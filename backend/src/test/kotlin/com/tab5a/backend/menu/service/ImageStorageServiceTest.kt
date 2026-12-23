package com.tab5a.backend.menu.service

import com.tab5a.backend.config.S3Properties
import com.tab5a.backend.image.service.ImageStorageService
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import software.amazon.awssdk.core.ResponseBytes
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectResponse
import software.amazon.awssdk.services.s3.model.NoSuchKeyException

class ImageStorageServiceTest {

    private val s3Client: S3Client = mock(S3Client::class.java)
    private val s3Properties = S3Properties(
        bucket = "tab5a-test-bucket",
        region = "us-east-1",
        endpoint = "http://localhost:9000"
    )
    private val imageStorageService = ImageStorageService(s3Client, s3Properties)

    @Test
    fun `resolveUrl uses the public endpoint so a real phone can load images`() {
        val service = ImageStorageService(
            s3Client,
            s3Properties.copy(publicEndpoint = "http://192.168.1.23:9000/")
        )

        assertEquals(
            "http://192.168.1.23:9000/tab5a-test-bucket/menu-items/13/a_display.jpg",
            service.resolveUrl("menu-items/13/a_display.jpg")
        )
    }

    @Test
    fun `resolveUrl falls back to the emulator address for local storage`() {
        assertEquals(
            "http://10.0.2.2:9000/tab5a-test-bucket/menu-items/13/a_display.jpg",
            imageStorageService.resolveUrl("menu-items/13/a_display.jpg")
        )
    }

    @Test
    fun `resolveUrl uses AWS when no endpoint is set and leaves full urls alone`() {
        val aws = ImageStorageService(s3Client, S3Properties(bucket = "tab5a-prod", region = "eu-west-1"))

        assertEquals("https://tab5a-prod.s3.eu-west-1.amazonaws.com/a.jpg", aws.resolveUrl("a.jpg"))
        assertEquals("https://images.example.com/a.jpg", aws.resolveUrl("https://images.example.com/a.jpg"))
        assertNull(aws.resolveUrl(" "))
    }

    @Test
    fun `deleteImagesSafely deletes all non-blank distinct keys`() {
        imageStorageService.deleteImagesSafely("menu-items/1/a_display.jpg", "menu-items/1/a_thumb.jpg", null, "  ")

        verify(s3Client, times(2)).deleteObject(any(DeleteObjectRequest::class.java))
    }

    @Test
    fun `deleteImagesSafely swallows transient S3 errors and continues deleting remaining keys`() {
        `when`(s3Client.deleteObject(any(DeleteObjectRequest::class.java)))
            .thenThrow(SdkClientException.create("Transient S3 timeout"))

        assertDoesNotThrow {
            imageStorageService.deleteImagesSafely("menu-items/1/a_display.jpg", "menu-items/1/a_thumb.jpg")
        }


        verify(s3Client, times(2)).deleteObject(any(DeleteObjectRequest::class.java))
    }

    @Test
    fun `downloadPublicImage returns bytes and sanitized metadata for valid public key`() {
        val payload = byteArrayOf(1, 2, 3, 4)
        val s3Response = ResponseBytes.fromByteArray(
            GetObjectResponse.builder().contentType("image/jpeg").eTag("\"abc123\"").build(),
            payload
        )
        `when`(s3Client.getObjectAsBytes(any(GetObjectRequest::class.java))).thenReturn(s3Response)

        val result = imageStorageService.downloadPublicImage("tab5a-test-bucket", "profile-images/3/a.jpg")

        assertNotNull(result)
        assertArrayEquals(payload, result!!.bytes)
        assertEquals("image/jpeg", result.contentType)
        assertEquals("\"abc123\"", result.eTag)
    }

    @Test
    fun `downloadPublicImage rejects private kyc bucket traversal and unknown prefixes without calling S3`() {
        assertNull(imageStorageService.downloadPublicImage("tab5a-vendor-kyc", "kyc/3/selfie/a.jpg"))
        assertNull(imageStorageService.downloadPublicImage("tab5a-vendor-kyc", "profile-images/3/a.jpg"))
        assertNull(imageStorageService.downloadPublicImage("other-bucket", "profile-images/3/a.jpg"))
        assertNull(imageStorageService.downloadPublicImage("tab5a-test-bucket", "kyc/3/a.jpg"))
        assertNull(imageStorageService.downloadPublicImage("tab5a-test-bucket", "profile-images/../secret/a.jpg"))
        assertNull(imageStorageService.downloadPublicImage("tab5a-test-bucket", "profile-images/3/nested/a.jpg"))
        assertNull(imageStorageService.downloadPublicImage("tab5a-test-bucket", "profile-images/a.jpg"))

        verify(s3Client, never()).getObjectAsBytes(any(GetObjectRequest::class.java))
    }

    @Test
    fun `downloadPublicImage downgrades unsafe content types and returns null when key is missing`() {
        val htmlResponse = ResponseBytes.fromByteArray(
            GetObjectResponse.builder().contentType("text/html; charset=utf-8").build(),
            "<script>".toByteArray()
        )
        `when`(s3Client.getObjectAsBytes(any(GetObjectRequest::class.java))).thenReturn(htmlResponse)
        val result = imageStorageService.downloadPublicImage("tab5a-test-bucket", "menu-items/1/a.jpg")
        assertEquals("application/octet-stream", result?.contentType)

        `when`(s3Client.getObjectAsBytes(any(GetObjectRequest::class.java)))
            .thenThrow(NoSuchKeyException.builder().message("missing").build())
        assertNull(imageStorageService.downloadPublicImage("tab5a-test-bucket", "community-posts/2/missing.jpg"))
    }
}