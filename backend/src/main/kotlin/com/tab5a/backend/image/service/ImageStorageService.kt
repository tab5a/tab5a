package com.tab5a.backend.image.service

import com.tab5a.backend.config.S3Properties
import com.tab5a.backend.image.model.ProcessedImage
import com.tab5a.backend.image.model.StoredMediaObject
import com.tab5a.backend.menu.model.UploadedImageKeys
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.NoSuchBucketException
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import java.util.Locale
import java.util.UUID

@Service
class ImageStorageService(
    private val s3Client: S3Client,
    private val s3Properties: S3Properties
) {

    companion object {
        const val PREFIX_MENU_ITEMS = "menu-items"
        const val PREFIX_PROFILE_IMAGES = "profile-images"
        const val PREFIX_KITCHEN_IMAGES = "kitchen-images"
        const val PREFIX_COMMUNITY_POSTS = "community-posts"
        const val PREFIX_DONATIONS = "donations"
        const val IMMUTABLE_CACHE_CONTROL = "public, max-age=31536000, immutable"

        val PUBLIC_PREFIXES = setOf(
            PREFIX_MENU_ITEMS,
            PREFIX_PROFILE_IMAGES,
            PREFIX_KITCHEN_IMAGES,
            PREFIX_COMMUNITY_POSTS,
            PREFIX_DONATIONS
        )

        private val SAFE_KEY_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9._/-]*$")
        private val ALLOWED_PUBLIC_CONTENT_TYPES = setOf(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
        )
    }

    private val logger = LoggerFactory.getLogger(ImageStorageService::class.java)

    fun upload(vendorId: Long, processed: ProcessedImage): UploadedImageKeys =
        uploadPair(PREFIX_MENU_ITEMS, vendorId, processed)

    fun uploadDonationImage(vendorId: Long, processed: ProcessedImage): UploadedImageKeys =
        uploadPair(PREFIX_DONATIONS, vendorId, processed)

    private fun uploadPair(prefix: String, ownerId: Long, processed: ProcessedImage): UploadedImageKeys {
        val baseId = UUID.randomUUID().toString()
        val displayKey = "$prefix/$ownerId/${baseId}_display.jpg"
        val thumbnailKey = "$prefix/$ownerId/${baseId}_thumb.jpg"

        var uploadedDisplay = false
        try {
            putBytes(displayKey, processed.displayBytes, processed.contentType)
            uploadedDisplay = true
            putBytes(thumbnailKey, processed.thumbnailBytes, processed.contentType)
            return UploadedImageKeys(imageKey = displayKey, thumbnailKey = thumbnailKey)
        } catch (ex: SdkException) {
            if (uploadedDisplay) {
                deleteImagesSafely(displayKey)
            }
            throw ImageStorageException("Failed to upload image to storage", ex)
        }
    }

    private fun putBytes(key: String, bytes: ByteArray, contentType: String) {
        val request = PutObjectRequest.builder()
            .bucket(s3Properties.bucket)
            .key(key)
            .contentType(contentType)
            .cacheControl(IMMUTABLE_CACHE_CONTROL)
            .build()

        s3Client.putObject(request, RequestBody.fromBytes(bytes))
    }

    /**
     * Reads an object strictly from the configured public media bucket ([S3Properties.bucket])
     * under an allowlisted domain prefix. Never reads [S3Properties.kycBucket].
     * Returns `null` when the bucket/key is disallowed or does not exist.
     */
    fun downloadPublicImage(bucket: String, objectKey: String): StoredMediaObject? {
        if (bucket != s3Properties.bucket || !isSafePublicKey(objectKey)) {
            return null
        }

        return try {
            val request = GetObjectRequest.builder()
                .bucket(s3Properties.bucket)
                .key(objectKey)
                .build()
            val response = s3Client.getObjectAsBytes(request)
            val rawType = response.response().contentType()
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT)
            val safeType = if (rawType in ALLOWED_PUBLIC_CONTENT_TYPES) rawType!! else "application/octet-stream"
            StoredMediaObject(
                bytes = response.asByteArray(),
                contentType = safeType,
                eTag = response.response().eTag()
            )
        } catch (_: NoSuchKeyException) {
            null
        } catch (_: NoSuchBucketException) {
            null
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to retrieve image from storage", ex)
        }
    }

    private fun isSafePublicKey(key: String): Boolean {
        if (key.isBlank() || key.startsWith('/') || key.endsWith('/') || !SAFE_KEY_REGEX.matches(key)) {
            return false
        }
        val segments = key.split('/')
        if (segments.size != 3) return false
        if (segments[0] !in PUBLIC_PREFIXES) return false
        return segments.all { it.isNotEmpty() && it != "." && it != ".." }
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
        val key = "$PREFIX_PROFILE_IMAGES/$userId/${UUID.randomUUID()}.jpg"
        try {
            putBytes(key, processed.displayBytes, processed.contentType)
            return key
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to upload profile image to storage", ex)
        }
    }

    fun uploadKitchenImage(vendorId: Long, processed: ProcessedImage): String {
        val key = "$PREFIX_KITCHEN_IMAGES/$vendorId/${UUID.randomUUID()}.jpg"
        try {
            putBytes(key, processed.displayBytes, processed.contentType)
            return key
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to upload kitchen image to storage", ex)
        }
    }

    fun uploadPostImages(userId: Long, processedImages: List<ProcessedImage>): List<UploadedImageKeys> {
        val uploadedResults = mutableListOf<UploadedImageKeys>()
        val uploadedKeysForCleanup = mutableListOf<String>()

        try {
            for (processed in processedImages) {
                val baseId = UUID.randomUUID().toString()
                val displayKey = "$PREFIX_COMMUNITY_POSTS/$userId/${baseId}_display.jpg"
                val thumbnailKey = "$PREFIX_COMMUNITY_POSTS/$userId/${baseId}_thumb.jpg"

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