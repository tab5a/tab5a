package com.tab5a.backend.image.model

data class ProcessedImage(
    val displayBytes: ByteArray,
    val thumbnailBytes: ByteArray,
    val contentType: String = "image/jpeg"
)
