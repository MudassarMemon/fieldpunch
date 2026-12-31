package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val EXIF_TAG_OFFSET_TIME_ORIGINAL = "OffsetTimeOriginal"
private const val EXIF_TAG_OFFSET_TIME_DIGITIZED = "OffsetTimeDigitized"
private const val EXIF_TAG_OFFSET_TIME = "OffsetTime"
private const val EXIF_TAG_GPS_IMG_DIRECTION = "GPSImgDirection"
private const val EXIF_TAG_GPS_IMG_DIRECTION_REF = "GPSImgDirectionRef"

class PhotoFileStorage(private val context: Context) {

    private val photosDir: File
        get() = File(context.filesDir, "fieldpunch_photos").apply {
            if (!exists()) mkdirs()
        }

    suspend fun saveBitmap(
        bitmap: Bitmap,
        prefix: String = "photo",
        quality: Int = 86,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
    ): String = withContext(Dispatchers.IO) {
        val ext = if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"
        val file = File(photosDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")
        FileOutputStream(file).use { out ->
            bitmap.compress(format, quality, out)
        }
        file.absolutePath
    }

    suspend fun saveDrawableResource(
        resId: Int,
        prefix: String = "sample",
        maxDim: Int = 960,
        quality: Int = 86,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply {
                inScaled = false
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            var sampleSize = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }
            val decoded = BitmapFactory.decodeResource(
                context.resources,
                resId,
                BitmapFactory.Options().apply {
                    inScaled = false
                    inSampleSize = sampleSize
                },
            ) ?: return@runCatching null
            val scaled = scaleBitmapDown(decoded, maxDim)
            val path = saveBitmap(scaled, prefix = prefix, quality = quality)
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            path
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    suspend fun readExifMetadata(uri: Uri): PhotoMetadata = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = FloatArray(2)
                val hasLatLong = exif.getLatLong(latLong)
                photoMetadataFromExif(
                    ExifFields(
                        dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                        offsetTimeOriginal = exif.getAttribute(EXIF_TAG_OFFSET_TIME_ORIGINAL),
                        dateTimeDigitized = exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED),
                        offsetTimeDigitized = exif.getAttribute(EXIF_TAG_OFFSET_TIME_DIGITIZED),
                        dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME),
                        offsetTime = exif.getAttribute(EXIF_TAG_OFFSET_TIME),
                        latitude = if (hasLatLong) latLong[0].toDouble() else null,
                        longitude = if (hasLatLong) latLong[1].toDouble() else null,
                        gpsImgDirection = exif.getAttribute(EXIF_TAG_GPS_IMG_DIRECTION),
                        gpsImgDirectionRef = exif.getAttribute(EXIF_TAG_GPS_IMG_DIRECTION_REF),
                    )
                )
            }
        }.getOrNull() ?: PhotoMetadata.EMPTY
    }

    suspend fun importUri(uri: Uri, maxDim: Int = 1400, prefix: String = "photo"): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                var sampleSize = 1
                val largest = max(bounds.outWidth, bounds.outHeight)
                while (largest / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: return@runCatching null

                val oriented = applyExifOrientation(decoded, uri)
                val scaled = scaleBitmapDown(oriented, maxDim)
                val path = saveBitmap(scaled, prefix = prefix, quality = 86)
                if (scaled !== oriented) scaled.recycle()
                if (oriented !== decoded) oriented.recycle()
                decoded.recycle()
                path
            }.getOrNull()
        }

    suspend fun importFile(file: File, maxDim: Int = 1400, prefix: String = "capture"): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sampleSize = 1
                val largest = max(bounds.outWidth, bounds.outHeight)
                while (largest / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }
                val decoded = BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize },
                ) ?: return@runCatching null

                val oriented = applyExifOrientationFile(decoded, file.absolutePath)
                val scaled = scaleBitmapDown(oriented, maxDim)
                val path = saveBitmap(scaled, prefix = prefix, quality = 86)
                if (scaled !== oriented) scaled.recycle()
                if (oriented !== decoded) oriented.recycle()
                decoded.recycle()
                path
            }.getOrNull()
        }

    fun loadBitmap(path: String, maxDim: Int = 1600): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > maxDim) {
            sampleSize *= 2
        }
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == "fieldpunch_photos") {
                file.delete()
            }
        }
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = max(1, (bitmap.width * ratio).roundToInt())
        val h = max(1, (bitmap.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, uri: Uri): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        return rotateForExif(bitmap, orientation)
    }

    private fun applyExifOrientationFile(bitmap: Bitmap, path: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        return rotateForExif(bitmap, orientation)
    }

    private fun rotateForExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
