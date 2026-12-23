package com.tab5a.backend.image.service

class ImageStorageException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)