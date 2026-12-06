package com.yourname.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

data class ChatMessage(val sender: String, val text: String, val timestamp: Long = System.currentTimeMillis())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatDialog(onDismiss: () -> Unit) {
    val scope=rememberCoroutineScope();val repository=remember{AiAccountantRepository()};val memory=remember{SupabaseMemoryManager()}
    var query by remember{mutableStateOf("")};var loading by remember{mutableStateOf(false)};var error by remember{mutableStateOf<String?>(null)}
    var messages by remember{mutableStateOf(listOf(ChatMessage("AI","اسأل عن أرصدة الحسابات أو نتائج النشاط. الإجابات للقراءة فقط وتعتمد على بيانات Supabase.")))}
    ModalBottomSheet(onDismissRequest=onDismiss){Column(Modifier.fillMaxWidth().fillMaxHeight(.85f).padding(16.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.AutoAwesome,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(8.dp));Column{Text("المساعد المحاسبي",fontWeight=FontWeight.Bold);Text("بيانات الحساب الفعلية · قراءة فقط",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}};IconButton(onClick=onDismiss){Icon(Icons.Default.Close,"إغلاق")}}
        HorizontalDivider();Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){items(messages){m->ChatBubbleItem(m)}}
        error?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
        Row(verticalAlignment=Alignment.CenterVertically){OutlinedTextField(query,{query=it},modifier=Modifier.weight(1f),placeholder={Text("مثال: ما صافي الربح؟")},enabled=!loading,shape=RoundedCornerShape(24.dp),singleLine=true);Spacer(Modifier.width(8.dp));IconButton(enabled=!loading&&query.isNotBlank(),onClick={val prompt=query.trim();query="";messages=messages+ChatMessage("USER",prompt);loading=true;error=null;scope.launch{try{val answer=repository.ask(prompt);messages=messages+ChatMessage("AI",answer);runCatching{memory.saveMemorySnippet("assistant_recent_context",(prompt+"\n"+answer).takeLast(1800))}}catch(e:Exception){error=e.message?:"تعذر الحصول على إجابة";messages=messages+ChatMessage("AI",error!!)}finally{loading=false}}},modifier=Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary,CircleShape)){if(loading)CircularProgressIndicator(Modifier.size(20.dp),color=Color.White,strokeWidth=2.dp)else Icon(Icons.Default.Send,"إرسال",tint=Color.White)}}
    }}
}

@Composable
fun ChatBubbleItem(message:ChatMessage){val user=message.sender=="USER";Row(Modifier.fillMaxWidth(),horizontalArrangement=if(user)Arrangement.End else Arrangement.Start){Surface(color=if(user)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(16.dp),modifier=Modifier.widthIn(max=300.dp)){Text(message.text,Modifier.padding(13.dp),color=if(user)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)}}}
