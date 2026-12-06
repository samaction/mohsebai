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
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(onLogout: () -> Unit) {
    val accountingRepository = remember { AccountingRepository() }
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(AppNavTab.DASHBOARD) }
    var showNewJournalEntry by remember { mutableStateOf(false) }
    var showChartOfAccounts by remember { mutableStateOf(false) }
    var showFinancialReports by remember { mutableStateOf(false) }
    var showAiChat by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<AccountingBalances?>(null) }
    var summaryLoading by remember { mutableStateOf(true) }
    var summaryFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            summary = accountingRepository.getBalances()
        } catch (_: Exception) {
            summaryFailed = true
        } finally {
            summaryLoading = false
        }
    }

    LaunchedEffect(currentTab) {
        if (currentTab == AppNavTab.DASHBOARD) {
            try {
                summary = accountingRepository.getBalances()
                summaryFailed = false
            } catch (_: Exception) {
                summaryFailed = true
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text("الرئيسية", fontWeight = FontWeight.SemiBold)
                },
                actions = {
                    IconButton(onClick = { showChartOfAccounts = true }) {
                        Icon(Icons.Default.AccountTree, contentDescription = "دليل الحسابات")
                    }
                    IconButton(onClick = { showFinancialReports = true }) {
                        Icon(Icons.Default.Assessment, contentDescription = "التقارير")
                    }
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
                    onClick = { showNewJournalEntry = true },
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

    if (showNewJournalEntry) {
        NewJournalEntrySheet(
            repository = accountingRepository,
            onDismiss = { showNewJournalEntry = false },
            onSaved = {
                showNewJournalEntry = false
                scope.launch {
                    try {
                        summary = accountingRepository.getBalances()
                        summaryFailed = false
                    } catch (_: Exception) {
                        summaryFailed = true
                    }
                }
            }
        )
    }

    if (showChartOfAccounts) {
        ChartOfAccountsDialog(
            repository = accountingRepository,
            onDismiss = { showChartOfAccounts = false }
        )
    }

    if (showFinancialReports) {
        FinancialReportsDialog(onDismiss = { showFinancialReports = false })
    }

    if (showAiChat) {
        AiChatDialog(onDismiss = { showAiChat = false })
    }
}

@Composable
private fun DashboardContent(
    modifier: Modifier = Modifier,
    summary: AccountingBalances?,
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
                    text = "إجمالي الأصول",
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
                        text = valueFormatter.format(summary.assets),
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
            title = "إجمالي الخصوم",
            amount = summary?.liabilities,
            isLoading = isLoading,
            hasError = hasError,
            formatter = valueFormatter,
            icon = Icons.Default.AccountBalance
        )
        SummaryMetricCard(
            title = "صافي الربح",
            amount = summary?.netProfit,
            isLoading = isLoading,
            hasError = hasError,
            formatter = valueFormatter,
            icon = Icons.Default.ShowChart
        )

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

        if (summary != null) {
            val maxValue = maxOf(summary.revenue, summary.expenses, 1.0)
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("توزيع الإيرادات والمصروفات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("الإيرادات", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { (summary.revenue / maxValue).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text("المصروفات", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { (summary.expenses / maxValue).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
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
