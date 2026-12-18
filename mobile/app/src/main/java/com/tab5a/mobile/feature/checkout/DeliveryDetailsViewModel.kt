package com.tab5a.mobile.feature.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.DeliveryDetailsRequestDto
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
import com.tab5a.mobile.core.network.SavedAddressDto
import com.tab5a.mobile.data.repository.CheckoutRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for Delivery Details screen (CART-02 / TAB-186).
 */
data class DeliveryDetailsUiState(
    val phone: String = "",
    val phoneError: String? = null,
    val address: String = "",
    val buildingFloor: String = "",
    val notes: String = "",
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val savedAddresses: List<SavedAddressDto> = emptyList(),
    val isFetchingLocation: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    // TAB-307: the dialog's title and its extra button for a refused checkout
    val errorTitle: String? = null,
    val errorAction: CheckoutErrorAction = CheckoutErrorAction.NONE,
    val isValid: Boolean = false
)

/**
 * Delivery Details ViewModel (CART-02 / TAB-186).
 * Handles phone validation (+20 Egyptian format), address selection, and notes.
 */
class DeliveryDetailsViewModel(
    private val repository: CheckoutRepository = CheckoutRepository(ApiClient.checkoutApi),
    private val cartSubtotal: Double = 0.0,
    private val cartVendorId: Long = 0L,
    private val cartKitchenName: String = "",
    private val cartNeighborhoodArea: String = ""
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeliveryDetailsUiState(
        address = cartNeighborhoodArea
    ))
    val uiState: StateFlow<DeliveryDetailsUiState> = _uiState.asStateFlow()

    // Result delivered to next screen
    private var onDeliveryDetailsSubmitted: ((DeliveryDetailsResponseDto) -> Unit)? = null

    fun setOnDeliveryDetailsSubmitted(callback: (DeliveryDetailsResponseDto) -> Unit) {
        onDeliveryDetailsSubmitted = callback
    }

    fun onPhoneChange(phone: String) {
        // phone parameter now contains raw digits from the input field
        val digitsOnly = phone.replace("\\D".toRegex(), "")
        val formattedPhone = formatEgyptianPhoneForDisplay(digitsOnly)
        val error = validateEgyptianPhoneLocal(digitsOnly)
        _uiState.update { it.copy(
            phone = formattedPhone,
            phoneError = error,
            isValid = error == null && it.address.isNotBlank()
        ) }
    }

    fun onAddressChange(address: String) {
        _uiState.update { it.copy(
            address = address,
            deliveryLat = null,
            deliveryLng = null,
            isValid = validateEgyptianPhoneLocal(it.phone.replace("\\D".toRegex(), "")) == null && address.isNotBlank()
        ) }
    }

    fun setGpsLocation(lat: Double, lng: Double, resolvedAddress: String) {
        _uiState.update { it.copy(
            address = resolvedAddress,
            deliveryLat = lat,
            deliveryLng = lng,
            isFetchingLocation = false,
            isValid = validateEgyptianPhoneLocal(it.phone.replace("\\D".toRegex(), "")) == null && resolvedAddress.isNotBlank()
        ) }
    }

    fun selectSavedAddress(saved: SavedAddressDto) {
        _uiState.update { it.copy(
            address = saved.address,
            deliveryLat = saved.latitude,
            deliveryLng = saved.longitude,
            isValid = validateEgyptianPhoneLocal(it.phone.replace("\\D".toRegex(), "")) == null && saved.address.isNotBlank()
        ) }
    }

    fun setFetchingLocation(fetching: Boolean) {
        _uiState.update { it.copy(isFetchingLocation = fetching) }
    }

    fun loadSavedAddresses() {
        viewModelScope.launch {
            val seenCoords = mutableSetOf<String>()
            val seenAddrs = mutableSetOf<String>()
            val addresses = repository.getSavedAddresses()
                .mapNotNull { item ->
                    val cleaned = item.address.trim()
                    if (cleaned.isEmpty()) return@mapNotNull null
                    val addrKey = cleaned.lowercase()
                    val coordKey = if (item.latitude != null && item.longitude != null) {
                        String.format(java.util.Locale.US, "%.4f,%.4f", item.latitude, item.longitude)
                    } else null
                    if (coordKey != null && !seenCoords.add(coordKey)) return@mapNotNull null
                    if (!seenAddrs.add(addrKey)) return@mapNotNull null
                    item.copy(address = cleaned)
                }
            _uiState.update { it.copy(savedAddresses = addresses) }
        }
    }

    fun onBuildingFloorChange(buildingFloor: String) {
        _uiState.update { it.copy(buildingFloor = buildingFloor) }
    }

    fun onNotesChange(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun submitDeliveryDetails() {
        val currentState = _uiState.value
        // Extract raw digits from the formatted display value
        val rawDigits = currentState.phone.replace("\\D".toRegex(), "")
        val phoneError = validateEgyptianPhoneLocal(rawDigits)
        if (phoneError != null || currentState.address.isBlank()) {
            _uiState.update { it.copy(
                phoneError = phoneError,
                errorMessage = "Please fix the errors above"
            ) }
            return
        }

        // Convert to international format (+20xxxxxxxxxx) for backend
        val internationalPhone = convertToInternationalFormat(rawDigits)

        val request = DeliveryDetailsRequestDto(
            phone = internationalPhone,
            address = currentState.address,
            buildingFloor = currentState.buildingFloor.ifBlank { null },
            notes = currentState.notes.ifBlank { null },
            deliveryLat = currentState.deliveryLat,
            deliveryLng = currentState.deliveryLng
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, errorTitle = null, errorAction = CheckoutErrorAction.NONE) }
            try {
                val response = repository.submitDeliveryDetails(request)
                _uiState.update { it.copy(isLoading = false) }
                onDeliveryDetailsSubmitted?.invoke(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val problem = CheckoutProblems.from(e, "Failed to save delivery details")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = problem.message,
                        errorTitle = problem.title,
                        errorAction = problem.action
                    )
                }
            }
        }
    }

    // Phone validation for Egyptian local format: 010xxxxxxxx (11 digits total)
    // Valid prefixes: 010, 011, 012, 015
    private fun validateEgyptianPhoneLocal(digits: String): String? {
        if (digits.isBlank()) return "Phone number is required"
        // Must be 11 digits starting with 010, 011, 012, or 015
        if (digits.length != 11) return "Enter a valid 11-digit Egyptian mobile number"
        if (!digits.startsWith("0")) return "Must start with 0"
        val prefix = digits.substring(1, 3)
        if (prefix !in setOf("10", "11", "12", "15")) return "Enter a valid mobile prefix (010, 011, 012, 015)"
        return null
    }

    // Format digits as local Egyptian format for display: 010 xxx xxx xxx
    private fun formatEgyptianPhoneForDisplay(digits: String): String {
        if (digits.isEmpty()) return ""
        // Ensure it starts with 0 for local format
        val localDigits = if (digits.startsWith("20")) {
            "0${digits.substring(2)}"
        } else if (digits.startsWith("0")) {
            digits
        } else {
            "0$digits"
        }
        return formatLocalEgyptianPhone(localDigits)
    }

    // Convert local Egyptian format (010xxxxxxxx) to international format (+2010xxxxxxxx) for backend
    private fun convertToInternationalFormat(localDigits: String): String {
        if (localDigits.isBlank()) return ""
        val digitsOnly = localDigits.replace("\\D".toRegex(), "")
        if (digitsOnly.startsWith("0")) {
            return "+2${digitsOnly}"
        } else if (digitsOnly.startsWith("20")) {
            return "+$digitsOnly"
        }
        return "+20$digitsOnly"
    }

    companion object {
        const val EGYPT_COUNTRY_CODE = "+20"
        // Local format: 010, 011, 012, 015 (11 digits)
        // International format: +2010, +2011, +2012, +2015 (12 digits with +)
        private fun formatLocalEgyptianPhone(digits: String): String {
            if (digits.length <= 3) return digits
            val prefix = digits.substring(0, 3)
            val rest = digits.substring(3)
            val grouped = rest.chunked(3).joinToString(" ")
            return "$prefix $grouped"
        }
    }
}