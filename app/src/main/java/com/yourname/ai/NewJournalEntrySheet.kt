package com.yourname.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewJournalEntrySheet(
    repository: AccountingRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var accounts by remember { mutableStateOf<List<AccountingAccount>>(emptyList()) }
    var isLoadingAccounts by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var debitAccountCode by remember { mutableStateOf("") }
    var creditAccountCode by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var statement by remember { mutableStateOf("") }
    var entryDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repository) {
        try {
            accounts = repository.getAccounts()
            debitAccountCode = accounts.firstOrNull { it.code == "1010" }?.code
                ?: accounts.firstOrNull()?.code.orEmpty()
            creditAccountCode = accounts.firstOrNull { it.code == "4010" }?.code
                ?: accounts.firstOrNull { it.code != debitAccountCode }?.code.orEmpty()
        } catch (error: Exception) {
            errorMessage = error.localizedMessage ?: "تعذر تحميل الحسابات"
        } finally {
            isLoadingAccounts = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "قيد يومية جديد",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "أدخل الطرفين بالقيمة نفسها ليبقى القيد متوازناً.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isLoadingAccounts) {
                CircularProgressIndicator()
            } else if (accounts.isNotEmpty()) {
                AccountPicker(
                    label = "الحساب المدين",
                    accounts = accounts,
                    selectedCode = debitAccountCode,
                    onSelect = { debitAccountCode = it }
                )
                AccountPicker(
                    label = "الحساب الدائن",
                    accounts = accounts,
                    selectedCode = creditAccountCode,
                    onSelect = { creditAccountCode = it }
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("المبلغ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = statement,
                    onValueChange = { statement = it; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("بيان القيد") },
                    minLines = 2,
                    maxLines = 4
                )
                TextButton(onClick = { showDatePicker = true }) {
                    Text("التاريخ: ${formatEntryDate(entryDate)}")
                }
            } else if (!isLoadingAccounts && errorMessage == null) {
                Text(
                    text = "لا توجد حسابات متاحة لهذا المستخدم.",
                    color = MaterialTheme.colorScheme.error
                )
            }

            errorMessage?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || !amount.isFinite() || amount <= 0) {
                        errorMessage = "أدخل مبلغاً صحيحاً أكبر من صفر"
                    } else if (statement.isBlank()) {
                        errorMessage = "اكتب بيان القيد"
                    } else if (debitAccountCode == creditAccountCode) {
                        errorMessage = "اختر حسابين مختلفين"
                    } else {
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            try {
                                repository.postDoubleEntry(
                                    debitAccountCode = debitAccountCode,
                                    creditAccountCode = creditAccountCode,
                                    debitAmount = amount,
                                    creditAmount = amount,
                                    statement = statement,
                                    dateMillis = entryDate
                                )
                                onSaved()
                            } catch (error: Exception) {
                                errorMessage = error.localizedMessage ?: "تعذر حفظ القيد"
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoadingAccounts && accounts.size >= 2 && !isSaving
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.height(0.dp))
                } else {
                    Text("حفظ القيد المتوازن")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = entryDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { entryDate = it }
                    showDatePicker = false
                }) { Text("تم") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPicker(
    label: String,
    accounts: List<AccountingAccount>,
    selectedCode: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.code == selectedCode }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selected?.let { "${it.code} · ${it.name}" }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = { Text("${account.code} · ${account.name}") },
                    onClick = {
                        onSelect(account.code)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun formatEntryDate(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
