package com.tab5a.backend.community.dto

import com.tab5a.backend.identity.model.Role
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
