package com.yourname.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun InventoryScreen() {
    val repository = remember { InventoryRepository() }; val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf(emptyList<InventoryItemRecord>()) }; var error by remember { mutableStateOf<String?>(null) }; var showAdd by remember { mutableStateOf(false) }
    fun refresh() { scope.launch { try { rows = repository.getItems(); error = null } catch(e: Exception) { error = e.message ?: "تعذر تحميل المخزون" } } }
    LaunchedEffect(Unit) { refresh() }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Column { Text("المخزون", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold); Text("الكميات تتغير من فواتير الشراء والبيع", color=MaterialTheme.colorScheme.onSurfaceVariant) }; Button(onClick={showAdd=true}) { Icon(Icons.Default.Add,null); Text("صنف") } }
        error?.let { Text(it, color=MaterialTheme.colorScheme.error) }
        if(rows.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) { Text("لا توجد أصناف مسجلة") }
        else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(rows) { row -> Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment=Alignment.CenterVertically) { Icon(Icons.Default.Inventory2,null,tint=MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(row.itemName,fontWeight=FontWeight.SemiBold); Text("${row.itemCode} · الكمية ${row.quantityInStock}",style=MaterialTheme.typography.bodySmall) }; Text(formatCurrency(row.unitSellingPrice)); IconButton(onClick={scope.launch { try { repository.deleteItem(row.id); refresh() } catch(e: Exception) { error=e.message } }}) { Icon(Icons.Default.Delete,"حذف",tint=MaterialTheme.colorScheme.error) } } } } }
    }
    if(showAdd) AddInventoryForm(onDismiss={showAdd=false}, onSave={code,name,category,buy,sell -> scope.launch { try { repository.createItem(code,name,category,buy,sell); showAdd=false; refresh() } catch(e: Exception) { error=e.message ?: "تعذر حفظ الصنف" } } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddInventoryForm(onDismiss:()->Unit,onSave:(String,String,String,Double,Double)->Unit) {
    var code by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }; var category by remember { mutableStateOf("عام") }; var buy by remember { mutableStateOf("") }; var sell by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest=onDismiss) { Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("صنف مخزون جديد",style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(name,{name=it},label={Text("اسم الصنف")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(code,{code=it},label={Text("الكود")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(category,{category=it},label={Text("الفئة")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(buy,{buy=it},label={Text("تكلفة الوحدة")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(sell,{sell=it},label={Text("سعر البيع")},modifier=Modifier.fillMaxWidth())
        Text("يبدأ رصيد الصنف بصفر. أدخل الكميات عبر فاتورة مشتريات حتى يسجل المخزون محاسبياً.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(modifier=Modifier.fillMaxWidth(),onClick={ val b=buy.toDoubleOrNull();val s=sell.toDoubleOrNull();if(name.isNotBlank()&&code.isNotBlank()&&b!=null&&s!=null)onSave(code,name,category,b,s) }) { Text("حفظ الصنف") }
    } }
}
