package com.tab5a.backend.menu.dto

data class ImageValidationResponse(
    val message: String,
    val contentType: String,
    val width: Int,
    val height: Int,
    val imageUrl : String? = null
)