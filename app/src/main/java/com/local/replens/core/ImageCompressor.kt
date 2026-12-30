package com.local.replens.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedPhoto(
    val jpegBytes: ByteArray,
    val base64: String,
    val width: Int,
    val height: Int,
    val approxKb: Int,
    val mimeType: String = "image/jpeg",
)

object ImageCompressor {

    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 70

    /**
     * Downsamples an Android camera/gallery Uri on-device to max 1024px (JPEG quality 70),
     * applying EXIF rotation and keeping payload around ~120–200 KB for fast AI inference.
     */
    suspend fun compressMealPhoto(context: Context, uri: Uri): CompressedPhoto =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver

            // 1. Read bounds without allocating full bitmap
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IllegalArgumentException("Nie udało się odczytać wybranego zdjęcia.")
            }

            // 2. Read EXIF rotation
            val exifOrientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            // 3. Decode subsampled bitmap safely
            var sampleSize = 1
            val longestRaw = max(bounds.outWidth, bounds.outHeight)
            while (longestRaw / (sampleSize * 2) >= MAX_DIMENSION_PX) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalArgumentException("Nie udało się zdekodować obrazu.")

            // 4. Rotate & scale to <= 1024px
            val oriented = applyExifOrientation(decoded, exifOrientation)
            if (oriented !== decoded) decoded.recycle()

            val scaled = if (oriented.width > MAX_DIMENSION_PX) {
                val targetW = MAX_DIMENSION_PX
                val targetH = ((oriented.height.toDouble() / oriented.width.toDouble()) * targetW)
                    .roundToInt()
                    .coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
                    if (it !== oriented) oriented.recycle()
                }
            } else {
                oriented
            }

            // 5. Compress to JPEG 70% + Base64
            val out = ByteArrayOutputStream()
            val finalW = scaled.width
            val finalH = scaled.height
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            scaled.recycle()

            val bytes = out.toByteArray()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val kb = max(1, (bytes.size / 1024.0).roundToInt())

            CompressedPhoto(
                jpegBytes = bytes,
                base64 = b64,
                width = finalW,
                height = finalH,
                approxKb = kb,
            )
        }

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return src
        }
        return runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        }.getOrDefault(src)
    }
}
