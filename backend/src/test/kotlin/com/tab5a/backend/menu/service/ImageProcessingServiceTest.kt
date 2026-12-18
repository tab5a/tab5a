package com.tab5a.backend.menu.service

import com.tab5a.backend.image.service.ImageProcessingService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

class ImageProcessingServiceTest {

    private val imageProcessingService = ImageProcessingService()

    private fun createTestImageBytes(width: Int, height: Int, format: String = "jpg"): ByteArray {
        val imageType = if (format == "png") BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB
        val image = BufferedImage(width, height, imageType)
        val graphics = image.createGraphics()

        for (y in 0 until height step 20) {
            graphics.color = Color((y * 7) % 255, (y * 13) % 255, (y * 19) % 255)
            graphics.fillRect(0, y, width, 20)
        }
        graphics.dispose()

        val output = ByteArrayOutputStream()
        ImageIO.write(image, format, output)
        return output.toByteArray()
    }

    @Test
    fun `process resizes large landscape image to display and thumbnail variants with smaller thumbnail size`() {
        val originalBytes = createTestImageBytes(width = 2400, height = 1600, format = "jpg")

        val result = imageProcessingService.processImage(originalBytes)

        val displayImg = ImageIO.read(ByteArrayInputStream(result.displayBytes))
        val thumbImg = ImageIO.read(ByteArrayInputStream(result.thumbnailBytes))

        assertEquals(1080, displayImg.width)
        assertEquals(720, displayImg.height)
        assertTrue(displayImg.width <= 1080 && displayImg.height <= 1080)

        assertEquals(240, thumbImg.width)
        assertEquals(160, thumbImg.height)
        assertTrue(thumbImg.width <= 240 && thumbImg.height <= 240)


        assertTrue(
            result.thumbnailBytes.size < result.displayBytes.size,
            "Expected thumbnail (${result.thumbnailBytes.size} B) to be smaller than display (${result.displayBytes.size} B)"
        )
    }

    @Test
    fun `process handles portrait PNG and converts both variants to valid images within bounds`() {
        val originalBytes = createTestImageBytes(width = 1200, height = 2400, format = "png")

        val result = imageProcessingService.processImage(originalBytes)

        val displayImg = ImageIO.read(ByteArrayInputStream(result.displayBytes))
        val thumbImg = ImageIO.read(ByteArrayInputStream(result.thumbnailBytes))


        assertEquals(540, displayImg.width)
        assertEquals(1080, displayImg.height)
        assertEquals(120, thumbImg.width)
        assertEquals(240, thumbImg.height)
        assertTrue(result.thumbnailBytes.size < result.displayBytes.size)
    }

    @Test
    fun `process does not upscale images smaller than target bounds`() {
        val smallBytes = createTestImageBytes(width = 200, height = 150, format = "jpg")

        val result = imageProcessingService.processImage(smallBytes)

        val displayImg = ImageIO.read(ByteArrayInputStream(result.displayBytes))
        val thumbImg = ImageIO.read(ByteArrayInputStream(result.thumbnailBytes))

        assertEquals(200, displayImg.width)
        assertEquals(150, displayImg.height)
        assertEquals(200, thumbImg.width)
        assertEquals(150, thumbImg.height)
    }

    @Test
    fun `processAvatar center crops landscape and portrait images to 512 and 160 squares`() {
        val landscape = imageProcessingService.processAvatar(createTestImageBytes(1600, 900, "jpg"))
        val landscapeDisplay = ImageIO.read(ByteArrayInputStream(landscape.displayBytes))
        val landscapeThumb = ImageIO.read(ByteArrayInputStream(landscape.thumbnailBytes))
        assertEquals(512, landscapeDisplay.width)
        assertEquals(512, landscapeDisplay.height)
        assertEquals(160, landscapeThumb.width)
        assertEquals(160, landscapeThumb.height)

        val portrait = imageProcessingService.processAvatar(createTestImageBytes(800, 1400, "png"))
        val portraitDisplay = ImageIO.read(ByteArrayInputStream(portrait.displayBytes))
        val portraitThumb = ImageIO.read(ByteArrayInputStream(portrait.thumbnailBytes))
        assertEquals(512, portraitDisplay.width)
        assertEquals(512, portraitDisplay.height)
        assertEquals(160, portraitThumb.width)
        assertEquals(160, portraitThumb.height)
    }
}