package com.tab5a.mobile.core.network

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query


data class PopularKitchenDto(
    val id: Long,
    val name: String,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val bio: String? = null,
    val imageUrl: String? = null,
    val rating: Double,
    val ratingCount: Int,
    val followerCount: Int
)

data class PopularKitchensPageResponse(
    val content: List<PopularKitchenDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class DeliveryQuoteDto(
    val locationProvided: Boolean,
    val outOfRange: Boolean,
    val distanceKm: Double? = null,
    val fee: Double? = null,
    val baseFee: Double,
    val etaMinMinutes: Int? = null,
    val etaMaxMinutes: Int? = null
)

data class KitchenDetailsDto(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val bio: String? = null,
    val imageUrl: String? = null,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val rating: Double,
    val ratingCount: Int,
    val followerCount: Int,
    val dishCount: Long,
    val delivery: DeliveryQuoteDto
)

interface KitchenDiscoveryApi {
    @GET("/api/kitchens/popular")
    suspend fun getPopularKitchens(
        @Query("category") category: String? = null,
        @Query("query") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): PopularKitchensPageResponse

    @GET("/api/kitchens/{id}")
    suspend fun getKitchenDetails(
        @Path("id") kitchenId: Long,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null
    ): KitchenDetailsDto
}
