package com.yourname.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialReportsDialog(onDismiss:()->Unit){
    val repository=remember{AccountingReportsRepository()};val scope=rememberCoroutineScope();var report by remember{mutableStateOf<FinancialReport?>(null)};var error by remember{mutableStateOf<String?>(null)};var selected by remember{mutableStateOf(0)}
    LaunchedEffect(Unit){try{report=repository.load()}catch(e:Exception){error=e.message?:"تعذر تحميل التقرير"}}
    ModalBottomSheet(onDismissRequest=onDismiss){Column(Modifier.fillMaxWidth().fillMaxHeight(.86f).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("التقارير المحاسبية",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);ScrollableTabRow(selectedTabIndex=selected){listOf("ميزان المراجعة","قائمة الدخل","الميزانية").forEachIndexed{i,t->Tab(selected==i,{selected=i},text={Text(t)})}}
        when { report==null&&error==null -> CircularProgressIndicator();error!=null -> Text(error!!,color=MaterialTheme.colorScheme.error);else->{val r=report!!;when(selected){0->LazyColumn{items(r.trialBalance){row->Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text("${row.account.code} · ${row.account.name}",fontWeight=FontWeight.Medium);Text("مدين ${formatCurrency(row.debits)} | دائن ${formatCurrency(row.credits)}",style=MaterialTheme.typography.bodySmall)};Text(formatCurrency(row.balance))}}};1->Column(verticalArrangement=Arrangement.spacedBy(12.dp)){ReportValue("الإيرادات",r.revenue);ReportValue("المصروفات",r.expense);HorizontalDivider();ReportValue("صافي الربح",r.netProfit)};else->Column(verticalArrangement=Arrangement.spacedBy(12.dp)){ReportValue("الأصول",r.assets);ReportValue("الخصوم",r.liabilities);ReportValue("حقوق الملكية",r.equity);ReportValue("الأرباح الحالية",r.netProfit)}}}}
    }}
}
@Composable private fun ReportValue(label:String,value:Double){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Text(formatCurrency(value),fontWeight=FontWeight.Bold)}}
