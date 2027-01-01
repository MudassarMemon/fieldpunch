// Tests for mapping full, partial, invalid, and missing EXIF metadata.
package com.fieldpunch.app.data

import com.fieldpunch.app.export.photoMetadataCsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class ExifMetadataTest {

    private fun expectedUtcMillis(isoUtc: String): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.parse(isoUtc)!!.time
    }

    @Test
    fun `all EXIF fields present with positive offset maps timestamp, GPS, and rational heading`() {
        val meta = photoMetadataFromExif(
            ExifFields(
                dateTimeOriginal = "2026:07:15 14:30:00",
                offsetTimeOriginal = "+05:00",
                latitude = 45.5122,
                longitude = -122.67855,
                gpsImgDirection = "270/1",
                gpsImgDirectionRef = "T",
            ),
            defaultTimeZone = TimeZone.getTimeZone("America/Los_Angeles"),
        )

        // 14:30:00+05:00 == 09:30:00Z
        assertEquals(expectedUtcMillis("2026-07-15T09:30:00Z"), meta.capturedAtMillis)
        assertEquals(45.5122, meta.latitude!!, 1e-6)
        assertEquals(-122.67855, meta.longitude!!, 1e-6)
        assertEquals(270f, meta.compassHeadingDegrees!!, 1e-4f)
    }

    @Test
    fun `all EXIF fields present with negative offset uses offset instead of default timezone`() {
        val meta = photoMetadataFromExif(
            ExifFields(
                dateTimeOriginal = "2026:07:15 14:30:00",
                offsetTimeOriginal = "-04:00",
                latitude = 40.7128,
                longitude = -74.0060,
                gpsImgDirection = "455/10",
                gpsImgDirectionRef = "M",
            ),
            defaultTimeZone = TimeZone.getTimeZone("UTC"),
        )

        // 14:30:00-04:00 == 18:30:00Z
        assertEquals(expectedUtcMillis("2026-07-15T18:30:00Z"), meta.capturedAtMillis)
        assertEquals(40.7128, meta.latitude!!, 1e-6)
        assertEquals(-74.0060, meta.longitude!!, 1e-6)
        assertEquals(45.5f, meta.compassHeadingDegrees!!, 1e-4f)
    }

    @Test
    fun `all EXIF fields present without offset interprets time in default timezone`() {
        val defaultTz = TimeZone.getTimeZone("GMT-07:00")
        val meta = photoMetadataFromExif(
            ExifFields(
                dateTimeOriginal = "2026:07:15 10:00:00",
                offsetTimeOriginal = null,
                latitude = 37.7749,
                longitude = -122.4194,
                gpsImgDirection = "180.25",
            ),
            defaultTimeZone = defaultTz,
        )

        // 10:00:00-07:00 == 17:00:00Z
        assertEquals(expectedUtcMillis("2026-07-15T17:00:00Z"), meta.capturedAtMillis)
        assertEquals(37.7749, meta.latitude!!, 1e-6)
        assertEquals(-122.4194, meta.longitude!!, 1e-6)
        assertEquals(180.25f, meta.compassHeadingDegrees!!, 1e-4f)
    }

    @Test
    fun `timestamp falls back from Original to Digitized to DateTime with matching offset`() {
        val fromDigitized = photoMetadataFromExif(
            ExifFields(
                dateTimeOriginal = "0000:00:00 00:00:00",
                offsetTimeOriginal = "+09:00",
                dateTimeDigitized = "2026:08:01 12:00:00",
                offsetTimeDigitized = "+02:00",
                dateTime = "2026:08:02 12:00:00",
                offsetTime = "-05:00",
            ),
            defaultTimeZone = TimeZone.getTimeZone("UTC"),
        )
        assertEquals(expectedUtcMillis("2026-08-01T10:00:00Z"), fromDigitized.capturedAtMillis)

        val fromDateTime = photoMetadataFromExif(
            ExifFields(
                dateTimeOriginal = null,
                dateTimeDigitized = "   ",
                dateTime = "2026:08:02 12:00:00",
                offsetTime = "-05:00",
            ),
            defaultTimeZone = TimeZone.getTimeZone("UTC"),
        )
        assertEquals(expectedUtcMillis("2026-08-02T17:00:00Z"), fromDateTime.capturedAtMillis)
    }

    @Test
    fun `partial EXIF keeps only present valid fields`() {
        val dateOnly = photoMetadataFromExif(
            ExifFields(dateTimeOriginal = "2026:05:10 08:15:30"),
            defaultTimeZone = TimeZone.getTimeZone("UTC"),
        )
        assertEquals(expectedUtcMillis("2026-05-10T08:15:30Z"), dateOnly.capturedAtMillis)
        assertNull(dateOnly.latitude)
        assertNull(dateOnly.longitude)
        assertNull(dateOnly.compassHeadingDegrees)

        val gpsOnly = photoMetadataFromExif(
            ExifFields(latitude = 45.5, longitude = -122.6),
        )
        assertNull(gpsOnly.capturedAtMillis)
        assertEquals(45.5, gpsOnly.latitude!!, 1e-6)
        assertEquals(-122.6, gpsOnly.longitude!!, 1e-6)
        assertNull(gpsOnly.compassHeadingDegrees)

        val invalidGpsAndHeading = photoMetadataFromExif(
            ExifFields(
                latitude = 45.5,
                longitude = null,
                gpsImgDirection = "90/0",
            ),
        )
        assertNull(invalidGpsAndHeading.capturedAtMillis)
        assertNull(invalidGpsAndHeading.latitude)
        assertNull(invalidGpsAndHeading.longitude)
        assertNull(invalidGpsAndHeading.compassHeadingDegrees)
    }

    @Test
    fun `absent EXIF returns completely empty metadata with no current time, GPS, or heading`() {
        val empty = photoMetadataFromExif(ExifFields())
        assertNull(empty.capturedAtMillis)
        assertNull(empty.latitude)
        assertNull(empty.longitude)
        assertNull(empty.compassHeadingDegrees)
        assertEquals("", photoMetadataSummary(empty))
    }

    @Test
    fun `zero sentinel capturedAtMillis maps to null and omits timestamp in summary and CSV`() {
        val noTimeEntity = PhotoEntity(
            projectId = 1L,
            displayPath = "/tmp/p.jpg",
            originalPath = "/tmp/p.jpg",
            capturedAtMillis = NO_CAPTURE_TIME,
            latitude = null,
            longitude = null,
            compassHeadingDegrees = null,
        )
        val meta = PhotoMetadata.fromPhotoEntity(noTimeEntity)
        assertNull(meta.capturedAtMillis)
        assertEquals("", photoMetadataSummary(meta))
        assertEquals("", photoMetadataCsv(listOf(noTimeEntity)))

        val gpsOnlyEntity = noTimeEntity.copy(
            latitude = 45.5122,
            longitude = -122.67855,
            markupJson = "[{\"type\":\"oval\"}]",
        )
        val gpsSummary = photoMetadataSummary(PhotoMetadata.fromPhotoEntity(gpsOnlyEntity))
        assertEquals("45.51220, -122.67855", gpsSummary)
        val csv = photoMetadataCsv(listOf(gpsOnlyEntity))
        assertEquals("45.51220, -122.67855 · marked up", csv)
        assertTrue("CSV must not format epoch 1970 timestamp", !csv.contains("1970") && !csv.contains("1969"))
    }
}
