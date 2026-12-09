package com.tab5a.backend.menu.model

data class ProcessedDishImages(
    val displayBytes: ByteArray,
    val thumbnailBytes: ByteArray,
    val contentType: String = "image/jpeg"
)
