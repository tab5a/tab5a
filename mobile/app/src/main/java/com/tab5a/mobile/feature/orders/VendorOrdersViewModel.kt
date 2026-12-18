package com.tab5a.mobile.feature.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.data.repository.VendorOrdersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The choices in the vendor's availability menu (ORD-01, TAB-312). */
enum class AvailabilityChoice(val label: String, val status: String, val busyMinutes: Int?) {
    OPEN("Open", "OPEN", null),
    BUSY_30("Busy for 30 min", "BUSY", 30),
    BUSY_60("Busy for 60 min", "BUSY", 60),
    CLOSED("Closed", "CLOSED", null)
}

data class VendorOrdersUiState(
    val orders: List<VendorOrderDto> = emptyList(),
    val selectedSection: OrderSection = OrderSection.NEW,
    val hasLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val availability: VendorKitchenAvailabilityDto? = null,
    val isUpdatingAvailability: Boolean = false,
    val availabilityError: String? = null
) {
    fun ordersIn(section: OrderSection): List<VendorOrderDto> = orders.filter { it.status == section.status }
    fun count(section: OrderSection): Int = orders.count { it.status == section.status }
}

/**
 * The vendor's live order queue (ORD-02, TAB-315) and their Open / Busy / Closed switch (TAB-312).
 * Loads when the screen opens and on pull-to-refresh; there's no polling (pushes come with ORD-06).
 */
class VendorOrdersViewModel(
    private val repository: VendorOrdersRepository =
        VendorOrdersRepository(ApiClient.vendorOrdersApi, ApiClient.vendorAvailabilityApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorOrdersUiState())
    val uiState: StateFlow<VendorOrdersUiState> = _uiState.asStateFlow()

    // bumped on reset (logout) so a late answer for the previous vendor is dropped
    private var generation = 0L

    /** First load when the Orders tab opens; later calls refresh quietly. */
    fun load() = fetch(refreshing = _uiState.value.hasLoaded)

    fun refresh() = fetch(refreshing = true)

    fun selectSection(section: OrderSection) {
        _uiState.update { it.copy(selectedSection = section) }
    }

    fun setAvailability(choice: AvailabilityChoice) {
        val token = generation
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingAvailability = true, availabilityError = null) }
            try {
                val updated = repository.setAvailability(choice.status, choice.busyMinutes)
                if (token != generation) return@launch
                _uiState.update { it.copy(availability = updated, isUpdatingAvailability = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(isUpdatingAvailability = false, availabilityError = "Couldn't change your status. Please try again.")
                }
            }
        }
    }

    fun reset() {
        generation++
        _uiState.value = VendorOrdersUiState()
    }

    private fun fetch(refreshing: Boolean) {
        val token = generation
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = !refreshing, isRefreshing = refreshing, error = null)
            }
            try {
                val orders = repository.getActiveOrders()
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(orders = orders, hasLoaded = true, isLoading = false, isRefreshing = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = "Couldn't load your orders. Pull down to try again.")
                }
            }
            // the status is separate so a hiccup there never hides the orders
            try {
                val availability = repository.getAvailability()
                if (token != generation) return@launch
                _uiState.update { it.copy(availability = availability, availabilityError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update { it.copy(availabilityError = "Couldn't load your status.") }
            }
        }
    }
}
