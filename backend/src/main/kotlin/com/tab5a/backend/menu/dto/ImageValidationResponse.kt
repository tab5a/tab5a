package com.tab5a.backend.menu.dto

data class ImageValidationResponse(
    val message: String,
    val imageUrl : String? = null,
    val thumbnailUrl : String? = null
)