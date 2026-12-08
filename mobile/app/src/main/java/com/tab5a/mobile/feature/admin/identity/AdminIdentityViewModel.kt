package com.tab5a.mobile.feature.admin.identity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.AdminIdentityDto
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.data.repository.AdminIdentityRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminIdentityUiState(
    val identity: AdminIdentityDto? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AdminIdentityViewModel(
    private val repository: AdminIdentityRepository =
        AdminIdentityRepository(ApiClient.adminIdentityApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminIdentityUiState())
    val uiState: StateFlow<AdminIdentityUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    fun loadIdentity() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = AdminIdentityUiState(isLoading = true)
            try {
                val identity = repository.getCurrentAdmin()
                _uiState.update { it.copy(identity = identity, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Could not load admin identity"
                    )
                }
            }
        }
    }

    fun clearIdentity() {
        loadJob?.cancel()
        loadJob = null
        _uiState.value = AdminIdentityUiState()
    }
}
