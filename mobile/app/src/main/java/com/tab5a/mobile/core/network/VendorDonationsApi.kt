package com.tab5a.mobile.core.network

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

data class SaveDonationRequestDto(
    val menuDishId: Long? = null,
    val title: String,
    val quantity: Int,
    val unit: String, // PORTIONS | TRAYS | BOXES
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val recipientType: String, // NEAREST_CHARITY | SPECIFIC_PARTNER | LOCAL_NEIGHBORS
    val partnerId: Long? = null,
    val pickupStart: String, // UTC ISO-8601
    val pickupEnd: String,   // UTC ISO-8601
    val handoffMode: String, // PICKUP | DROP_OFF
    val safetyConfirmed: Boolean,
    val clearPhoto: Boolean = false
)

data class CharityPartnerDto(
    val id: Long,
    val name: String,
    val branchArea: String,
    val city: String = "Alexandria",
    val contactPhone: String? = null,
    val isVerified: Boolean = true,
    val distanceKm: Double? = null
)

data class DonationBatchDto(
    val id: Long,
    val menuDishId: Long? = null,
    val title: String,
    val photoUrl: String? = null,
    val thumbnailUrl: String? = null,
    val quantity: Int,
    val unit: String,
    val estimatedMeals: Int = 0,
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val recipientType: String,
    val partnerId: Long? = null,
    val recipientName: String = "",
    val recipientVerified: Boolean = true,
    val pickupStart: String,
    val pickupEnd: String,
    val handoffMode: String,
    val safetyConfirmed: Boolean = true,
    val status: String, // SCHEDULED | AWAITING_PICKUP | COURIER_ASSIGNED | COMPLETED | CANCELLED
    val volunteerName: String? = null,
    val volunteerPhone: String? = null,
    val volunteerEtaMinutes: Int? = null,
    val completedAt: String? = null,
    val cancelledAt: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class DonationPageDto(
    val donations: List<DonationBatchDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val hasNext: Boolean = false,
    val totalElements: Long = 0,
    val activeCount: Long = 0,
    val scheduledCount: Long = 0,
    val completedCount: Long = 0
)

data class DonationImpactDto(
    val mealsDonated: Long = 0,
    val familiesFed: Long = 0,
    val activeToday: Long = 0,
    val completedBatches: Long = 0,
    val formulaNote: String = ""
)

interface VendorDonationsApi {
    @GET("/api/vendor/donations")
    suspend fun listDonations(
        @Query("statusGroup") statusGroup: String = "ACTIVE",
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): DonationPageDto

    @GET("/api/vendor/donations/impact")
    suspend fun getImpact(): DonationImpactDto

    @GET("/api/vendor/charity-partners")
    suspend fun listCharityPartners(): List<CharityPartnerDto>

    @POST("/api/vendor/donations")
    suspend fun createDonation(@Body request: SaveDonationRequestDto): DonationBatchDto

    @PUT("/api/vendor/donations/{id}")
    suspend fun updateDonation(
        @Path("id") id: Long,
        @Body request: SaveDonationRequestDto
    ): DonationBatchDto

    @Multipart
    @POST("/api/vendor/donations/{id}/photo")
    suspend fun uploadPhoto(
        @Path("id") id: Long,
        @Part file: MultipartBody.Part
    ): ImageValidationResponseDto

    @POST("/api/vendor/donations/{id}/handover")
    suspend fun markHandedOver(@Path("id") id: Long): DonationBatchDto

    @POST("/api/vendor/donations/{id}/cancel")
    suspend fun cancelDonation(@Path("id") id: Long): DonationBatchDto
}
