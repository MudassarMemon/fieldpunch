// Reads capture date, GPS, and heading from a photo's own EXIF data.
package com.fieldpunch.app.data

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class ExifFields(
    val dateTimeOriginal: String? = null,
    val offsetTimeOriginal: String? = null,
    val dateTimeDigitized: String? = null,
    val offsetTimeDigitized: String? = null,
    val dateTime: String? = null,
    val offsetTime: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsImgDirection: String? = null,
    val gpsImgDirectionRef: String? = null,
)

private val OFFSET_REGEX = Regex("^([+-])(\\d{2}):?(\\d{2})$")

internal fun parseExifOffsetTimeZone(rawOffset: String?): TimeZone? {
    val trimmed = rawOffset?.trimEnd('\u0000')?.trim() ?: return null
    if (trimmed.isEmpty()) return null
    if (trimmed.equals("Z", ignoreCase = true)) {
        return TimeZone.getTimeZone("GMT+00:00")
    }
    val match = OFFSET_REGEX.matchEntire(trimmed) ?: return null
    val sign = match.groupValues[1]
    val hours = match.groupValues[2].toIntOrNull() ?: return null
    val minutes = match.groupValues[3].toIntOrNull() ?: return null
    if (hours > 14 || minutes > 59) return null
    if (hours == 14 && minutes > 0) return null
    val id = String.format(Locale.US, "GMT%s%02d:%02d", sign, hours, minutes)
    return TimeZone.getTimeZone(id)
}

internal fun parseExifDateTimeMillis(
    rawDateTime: String?,
    rawOffset: String?,
    defaultTimeZone: TimeZone = TimeZone.getDefault(),
): Long? {
    val cleaned = rawDateTime?.trimEnd('\u0000')?.trim() ?: return null
    if (cleaned.isEmpty() || cleaned.startsWith("0000:00:00")) return null
    val tz = parseExifOffsetTimeZone(rawOffset) ?: defaultTimeZone
    return runCatching {
        val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
            isLenient = false
            timeZone = tz
        }
        val pos = ParsePosition(0)
        val parsed = fmt.parse(cleaned, pos)
        if (parsed != null && pos.errorIndex < 0 && pos.index == cleaned.length) {
            parsed.time.takeIf { it > NO_CAPTURE_TIME }
        } else {
            null
        }
    }.getOrNull()
}

internal fun parseExifHeadingDegrees(rawDirection: String?): Float? {
    val cleaned = rawDirection?.trimEnd('\u0000')?.trim() ?: return null
    if (cleaned.isEmpty()) return null
    val value: Double = if ('/' in cleaned) {
        val parts = cleaned.split('/')
        if (parts.size != 2) return null
        val num = parts[0].trim().toDoubleOrNull() ?: return null
        val den = parts[1].trim().toDoubleOrNull() ?: return null
        if (!num.isFinite() || !den.isFinite() || den == 0.0) return null
        num / den
    } else {
        cleaned.toDoubleOrNull() ?: return null
    }
    if (!value.isFinite() || value < 0.0 || value > 360.0) return null
    return normalizeCompassHeading(value.toFloat())
}

fun photoMetadataFromExif(
    fields: ExifFields,
    defaultTimeZone: TimeZone = TimeZone.getDefault(),
): PhotoMetadata {
    val capturedAtMillis =
        parseExifDateTimeMillis(fields.dateTimeOriginal, fields.offsetTimeOriginal, defaultTimeZone)
            ?: parseExifDateTimeMillis(fields.dateTimeDigitized, fields.offsetTimeDigitized, defaultTimeZone)
            ?: parseExifDateTimeMillis(fields.dateTime, fields.offsetTime, defaultTimeZone)

    val validLatLong = fields.latitude != null &&
        fields.longitude != null &&
        fields.latitude.isFinite() &&
        fields.longitude.isFinite() &&
        fields.latitude in -90.0..90.0 &&
        fields.longitude in -180.0..180.0

    val heading = parseExifHeadingDegrees(fields.gpsImgDirection)

    return PhotoMetadata(
        capturedAtMillis = capturedAtMillis,
        latitude = if (validLatLong) fields.latitude else null,
        longitude = if (validLatLong) fields.longitude else null,
        compassHeadingDegrees = heading,
    )
}
