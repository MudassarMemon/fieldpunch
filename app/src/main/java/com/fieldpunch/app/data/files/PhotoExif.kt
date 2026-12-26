package com.fieldpunch.app.data.files

import androidx.exifinterface.media.ExifInterface
import com.fieldpunch.app.data.model.PhotoMetadata
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object PhotoExif {
    private val exifDateTime: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")

    fun metadataFromFile(
        file: File,
        fallback: PhotoMetadata,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PhotoMetadata {
        if (!file.exists()) return fallback
        val exif = try {
            ExifInterface(file)
        } catch (_: Exception) {
            return fallback
        }
        val capturedAt = readCapturedAt(exif, zone) ?: fallback.capturedAtMillis
        val gps = readLatLong(exif)
        return PhotoMetadata(
            capturedAtMillis = capturedAt,
            latitude = gps?.first ?: fallback.latitude,
            longitude = gps?.second ?: fallback.longitude,
            compassHeadingDegrees = fallback.compassHeadingDegrees,
        )
    }

    private fun readCapturedAt(exif: ExifInterface, zone: ZoneId): Long? {
        val raw = sequenceOf(
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_DATETIME,
        ).mapNotNull { tag -> exif.getAttribute(tag)?.trim()?.takeIf { it.isNotBlank() } }
            .firstOrNull()
            ?: return null
        return try {
            LocalDateTime.parse(raw, exifDateTime).atZone(zone).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun readLatLong(exif: ExifInterface): Pair<Double, Double>? {
        val latLong = exif.latLong ?: return null
        return latLong[0] to latLong[1]
    }
}
