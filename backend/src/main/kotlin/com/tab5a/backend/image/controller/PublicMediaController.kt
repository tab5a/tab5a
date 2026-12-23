package com.tab5a.backend.image.controller

import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.context.annotation.Profile
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.concurrent.TimeUnit

/**
 * Non-production read-only proxy for the public media bucket (e.g. local MinIO).
 * Allows physical phones on LAN to load public images over the backend's HTTP port (8080)
 * when the host firewall blocks direct access to Docker Desktop's MinIO port (9000).
 * Private buckets (such as vendor KYC documents) are never served here.
 * Disabled in `prod`, where clients load directly from S3/CDN.
 */
@Profile("!prod")
@RestController
@RequestMapping("/api/media")
class PublicMediaController(
    private val imageStorageService: ImageStorageService
) {

    @GetMapping("/{bucket}/{prefix}/{ownerId}/{fileName:.+}")
    fun getPublicMedia(
        @PathVariable bucket: String,
        @PathVariable prefix: String,
        @PathVariable ownerId: String,
        @PathVariable fileName: String
    ): ResponseEntity<ByteArray> {
        val objectKey = "$prefix/$ownerId/$fileName"
        val media = imageStorageService.downloadPublicImage(bucket = bucket, objectKey = objectKey)
            ?: return ResponseEntity.notFound().build()

        val builder = ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable())
            .header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType(media.contentType))
            .contentLength(media.bytes.size.toLong())

        media.eTag?.trim()?.takeIf { it.isNotEmpty() }?.let { tag ->
            val quoted = if (tag.startsWith("\"") && tag.endsWith("\"")) tag else "\"$tag\""
            builder.eTag(quoted)
        }

        return builder.body(media.bytes)
    }
}
