package com.tab5a.backend.onboarding.dto

import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.PhoneVerificationStatus
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import java.time.Instant

data class StartPhoneVerificationRequest(
    @field:NotBlank(message = "Phone number is required")
    @field:Pattern(
        regexp = "^\\+201[0125][0-9]{8}$",
        message = "Phone number must be a valid Egyptian mobile number in +20 format (e.g., +201012345678)"
    )
    val phoneNumber: String
)

data class StartPhoneVerificationResponse(
    val challengeId: String,
    val phoneNumber: String,
    val code: String,
    val whatsappUrl: String?,
    val status: PhoneVerificationStatus,
    val expiresAt: Instant,
    val isSimulated: Boolean
)

data class PhoneVerificationStatusResponse(
    val challengeId: String,
    val phoneNumber: String,
    val status: PhoneVerificationStatus,
    val expiresAt: Instant,
    val verifiedAt: Instant?
)

data class KycDocumentUploadResponse(
    val documentId: String,
    val documentType: KycDocumentType,
    val contentType: String,
    val sizeBytes: Long,
    val uploadedAt: Instant
)
