package com.tab5a.mobile.feature.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import com.tab5a.mobile.feature.profile.ui.PickedAvatarData
import java.io.ByteArrayOutputStream

sealed class AvatarPrepareResult {
    data class Success(val data: PickedAvatarData) : AvatarPrepareResult()
    data class Failure(val message: String) : AvatarPrepareResult()
}

/**
 * Decodes any Android-supported raster image (JPEG, PNG, WebP, HEIC/HEIF, GIF first frame,
 * BMP, WBMP, DNG, and AVIF on Android 12+), applies EXIF orientation, center-crops into a
 * square matching backend `ImageProcessingService.processAvatar`, flattens transparency onto
 * white, normalizes dimensions into 400..1024 px, and encodes as JPEG under 5 MB.
 */
object AvatarImagePreparer {
    private const val TAG = "AvatarImagePreparer"
    internal const val MIN_BACKEND_DIMENSION = 400
    internal const val MIN_UPSCALE_DIMENSION = 512
    internal const val TARGET_DIMENSION = 1024
    internal const val MAX_DECODED_EDGE = 4096
    internal const val MAX_OUTPUT_BYTES = 5 * 1024 * 1024
    internal const val BANNER_MAX_DIMENSION = 1080
    internal const val MAX_ASPECT_RATIO = 2.5
    private val JPEG_QUALITY_STEPS = intArrayOf(90, 82, 72, 60)

