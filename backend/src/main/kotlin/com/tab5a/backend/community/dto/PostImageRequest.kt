package com.tab5a.backend.community.dto
import jakarta.validation.constraints.NotBlank

data class PostImageRequest(
    @field:NotBlank(message = "imageKey is required")
    val imageKey: String,
    val thumbnailKey: String? = null
)