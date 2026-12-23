package com.tab5a.mobile.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.KycDocumentTypes
import com.tab5a.mobile.core.network.PhoneVerificationStatuses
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

data class PhoneVerificationUiState(
    val challengeId: String? = null,
    val phoneNumber: String? = null,
    val code: String? = null,
    val whatsappUrl: String? = null,
    val status: String? = null,
    val expiresAt: String? = null,
    val verifiedAt: String? = null,
    val isSimulated: Boolean = false,
    val isStarting: Boolean = false,
    val isChecking: Boolean = false,
    val errorMessage: String? = null
) {
    val isPending: Boolean
        get() = status == PhoneVerificationStatuses.PENDING && !challengeId.isNullOrBlank()

    val isVerified: Boolean
        get() = status == PhoneVerificationStatuses.VERIFIED && !challengeId.isNullOrBlank()

    val isExpired: Boolean
        get() = status == PhoneVerificationStatuses.EXPIRED

    fun isVerifiedFor(normalizedPhone: String): Boolean =
        isVerified && phoneNumber == normalizedPhone
}

data class KycDocumentSlotState(
    val localPreviewUri: String? = null,
    val documentId: String? = null,
    val isUploading: Boolean = false,
    val errorMessage: String? = null
) {
    val isUploaded: Boolean
        get() = !documentId.isNullOrBlank() && !isUploading
}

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
    val dismissedBannerAppId: Long? = null,
    val phoneVerification: PhoneVerificationUiState = PhoneVerificationUiState(),
    val kycDocuments: Map<String, KycDocumentSlotState> = emptyMap()
) {
    val allKycDocumentsUploaded: Boolean
        get() = kycDocuments[KycDocumentTypes.NATIONAL_ID_FRONT]?.isUploaded == true &&
            kycDocuments[KycDocumentTypes.NATIONAL_ID_BACK]?.isUploaded == true &&
            kycDocuments[KycDocumentTypes.SELFIE]?.isUploaded == true

    val isAnyKycUploading: Boolean
        get() = kycDocuments.values.any { it.isUploading }
}

