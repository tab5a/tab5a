package com.tab5a.mobile.feature.support.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.feature.support.CustomerComplaintsViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

private val ComplaintCategories = listOf("ORDER_ISSUE", "FOOD_QUALITY", "SAFETY_CONCERN", "SERVICE", "OTHER")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerComplaintsScreen(kitchenId: Long, kitchenName: String, viewModel: CustomerComplaintsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var category by remember { mutableStateOf(ComplaintCategories.first()) }
    var description by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(state.message) { if (state.message == "Complaint submitted") description = "" }
    Scaffold(topBar={TopAppBar(title={Text("Report $kitchenName")},navigationIcon={IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,contentDescription="Back")}})},containerColor=Color(0xFFFAF8F5)) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors=CardDefaults.cardColors(containerColor=Color.White)) { Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("Submit a private complaint",fontWeight=FontWeight.Bold,color=Tab5aTextPrimary)
                    Text("Choose a category",color=Tab5aTextSecondary,fontSize=13.sp)
                    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){ComplaintCategories.chunked(3).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){row.forEach{value->FilterChip(selected=category==value,onClick={category=value},label={Text(value.replace('_',' ').lowercase().replaceFirstChar(Char::uppercase),fontSize=10.sp)})}}}}
                    OutlinedTextField(value=description,onValueChange={description=it.take(2000)},label={Text("What happened?")},modifier=Modifier.fillMaxWidth(),minLines=3)
                    state.error?.let{Text(it,color=Color(0xFFB42318),fontSize=12.sp)}
                    state.message?.let{Text(it,color=Color(0xFF15803D),fontSize=12.sp)}
                    Button(onClick={viewModel.submit(kitchenId,category,description)},enabled=!state.isSubmitting&&description.isNotBlank(),modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=HarissaRed)){if(state.isSubmitting) CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp) else Text("Submit complaint")}
                }}
            }
            item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("My complaints",fontWeight=FontWeight.Bold,color=Tab5aTextPrimary);IconButton(onClick=viewModel::load){Icon(Icons.Default.Refresh,contentDescription="Refresh")}} }
            if(state.isLoading) item { Box(Modifier.fillMaxWidth(),contentAlignment=androidx.compose.ui.Alignment.Center){CircularProgressIndicator(color=HarissaRed)} }
            else if(state.error!=null&&state.complaints.isEmpty()) item { TextButton(onClick=viewModel::load){Text("Retry loading complaints")} }
            else if(state.complaints.isEmpty()) item { Text("You have not submitted any complaints yet.",color=Tab5aTextSecondary) }
            items(state.complaints,key={it.id}) { complaint -> Card(colors=CardDefaults.cardColors(containerColor=Color.White),modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(complaint.kitchenName,fontWeight=FontWeight.SemiBold,color=Tab5aTextPrimary);Text(complaint.status.replace('_',' '),color=HarissaRed,fontSize=11.sp)}
                Text(complaint.category.replace('_',' '),fontSize=11.sp,color=Tab5aTextSecondary);Text(complaint.description,fontSize=13.sp,color=Tab5aTextPrimary)
                complaint.response?.takeIf{it.isNotBlank()}?.let{HorizontalDivider();Text("Support response",fontWeight=FontWeight.SemiBold,fontSize=12.sp);Text(it,fontSize=13.sp)}
                Text(complaint.createdAt.take(10),fontSize=10.sp,color=Tab5aTextSecondary)
            } } }
        }
    }
}
