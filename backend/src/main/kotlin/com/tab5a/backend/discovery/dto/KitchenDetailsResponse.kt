package com.tab5a.backend.discovery.dto

/**
 * Public kitchen profile for the customer kitchen page (KIT-01).
 * Never carries the kitchen's latitude/longitude: only the computed [delivery] quote.
 */
data class KitchenDetailsResponse(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val bio: String?,
    val imageUrl: String?,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val rating: Double,
    val ratingCount: Int,
    val followerCount: Int,
    val dishCount: Long,
    val delivery: DeliveryQuoteResponse,
    /** ORD-01: whether the kitchen takes orders right now (the app greys the page out when it doesn't). */
    val availability: KitchenAvailabilityResponse,
    val ownerUserId: Long? = null,
    val followStatusByMe: String? = null
)
