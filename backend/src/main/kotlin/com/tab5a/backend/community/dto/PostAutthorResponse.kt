package com.tab5a.backend.community.dto

data class PostAuthorResponse(
    val id: Long,
    val name: String,
    val profileImageUrl: String?,
    val isVerified: Boolean,
    val isPrivate: Boolean
)
