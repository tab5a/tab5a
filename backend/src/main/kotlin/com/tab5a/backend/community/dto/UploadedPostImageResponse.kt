package com.tab5a.backend.community.dto

data class UploadedPostImageResponse(
    val imageKey: String,
    val thumbnailKey: String?,
    val imageUrl: String?,
    val thumbnailUrl: String?
)