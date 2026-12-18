package com.tab5a.backend.menu.service

import com.tab5a.backend.config.S3Properties
import com.tab5a.backend.image.service.ImageStorageService
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest

class ImageStorageServiceTest {

    private val s3Client: S3Client = mock(S3Client::class.java)
    private val s3Properties = S3Properties(
        bucket = "tab5a-test-bucket",
        region = "us-east-1",
        endpoint = "http://localhost:9000"
    )
    private val imageStorageService = ImageStorageService(s3Client, s3Properties)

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
}