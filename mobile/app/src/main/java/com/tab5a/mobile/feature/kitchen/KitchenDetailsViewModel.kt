package com.tab5a.mobile.feature.kitchen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.data.repository.KitchenDiscoveryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Customer location sent with the kitchen details request; null when permission was not granted. */
data class CustomerLocation(val latitude: Double, val longitude: Double)

data class KitchenDetailsUiState(
    val kitchenId: Long? = null,
    val isLoading: Boolean = false,
    val details: KitchenDetailsDto? = null,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null
)

/** Kitchen page profile and delivery quote (KIT-01 / TAB-180). */
class KitchenDetailsViewModel(
    private val repository: KitchenDiscoveryRepository =
        KitchenDiscoveryRepository(ApiClient.kitchenDiscoveryApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(KitchenDetailsUiState())
    val uiState: StateFlow<KitchenDetailsUiState> = _uiState.asStateFlow()

    private var lastLocation: CustomerLocation? = null
    private var loadJob: Job? = null

    /**
     * Loads a kitchen straight away. The last known location (if any) is used for the quote;
     * a fresher one arrives later through [updateLocation].
     */
    fun open(kitchenId: Long, location: CustomerLocation? = null) {
        if (location != null) lastLocation = location
        load(kitchenId)
    }

    /**
     * Called when the customer's location is ready. Reloads the open kitchen so the delivery quote
     * uses it; the profile already on screen stays while this runs.
     */
    fun updateLocation(kitchenId: Long, location: CustomerLocation?) {
        if (location == null || location == lastLocation) return
        lastLocation = location
        val state = _uiState.value
        if (state.kitchenId == kitchenId && !state.isNotFound) load(kitchenId)
    }

    fun retry() {
        _uiState.value.kitchenId?.let { load(it) }
    }

    private fun load(kitchenId: Long) {
        loadJob?.cancel()
        // keep the current details while refreshing the same kitchen, clear them for a new one
        val keep = _uiState.value.details?.takeIf { it.id == kitchenId }
        _uiState.value = KitchenDetailsUiState(kitchenId = kitchenId, isLoading = true, details = keep)

        loadJob = viewModelScope.launch {
            try {
                val details = repository.getKitchenDetails(
                    kitchenId = kitchenId,
                    lat = lastLocation?.latitude,
                    lng = lastLocation?.longitude
                )
                _uiState.value = KitchenDetailsUiState(kitchenId = kitchenId, details = details)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _uiState.value = if (e.code() == 404) {
                    KitchenDetailsUiState(kitchenId = kitchenId, isNotFound = true)
                } else {
                    KitchenDetailsUiState(
                        kitchenId = kitchenId,
                        details = keep,
                        errorMessage = "Couldn't load this kitchen. Please try again."
                    )
                }
            } catch (e: Exception) {
                _uiState.value = KitchenDetailsUiState(
                    kitchenId = kitchenId,
                    details = keep,
                    errorMessage = "Couldn't load this kitchen. Check your connection and try again."
                )
            }
        }
    }
}
