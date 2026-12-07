package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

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

// vend-01 (TAB-160): request payload for POST /api/vendor-applications
data class SubmitVendorApplicationRequestDto(
    val kitchenName: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val exactAddress: String,
    val primaryCategory: String,
    val kitchenBio: String? = null,
    val acceptedTerms: Boolean = true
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
    val rejectionReason: String? = null
)

// structured 400 validation error payload returned by backend GlobalExceptionHandler
data class ValidationErrorResponseDto(
    val status: Int? = null,
    val error: String? = null,
    val message: String? = null,
    val fieldErrors: Map<String, String>? = null
)

interface VendorOnboardingApi {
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