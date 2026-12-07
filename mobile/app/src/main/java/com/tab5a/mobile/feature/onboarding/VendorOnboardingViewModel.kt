package com.tab5a.mobile.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.SubmitVendorApplicationRequestDto
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.data.repository.OnboardingApiException
import com.tab5a.mobile.data.repository.VendorOnboardingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VendorOnboardingUiState(
    val isLoadingStatus: Boolean = false,
    val isSubmitting: Boolean = false,
    val isWithdrawing: Boolean = false,
    val latestApplication: VendorApplicationResponseDto? = null,
    val isReapplying: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val formErrorMessage: String? = null,
    val statusErrorMessage: String? = null,
    val successMessage: String? = null,
    val dismissedBannerAppId: Long? = null
)

// viewmodel for VEND-01 (submit), VEND-03 (status tracker & withdraw), and VEND-06 (decision banner)
class VendorOnboardingViewModel(
    private val repository: VendorOnboardingRepository = VendorOnboardingRepository(ApiClient.vendorOnboardingApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorOnboardingUiState())
    val uiState: StateFlow<VendorOnboardingUiState> = _uiState.asStateFlow()

    companion object {
        // exact match with backend SubmitVendorApplicationRequest @Pattern
        private val EGYPT_PHONE_REGEX = Regex("^\\+201[0125][0-9]{8}$")

        // normalizes "10 1234 5678", "01012345678", "+20 101 234 5678" -> "+201012345678"
        fun normalizeEgyptianPhone(rawInput: String): String {
            val cleaned = rawInput.trim().replace(Regex("[\\s\\-()]"), "")
            return when {
                cleaned.startsWith("+20") -> cleaned
                cleaned.startsWith("20") && cleaned.length == 12 -> "+$cleaned"
                cleaned.startsWith("0") && cleaned.length == 11 -> "+20${cleaned.drop(1)}"
                cleaned.startsWith("1") && cleaned.length == 10 -> "+20$cleaned"
                else -> cleaned
            }
        }
    }

    // vend-03: fetch latest application status on screen entry / refresh
    fun loadLatestApplication(silent: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingStatus = if (!silent) true else it.isLoadingStatus,
                    statusErrorMessage = null
                )
            }
            try {
                val latest = repository.getMyLatestApplication()
                _uiState.update {
                    it.copy(
                        isLoadingStatus = false,
                        latestApplication = latest,
                        statusErrorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingStatus = false,
                        statusErrorMessage = if (silent) it.statusErrorMessage else (e.message ?: "Failed to load application status")
                    )
                }
            }
        }
    }

    // vend-01: client-side validation mirroring backend constraints + POST /api/vendor-applications
    fun submitApplication(
        kitchenName: String,
        phoneInput: String,
        neighborhoodArea: String,
        exactAddress: String,
        primaryCategory: CulinaryCategoryOption,
        kitchenBio: String,
        acceptedTerms: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (_uiState.value.isSubmitting) return

        val trimmedName = kitchenName.trim()
        val normalizedPhone = normalizeEgyptianPhone(phoneInput)
        val trimmedNeighborhood = neighborhoodArea.trim()
        val trimmedAddress = exactAddress.trim()
        val trimmedBio = kitchenBio.trim()

        val errors = linkedMapOf<String, String>()
        when {
            trimmedName.isEmpty() -> errors["kitchenName"] = "Kitchen name is required"
            trimmedName.length < 2 || trimmedName.length > 120 ->
                errors["kitchenName"] = "Kitchen name must be between 2 and 120 characters"
        }
        when {
            phoneInput.trim().isEmpty() -> errors["phoneNumber"] = "Phone number is required"
            !EGYPT_PHONE_REGEX.matches(normalizedPhone) ->
                errors["phoneNumber"] = "Enter a valid Egyptian mobile number (e.g., 10 1234 5678)"
        }
        when {
            trimmedNeighborhood.isEmpty() -> errors["neighborhoodArea"] = "Neighborhood area is required"
            trimmedNeighborhood.length > 100 ->
                errors["neighborhoodArea"] = "Neighborhood area must be at most 100 characters"
        }
        when {
            trimmedAddress.isEmpty() -> errors["exactAddress"] = "Private exact address is required"
            trimmedAddress.length > 255 ->
                errors["exactAddress"] = "Exact address must be at most 255 characters"
        }
        if (trimmedBio.length > 180) {
            errors["kitchenBio"] = "Kitchen bio must be at most 180 characters"
        }
        if (!acceptedTerms) {
            errors["acceptedTerms"] = "You must accept the Partner Terms & Food Quality Standards"
        }

        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    fieldErrors = errors,
                    formErrorMessage = "Please fix the highlighted fields before continuing."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    fieldErrors = emptyMap(),
                    formErrorMessage = null,
                    successMessage = null
                )
            }
            try {
                val created = repository.submitApplication(
                    SubmitVendorApplicationRequestDto(
                        kitchenName = trimmedName,
                        phoneNumber = normalizedPhone,
                        neighborhoodArea = trimmedNeighborhood,
                        exactAddress = trimmedAddress,
                        primaryCategory = primaryCategory.apiValue,
                        kitchenBio = trimmedBio.ifEmpty { null },
                        acceptedTerms = true
                    )
                )
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        latestApplication = created,
                        isReapplying = false,
                        fieldErrors = emptyMap(),
                        formErrorMessage = null,
                        successMessage = "Application submitted! Our culinary team will reach out shortly."
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: OnboardingApiException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        fieldErrors = e.fieldErrors,
                        formErrorMessage = e.message
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formErrorMessage = e.message ?: "Failed to submit application. Please try again."
                    )
                }
            }
        }
    }

    // vend-03: withdraw a PENDING application owned by the authenticated user
    fun withdrawApplication(applicationId: Long) {
        if (_uiState.value.isWithdrawing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isWithdrawing = true,
                    statusErrorMessage = null,
                    successMessage = null
                )
            }
            try {
                val withdrawn = repository.withdrawApplication(applicationId)
                _uiState.update {
                    it.copy(
                        isWithdrawing = false,
                        latestApplication = withdrawn,
                        statusErrorMessage = null,
                        successMessage = "Application withdrawn. You can submit a new application anytime."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isWithdrawing = false,
                        statusErrorMessage = e.message ?: "Failed to withdraw application."
                    )
                }
            }
        }
    }

    fun startReapply() {
        _uiState.update {
            it.copy(
                isReapplying = true,
                fieldErrors = emptyMap(),
                formErrorMessage = null,
                successMessage = null
            )
        }
    }

    fun cancelReapply() {
        _uiState.update {
            it.copy(
                isReapplying = false,
                fieldErrors = emptyMap(),
                formErrorMessage = null
            )
        }
    }

    fun clearFieldError(fieldName: String) {
        _uiState.update { state ->
            if (!state.fieldErrors.containsKey(fieldName)) state
            else state.copy(fieldErrors = state.fieldErrors - fieldName)
        }
    }

    fun dismissDecisionBanner(applicationId: Long) {
        _uiState.update { it.copy(dismissedBannerAppId = applicationId) }
    }

    fun clearMessages() {
        _uiState.update {
            it.copy(formErrorMessage = null, statusErrorMessage = null, successMessage = null)
        }
    }

    fun reset() {
        _uiState.value = VendorOnboardingUiState()
    }
}