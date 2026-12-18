package com.tab5a.mobile.feature.support

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.VendorSupportApi
import com.tab5a.mobile.core.network.VendorSupportRequestDto
import com.tab5a.mobile.core.network.SubmitVendorSupportRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VendorSupportState(
    val requests: List<VendorSupportRequestDto> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class VendorSupportViewModel(private val api: VendorSupportApi = ApiClient.vendorSupportApi) : ViewModel() {
    private val mutableState = MutableStateFlow(VendorSupportState())
    val state = mutableState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            mutableState.update { it.copy(isLoading = true, error = null) }
            try {
                val page = api.mine()
                mutableState.update { it.copy(requests = page.content, isLoading = false) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableState.update { it.copy(isLoading = false, error = "Could not load support requests. Retry.") } }
        }
    }

    fun submit(category: String, description: String) {
        viewModelScope.launch {
            mutableState.update { it.copy(isSubmitting = true, error = null, message = null) }
            try {
                api.submit(SubmitVendorSupportRequestDto(category, description))
                val page = api.mine()
                mutableState.update { it.copy(requests = page.content, isSubmitting = false, message = "Support request submitted") }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableState.update { it.copy(isSubmitting = false, error = "Could not submit the request. Retry.") } }
        }
    }
}
