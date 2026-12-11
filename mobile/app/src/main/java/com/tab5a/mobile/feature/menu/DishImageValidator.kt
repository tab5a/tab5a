package com.tab5a.mobile.feature.menu

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns

sealed class ImageValidationResult {
    data class Valid(val uri: Uri, val width: Int, val height: Int, val mimeType: String) : ImageValidationResult()
    data class Invalid(val message: String) : ImageValidationResult()
}

object DishImageValidator {
    private const val MAX_SIZE_BYTES = 5L * 1024 * 1024 // 5 MB
    private const val MIN_DIMENSION = 400
    private const val MAX_DIMENSION = 4000

    fun validate(context: Context, uri: Uri): ImageValidationResult {
        return try {
            val resolver = context.contentResolver

            val sizeBytes = queryFileSize(context, uri)
            if (sizeBytes != null && sizeBytes > MAX_SIZE_BYTES) {
                return ImageValidationResult.Invalid("Image size must not exceed 5 MB.")
            }

            val header = ByteArray(8)
            val bytesRead = resolver.openInputStream(uri)?.use { it.read(header) } ?: -1
            if (bytesRead <= 0) {
                return ImageValidationResult.Invalid("Image file must not be empty.")
            }

            val detectedMime = detectMagicBytes(header, bytesRead)
                ?: return ImageValidationResult.Invalid("Only JPEG and PNG images are allowed.")

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

            val width = options.outWidth
            val height = options.outHeight
            if (width <= 0 || height <= 0) {
                return ImageValidationResult.Invalid("Invalid or corrupted image file.")
            }

            if (width < MIN_DIMENSION || height < MIN_DIMENSION ||
                width > MAX_DIMENSION || height > MAX_DIMENSION
            ) {
                return ImageValidationResult.Invalid(
                    "Image dimensions must be between ${MIN_DIMENSION}x${MIN_DIMENSION} and ${MAX_DIMENSION}x${MAX_DIMENSION} pixels (selected: ${width}x${height})."
                )
            }

            ImageValidationResult.Valid(uri, width, height, detectedMime)
        } catch (_: Exception) {
            ImageValidationResult.Invalid("Could not read selected image.")
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx != -1 && !cursor.isNull(idx)) cursor.getLong(idx) else null
            } else null
        }
    }

    private fun detectMagicBytes(bytes: ByteArray, length: Int): String? {
        val isJpeg = length >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
        if (isJpeg) return "image/jpeg"

        val isPng = length >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() &&
                bytes[3] == 0x47.toByte() &&
                bytes[4] == 0x0D.toByte() &&
                bytes[5] == 0x0A.toByte() &&
                bytes[6] == 0x1A.toByte() &&
                bytes[7] == 0x0A.toByte()
        if (isPng) return "image/png"

        return null
    }
}