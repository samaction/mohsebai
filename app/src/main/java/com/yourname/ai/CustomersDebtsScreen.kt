package com.yourname.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun CustomersDebtsScreen() {
    val repository=remember{ContactRepository()};val scope=rememberCoroutineScope();var type by remember{mutableStateOf(ContactType.CUSTOMER)};var contacts by remember{mutableStateOf(emptyList<ContactRecord>())};var error by remember{mutableStateOf<String?>(null)};var showAdd by remember{mutableStateOf(false)}
    fun refresh(){scope.launch{try{contacts=repository.getContacts(type);error=null}catch(e:Exception){error=e.message?:"تعذر تحميل جهات التعامل"}}}
    LaunchedEffect(type){refresh()}
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text("العملاء والموردون",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text("الأرصدة تتحدث عند ترحيل الفواتير",color=MaterialTheme.colorScheme.onSurfaceVariant)};Button(onClick={showAdd=true}){Icon(Icons.Default.Add,null);Text("إضافة")}}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ContactType.entries.forEach{t->FilterChip(type==t,{type=t},label={Text(if(t==ContactType.CUSTOMER)"العملاء" else "الموردون")})}}
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        if(contacts.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Icon(Icons.Default.People,null);Spacer(Modifier.width(8.dp));Text("لا توجد جهات تعامل")}
        else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(contacts){contact->Card(Modifier.fillMaxWidth()){Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text(contact.name,fontWeight=FontWeight.SemiBold);Text(contact.phone.ifBlank{"لا يوجد هاتف"},style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Text(formatCurrency(contact.totalBalance),fontWeight=FontWeight.Bold)}}}}
    }
    if(showAdd)AddContactForm(type,{showAdd=false}){name,phone,newType->scope.launch{try{repository.createContact(name,phone,newType);showAdd=false;refresh()}catch(e:Exception){error=e.message?:"تعذر حفظ جهة التعامل"}}}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddContactForm(default:ContactType,onDismiss:()->Unit,onSave:(String,String,ContactType)->Unit){var name by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")};var type by remember{mutableStateOf(default)}
    ModalBottomSheet(onDismissRequest=onDismiss){Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("جهة تعامل جديدة",style=MaterialTheme.typography.titleLarge);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ContactType.entries.forEach{t->FilterChip(type==t,{type=t},label={Text(if(t==ContactType.CUSTOMER)"عميل" else "مورد")})}};OutlinedTextField(name,{name=it},label={Text("الاسم")},modifier=Modifier.fillMaxWidth());OutlinedTextField(phone,{phone=it},label={Text("الهاتف")},modifier=Modifier.fillMaxWidth());Text("الرصيد الافتتاحي غير مدعوم؛ سجل الأرصدة عبر القيود والفواتير.",style=MaterialTheme.typography.bodySmall);Button(onClick={if(name.isNotBlank())onSave(name,phone,type)},modifier=Modifier.fillMaxWidth()){Text("حفظ")}}}
}
