package com.tab5a.mobile.feature.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.DeliveryDetailsRequestDto
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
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
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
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
        val digitsOnly = phone.replace("\\D".toRegex(), "")
        val formattedPhone = formatEgyptianPhone(digitsOnly)
        val error = validateEgyptianPhone(formattedPhone)
        _uiState.update { it.copy(
            phone = formattedPhone,
            phoneError = error,
            isValid = error == null && it.address.isNotBlank()
        ) }
    }

    fun onAddressChange(address: String) {
        _uiState.update { it.copy(
            address = address,
            isValid = validateEgyptianPhone(it.phone) == null && address.isNotBlank()
        ) }
    }

    fun onBuildingFloorChange(buildingFloor: String) {
        _uiState.update { it.copy(buildingFloor = buildingFloor) }
    }

    fun onNotesChange(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun submitDeliveryDetails() {
        val currentState = _uiState.value
        val phoneError = validateEgyptianPhone(currentState.phone)
        if (phoneError != null || currentState.address.isBlank()) {
            _uiState.update { it.copy(
                phoneError = phoneError,
                errorMessage = "Please fix the errors above"
            ) }
            return
        }

        val request = DeliveryDetailsRequestDto(
            phone = currentState.phone,
            address = currentState.address,
            buildingFloor = currentState.buildingFloor.ifBlank { null },
            notes = currentState.notes.ifBlank { null }
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val response = repository.submitDeliveryDetails(request)
                _uiState.update { it.copy(isLoading = false) }
                onDeliveryDetailsSubmitted?.invoke(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to save delivery details"
                    )
                }
            }
        }
    }

    // Phone validation for Egyptian format: +20xxxxxxxxxx (12 digits total including country code)
    private fun validateEgyptianPhone(phone: String): String? {
        if (phone.isBlank()) return "Phone number is required"
        if (!phone.startsWith("+20")) return "Must start with +20"
        val digitsOnly = phone.replace("\\D".toRegex(), "")
        if (digitsOnly.length != 12) return "Enter a valid Egyptian number (+20xxxxxxxxxx)"
        // Egyptian mobile prefixes: 10, 11, 12, 15
        val prefix = digitsOnly.substring(3, 5)
        if (prefix !in setOf("10", "11", "12", "15")) return "Enter a valid mobile prefix (10, 11, 12, 15)"
        return null
    }

    // Format digits as +20 xxx xxx xxxx
    private fun formatEgyptianPhone(digits: String): String {
        if (digits.isEmpty()) return ""
        if (digits.startsWith("20")) {
            return "+$digits"
        }
        if (digits.startsWith("0")) {
            return "+2${digits}"
        }
        return "+20$digits"
    }

    companion object {
        const val EGYPT_COUNTRY_CODE = "+20"
    }
}