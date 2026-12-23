package com.tab5a.mobile.core.network

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

// vend-01 (TAB-160): culinary categories matching backend CulinaryCategory enum
enum class CulinaryCategoryOption(
    val apiValue: String,
    val title: String,
    val subtitle: String,
    val emoji: String
) {
    SAVORY_HOME_FEASTS(
        apiValue = "SAVORY_HOME_FEASTS",
        title = "Savory & Home Feasts",
        subtitle = "Mahshi, Tagines, Roz Meammar, Roasts",
        emoji = "\uD83C\uDF72"
    ),
    SWEET_DESSERTS(
        apiValue = "SWEET_DESSERTS",
        title = "Sweet & Desserts",
        subtitle = "Om Ali, Basbousa, Tarts, Cookies",
        emoji = "\uD83C\uDF70"
    ),
    CLOUD_KITCHEN(
        apiValue = "CLOUD_KITCHEN",
        title = "Cloud Kitchen",
        subtitle = "Commercial batch prep, burger hubs, delivery-only",
        emoji = "\uD83C\uDF7D\uFE0F"
    );

    companion object {
        fun fromApiValue(value: String?): CulinaryCategoryOption =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
                ?: SAVORY_HOME_FEASTS
    }
}

// vend-01 / vend-03: application lifecycle status matching backend VendorApplicationStatus enum
object VendorApplicationStatuses {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    const val WITHDRAWN = "WITHDRAWN"
}

object KycDocumentTypes {
    const val NATIONAL_ID_FRONT = "NATIONAL_ID_FRONT"
    const val NATIONAL_ID_BACK = "NATIONAL_ID_BACK"
    const val SELFIE = "SELFIE"
}

object PhoneVerificationStatuses {
    const val PENDING = "PENDING"
    const val VERIFIED = "VERIFIED"
    const val EXPIRED = "EXPIRED"
    const val CONSUMED = "CONSUMED"
}

data class StartPhoneVerificationRequestDto(
    val phoneNumber: String
)

data class StartPhoneVerificationResponseDto(
    val challengeId: String,
    val phoneNumber: String,
    val code: String,
    val whatsappUrl: String? = null,
    val status: String,
    val expiresAt: String,
    val isSimulated: Boolean = false
)

data class PhoneVerificationStatusResponseDto(
    val challengeId: String,
    val phoneNumber: String,
    val status: String,
    val expiresAt: String,
    val verifiedAt: String? = null
)

data class KycDocumentUploadResponseDto(
    val documentId: String,
    val documentType: String,
    val contentType: String,
    val sizeBytes: Long,
    val uploadedAt: String
)

// vend-01 (TAB-160): request payload for POST /api/vendor-applications
data class SubmitVendorApplicationRequestDto(
    val kitchenName: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val exactAddress: String,
    val primaryCategory: String,
    val kitchenBio: String? = null,
    val acceptedTerms: Boolean = true,
    val phoneVerificationId: String = "",
    val nationalIdFrontId: String = "",
    val nationalIdBackId: String = "",
    val selfieId: String = ""
)

// vend-01 & vend-03: applicant-facing response DTO (intentionally omits private exactAddress)
data class VendorApplicationResponseDto(
    val applicationId: Long,
    val kitchenName: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val kitchenBio: String? = null,
    val status: String,
    val submittedAt: String,
    val reviewedAt: String? = null,
    val rejectionReason: String? = null,
    val phoneVerifiedAt: String? = null,
    val hasNationalIdFront: Boolean = false,
    val hasNationalIdBack: Boolean = false,
    val hasSelfie: Boolean = false
)

// structured 400 validation error payload returned by backend GlobalExceptionHandler
data class ValidationErrorResponseDto(
    val status: Int? = null,
    val error: String? = null,
    val message: String? = null,
    val fieldErrors: Map<String, String>? = null
)

interface VendorOnboardingApi {
    @POST("/api/vendor-applications/phone-verification/start")
    suspend fun startPhoneVerification(
        @Body request: StartPhoneVerificationRequestDto
    ): Response<StartPhoneVerificationResponseDto>

    @GET("/api/vendor-applications/phone-verification/{challengeId}")
    suspend fun getPhoneVerificationStatus(
        @Path("challengeId") challengeId: String
    ): Response<PhoneVerificationStatusResponseDto>

    @POST("/api/vendor-applications/phone-verification/{challengeId}/simulate")
    suspend fun simulatePhoneVerification(
        @Path("challengeId") challengeId: String
    ): Response<PhoneVerificationStatusResponseDto>

    @Multipart
    @POST("/api/vendor-applications/kyc-documents")
    suspend fun uploadKycDocument(
        @Query("type") type: String,
        @Part file: MultipartBody.Part
    ): Response<KycDocumentUploadResponseDto>

    @POST("/api/vendor-applications")
    suspend fun submitApplication(
        @Body request: SubmitVendorApplicationRequestDto
    ): Response<VendorApplicationResponseDto>

    @GET("/api/vendor-applications/me")
    suspend fun getMyLatestApplication(): Response<VendorApplicationResponseDto>

    @DELETE("/api/vendor-applications/{id}")
    suspend fun withdrawApplication(
        @Path("id") id: Long
    ): Response<VendorApplicationResponseDto>
}