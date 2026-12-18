package com.tab5a.backend.image.service

import com.tab5a.backend.config.S3Properties
import com.tab5a.backend.menu.model.UploadedImageKeys
import com.tab5a.backend.image.model.ProcessedImage
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import java.util.UUID

@Service
class ImageStorageService(
    private val s3Client: S3Client,
    private val s3Properties: S3Properties
) {

    private val logger = LoggerFactory.getLogger(ImageStorageService::class.java)

    fun upload(vendorId: Long, processed: ProcessedImage): UploadedImageKeys {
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
            return null
        }

        val trimmedKey = imageKey.trim()
        if (trimmedKey.startsWith("http://", ignoreCase = true) ||
            trimmedKey.startsWith("https://", ignoreCase = true)
        ) {
            return trimmedKey
        }

        return when {
            // a real phone needs an address it can reach, e.g. the PC's Wi-Fi address
            s3Properties.publicEndpoint.isNotBlank() ->
                "${s3Properties.publicEndpoint.trimEnd('/')}/${s3Properties.bucket}/$trimmedKey"
            // local storage with nothing else set: the Android emulator reaches the PC as 10.0.2.2
            s3Properties.endpoint.isNotBlank() -> {
                val emulatorEndpoint = s3Properties.endpoint.trimEnd('/')
                    .replace("localhost", "10.0.2.2")
                    .replace("127.0.0.1", "10.0.2.2")
                "$emulatorEndpoint/${s3Properties.bucket}/$trimmedKey"
            }
            else -> "https://${s3Properties.bucket}.s3.${s3Properties.region}.amazonaws.com/$trimmedKey"
        }
    }

    fun deleteImagesSafely(vararg keys: String?) {
        keys.asSequence()
            .filterNotNull()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { key ->
                try {
                    val request = DeleteObjectRequest.builder()
                        .bucket(s3Properties.bucket)
                        .key(key)
                        .build()
                    s3Client.deleteObject(request)
                } catch (ex: Exception) {
                    logger.warn("Failed to delete image '{}' from bucket '{}': {}", key, s3Properties.bucket, ex.message, ex)
                }
            }
    }

    fun uploadProfileImage(userId: Long, processed: ProcessedImage): String {
        val key = "profile-images/$userId/${UUID.randomUUID()}.jpg"
        try {
            putBytes(key, processed.displayBytes, processed.contentType)
            return key
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to upload profile image to storage", ex)
        }
    }

    fun uploadPostImages(userId: Long, processedImages: List<ProcessedImage>): List<UploadedImageKeys> {
        val uploadedResults = mutableListOf<UploadedImageKeys>()
        val uploadedKeysForCleanup = mutableListOf<String>()

        try {
            for (processed in processedImages) {
                val baseId = UUID.randomUUID().toString()
                val displayKey = "community-posts/$userId/${baseId}_display.jpg"
                val thumbnailKey = "community-posts/$userId/${baseId}_thumb.jpg"

                putBytes(displayKey, processed.displayBytes, processed.contentType)
                uploadedKeysForCleanup.add(displayKey)

                putBytes(thumbnailKey, processed.thumbnailBytes, processed.contentType)
                uploadedKeysForCleanup.add(thumbnailKey)

                uploadedResults.add(UploadedImageKeys(imageKey = displayKey, thumbnailKey = thumbnailKey))
            }
            return uploadedResults
        } catch (ex: SdkException) {
            deleteImagesSafely(*uploadedKeysForCleanup.toTypedArray())
            throw ImageStorageException("Failed to upload post images to storage", ex)
        }
    }


}