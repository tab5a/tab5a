package com.tab5a.mobile.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.VendorEarningsSummaryDto
import com.tab5a.mobile.data.repository.VendorEarningsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VendorEarningsUiState(
    val summary: VendorEarningsSummaryDto? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class VendorEarningsViewModel(
    private val repository: VendorEarningsRepository = VendorEarningsRepository(ApiClient.vendorEarningsApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorEarningsUiState())
    val uiState: StateFlow<VendorEarningsUiState> = _uiState.asStateFlow()

    private var generation = 0L

    fun load() {
        val token = ++generation
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val summary = repository.getSummary()
                if (token != generation) return@launch
                _uiState.value = VendorEarningsUiState(summary = summary, isLoading = false, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Couldn't load your sales summary. Please try again."
                    )
                }
            }
        }
    }

    fun reset() {
        generation++
        _uiState.value = VendorEarningsUiState()
    }
}
