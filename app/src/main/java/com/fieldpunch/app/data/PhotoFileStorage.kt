package com.fieldpunch.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class PhotoFileStorage(private val context: Context) {

    val photosDirectory: File
        get() = File(context.filesDir, PHOTOS_DIR_NAME)

    private val photosDir: File
        get() = photosDirectory.apply {
            if (!exists()) mkdirs()
        }

    fun listPhotoFiles(): List<File> {
        val dir = photosDirectory
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()?.filter { it.isFile }.orEmpty()
    }

    suspend fun saveBitmap(
        bitmap: Bitmap,
        prefix: String = "photo",
        quality: Int = 86,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
    ): String = withContext(Dispatchers.IO) {
        val ext = if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"
        val dir = photosDir
        val targetFile = File(dir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")
        val tempFile = File(dir, ".tmp_${UUID.randomUUID().toString().take(8)}.$ext")
        try {
            FileOutputStream(tempFile).use { out ->
                val ok = bitmap.compress(format, quality, out)
                if (!ok) throw IOException("Failed to compress bitmap")
                out.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("Failed to move temporary photo file into place")
            }
            targetFile.absolutePath
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            runCatching { targetFile.delete() }
            throw e
        }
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

    suspend fun readExifMetadata(uri: Uri): PhotoMetadata = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = exif.latLong
                photoMetadataFromExif(
                    ExifFields(
                        dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                        offsetTimeOriginal = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                        dateTimeDigitized = exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED),
                        offsetTimeDigitized = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED),
                        dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME),
                        offsetTime = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME),
                        latitude = latLong?.getOrNull(0),
                        longitude = latLong?.getOrNull(1),
                        gpsImgDirection = exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION),
                        gpsImgDirectionRef = exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF),
                    )
                )
            }
        }.getOrNull() ?: PhotoMetadata.EMPTY
    }

    /**
     * Streams gallery imports in two passes (bounds-only pass, then subsampled decode pass)
     * without loading the full compressed file into heap memory.
     */
    suspend fun importUri(uri: Uri, maxDim: Int = 1400, prefix: String = "photo"): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                val openedBounds = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                    true
                } ?: false
                if (!openedBounds || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@runCatching null
                }

                var sampleSize = 1
                val largest = max(bounds.outWidth, bounds.outHeight)
                while (largest / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching null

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
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@runCatching null
                }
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
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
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
            if (file.exists() && file.parentFile?.name == PHOTOS_DIR_NAME) {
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
        return bitmap.scale(w, h)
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

    companion object {
        const val PHOTOS_DIR_NAME = "fieldpunch_photos"
    }
}
