package com.tab5a.backend.menu.service

import com.tab5a.backend.menu.model.ProcessedDishImages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam



@Service
class ImageProcessingService {

    companion object {
        const val DISPLAY_MAX_DIMENSION = 1080
        const val THUMBNAIL_MAX_DIMENSION = 240
        const val KYC_MAX_DIMENSION = 1920
    }

    fun processKycImage(rawBytes: ByteArray): ByteArray {
        val original = ByteArrayInputStream(rawBytes).use { ImageIO.read(it) }
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image file")
        return resizeToJpeg(original, maxDimension = KYC_MAX_DIMENSION, quality = 0.88f)
    }

    fun processDishImage(rawBytes: ByteArray): ProcessedDishImages {
        val original = ByteArrayInputStream(rawBytes).use { ImageIO.read(it) }
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image file")

        val displayBytes = createDisplayVariant(original)
        val thumbnailBytes = createThumbnailVariant(original)

        return ProcessedDishImages(
            displayBytes = displayBytes,
            thumbnailBytes = thumbnailBytes
        )
    }


    fun createDisplayVariant(original: BufferedImage): ByteArray {
        return resizeToJpeg(original, maxDimension = DISPLAY_MAX_DIMENSION, quality = 0.85f)
    }


    fun createThumbnailVariant(original: BufferedImage): ByteArray {
        return resizeToJpeg(original, maxDimension = THUMBNAIL_MAX_DIMENSION, quality = 0.80f)
    }

    private fun resizeToJpeg(original: BufferedImage, maxDimension: Int, quality: Float): ByteArray {
        val scale = minOf(
            maxDimension.toDouble() / original.width,
            maxDimension.toDouble() / original.height,
            1.0
        )

        val targetWidth = (original.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (original.height * scale).toInt().coerceAtLeast(1)

        val resized = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB)
        val graphics = resized.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.color = Color.WHITE
            graphics.fillRect(0, 0, targetWidth, targetHeight)
            graphics.drawImage(original, 0, 0, targetWidth, targetHeight, null)
        } finally {
            graphics.dispose()
        }

        val output = ByteArrayOutputStream()
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val writeParam = writer.defaultWriteParam.apply {
            compressionMode = ImageWriteParam.MODE_EXPLICIT
            compressionQuality = quality
        }

        ImageIO.createImageOutputStream(output).use { ios ->
            writer.output = ios
            writer.write(null, IIOImage(resized, null, null), writeParam)
            writer.dispose()
        }

        return output.toByteArray()
    }
}