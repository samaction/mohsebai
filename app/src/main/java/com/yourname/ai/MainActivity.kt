package com.yourname.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourname.ai.ui.theme.MohasibTheme
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.NumberFormat
import java.util.Locale

enum class AppNavTab {
    DASHBOARD,
    INVOICES,
    DEBTS,
    INVENTORY,
    AI_CHAT
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MohasibTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var isLoggedIn by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()

                    if (!isLoggedIn) {
                        LoginScreen(onLoginSuccess = { isLoggedIn = true })
                    } else {
                        MainDashboardScreen(onLogout = {
                            scope.launch {
                                SupabaseClient.client.auth.signOut()
                                isLoggedIn = false
                            }
                        })
                    }
                }
            }
        }
    }
}

private data class DashboardSummary(
    val liquidity: Double,
    val revenue: Double,
    val expenses: Double
)

@Serializable
private data class DashboardAccountRow(
    @SerialName("account_code") val accountCode: String,
    @SerialName("account_name") val accountName: String,
    val category: String,
    @SerialName("current_balance") val currentBalance: Double
)

private suspend fun loadDashboardSummary(): DashboardSummary {
    val client = SupabaseClient.client
    val userId = client.auth.currentUserOrNull()?.id ?: "main_user"
    val accounts = client.from("chart_of_accounts").select {
        filter { eq("user_id", userId) }
    }.decodeList<DashboardAccountRow>()

    val liquidity = accounts.asSequence()
        .filter { it.category == "ASSET" && it.isCashOrBankAccount() }
        .sumOf { it.currentBalance }
    val revenue = accounts.asSequence()
        .filter { it.category == "REVENUE" }
        .sumOf { it.currentBalance }
    val expenses = accounts.asSequence()
        .filter { it.category == "EXPENSE" }
        .sumOf { it.currentBalance }

    return DashboardSummary(liquidity, revenue, expenses)
}

private fun DashboardAccountRow.isCashOrBankAccount(): Boolean {
    val name = accountName.lowercase(Locale.ROOT)
    return accountCode.startsWith("10") || listOf("صندوق", "نقد", "بنك", "خزينة", "cash", "bank")
        .any { keyword -> name.contains(keyword) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(onLogout: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(AppNavTab.DASHBOARD) }
    var showAddEntry by remember { mutableStateOf(false) }
    var showAiChat by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<DashboardSummary?>(null) }
    var summaryLoading by remember { mutableStateOf(true) }
    var summaryFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            summary = loadDashboardSummary()
        } catch (_: Exception) {
            summaryFailed = true
        } finally {
            summaryLoading = false
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text("الرئيسية", fontWeight = FontWeight.SemiBold)
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, contentDescription = "تسجيل الخروج")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = currentTab == AppNavTab.DASHBOARD,
                    onClick = { currentTab = AppNavTab.DASHBOARD },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text("الرئيسية") }
                )
                NavigationBarItem(
                    selected = currentTab == AppNavTab.INVOICES,
                    onClick = { currentTab = AppNavTab.INVOICES },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                    label = { Text("الفواتير") }
                )
                NavigationBarItem(
                    selected = currentTab == AppNavTab.DEBTS,
                    onClick = { currentTab = AppNavTab.DEBTS },
                    icon = { Icon(Icons.Default.People, contentDescription = null) },
                    label = { Text("الذمم") }
                )
                NavigationBarItem(
                    selected = currentTab == AppNavTab.INVENTORY,
                    onClick = { currentTab = AppNavTab.INVENTORY },
                    icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
                    label = { Text("المخزون") }
                )
                NavigationBarItem(
                    selected = currentTab == AppNavTab.AI_CHAT,
                    onClick = { showAiChat = true },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    label = { Text("المساعد") }
                )
            }
        },
        floatingActionButton = {
            if (currentTab == AppNavTab.DASHBOARD) {
                ExtendedFloatingActionButton(
                    onClick = { showAddEntry = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("قيد جديد", fontWeight = FontWeight.SemiBold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (currentTab) {
                AppNavTab.DASHBOARD -> DashboardContent(
                    summary = summary,
                    isLoading = summaryLoading,
                    hasError = summaryFailed
                )
                AppNavTab.INVOICES -> SalesInvoicesScreen()
                AppNavTab.DEBTS -> CustomersDebtsScreen()
                AppNavTab.INVENTORY -> InventoryScreen()
                AppNavTab.AI_CHAT -> Unit
            }
        }
    }

    if (showAddEntry) {
        AddTransactionBottomSheet(
            onDismiss = { showAddEntry = false },
            onSave = { title, amount, type, category, paymentMethod, note ->
                scope.launch {
                    val methodLabel = when (paymentMethod) {
                        PaymentMethod.CASH -> "نقداً"
                        PaymentMethod.CREDIT -> "ذمة"
                        PaymentMethod.BANK -> "بنك"
                    }
                    db.transactionDao().insertTransaction(
                        TransactionEntity(
                            title = "$title [$methodLabel]",
                            amount = amount,
                            type = type,
                            category = category,
                            note = note
                        )
                    )
                }
            }
        )
    }

    if (showAiChat) {
        AiChatDialog(onDismiss = { showAiChat = false })
    }
}

@Composable
private fun DashboardContent(
    modifier: Modifier = Modifier,
    summary: DashboardSummary?,
    isLoading: Boolean,
    hasError: Boolean
) {
    val valueFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale.US)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "ملخصك المالي",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "السيولة المتاحة",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                )
                when {
                    isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    summary != null -> Text(
                        text = valueFormatter.format(summary.liquidity),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    else -> Text(
                        text = "—",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                if (hasError) {
                    Text(
                        text = "تعذر تحميل الأرصدة من Supabase",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                }
            }
        }

        SummaryMetricCard(
            title = "إجمالي الإيرادات",
            amount = summary?.revenue,
            isLoading = isLoading,
            hasError = hasError,
            formatter = valueFormatter,
            icon = Icons.Default.TrendingUp
        )
        SummaryMetricCard(
            title = "إجمالي المصروفات",
            amount = summary?.expenses,
            isLoading = isLoading,
            hasError = hasError,
            formatter = valueFormatter,
            icon = Icons.Default.TrendingDown
        )
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    amount: Double?,
    isLoading: Boolean,
    hasError: Boolean,
    formatter: NumberFormat,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        isLoading -> "جارٍ التحميل…"
                        amount != null -> formatter.format(amount)
                        hasError -> "غير متاح"
                        else -> "—"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

fun formatCurrency(amount: Double): String =
    NumberFormat.getCurrencyInstance(Locale.US).format(amount)
