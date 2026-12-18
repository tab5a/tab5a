package com.tab5a.mobile.feature.onboarding

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min

sealed class PreparedKycImage {
    data class Ready(val bytes: ByteArray, val width: Int, val height: Int) : PreparedKycImage()
    data class Error(val message: String) : PreparedKycImage()
}

/**
 * Prepares camera or gallery KYC images for upload:
 * - rejects tiny/unreadable images (< 400px on either side)
 * - applies EXIF rotation (important for front-camera selfies)
 * - downscales longest edge to at most 1920px so National ID text stays crisp
 * - re-encodes as JPEG (quality 85), stripping EXIF metadata and keeping payloads well under 5 MB
 */
object KycImagePreparer {
    private const val MIN_DIMENSION = 400
    private const val MAX_DIMENSION = 1920
    private const val JPEG_QUALITY = 85
    private const val MAX_OUTPUT_BYTES = 5 * 1024 * 1024

    fun createTempCaptureUri(context: Context, prefix: String): Uri {
        val dir = File(context.cacheDir, "kyc_captures").apply { mkdirs() }
        val file = File.createTempFile("${prefix}_", ".jpg", dir)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun prepare(context: Context, uri: Uri): PreparedKycImage {
        return try {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            // BitmapFactory.decodeStream always returns null when inJustDecodeBounds = true;
            // return a boolean from use {} so we only fail when openInputStream itself is null.
            val opened = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
                true
            } ?: false
            if (!opened) {
                return PreparedKycImage.Error("Could not read selected photo.")
            }

            val rawWidth = bounds.outWidth
            val rawHeight = bounds.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                return PreparedKycImage.Error("Invalid or corrupted image file.")
            }
            if (rawWidth < MIN_DIMENSION || rawHeight < MIN_DIMENSION) {
                return PreparedKycImage.Error(
                    "Photo is too small (${rawWidth}x${rawHeight}). Use a clearer photo at least ${MIN_DIMENSION}x${MIN_DIMENSION} px."
                )
            }

            val rotationDegrees = readExifRotationDegrees(context, uri)
            val sampleSize = calculateInSampleSize(rawWidth, rawHeight, MAX_DIMENSION)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
                ?: return PreparedKycImage.Error("Could not decode selected photo.")

            val oriented = if (rotationDegrees != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val finalBitmap = scaleDownIfNeeded(oriented, MAX_DIMENSION).also {
                if (it !== oriented) oriented.recycle()
            }

            if (finalBitmap.width < MIN_DIMENSION || finalBitmap.height < MIN_DIMENSION) {
                finalBitmap.recycle()
                return PreparedKycImage.Error("Photo is too small to read clearly. Please take a sharper photo.")
            }

            val output = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            val width = finalBitmap.width
            val height = finalBitmap.height
            finalBitmap.recycle()

            val bytes = output.toByteArray()
            if (bytes.isEmpty() || bytes.size > MAX_OUTPUT_BYTES) {
                return PreparedKycImage.Error("Photo must be smaller than 5 MB after compression.")
            }

            PreparedKycImage.Ready(bytes = bytes, width = width, height = height)
        } catch (ex: OutOfMemoryError) {
            Log.e("KycImagePreparer", "OOM preparing KYC image", ex)
            PreparedKycImage.Error("Photo is too large to process. Please try a smaller image.")
        } catch (ex: Exception) {
            Log.e("KycImagePreparer", "Failed to prepare KYC image from $uri", ex)
            PreparedKycImage.Error("Could not process selected photo. Please try again.")
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= maxDim) {
            inSampleSize *= 2
            longest /= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val scale = min(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