// viewmodel for VEND-01 (submit), VEND-03 (status tracker & withdraw), VEND-06 (decision banner),
// plus WhatsApp Reverse OTP phone verification and KYC identity document uploads
class VendorOnboardingViewModel(
    private val repository: VendorOnboardingRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    // Used by ComponentActivity.by viewModels() (SavedStateViewModelFactory) so WhatsApp verification
    // and uploaded KYC document IDs survive Android process death while the camera app is open.
    constructor(savedStateHandle: SavedStateHandle) : this(
        repository = VendorOnboardingRepository(ApiClient.vendorOnboardingApi),
        savedStateHandle = savedStateHandle
    )

    private val _uiState = MutableStateFlow(restoreDraftState(savedStateHandle))
    val uiState: StateFlow<VendorOnboardingUiState> = _uiState.asStateFlow()

    companion object {
        // exact match with backend SubmitVendorApplicationRequest @Pattern
        private val EGYPT_PHONE_REGEX = Regex("^\\+201[0125][0-9]{8}$")

        private const val KEY_IS_REAPPLYING = "onboarding_is_reapplying"
        private const val KEY_PV_CHALLENGE_ID = "onboarding_pv_challenge_id"
        private const val KEY_PV_PHONE = "onboarding_pv_phone"
        private const val KEY_PV_CODE = "onboarding_pv_code"
        private const val KEY_PV_URL = "onboarding_pv_url"
        private const val KEY_PV_STATUS = "onboarding_pv_status"
        private const val KEY_PV_EXPIRES_AT = "onboarding_pv_expires_at"
        private const val KEY_PV_VERIFIED_AT = "onboarding_pv_verified_at"
        private const val KEY_PV_SIMULATED = "onboarding_pv_simulated"

        private val ALL_KYC_TYPES = listOf(
            KycDocumentTypes.NATIONAL_ID_FRONT,
            KycDocumentTypes.NATIONAL_ID_BACK,
            KycDocumentTypes.SELFIE
        )

        private val KYC_ERROR_KEYS = setOf("nationalIdFrontId", "nationalIdBackId", "selfieId")

        private fun kycIdKey(type: String) = "onboarding_kyc_${type}_id"
        private fun kycUriKey(type: String) = "onboarding_kyc_${type}_uri"

        private fun restoreDraftState(handle: SavedStateHandle): VendorOnboardingUiState {
            val isReapplying = handle.get<Boolean>(KEY_IS_REAPPLYING) ?: false
            val challengeId = handle.get<String>(KEY_PV_CHALLENGE_ID)
            val phoneVerification = if (!challengeId.isNullOrBlank()) {
                PhoneVerificationUiState(
                    challengeId = challengeId,
                    phoneNumber = handle.get<String>(KEY_PV_PHONE),
                    code = handle.get<String>(KEY_PV_CODE),
                    whatsappUrl = handle.get<String>(KEY_PV_URL),
                    status = handle.get<String>(KEY_PV_STATUS),
                    expiresAt = handle.get<String>(KEY_PV_EXPIRES_AT),
                    verifiedAt = handle.get<String>(KEY_PV_VERIFIED_AT),
                    isSimulated = handle.get<Boolean>(KEY_PV_SIMULATED) ?: false
                )
            } else {
                PhoneVerificationUiState()
            }

            val kycDocs = buildMap {
                for (type in ALL_KYC_TYPES) {
                    val docId = handle.get<String>(kycIdKey(type))
                    if (!docId.isNullOrBlank()) {
                        put(
                            type,
                            KycDocumentSlotState(
                                localPreviewUri = handle.get<String>(kycUriKey(type)),
                                documentId = docId,
                                isUploading = false,
                                errorMessage = null
                            )
                        )
                    }
                }
            }

            return VendorOnboardingUiState(
                isReapplying = isReapplying,
                phoneVerification = phoneVerification,
                kycDocuments = kycDocs
            )
        }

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

    fun onPhoneInputChanged(rawInput: String) {
        val normalized = normalizeEgyptianPhone(rawInput)
        _uiState.update { state ->
            val currentPv = state.phoneVerification
            val shouldReset = currentPv.phoneNumber != null && currentPv.phoneNumber != normalized
            state.copy(
                fieldErrors = state.fieldErrors - "phoneNumber" - "phoneVerificationId",
                phoneVerification = if (shouldReset) PhoneVerificationUiState() else currentPv.copy(errorMessage = null)
            )
        }
        persistDraftState(_uiState.value)
    }

    fun startPhoneVerification(phoneInput: String) {
        if (_uiState.value.phoneVerification.isStarting) return
        val normalized = normalizeEgyptianPhone(phoneInput)
        if (!EGYPT_PHONE_REGEX.matches(normalized)) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("phoneNumber" to "Enter a valid Egyptian mobile number (e.g., 10 1234 5678)")
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phoneVerification = PhoneVerificationUiState(
                        phoneNumber = normalized,
                        isStarting = true
                    ),
                    fieldErrors = it.fieldErrors - "phoneNumber" - "phoneVerificationId",
                    formErrorMessage = null
                )
            }
            try {
                val res = repository.startPhoneVerification(normalized)
                _uiState.update {
                    it.copy(
                        phoneVerification = PhoneVerificationUiState(
                            challengeId = res.challengeId,
                            phoneNumber = res.phoneNumber,
                            code = res.code,
                            whatsappUrl = res.whatsappUrl,
                            status = res.status,
                            expiresAt = res.expiresAt,
                            isSimulated = res.isSimulated,
                            isStarting = false
                        )
                    )
                }
                persistDraftState(_uiState.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phoneVerification = it.phoneVerification.copy(
                            isStarting = false,
                            errorMessage = e.message ?: "Failed to start WhatsApp verification."
                        )
                    )
                }
            }
        }
    }

    fun checkPhoneVerificationStatus(silent: Boolean = true) {
        val current = _uiState.value.phoneVerification
        val challengeId = current.challengeId ?: return
        if (!current.isPending || current.isChecking) return

        viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(phoneVerification = it.phoneVerification.copy(isChecking = true, errorMessage = null))
                }
            }
            try {
                val res = repository.getPhoneVerificationStatus(challengeId)
                _uiState.update { state ->
                    // Ignore stale poll if user already changed the phone number / started a new challenge
                    if (state.phoneVerification.challengeId != challengeId) return@update state
                    state.copy(
                        phoneVerification = state.phoneVerification.copy(
                            status = res.status,
                            verifiedAt = res.verifiedAt,
                            expiresAt = res.expiresAt,
                            isChecking = false,
                            errorMessage = if (res.status == PhoneVerificationStatuses.EXPIRED) {
                                "Verification code expired. Please request a new one."
                            } else if (!silent && res.status == PhoneVerificationStatuses.PENDING) {
                                "Not verified yet. Make sure you sent the message on WhatsApp from ${res.phoneNumber}."
                            } else null
                        ),
                        fieldErrors = if (res.status == PhoneVerificationStatuses.VERIFIED) {
                            state.fieldErrors - "phoneVerificationId"
                        } else state.fieldErrors
                    )
                }
                persistDraftState(_uiState.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.phoneVerification.challengeId != challengeId) return@update state
                    state.copy(
                        phoneVerification = state.phoneVerification.copy(
                            isChecking = false,
                            errorMessage = if (silent) state.phoneVerification.errorMessage else (e.message ?: "Failed to check status.")
                        )
                    )
                }
            }
        }
    }

    fun simulatePhoneVerification() {
        val current = _uiState.value.phoneVerification
        val challengeId = current.challengeId ?: return
        if (!current.isPending || current.isChecking) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(phoneVerification = it.phoneVerification.copy(isChecking = true, errorMessage = null))
            }
            try {
                val res = repository.simulatePhoneVerification(challengeId)
                _uiState.update { state ->
                    if (state.phoneVerification.challengeId != challengeId) return@update state
                    state.copy(
                        phoneVerification = state.phoneVerification.copy(
                            status = res.status,
                            verifiedAt = res.verifiedAt,
                            isChecking = false,
                            errorMessage = null
                        ),
                        fieldErrors = state.fieldErrors - "phoneVerificationId"
                    )
                }
                persistDraftState(_uiState.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        phoneVerification = state.phoneVerification.copy(
                            isChecking = false,
                            errorMessage = e.message ?: "Failed to simulate verification."
                        )
                    )
                }
            }
        }
    }

    fun markKycDocumentPreparing(documentType: String, localPreviewUri: String?) {
        val errorKey = kycFieldErrorKey(documentType)
        _uiState.update { state ->
            val updated = state.kycDocuments.toMutableMap()
            updated[documentType] = KycDocumentSlotState(
                localPreviewUri = localPreviewUri,
                documentId = null,
                isUploading = true,
                errorMessage = null
            )
            state.copy(
                kycDocuments = updated,
                fieldErrors = state.fieldErrors - errorKey,
                formErrorMessage = null
            )
        }
        persistDraftState(_uiState.value)
    }

    fun uploadKycDocument(documentType: String, jpegBytes: ByteArray, localPreviewUri: String?) {
        val errorKey = kycFieldErrorKey(documentType)
        viewModelScope.launch {
            _uiState.update { state ->
                val updated = state.kycDocuments.toMutableMap()
                updated[documentType] = KycDocumentSlotState(
                    localPreviewUri = localPreviewUri,
                    documentId = null,
                    isUploading = true,
                    errorMessage = null
                )
                state.copy(
                    kycDocuments = updated,
                    fieldErrors = state.fieldErrors - errorKey,
                    formErrorMessage = null
                )
            }
            try {
                val res = repository.uploadKycDocument(documentType, jpegBytes)
                _uiState.update { state ->
                    val updated = state.kycDocuments.toMutableMap()
                    updated[documentType] = KycDocumentSlotState(
                        localPreviewUri = localPreviewUri,
                        documentId = res.documentId,
                        isUploading = false,
                        errorMessage = null
                    )
                    state.copy(kycDocuments = updated, fieldErrors = state.fieldErrors - errorKey)
                }
                persistDraftState(_uiState.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    val updated = state.kycDocuments.toMutableMap()
                    updated[documentType] = KycDocumentSlotState(
                        localPreviewUri = localPreviewUri,
                        documentId = null,
                        isUploading = false,
                        errorMessage = e.message ?: "Failed to upload photo. Please try again."
                    )
                    state.copy(kycDocuments = updated)
                }
                persistDraftState(_uiState.value)
            }
        }
    }

    fun setKycDocumentError(documentType: String, message: String) {
        _uiState.update { state ->
            val updated = state.kycDocuments.toMutableMap()
            val prev = updated[documentType]
            updated[documentType] = KycDocumentSlotState(
                localPreviewUri = prev?.localPreviewUri,
                documentId = prev?.documentId,
                isUploading = false,
                errorMessage = message
            )
            state.copy(kycDocuments = updated)
        }
    }

    fun validateStep1(
        kitchenName: String,
        phoneInput: String,
        neighborhoodArea: String,
        exactAddress: String,
        kitchenBio: String
    ): Boolean {
        val errors = collectStep1Errors(kitchenName, phoneInput, neighborhoodArea, exactAddress, kitchenBio)
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    fieldErrors = errors,
                    formErrorMessage = "Please complete all required fields and verify your WhatsApp number."
                )
            }
            return false
        }
        _uiState.update { it.copy(fieldErrors = emptyMap(), formErrorMessage = null) }
        return true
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
        val currentState = _uiState.value
        if (currentState.isSubmitting || currentState.isAnyKycUploading) return

        val trimmedName = kitchenName.trim()
        val normalizedPhone = normalizeEgyptianPhone(phoneInput)
        val trimmedNeighborhood = neighborhoodArea.trim()
        val trimmedAddress = exactAddress.trim()
        val trimmedBio = kitchenBio.trim()

        val step1Errors = collectStep1Errors(kitchenName, phoneInput, neighborhoodArea, exactAddress, kitchenBio)
        val errors = linkedMapOf<String, String>().apply { putAll(step1Errors) }

        val frontId = currentState.kycDocuments[KycDocumentTypes.NATIONAL_ID_FRONT]?.documentId
        val backId = currentState.kycDocuments[KycDocumentTypes.NATIONAL_ID_BACK]?.documentId
        val selfieId = currentState.kycDocuments[KycDocumentTypes.SELFIE]?.documentId
        if (frontId.isNullOrBlank()) errors["nationalIdFrontId"] = "National ID front photo is required"
        if (backId.isNullOrBlank()) errors["nationalIdBackId"] = "National ID back photo is required"
        if (selfieId.isNullOrBlank()) errors["selfieId"] = "Selfie holding your National ID is required"

        if (!acceptedTerms) {
            errors["acceptedTerms"] = "You must accept the Partner Terms & Food Quality Standards"
        }

        if (errors.isNotEmpty()) {
            val hasStep1Errors = step1Errors.isNotEmpty()
            val hasPhotoErrors = errors.keys.any { it in KYC_ERROR_KEYS }
            val hasTermsError = errors.containsKey("acceptedTerms")
            val message = when {
                hasStep1Errors && !hasPhotoErrors && !hasTermsError -> step1Errors.values.first()
                hasPhotoErrors && !hasStep1Errors && !hasTermsError ->
                    "Please upload all verification photos before submitting."
                hasTermsError && !hasPhotoErrors && !hasStep1Errors -> errors.getValue("acceptedTerms")
                hasStep1Errors && !hasPhotoErrors -> step1Errors.values.first()
                else -> "Please upload all verification photos and fix the highlighted fields."
            }
            _uiState.update {
                it.copy(
                    fieldErrors = errors,
                    formErrorMessage = message
                )
            }
            return
        }

        val phoneVerificationId = currentState.phoneVerification.challengeId!!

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
                        acceptedTerms = true,
                        phoneVerificationId = phoneVerificationId,
                        nationalIdFrontId = frontId!!,
                        nationalIdBackId = backId!!,
                        selfieId = selfieId!!
                    )
                )
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        latestApplication = created,
                        isReapplying = false,
                        fieldErrors = emptyMap(),
                        formErrorMessage = null,
                        successMessage = "Application submitted! Our team will verify your ID and reach out shortly.",
                        phoneVerification = PhoneVerificationUiState(),
                        kycDocuments = emptyMap()
                    )
                }
                persistDraftState(_uiState.value)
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
                successMessage = null,
                phoneVerification = PhoneVerificationUiState(),
                kycDocuments = emptyMap()
            )
        }
        persistDraftState(_uiState.value)
    }

    fun cancelReapply() {
        _uiState.update {
            it.copy(
                isReapplying = false,
                fieldErrors = emptyMap(),
                formErrorMessage = null,
                phoneVerification = PhoneVerificationUiState(),
                kycDocuments = emptyMap()
            )
        }
        persistDraftState(_uiState.value)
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
        persistDraftState(_uiState.value)
    }

    private fun persistDraftState(state: VendorOnboardingUiState) {
        savedStateHandle[KEY_IS_REAPPLYING] = state.isReapplying
        val pv = state.phoneVerification
        if (!pv.challengeId.isNullOrBlank()) {
            savedStateHandle[KEY_PV_CHALLENGE_ID] = pv.challengeId
            savedStateHandle[KEY_PV_PHONE] = pv.phoneNumber
            savedStateHandle[KEY_PV_CODE] = pv.code
            savedStateHandle[KEY_PV_URL] = pv.whatsappUrl
            savedStateHandle[KEY_PV_STATUS] = pv.status
            savedStateHandle[KEY_PV_EXPIRES_AT] = pv.expiresAt
            savedStateHandle[KEY_PV_VERIFIED_AT] = pv.verifiedAt
            savedStateHandle[KEY_PV_SIMULATED] = pv.isSimulated
        } else {
            savedStateHandle.remove<String>(KEY_PV_CHALLENGE_ID)
            savedStateHandle.remove<String>(KEY_PV_PHONE)
            savedStateHandle.remove<String>(KEY_PV_CODE)
            savedStateHandle.remove<String>(KEY_PV_URL)
            savedStateHandle.remove<String>(KEY_PV_STATUS)
            savedStateHandle.remove<String>(KEY_PV_EXPIRES_AT)
            savedStateHandle.remove<String>(KEY_PV_VERIFIED_AT)
            savedStateHandle.remove<Boolean>(KEY_PV_SIMULATED)
        }

        for (type in ALL_KYC_TYPES) {
            val slot = state.kycDocuments[type]
            if (slot != null && !slot.documentId.isNullOrBlank()) {
                savedStateHandle[kycIdKey(type)] = slot.documentId
                savedStateHandle[kycUriKey(type)] = slot.localPreviewUri
            } else {
                savedStateHandle.remove<String>(kycIdKey(type))
                savedStateHandle.remove<String>(kycUriKey(type))
            }
        }
    }

    private fun collectStep1Errors(
        kitchenName: String,
        phoneInput: String,
        neighborhoodArea: String,
        exactAddress: String,
        kitchenBio: String
    ): LinkedHashMap<String, String> {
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
            !_uiState.value.phoneVerification.isVerifiedFor(normalizedPhone) ->
                errors["phoneVerificationId"] = "Please verify your phone number via WhatsApp before continuing"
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
        return errors
    }

    private fun kycFieldErrorKey(documentType: String): String = when (documentType) {
        KycDocumentTypes.NATIONAL_ID_FRONT -> "nationalIdFrontId"
        KycDocumentTypes.NATIONAL_ID_BACK -> "nationalIdBackId"
        KycDocumentTypes.SELFIE -> "selfieId"
        else -> documentType
    }
}
