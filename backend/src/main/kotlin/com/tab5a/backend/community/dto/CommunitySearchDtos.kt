package com.tab5a.backend.community.dto

data class CommunityUserSearchItem(
    val id: Long,
    val name: String,
    val handle: String?,
    val bio: String?,
    val profileImageUrl: String?,
    val isVerified: Boolean,
    val isPrivate: Boolean,
    val ownedKitchen: OwnedKitchenSummaryDto?,
    val followersCount: Int,
    val isMe: Boolean,
    val followStatusByMe: String?
)

data class CommunityUsersPageResponse(
    val content: List<CommunityUserSearchItem>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class CommunityKitchenSearchItem(
    val id: Long,
    val ownerUserId: Long,
    val name: String,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val bio: String?,
    val imageUrl: String?,
    val rating: Double,
    val ratingCount: Int,
    val followerCount: Int,
    val isVerified: Boolean,
    val isOwnKitchen: Boolean,
    val followStatusByMe: String?
)

data class CommunityKitchensPageResponse(
    val content: List<CommunityKitchenSearchItem>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class MentionSuggestionDto(
    val targetType: String, // "USER" or "KITCHEN"
    val targetId: Long,
    val displayName: String,
    val handle: String? = null,
    val insertLabel: String,
    val imageUrl: String? = null,
    val isVerified: Boolean = false,
    val ownedKitchenName: String? = null,
    val neighborhoodArea: String? = null
)
