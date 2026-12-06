package com.yourname.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartOfAccountsDialog(
    repository: AccountingRepository,
    onDismiss: () -> Unit
) {
    var accounts by remember { mutableStateOf<List<AccountingAccount>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repository) {
        try {
            accounts = repository.getAccounts()
        } catch (e: Exception) {
            error = e.localizedMessage ?: "تعذر تحميل دليل الحسابات"
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.85f).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("دليل الحسابات", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Text("الحسابات وأرصدتها الحالية من قاعدة البيانات.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            when {
                loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = {
                        loading = true
                        error = null
                        scope.launch {
                            try { accounts = repository.getAccounts() }
                            catch (e: Exception) { error = e.localizedMessage ?: "تعذر تحميل دليل الحسابات" }
                            finally { loading = false }
                        }
                    }) { Text("إعادة المحاولة") }
                }
                accounts.isEmpty() -> Text("لا توجد حسابات لهذا المستخدم.")
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(accounts, key = { it.id }) { account -> AccountCardItem(account) }
                }
            }
        }
    }
}

@Composable
private fun AccountCardItem(account: AccountingAccount) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${account.code} · ${account.name}", fontWeight = FontWeight.SemiBold)
                Text(account.category.toArabic(), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Text(NumberFormat.getCurrencyInstance(Locale.US).format(account.balance), fontWeight = FontWeight.Bold)
        }
    }
}

private fun AccountCategory.toArabic(): String = when (this) {
    AccountCategory.ASSET -> "أصول"
    AccountCategory.LIABILITY -> "خصوم"
    AccountCategory.EQUITY -> "حقوق الملكية"
    AccountCategory.REVENUE -> "إيرادات"
    AccountCategory.EXPENSE -> "مصروفات"
}
