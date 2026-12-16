package com.tab5a.mobile.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.VendorNotificationDto
import com.tab5a.mobile.data.repository.VendorNotificationsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VendorNotificationsUiState(
    val notifications: List<VendorNotificationDto> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class VendorNotificationsViewModel(
    private val repository: VendorNotificationsRepository =
        VendorNotificationsRepository(ApiClient.vendorNotificationsApi)
) : ViewModel() {
    private val _uiState = MutableStateFlow(VendorNotificationsUiState())
    val uiState: StateFlow<VendorNotificationsUiState> = _uiState.asStateFlow()

    fun loadNotifications() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val response = repository.listNotifications()
                _uiState.update {
                    it.copy(notifications = response.content, isLoading = false, errorMessage = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Could not load notifications.")
                }
            }
        }
    }

    fun clear() {
        _uiState.value = VendorNotificationsUiState()
    }
}
