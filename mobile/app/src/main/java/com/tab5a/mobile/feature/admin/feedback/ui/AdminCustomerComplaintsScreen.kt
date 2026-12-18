package com.tab5a.mobile.feature.admin.feedback.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.feature.admin.feedback.AdminCustomerComplaintsViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

@Composable
fun AdminCustomerComplaintsScreen(viewModel:AdminCustomerComplaintsViewModel,modifier:Modifier=Modifier){
    val state by viewModel.state.collectAsState();LaunchedEffect(Unit){viewModel.load()}
    val selectedCase = state.cases.firstOrNull { it.id == state.selectedId }
    var response by remember(state.selectedId){mutableStateOf(selectedCase?.response.orEmpty())};var note by remember(state.selectedId){mutableStateOf(selectedCase?.internalNote.orEmpty())};var editStatus by remember(state.selectedId){mutableStateOf(selectedCase?.status ?: "OPEN")}
    Column(modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedTextField(value=state.search,onValueChange=viewModel::setSearch,label={Text("Search customer, kitchen, complaint")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(value=state.fromDate,onValueChange={viewModel.setDates(it,state.toDate)},label={Text("From YYYY-MM-DD")},modifier=Modifier.weight(1f),singleLine=true);OutlinedTextField(value=state.toDate,onValueChange={viewModel.setDates(state.fromDate,it)},label={Text("To YYYY-MM-DD")},modifier=Modifier.weight(1f),singleLine=true)}
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(null,"OPEN","IN_PROGRESS","RESOLVED").forEach{status->FilterChip(selected=state.status==status,onClick={viewModel.setStatus(status)},label={Text(status?.replace('_',' ')?:"All",fontSize=10.sp)})};IconButton(onClick=viewModel::load){Icon(Icons.Default.Refresh,contentDescription="Refresh")}}
        state.error?.let{Text(it,color=Color(0xFFB42318),fontSize=12.sp)};state.message?.let{Text(it,color=Color(0xFF15803D),fontSize=12.sp)}
        when{state.isLoading->Box(Modifier.fillMaxSize(),contentAlignment=androidx.compose.ui.Alignment.Center){CircularProgressIndicator(color=HarissaRed)};state.cases.isEmpty()->Box(Modifier.fillMaxSize(),contentAlignment=androidx.compose.ui.Alignment.Center){Column {Text("No customer complaints found",color=Tab5aTextSecondary);if(state.error!=null)TextButton(onClick=viewModel::load){Text("Retry")}}};else->LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(state.cases,key={it.id}){case->Card(Modifier.fillMaxWidth().clickable{viewModel.select(if(state.selectedId==case.id)null else case.id)},colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("${case.kitchenName} · ${case.customerName}",fontWeight=FontWeight.Bold,color=Tab5aTextPrimary);Text(case.status.replace('_',' '),color=HarissaRed,fontSize=10.sp)};Text("${case.category.replace('_',' ')} · ${case.createdAt.take(10)}",fontSize=11.sp,color=Tab5aTextSecondary);Text(case.description,fontSize=13.sp,color=Tab5aTextPrimary)
            if(state.selectedId==case.id){var menuExpanded by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={menuExpanded=true}){Text(editStatus.replace('_',' '))};DropdownMenu(expanded=menuExpanded,onDismissRequest={menuExpanded=false}){listOf("OPEN","IN_PROGRESS","RESOLVED").forEach{DropdownMenuItem(text={Text(it.replace('_',' '))},onClick={editStatus=it;menuExpanded=false})}}};OutlinedTextField(value=response,onValueChange={response=it},label={Text("Customer-visible response")},modifier=Modifier.fillMaxWidth(),minLines=2);OutlinedTextField(value=note,onValueChange={note=it},label={Text("Internal note (customer cannot see)")},modifier=Modifier.fillMaxWidth(),minLines=2);Button(onClick={viewModel.update(case.id,editStatus,response,note)},enabled=!state.isSaving,colors=ButtonDefaults.buttonColors(containerColor=HarissaRed)){Text(if(state.isSaving)"Saving…" else "Save update")}}
        }}}}}
    }
}
