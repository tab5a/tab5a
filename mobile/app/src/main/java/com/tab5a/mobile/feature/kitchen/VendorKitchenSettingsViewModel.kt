package com.tab5a.mobile.feature.kitchen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.UpdateVendorKitchenSettingsRequestDto
import com.tab5a.mobile.core.network.VendorKitchenSettingsDto
import com.tab5a.mobile.data.repository.VendorKitchenSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class VendorKitchenSettingsUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val settings: VendorKitchenSettingsDto? = null,
    val needsLocationReminder: Boolean = false,
    val errorMessage: String? = null,
    val formErrorMessage: String? = null,
    val saveSuccess: Boolean = false
)

// kit-06: viewmodel for vendor kitchen profile, location, delivery pricing, and opening hours
class VendorKitchenSettingsViewModel(
    private val repository: VendorKitchenSettingsRepository = VendorKitchenSettingsRepository(
        ApiClient.vendorKitchenSettingsApi
    )
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorKitchenSettingsUiState())
    val uiState: StateFlow<VendorKitchenSettingsUiState> = _uiState.asStateFlow()

    companion object {
        private val EGYPT_PHONE_REGEX = Regex("^01[0125][0-9]{8}$")
        private val TIME_HH_MM_REGEX = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    }

    init {
        loadSettings()
    }

    fun loadSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val dto = repository.getSettings()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        settings = dto,
                        needsLocationReminder = dto.latitude == null || dto.longitude == null,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = extractError(e, "Failed to load kitchen settings")
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(formErrorMessage = null, saveSuccess = false) }
    }

    fun reset() {
        _uiState.value = VendorKitchenSettingsUiState()
    }

    fun uploadPhoto(
        bytes: ByteArray,
        fileName: String,
        mimeType: String = "image/jpeg",
        onSuccess: (VendorKitchenSettingsDto) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_uiState.value.isUploadingPhoto) return
        if (bytes.isEmpty()) {
            onError("Selected image is empty")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true, formErrorMessage = null) }
            try {
                val updated = repository.uploadPhoto(bytes, fileName, mimeType)
                _uiState.update { it.copy(isUploadingPhoto = false, settings = updated, formErrorMessage = null) }
                onSuccess(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = extractError(e, "Failed to upload kitchen photo")
                _uiState.update { it.copy(isUploadingPhoto = false, formErrorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun removePhoto(
        onSuccess: (VendorKitchenSettingsDto) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_uiState.value.isUploadingPhoto) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true, formErrorMessage = null) }
            try {
                val updated = repository.removePhoto()
                _uiState.update { it.copy(isUploadingPhoto = false, settings = updated, formErrorMessage = null) }
                onSuccess(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = extractError(e, "Failed to remove kitchen photo")
                _uiState.update { it.copy(isUploadingPhoto = false, formErrorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun saveHours(
        opensAtText: String,
        closesAtText: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val cleanOpens = opensAtText.trim().take(5).takeIf { it.isNotEmpty() }
        val cleanCloses = closesAtText.trim().take(5).takeIf { it.isNotEmpty() }
        if ((cleanOpens == null) != (cleanCloses == null)) {
            onError("Set both opening and closing times, or clear both")
            return
        }
        if (cleanOpens != null && (!TIME_HH_MM_REGEX.matches(cleanOpens) || !TIME_HH_MM_REGEX.matches(cleanCloses!!))) {
            onError("Times must use HH:mm format")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, formErrorMessage = null) }
            try {
                val updated = repository.updateHours(cleanOpens, cleanCloses)
                _uiState.update { it.copy(isSaving = false, settings = updated, formErrorMessage = null) }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = extractError(e, "Failed to save operating hours")
                _uiState.update { it.copy(isSaving = false, formErrorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun saveSettings(
        name: String,
        bio: String,
        phoneNumber: String,
        neighborhoodArea: String,
        imageUrl: String,
        latitudeText: String,
        longitudeText: String,
        baseFeeText: String,
        perKmFeeText: String,
        maxDistanceText: String,
        prepTimeText: String,
        opensAtText: String,
        closesAtText: String,
        acceptedPaymentMethods: List<String> = listOf("CASH_ON_DELIVERY")
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _uiState.update { it.copy(formErrorMessage = "Kitchen name is required", saveSuccess = false) }
            return
        }
        val cleanArea = neighborhoodArea.trim()
        if (cleanArea.isEmpty()) {
            _uiState.update { it.copy(formErrorMessage = "Neighborhood area is required", saveSuccess = false) }
            return
        }
        val cleanPhone = phoneNumber.trim()
        if (!EGYPT_PHONE_REGEX.matches(cleanPhone)) {
            _uiState.update {
                it.copy(
                    formErrorMessage = "Enter a valid Egyptian mobile number (e.g. 01012345678)",
                    saveSuccess = false
                )
            }
            return
        }

        val lat = latitudeText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        val lng = longitudeText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        if ((latitudeText.isNotBlank() && lat == null) || (longitudeText.isNotBlank() && lng == null)) {
            _uiState.update { it.copy(formErrorMessage = "Enter valid numeric coordinates", saveSuccess = false) }
            return
        }
        if ((lat == null) != (lng == null)) {
            _uiState.update { it.copy(formErrorMessage = "Set both latitude and longitude", saveSuccess = false) }
            return
        }
        if (lat != null && (lat < -90.0 || lat > 90.0 || lng!! < -180.0 || lng > 180.0)) {
            _uiState.update { it.copy(formErrorMessage = "Coordinates are out of valid range", saveSuccess = false) }
            return
        }

        val baseFee = baseFeeText.trim().toDoubleOrNull()
        val perKmFee = perKmFeeText.trim().toDoubleOrNull()
        if (baseFee == null || baseFee < 0.0 || perKmFee == null || perKmFee < 0.0) {
            _uiState.update { it.copy(formErrorMessage = "Delivery fees must be 0 or greater", saveSuccess = false) }
            return
        }

        val maxKm = maxDistanceText.trim().toDoubleOrNull()
        if (maxKm == null || maxKm < 1.0 || maxKm > 50.0) {
            _uiState.update {
                it.copy(formErrorMessage = "Max delivery distance must be between 1 and 50 km", saveSuccess = false)
            }
            return
        }

        val prepTime = prepTimeText.trim().toIntOrNull()
        if (prepTime == null || prepTime < 5 || prepTime > 180) {
            _uiState.update {
                it.copy(formErrorMessage = "Prep time must be between 5 and 180 minutes", saveSuccess = false)
            }
            return
        }

        val cleanOpensAt = opensAtText.trim().take(5).takeIf { it.isNotEmpty() }
        val cleanClosesAt = closesAtText.trim().take(5).takeIf { it.isNotEmpty() }
        if ((cleanOpensAt == null) != (cleanClosesAt == null)) {
            _uiState.update {
                it.copy(formErrorMessage = "Set both opening and closing times, or leave both empty", saveSuccess = false)
            }
            return
        }
        if (cleanOpensAt != null && (!TIME_HH_MM_REGEX.matches(cleanOpensAt) || !TIME_HH_MM_REGEX.matches(cleanClosesAt!!))) {
            _uiState.update {
                it.copy(formErrorMessage = "Opening hours must use HH:mm format (e.g. 18:00)", saveSuccess = false)
            }
            return
        }

        val cleanPaymentMethods = acceptedPaymentMethods.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanPaymentMethods.isEmpty()) {
            _uiState.update {
                it.copy(formErrorMessage = "Select at least one accepted payment method", saveSuccess = false)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, formErrorMessage = null, saveSuccess = false) }
            try {
                val updated = repository.updateSettings(
                    UpdateVendorKitchenSettingsRequestDto(
                        name = cleanName,
                        bio = bio.trim().takeIf { it.isNotEmpty() },
                        phoneNumber = cleanPhone,
                        neighborhoodArea = cleanArea,
                        imageUrl = imageUrl.trim().takeIf { it.isNotEmpty() },
                        latitude = lat,
                        longitude = lng,
                        baseDeliveryFee = baseFee,
                        deliveryFeePerKm = perKmFee,
                        maxDeliveryKm = maxKm,
                        prepTimeMinutes = prepTime,
                        opensAt = cleanOpensAt,
                        closesAt = cleanClosesAt,
                        acceptedPaymentMethods = cleanPaymentMethods
                    )
                )
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        settings = updated,
                        needsLocationReminder = updated.latitude == null || updated.longitude == null,
                        formErrorMessage = null,
                        saveSuccess = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        formErrorMessage = extractError(e, "Failed to save kitchen settings"),
                        saveSuccess = false
                    )
                }
            }
        }
    }

    private fun extractError(e: Exception, fallback: String): String {
        if (e is HttpException) {
            val raw = e.response()?.errorBody()?.string()
            if (!raw.isNullOrBlank()) {
                val match = Regex("\"(?:error|message)\"\\s*:\\s*\"([^\"]+)\"").find(raw)
                if (match != null) return match.groupValues[1]
            }
        }
        return e.message ?: fallback
    }
}
