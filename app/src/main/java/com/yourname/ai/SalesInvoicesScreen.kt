package com.yourname.ai

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun SalesInvoicesScreen() {
    val repository = remember { InvoiceRepository() }
    val inventoryRepository = remember { InventoryRepository() }
    val contactRepository = remember { ContactRepository() }
    val scope = rememberCoroutineScope()
    var invoices by remember { mutableStateOf(emptyList<InvoiceRecord>()) }
    var items by remember { mutableStateOf(emptyList<InventoryItemRecord>()) }
    var contacts by remember { mutableStateOf(emptyList<ContactRecord>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    fun refresh() { scope.launch {
        loading = true
        try { invoices = repository.getInvoices(); items = inventoryRepository.getItems(); contacts = contactRepository.getContacts() }
        catch (e: Exception) { error = e.message ?: "تعذر تحميل الفواتير" }
        finally { loading = false }
    } }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("الفواتير", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text("المبيعات والمشتريات المرحّلة", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Button(onClick = { showCreate = true }) { Text("فاتورة جديدة") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        when { loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            invoices.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("لا توجد فواتير مسجلة") }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(invoices) { inv ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text(inv.invoiceNumber, fontWeight = FontWeight.Bold); Text("${inv.customerOrSupplier} · ${if (inv.type == "SALE") "مبيعات" else "مشتريات"}", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(formatCurrency(inv.totalAmount), fontWeight = FontWeight.SemiBold)
                } }
            } }
        }
    }
    if (showCreate) CreateInvoiceForm(items, contacts, onDismiss = { showCreate = false }, onSave = { type, contact, payment, lines ->
        scope.launch { try { repository.createInvoice(type, contact.id, contact.name, payment, lines); showCreate = false; error = null; refresh() } catch (e: Exception) { error = e.message ?: "تعذر إنشاء الفاتورة" } }
    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateInvoiceForm(items: List<InventoryItemRecord>, contacts: List<ContactRecord>, onDismiss: () -> Unit, onSave: (InvoiceType, ContactRecord, PaymentMethod, List<InvoiceLineDraft>) -> Unit) {
    val context = LocalContext.current
    var type by remember { mutableStateOf(InvoiceType.SALE) }
    var payment by remember { mutableStateOf(PaymentMethod.CASH) }
    var contact by remember { mutableStateOf<ContactRecord?>(null) }
    var item by remember { mutableStateOf<InventoryItemRecord?>(null) }
    var quantity by remember { mutableStateOf("1") }
    var unitPrice by remember { mutableStateOf("") }
    var expandedContact by remember { mutableStateOf(false) }
    var expandedItem by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val validContacts = contacts.filter { it.type == if (type == InvoiceType.SALE) "CUSTOMER" else "SUPPLIER" }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("فاتورة جديدة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(type == InvoiceType.SALE, { type = InvoiceType.SALE; contact = null }, label = { Text("مبيعات") })
                FilterChip(type == InvoiceType.PURCHASE, { type = InvoiceType.PURCHASE; contact = null }, label = { Text("مشتريات") })
            }
            ExposedDropdownMenuBox(expanded = expandedContact, onExpandedChange = { expandedContact = it }) {
                OutlinedTextField(contact?.name ?: "", { }, readOnly = true, label = { Text(if(type == InvoiceType.SALE) "العميل" else "المورد") }, modifier = Modifier.fillMaxWidth().menuAnchor())
                ExposedDropdownMenu(expanded = expandedContact, onDismissRequest = { expandedContact = false }) { validContacts.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { contact = c; expandedContact = false }) } }
            }
            ExposedDropdownMenuBox(expanded = expandedItem, onExpandedChange = { expandedItem = it }) {
                OutlinedTextField(item?.itemName ?: "", { }, readOnly = true, label = { Text("الصنف (${items.size})") }, modifier = Modifier.fillMaxWidth().menuAnchor())
                ExposedDropdownMenu(expanded = expandedItem, onDismissRequest = { expandedItem = false }) { items.forEach { p -> DropdownMenuItem(text = { Text("${p.itemName} · المتاح ${p.quantityInStock}") }, onClick = { item = p; unitPrice = if(type == InvoiceType.SALE) p.unitSellingPrice.toString() else p.unitPurchasePrice.toString(); expandedItem = false }) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(quantity, { quantity = it }, label = { Text("الكمية") }, modifier = Modifier.weight(1f))
                OutlinedTextField(unitPrice, { unitPrice = it }, label = { Text("سعر الوحدة") }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PaymentMethod.entries.forEach { p -> FilterChip(payment == p, { payment = p }, label = { Text(when(p) { PaymentMethod.CASH -> "نقد"; PaymentMethod.BANK -> "بنك"; PaymentMethod.CREDIT -> "آجل" }) }) } }
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent("android.media.action.IMAGE_CAPTURE")) }.onFailure { error = "تعذر فتح الكاميرا" } }) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(6.dp)); Text("تصوير فاتورة · OCR قريباً") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(enabled = !busy && contact != null && item != null, modifier = Modifier.fillMaxWidth(), onClick = {
                val q = quantity.toDoubleOrNull(); val price = unitPrice.toDoubleOrNull(); val selected = item
                if(q == null || price == null || q <= 0 || price < 0) error = "أدخل كمية وسعراً صحيحين"
                else if(type == InvoiceType.SALE && selected != null && q > selected.quantityInStock) error = "الكمية المطلوبة أكبر من المخزون"
                else { busy = true; val c = contact!!; onSave(type, c, payment, listOf(InvoiceLineDraft(selected!!.id,q,price))); busy = false }
            }) { if(busy) CircularProgressIndicator(Modifier.size(20.dp)) else Text("حفظ وترحيل الفاتورة") }
        }
    }
}
