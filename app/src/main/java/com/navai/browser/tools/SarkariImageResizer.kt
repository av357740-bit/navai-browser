package com.navai.browser.tools

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.navai.browser.core.BrandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ResizedImagePreview(
    val originalBytes: Long,
    val resizedBytes: Int,
    val width: Int,
    val height: Int,
    val jpegQuality: Int,
    val jpegData: ByteArray,
    val presetLabel: String
)

data class SavedResizedFile(
    val fileName: String,
    val sizeBytes: Int,
    val localFilePath: String?,
    val mediaStoreUri: Uri?
)

/**
 * Pure JVM math & binary-search compression helpers for SarkariImageResizer.
 * Decoupled from Android Bitmap so JVM unit tests prove exact KB convergence without OOM.
 */
object SarkariResizerMath {

    /**
     * Computes power-of-two BitmapFactory.Options.inSampleSize to prevent OutOfMemoryError
     * when decoding 12MP–50MP phone camera photos on 3GB RAM Android devices.
     */
    fun calculatePowerOfTwoSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (srcHeight > reqHeight || srcWidth > reqWidth) {
            val halfHeight = srcHeight / 2
            val halfWidth = srcWidth / 2
            while (
                (halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    /**
     * Computes final scaled dimensions either exact (W x H) or aspect-fit inside bounds.
     */
    fun computeTargetDimensions(
        srcWidth: Int,
        srcHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
        exactDimensions: Boolean
    ): Pair<Int, Int> {
        val safeW = max(16, targetWidth)
        val safeH = max(16, targetHeight)
        if (exactDimensions || srcWidth <= 0 || srcHeight <= 0) {
            return safeW to safeH
        }
        val ratio = min(safeW.toDouble() / srcWidth.toDouble(), safeH.toDouble() / srcHeight.toDouble())
        val clampedRatio = min(1.0, ratio)
        val outW = max(16, (srcWidth * clampedRatio).roundToInt())
        val outH = max(16, (srcHeight * clampedRatio).roundToInt())
        return outW to outH
    }

    /**
     * Binary searches JPEG quality in [10..95] using the supplied encoder callback
     * to hit strictly <= maxBytes (while maximizing visual sharpness inside [minBytes, maxBytes]).
     */
    fun binarySearchQualityForTargetBytes(
        minBytes: Int,
        maxBytes: Int,
        encodeAtQuality: (quality: Int) -> ByteArray
    ): Pair<Int, ByteArray> {
        var low = 10
        var high = 95
        var bestQuality = 10
        var bestBytes = encodeAtQuality(10)

        // Fast path: if max quality already fits under maxBytes, return immediately!
        val highBytes = encodeAtQuality(high)
        if (highBytes.size <= maxBytes) {
            return high to highBytes
        }

        while (low <= high) {
            val mid = (low + high) / 2
            val candidate = encodeAtQuality(mid)
            if (candidate.size <= maxBytes) {
                bestQuality = mid
                bestBytes = candidate
                // Push quality higher for sharpest possible image while staying <= maxBytes
                low = mid + 1
                if (candidate.size >= minBytes && (high - low) <= 1) {
                    break
                }
            } else {
                high = mid - 1
            }
        }
        return bestQuality to bestBytes
    }
}

/**
 * 100% Offline, OOM-proof Sarkari Photo & Signature Auto-Resizer.
 * Strictly MANUAL tool: user picks image manually, previews Before/After KB, saves to Downloads/NavAI/Resized/,
 * manually uploads on portal, and can 1-tap delete all temporary resized files for privacy.
 */
class SarkariImageResizer(private val context: Context) {

    suspend fun resizeFromUri(
        imageUri: Uri,
        preset: ResizerPreset,
        customMaxKb: Int = preset.maxKb,
        customWidth: Int = preset.targetWidth,
        customHeight: Int = preset.targetHeight,
        exactDimensions: Boolean = preset.exactDimensions
    ): Result<ResizedImagePreview> = withContext(Dispatchers.IO) {
        runCatching {
            val originalSize = queryUriSizeBytes(imageUri)
            val targetMaxKb = customMaxKb.coerceIn(5, 2048)
            val targetMinKb = min(preset.minKb, targetMaxKb).coerceAtLeast(1)
            val maxBytes = targetMaxKb * 1024
            val minBytes = targetMinKb * 1024

            // Pass 1: Read bounds only (zero pixel allocation -> OOM-proof!)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(imageUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            } ?: error("Could not read selected image.")

            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) error("Unsupported or corrupted image file.")

            // Decode with power-of-two sample size (keep 2x target resolution headroom for crisp downscale)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = SarkariResizerMath.calculatePowerOfTwoSampleSize(
                    srcWidth = srcW,
                    srcHeight = srcH,
                    reqWidth = max(customWidth * 2, 400),
                    reqHeight = max(customHeight * 2, 400)
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            var decoded = context.contentResolver.openInputStream(imageUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: error("Failed to decode image.")

            // Fix EXIF rotation so vertical portrait selfies never rotate sideways
            val orientation = readExifOrientation(imageUri)
            decoded = applyExifOrientation(decoded, orientation)

            val (initialW, initialH) = SarkariResizerMath.computeTargetDimensions(
                srcWidth = decoded.width,
                srcHeight = decoded.height,
                targetWidth = customWidth,
                targetHeight = customHeight,
                exactDimensions = exactDimensions
            )

            var currentW = initialW
            var currentH = initialH
            var finalQuality = 85
            var finalBytes = ByteArray(0)

            // Up to 5 passes: binary-search quality first; if even quality=10 > maxBytes, gently step down dimensions
            for (attempt in 0..4) {
                val scaled = scaleWithWhiteBackground(decoded, currentW, currentH)
                val (quality, encoded) = SarkariResizerMath.binarySearchQualityForTargetBytes(
                    minBytes = minBytes,
                    maxBytes = maxBytes
                ) { q ->
                    ByteArrayOutputStream().use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                        out.toByteArray()
                    }
                }
                if (scaled !== decoded) scaled.recycle()

                finalQuality = quality
                finalBytes = encoded
                if (encoded.size <= maxBytes) break

                currentW = max(64, (currentW * 0.85).roundToInt())
                currentH = max(40, (currentH * 0.85).roundToInt())
            }

            decoded.recycle()

            ResizedImagePreview(
                originalBytes = originalSize,
                resizedBytes = finalBytes.size,
                width = currentW,
                height = currentH,
                jpegQuality = finalQuality,
                jpegData = finalBytes,
                presetLabel = preset.label
            )
        }
    }

    suspend fun saveResizedToDownloads(
        preview: ResizedImagePreview,
        prefix: String = "navai_resized"
    ): Result<SavedResizedFile> = withContext(Dispatchers.IO) {
        runCatching {
            val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "navai_resized" }
            val fileName = "${safePrefix}_${preview.width}x${preview.height}_${preview.resizedBytes / 1024}KB_${System.currentTimeMillis() % 10000}.jpg"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/${BrandConfig.DOWNLOAD_SUBFOLDER}/Resized"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create resized file in Downloads/NavAI/Resized.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(preview.jpegData)
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)

                // Also keep a lightweight app-private copy path record for reliable tracking
                SavedResizedFile(
                    fileName = fileName,
                    sizeBytes = preview.resizedBytes,
                    localFilePath = null,
                    mediaStoreUri = uri
                )
            } else {
                val dir = resolveLegacyResizedDir()
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { it.write(preview.jpegData) }
                SavedResizedFile(
                    fileName = fileName,
                    sizeBytes = preview.resizedBytes,
                    localFilePath = outFile.absolutePath,
                    mediaStoreUri = null
                )
            }
        }
    }

    suspend fun deleteSavedFile(saved: SavedResizedFile): Boolean = withContext(Dispatchers.IO) {
        var deleted = false
        if (saved.mediaStoreUri != null) {
            deleted = runCatching {
                context.contentResolver.delete(saved.mediaStoreUri, null, null) > 0
            }.getOrDefault(false)
        }
        if (saved.localFilePath != null) {
            deleted = runCatching { File(saved.localFilePath).delete() }.getOrDefault(false) || deleted
        }
        deleted
    }

    suspend fun deleteAllTemporaryResizedFiles(tracked: List<SavedResizedFile>): Int = withContext(Dispatchers.IO) {
        var count = 0
        tracked.forEach { if (deleteSavedFile(it)) count++ }
        val legacyDir = resolveLegacyResizedDir()
        legacyDir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) count++
        }
        count
    }

    private fun resolveLegacyResizedDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return File(base, "${BrandConfig.DOWNLOAD_SUBFOLDER}/Resized").apply { mkdirs() }
    }

    private fun queryUriSizeBytes(uri: Uri): Long {
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L)
    }

    private fun readExifOrientation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleWithWhiteBackground(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (scaled !== src) scaled.recycle()
        return out
    }
}
