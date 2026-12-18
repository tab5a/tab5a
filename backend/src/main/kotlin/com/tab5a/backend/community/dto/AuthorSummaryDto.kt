package com.tab5a.backend.community.dto

import com.tab5a.backend.identity.model.Role

data class OwnedKitchenSummaryDto(
    val id: Long?,
    val name: String,
    val neighborhoodArea: String?,
    val imageUrl: String?,
    val isActive: Boolean
)

data class AuthorSummaryDto(
    val id: Long,
    val name: String,
    val handle: String?,
    val role: Role,
    val profileImageUrl: String?,
    val isVerified: Boolean,
    val ownedKitchen: OwnedKitchenSummaryDto?,
    val isPrivate: Boolean = false
)
