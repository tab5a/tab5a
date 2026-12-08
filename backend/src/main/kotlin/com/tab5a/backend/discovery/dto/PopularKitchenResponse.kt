package com.tab5a.backend.discovery.dto

import com.tab5a.backend.discovery.model.Kitchen

data class PopularKitchenResponse(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val bio: String?,
    val imageUrl: String?,
    val rating: Double,
    val ratingCount: Int,
    val followerCount: Int
) {
    companion object {
        fun from(kitchen: Kitchen): PopularKitchenResponse {
            return PopularKitchenResponse(
                id = kitchen.id,
                name = kitchen.name,
                phoneNumber = kitchen.phoneNumber,
                neighborhoodArea = kitchen.neighborhoodArea,
                primaryCategory = kitchen.primaryCategory,
                bio = kitchen.bio,
                imageUrl = kitchen.imageUrl,
                rating = kitchen.rating.toDouble(),
                ratingCount = kitchen.ratingCount,
                followerCount = kitchen.followerCount
            )
        }
    }
}
