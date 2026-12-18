package com.tab5a.backend.community.dto

data class PostImageResponse(
    val id: Long,
    val imageKey: String,
    val thumbnailKey: String?,
    val imageUrl: String?,
    val thumbnailUrl: String?,
    val displayOrder: Int
)