    fun prepare(context: Context, uri: Uri, cropSquare: Boolean = true): AvatarPrepareResult {
        return try {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            if (mimeType.equals("image/svg+xml", ignoreCase = true)) {
                return AvatarPrepareResult.Failure(
                    "SVG images aren't supported. Please choose a photo (JPG, PNG, WebP, HEIC, GIF, or BMP)."
                )
            }

            val decoded = decodeBitmap(context, uri)
                ?: return AvatarPrepareResult.Failure(
                    "Couldn't read that image. Please choose a valid photo (JPG, PNG, WebP, HEIC, GIF, or BMP)."
                )

            val jpegBytes = try {
                if (cropSquare) {
                    encodeNormalizedSquareJpeg(decoded)
                } else {
                    encodeNormalizedAspectJpeg(decoded)
                }
            } finally {
                if (!decoded.isRecycled) decoded.recycle()
            }

            if (jpegBytes == null || jpegBytes.isEmpty()) {
                return AvatarPrepareResult.Failure("Photo is too large after compression. Please choose a smaller image.")
            }

            val displayName = queryDisplayName(context, uri)
            AvatarPrepareResult.Success(
                PickedAvatarData(
                    uri = uri,
                    bytes = jpegBytes,
                    fileName = buildJpegFileName(displayName),
                    mimeType = "image/jpeg"
                )
            )
        } catch (ex: OutOfMemoryError) {
            Log.e(TAG, "OOM preparing avatar from $uri", ex)
            AvatarPrepareResult.Failure("Photo is too large to process. Please choose a smaller image.")
        } catch (ex: SecurityException) {
            Log.e(TAG, "Permission error reading avatar from $uri", ex)
            AvatarPrepareResult.Failure("Couldn't access the selected image. Please try another file.")
        } catch (ex: Exception) {
            Log.e(TAG, "Failed to prepare avatar from $uri", ex)
            AvatarPrepareResult.Failure("Couldn't process the selected image. Please try another photo.")
        }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val viaImageDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val width = info.size.width
                    val height = info.size.height
                    if (width > 0 && height > 0) {
                        val sample = computeSampleSize(width, height)
                        if (sample > 1) {
                            decoder.setTargetSampleSize(sample)
                        }
                    }
                }
            }.onFailure { ex ->
                Log.w(TAG, "ImageDecoder failed for $uri, falling back to BitmapFactory", ex)
            }.getOrNull()

            if (viaImageDecoder != null && viaImageDecoder.width > 0 && viaImageDecoder.height > 0) {
                return viaImageDecoder
            }
            viaImageDecoder?.recycle()
        }

        return decodeWithBitmapFactory(context, uri)
    }

    private fun decodeWithBitmapFactory(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
            true
        } ?: false
        if (!opened || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val orientation = readExifOrientation(context, uri)
        val matrix = orientationMatrix(orientation) ?: return decoded
        return try {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded && !decoded.isRecycled) decoded.recycle()
            }
        } catch (ex: Exception) {
            Log.w(TAG, "Failed to apply EXIF orientation $orientation", ex)
            decoded
        }
    }

    private fun encodeNormalizedSquareJpeg(source: Bitmap): ByteArray? {
        val side = minOf(source.width, source.height).coerceAtLeast(1)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val outSize = computeOutputSquareSize(source.width, source.height)

        val square = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(square)
            canvas.drawColor(Color.WHITE)
            val srcRect = Rect(left, top, left + side, top + side)
            val dstRect = Rect(0, 0, outSize, outSize)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, srcRect, dstRect, paint)

            val output = ByteArrayOutputStream()
            for (quality in JPEG_QUALITY_STEPS) {
                output.reset()
                if (square.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    val bytes = output.toByteArray()
                    if (bytes.isNotEmpty() && bytes.size <= MAX_OUTPUT_BYTES) {
                        return bytes
                    }
                }
            }
            return null
        } finally {
            if (!square.isRecycled) square.recycle()
        }
    }

    /**
     * Preserves aspect ratio (clamped gently to 2.5:1) and normalizes edges into 400..1080 px
     * so kitchen banner photos satisfy backend ImageValidationService & stay sharp on Home's KitchenCard.
     */
    private fun encodeNormalizedAspectJpeg(source: Bitmap): ByteArray? {
        val srcW = source.width.coerceAtLeast(1)
        val srcH = source.height.coerceAtLeast(1)
        val (cropW, cropH) = when {
            srcW.toDouble() / srcH > MAX_ASPECT_RATIO -> (srcH * MAX_ASPECT_RATIO).toInt().coerceAtLeast(1) to srcH
            srcH.toDouble() / srcW > MAX_ASPECT_RATIO -> srcW to (srcW * MAX_ASPECT_RATIO).toInt().coerceAtLeast(1)
            else -> srcW to srcH
        }
        val left = (srcW - cropW) / 2
        val top = (srcH - cropH) / 2
        val (outW, outH) = computeOutputAspectSize(cropW, cropH)

        val normalized = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(normalized)
            canvas.drawColor(Color.WHITE)
            val srcRect = Rect(left, top, left + cropW, top + cropH)
            val dstRect = Rect(0, 0, outW, outH)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, srcRect, dstRect, paint)

            val output = ByteArrayOutputStream()
            for (quality in JPEG_QUALITY_STEPS) {
                output.reset()
                if (normalized.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    val bytes = output.toByteArray()
                    if (bytes.isNotEmpty() && bytes.size <= MAX_OUTPUT_BYTES) {
                        return bytes
                    }
                }
            }
            return null
        } finally {
            if (!normalized.isRecycled) normalized.recycle()
        }
    }

    internal fun computeOutputAspectSize(
        width: Int,
        height: Int,
        minEdge: Int = MIN_BACKEND_DIMENSION,
        maxEdge: Int = BANNER_MAX_DIMENSION
    ): Pair<Int, Int> {
        val w = width.coerceAtLeast(1).toDouble()
        val h = height.coerceAtLeast(1).toDouble()
        val minSide = minOf(w, h)
        val maxSide = maxOf(w, h)
        val scale = when {
            maxSide > maxEdge -> maxEdge / maxSide
            minSide < minEdge -> minEdge / minSide
            else -> 1.0
        }
        var outW = (w * scale).toInt().coerceAtLeast(1)
        var outH = (h * scale).toInt().coerceAtLeast(1)
        if (outW < minEdge) outW = minEdge
        if (outH < minEdge) outH = minEdge
        if (outW > maxEdge) outW = maxEdge
        if (outH > maxEdge) outH = maxEdge
        return outW to outH
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun orientationMatrix(orientation: Int): Matrix? {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return null
        }
        return matrix
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx != -1 && !cursor.isNull(idx)) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    internal fun computeSampleSize(
        width: Int,
        height: Int,
        targetMinSide: Int = TARGET_DIMENSION,
        maxDecodedEdge: Int = MAX_DECODED_EDGE
    ): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        val minSide = minOf(width, height)
        val maxSide = maxOf(width, height)
        while ((minSide / (sample * 2)) >= targetMinSide || (maxSide / sample) > maxDecodedEdge) {
            sample *= 2
        }
        return sample
    }

    internal fun computeOutputSquareSize(
        width: Int,
        height: Int,
        minUpscale: Int = MIN_UPSCALE_DIMENSION,
        maxTarget: Int = TARGET_DIMENSION
    ): Int {
        val side = minOf(width, height).coerceAtLeast(1)
        return when {
            side < MIN_BACKEND_DIMENSION -> minUpscale
            side > maxTarget -> maxTarget
            else -> side
        }
    }

    internal fun buildJpegFileName(displayName: String?): String {
        val clean = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: return "avatar.jpg"
        val dotIndex = clean.lastIndexOf('.')
        val base = if (dotIndex > 0) clean.substring(0, dotIndex) else clean
        val sanitizedBase = base.trim().takeIf { it.isNotEmpty() } ?: "avatar"
        return "$sanitizedBase.jpg"
    }
}
