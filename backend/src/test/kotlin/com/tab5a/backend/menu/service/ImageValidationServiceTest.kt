package com.tab5a.backend.menu.service

import com.tab5a.backend.image.service.ImageTooLargeException
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.image.service.InvalidImageException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.mock.web.MockMultipartFile
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

class ImageValidationServiceTest {

    private val service = ImageValidationService()

    private fun createImageBytes(width: Int, height: Int, format: String): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val out = ByteArrayOutputStream()
        ImageIO.write(image, format, out)
        return out.toByteArray()
    }

    @Test
    fun `accepts valid JPEG within allowed dimensions and size`() {
        val bytes = createImageBytes(800, 600, "jpg")
        val file = MockMultipartFile("file", "dish.jpg", "image/jpeg", bytes)

        val result = service.validate(file)

        assertEquals("image/jpeg", result.contentType)
        assertEquals(800, result.width)
        assertEquals(600, result.height)
    }

    @Test
    fun `accepts valid PNG at minimum boundary 400x400`() {
        val bytes = createImageBytes(400, 400, "png")
        val file = MockMultipartFile("file", "dish.png", "image/png", bytes)

        val result = service.validate(file)

        assertEquals("image/png", result.contentType)
        assertEquals(400, result.width)
        assertEquals(400, result.height)
    }

    @Test
    fun `rejects empty file`() {
        val file = MockMultipartFile("file", "empty.jpg", "image/jpeg", ByteArray(0))

        assertThrows<InvalidImageException> {
            service.validate(file)
        }
    }

    @Test
    fun `rejects file larger than 5MB`() {
        val oversized = ByteArray(5 * 1024 * 1024 + 1)
        val file = MockMultipartFile("file", "huge.jpg", "image/jpeg", oversized)

        assertThrows<ImageTooLargeException> {
            service.validate(file)
        }
    }

    @Test
    fun `rejects spoofed text file with jpg extension`() {
        val fakeBytes = "not a real image".toByteArray()
        val file = MockMultipartFile("file", "fake.jpg", "image/jpeg", fakeBytes)

        assertThrows<InvalidImageException> {
            service.validate(file)
        }
    }

    @Test
    fun `rejects image smaller than 400x400`() {
        val bytes = createImageBytes(399, 400, "png")
        val file = MockMultipartFile("file", "small.png", "image/png", bytes)

        assertThrows<InvalidImageException> {
            service.validate(file)
        }
    }

    @Test
    fun `rejects image larger than 4000x4000`() {
        val bytes = createImageBytes(4001, 4000, "jpg")
        val file = MockMultipartFile("file", "large.jpg", "image/jpeg", bytes)

        assertThrows<InvalidImageException> {
            service.validate(file)
        }
    }

    @Test
    fun `rejects corrupted image with valid JPEG magic bytes`() {
        val corrupted = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00, 0x01)
        val file = MockMultipartFile("file", "corrupted.jpg", "image/jpeg", corrupted)

        assertThrows<InvalidImageException> {
            service.validate(file)
        }
    }
}