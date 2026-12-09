package com.tab5a.mobile.core.network

import retrofit2.http.GET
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

interface KitchenDiscoveryApi {
    @GET("/api/kitchens/popular")
    suspend fun getPopularKitchens(
        @Query("category") category: String? = null,
        @Query("query") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): PopularKitchensPageResponse
}