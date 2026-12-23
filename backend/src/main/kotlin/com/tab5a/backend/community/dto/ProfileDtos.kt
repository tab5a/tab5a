package com.tab5a.backend.community.dto

import com.tab5a.backend.identity.model.Role
import jakarta.validation.constraints.Size
import java.time.Instant

data class UserProfileResponse(
    val id: Long,
    val name: String,
    val handle: String?,
    val email: String,
    val role: Role,
    val bio: String?,
    val location: String?,
    val profileImageUrl: String?,
    val isPrivate: Boolean,
    val isVerified: Boolean,
    val postsCount: Long,
    val savedPostsCount: Long,
    val followersCount: Int,
    val followingCount: Int,
    val ownedKitchen: OwnedKitchenSummaryDto?,
    val createdAt: Instant
)

data class PublicProfileResponse(
    val id: Long,
    val name: String,
    val handle: String?,
    val role: Role,
    val bio: String?,
    val location: String?,
    val profileImageUrl: String?,
    val isPrivate: Boolean,
    val isVerified: Boolean,
    val postsCount: Long,
    val followersCount: Int,
    val followingCount: Int,
    val ownedKitchen: OwnedKitchenSummaryDto?,
    val createdAt: Instant,
    val isMe: Boolean,
    val followStatusByMe: String?,
    val followsMe: Boolean,
    val canViewContent: Boolean
)

data class UpdateProfileRequest(
    @field:Size(max = 100, message = "Display name must be at most 100 characters")
    val name: String? = null,
    @field:Size(max = 60, message = "Username must be at most 60 characters")
    val handle: String? = null,
    @field:Size(max = 160, message = "Bio must be at most 160 characters")
    val bio: String? = null,
    @field:Size(max = 100, message = "Location must be at most 100 characters")
    val location: String? = null
)

data class HandleAvailabilityResponse(
    val handle: String,
    val available: Boolean,
    val reason: String? = null
)

data class PostsPageResponse(
    val content: List<PostResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class UpdateProfilePrivacyRequest(
    val isPrivate: Boolean
)
