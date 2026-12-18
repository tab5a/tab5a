package com.tab5a.mobile.feature.support

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CustomerComplaintDto
import com.tab5a.mobile.core.network.CustomerComplaintsApi
import com.tab5a.mobile.core.network.SubmitCustomerComplaintRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerComplaintsState(
    val complaints: List<CustomerComplaintDto> = emptyList(), val isLoading: Boolean = false,
    val isSubmitting: Boolean = false, val error: String? = null, val message: String? = null
)

class CustomerComplaintsViewModel(private val api: CustomerComplaintsApi = ApiClient.customerComplaintsApi) : ViewModel() {
    private val mutableState = MutableStateFlow(CustomerComplaintsState())
    val state = mutableState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            mutableState.update { it.copy(isLoading = true, error = null) }
            try { val page=api.mine();mutableState.update{it.copy(isLoading=false,complaints=page.content)} }
            catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isLoading=false,error="Could not load your complaints. Check your connection and retry.")}}
        }
    }
    fun submit(kitchenId:Long,category:String,description:String) {
        viewModelScope.launch {
            mutableState.update{it.copy(isSubmitting=true,error=null,message=null)}
            try { api.submit(SubmitCustomerComplaintRequestDto(kitchenId,category,description));val page=api.mine();mutableState.update{it.copy(isSubmitting=false,complaints=page.content,message="Complaint submitted")}}
            catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isSubmitting=false,error="Could not submit the complaint. Please retry.")}}
        }
    }
}
