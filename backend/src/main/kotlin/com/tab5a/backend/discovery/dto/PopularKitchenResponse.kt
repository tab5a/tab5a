package com.tab5a.backend.discovery.dto

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.service.AvailabilityResult

data class PopularKitchenResponse(
    val id: Long,
    val name: String,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val bio: String?,
    val imageUrl: String?,
    val rating: Double,
    val ratingCount: Int,
    val followerCount: Int,
    val availability: KitchenAvailabilityResponse
) {
    companion object {
        fun from(
            kitchen: Kitchen,
            availability: AvailabilityResult,
            resolvedImageUrl: String? = kitchen.imageUrl
        ): PopularKitchenResponse {
            return PopularKitchenResponse(
                id = kitchen.id,
                name = kitchen.name,
                neighborhoodArea = kitchen.neighborhoodArea,
                primaryCategory = kitchen.primaryCategory,
                bio = kitchen.bio,
                imageUrl = resolvedImageUrl,
                rating = kitchen.rating.toDouble(),
                ratingCount = kitchen.ratingCount,
                followerCount = kitchen.followerCount,
                availability = KitchenAvailabilityResponse.from(availability)
            )
        }
    }
}
