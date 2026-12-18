package com.tab5a.backend.image.service

import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

data class ValidatedImage(
    val bytes: ByteArray,
    val contentType: String,
    val width: Int,
    val height: Int
)

class InvalidImageException(message: String) : RuntimeException(message)
class ImageTooLargeException(message: String) : RuntimeException(message)

@Service
class ImageValidationService {

    companion object {
        private const val MAX_SIZE_BYTES = 5L * 1024 * 1024 // 5 MB
        private const val MIN_DIMENSION = 400
        private const val MAX_DIMENSION = 4000
    }

    fun validate(file: MultipartFile): ValidatedImage {

        if (file.isEmpty) {
            throw InvalidImageException("Image file must not be empty")
        }


        if (file.size > MAX_SIZE_BYTES) {
            throw ImageTooLargeException("Image size must not exceed 5 MB")
        }

        val bytes = file.bytes

        val detectedType = detectImageType(bytes)
            ?: throw InvalidImageException("Only JPEG and PNG images are allowed")


        val (width, height) = try {
            ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { stream ->
                val readers = ImageIO.getImageReaders(stream)
                if (!readers.hasNext()) throw InvalidImageException("Invalid or corrupted image file")
                val reader = readers.next()
                try {
                    reader.input = stream
                    reader.getWidth(0) to reader.getHeight(0)
                } finally {
                    reader.dispose()
                }
            }
        } catch (ex: InvalidImageException) {
            throw ex
        } catch (ex: Exception) {
            throw InvalidImageException("Invalid or corrupted image file")
        }

        if (width < MIN_DIMENSION || height < MIN_DIMENSION ||
            width > MAX_DIMENSION || height > MAX_DIMENSION
        ) {
            throw InvalidImageException(
                "Image dimensions must be between ${MIN_DIMENSION}x${MIN_DIMENSION} and ${MAX_DIMENSION}x${MAX_DIMENSION} pixels"
            )
        }

        return ValidatedImage(
            bytes = bytes,
            contentType = detectedType,
            width = width,
            height = height
        )
    }

    private fun detectImageType(bytes: ByteArray): String? {
        // JPEG starts with: FF D8 FF
        val isJpeg = bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
        if (isJpeg) return "image/jpeg"

        // PNG starts with: 89 50 4E 47 0D 0A 1A 0A
        val isPng = bytes.size >= 8 &&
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