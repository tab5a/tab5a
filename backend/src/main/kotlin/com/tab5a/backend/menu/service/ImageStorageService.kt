package com.tab5a.backend.menu.service

import com.tab5a.backend.config.S3Properties
import com.tab5a.backend.menu.model.ProcessedDishImages
import com.tab5a.backend.menu.model.UploadedImageKeys
import org.springframework.stereotype.Service
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import java.util.UUID

@Service
class ImageStorageService(
    private val s3Client: S3Client,
    private val s3Properties: S3Properties
) {

    fun upload(vendorId: Long, processed: ProcessedDishImages): UploadedImageKeys {
        val baseId = UUID.randomUUID().toString()
        val displayKey = "menu-items/$vendorId/${baseId}_display.jpg"
        val thumbnailKey = "menu-items/$vendorId/${baseId}_thumb.jpg"

        try {
            putBytes(displayKey, processed.displayBytes, processed.contentType)
            putBytes(thumbnailKey, processed.thumbnailBytes, processed.contentType)
            return UploadedImageKeys(imageKey = displayKey, thumbnailKey = thumbnailKey)
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to upload image to storage", ex)
        }
    }

    private fun putBytes(key: String, bytes: ByteArray, contentType: String) {
        val request = PutObjectRequest.builder()
            .bucket(s3Properties.bucket)
            .key(key)
            .contentType(contentType)
            .build()

        s3Client.putObject(request, RequestBody.fromBytes(bytes))
    }

    fun resolveUrl(imageKey: String?): String? {
        if (imageKey.isNullOrBlank()) {
            println(">>> RESOLVE_URL: imageKey is null/blank")
            return null
        }

        val url = if (s3Properties.endpoint.isNotBlank()) {
            val publicEndpoint = s3Properties.endpoint.trimEnd('/')
                .replace("localhost", "10.0.2.2")
                .replace("127.0.0.1", "10.0.2.2")
            "$publicEndpoint/${s3Properties.bucket}/$imageKey"
        } else {
            "https://${s3Properties.bucket}.s3.${s3Properties.region}.amazonaws.com/$imageKey"
        }

        println(">>> RESOLVE_URL: key=$imageKey -> url=$url")
        return url
    }
}