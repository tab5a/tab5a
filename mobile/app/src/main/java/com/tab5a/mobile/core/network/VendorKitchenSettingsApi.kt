package com.tab5a.mobile.core.network

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Part

// kit-06: DTOs and endpoints for GET and PUT /api/vendor/kitchen
data class VendorKitchenSettingsDto(
    val id: Long,
    val name: String,
    val bio: String? = null,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val imageUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val baseDeliveryFee: Double,
    val deliveryFeePerKm: Double,
    val maxDeliveryKm: Double,
    val prepTimeMinutes: Int,
    val opensAt: String? = null,
    val closesAt: String? = null,
    val acceptedPaymentMethods: List<String> = listOf("CASH_ON_DELIVERY")
)

data class UpdateVendorKitchenSettingsRequestDto(
    val name: String,
    val bio: String? = null,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val imageUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val baseDeliveryFee: Double,
    val deliveryFeePerKm: Double,
    val maxDeliveryKm: Double,
    val prepTimeMinutes: Int,
    val opensAt: String? = null,
    val closesAt: String? = null,
    val acceptedPaymentMethods: List<String> = listOf("CASH_ON_DELIVERY")
)

data class UpdateKitchenHoursRequestDto(
    val opensAt: String? = null,
    val closesAt: String? = null
)

interface VendorKitchenSettingsApi {
    @GET("/api/vendor/kitchen")
    suspend fun getSettings(): VendorKitchenSettingsDto

    @PUT("/api/vendor/kitchen")
    suspend fun updateSettings(@Body request: UpdateVendorKitchenSettingsRequestDto): VendorKitchenSettingsDto

    @PATCH("/api/vendor/kitchen/hours")
    suspend fun updateHours(@Body request: UpdateKitchenHoursRequestDto): VendorKitchenSettingsDto

    @Multipart
    @PUT("/api/vendor/kitchen/photo")
    suspend fun uploadPhoto(@Part file: MultipartBody.Part): VendorKitchenSettingsDto

    @DELETE("/api/vendor/kitchen/photo")
    suspend fun removePhoto(): VendorKitchenSettingsDto
}
