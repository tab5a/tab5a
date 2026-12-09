package com.tab5a.backend.menu.service

import com.tab5a.backend.config.S3Properties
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

    fun upload(vendorId: Long, image: ValidatedImage): String {
        val ext = when (image.contentType) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            else -> throw ImageStorageException("Unsupported content type: ${image.contentType}")
        }

        val key = "menu-items/$vendorId/${UUID.randomUUID()}.$ext"

        try {
            val request = PutObjectRequest.builder()
                .bucket(s3Properties.bucket)
                .key(key)
                .contentType(image.contentType)
                .build()

            s3Client.putObject(request, RequestBody.fromBytes(image.bytes))
            return key
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to upload image to storage", ex)
        }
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