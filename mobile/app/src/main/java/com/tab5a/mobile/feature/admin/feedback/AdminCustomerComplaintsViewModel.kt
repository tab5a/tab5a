package com.tab5a.mobile.feature.admin.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminCustomerComplaintsState(val cases:List<AdminCustomerComplaintDto> = emptyList(),val search:String="",val status:String?=null,val fromDate:String="",val toDate:String="",val isLoading:Boolean=false,val error:String?=null,val selectedId:Long?=null,val isSaving:Boolean=false,val message:String?=null)
class AdminCustomerComplaintsViewModel(private val api:CustomerComplaintsApi=ApiClient.customerComplaintsApi):ViewModel(){
    private val mutableState=MutableStateFlow(AdminCustomerComplaintsState());val state=mutableState.asStateFlow()
    fun setSearch(value:String){mutableState.update{it.copy(search=value)};load()}
    fun setStatus(value:String?){mutableState.update{it.copy(status=value)};load()}
    fun setDates(from:String,to:String){mutableState.update{it.copy(fromDate=from,toDate=to)}}
    fun load(){val s=mutableState.value;viewModelScope.launch{mutableState.update{it.copy(isLoading=true,error=null)};try{val p=api.adminList(search=s.search.takeIf{it.isNotBlank()},status=s.status,fromDate=s.fromDate.takeIf{it.isNotBlank()},toDate=s.toDate.takeIf{it.isNotBlank()});mutableState.update{it.copy(cases=p.content,isLoading=false)}}catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isLoading=false,error="Could not load complaints. Retry.")}}}}
    fun select(id:Long?){mutableState.update{it.copy(selectedId=id,message=null)}}
    fun update(id:Long,status:String,response:String,note:String){viewModelScope.launch{mutableState.update{it.copy(isSaving=true,error=null)};try{api.adminUpdate(id,UpdateSupportCaseRequestDto(status,response.takeIf{it.isNotBlank()},note.takeIf{it.isNotBlank()}));mutableState.update{it.copy(isSaving=false,message="Complaint updated")};load()}catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isSaving=false,error="Could not update the complaint. Retry.")}}}}
}
