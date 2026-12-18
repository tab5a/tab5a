package com.tab5a.backend.onboarding.service

import com.tab5a.backend.config.S3Properties
import com.tab5a.backend.image.service.ImageStorageException
import com.tab5a.backend.onboarding.model.KycDocumentType
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.BucketAlreadyExistsException
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException
import software.amazon.awssdk.services.s3.model.CreateBucketRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadBucketRequest
import software.amazon.awssdk.services.s3.model.NoSuchBucketException
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import java.util.UUID

/**
 * Private MinIO/S3 storage for sensitive vendor KYC verification documents.
 * Uses [S3Properties.kycBucket], which must never be granted anonymous/public read access.
 */
@Service
class VendorKycStorageService(
    private val s3Client: S3Client,
    private val s3Properties: S3Properties
) {
    private val logger = LoggerFactory.getLogger(VendorKycStorageService::class.java)

    @Volatile
    private var bucketEnsured: Boolean = false

    fun upload(userId: Long, documentType: KycDocumentType, bytes: ByteArray, contentType: String = "image/jpeg"): String {
        val typeSlug = documentType.name.lowercase().replace('_', '-')
        val key = "kyc/$userId/$typeSlug/${UUID.randomUUID()}.jpg"

        try {
            ensureBucketExistsForLocalEndpoint()
            val request = PutObjectRequest.builder()
                .bucket(s3Properties.kycBucket)
                .key(key)
                .contentType(contentType)
                .build()
            s3Client.putObject(request, RequestBody.fromBytes(bytes))
            return key
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to upload KYC document to private storage", ex)
        }
    }

    fun download(objectKey: String): ByteArray {
        try {
            val request = GetObjectRequest.builder()
                .bucket(s3Properties.kycBucket)
                .key(objectKey)
                .build()
            return s3Client.getObjectAsBytes(request).asByteArray()
        } catch (ex: NoSuchKeyException) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "KYC document not found in storage")
        } catch (ex: NoSuchBucketException) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "KYC document storage bucket not found")
        } catch (ex: SdkException) {
            throw ImageStorageException("Failed to retrieve KYC document from private storage", ex)
        }
    }

    fun deleteSafely(vararg keys: String?) {
        keys.asSequence()
            .filterNotNull()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { key ->
                try {
                    val request = DeleteObjectRequest.builder()
                        .bucket(s3Properties.kycBucket)
                        .key(key)
                        .build()
                    s3Client.deleteObject(request)
                } catch (ex: Exception) {
                    logger.warn(
                        "Failed to delete draft KYC object '{}' from bucket '{}': {}",
                        key,
                        s3Properties.kycBucket,
                        ex.message
                    )
                }
            }
    }

    private fun ensureBucketExistsForLocalEndpoint() {
        if (bucketEnsured || s3Properties.endpoint.isBlank()) return
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(s3Properties.kycBucket).build())
            bucketEnsured = true
        } catch (_: NoSuchBucketException) {
            try {
                // Created without any anonymous policy (strictly private).
                s3Client.createBucket(CreateBucketRequest.builder().bucket(s3Properties.kycBucket).build())
                logger.info("Created private KYC bucket '{}'", s3Properties.kycBucket)
                bucketEnsured = true
            } catch (_: BucketAlreadyOwnedByYouException) {
                bucketEnsured = true
            } catch (_: BucketAlreadyExistsException) {
                bucketEnsured = true
            }
        }
    }
}
