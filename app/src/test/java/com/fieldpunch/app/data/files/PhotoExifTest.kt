package com.fieldpunch.app.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.model.PhotoMetadata
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoExifTest {
    @Test
    fun galleryImportReadsOriginalCaptureTimeAndGpsWhenPresent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "gallery-exif.jpg")
        writeJpeg(file)
        val zone = ZoneId.of("UTC")
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2024:06:15 14:30:00")
            setLatLong(45.5123, -122.6784)
            saveAttributes()
        }
        val fallback = PhotoMetadata(
            capturedAtMillis = 1_800_000_000_000,
            latitude = 1.0,
            longitude = 2.0,
            compassHeadingDegrees = 90f,
        )
        val metadata = PhotoExif.metadataFromFile(file, fallback, zone)
        val expected = LocalDateTime.of(2024, 6, 15, 14, 30, 0).atZone(zone).toInstant().toEpochMilli()
        assertThat(metadata.capturedAtMillis).isEqualTo(expected)
        assertThat(metadata.latitude).isWithin(0.0001).of(45.5123)
        assertThat(metadata.longitude).isWithin(0.0001).of(-122.6784)
        assertThat(metadata.compassHeadingDegrees).isEqualTo(90f)
    }

    @Test
    fun missingExifFallsBackToImportSnapshot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "gallery-no-exif.jpg")
        writeJpeg(file)
        val fallback = PhotoMetadata(
            capturedAtMillis = 1_700_000_000_000,
            latitude = 10.0,
            longitude = 20.0,
            compassHeadingDegrees = 45f,
        )
        val metadata = PhotoExif.metadataFromFile(file, fallback)
        assertThat(metadata.capturedAtMillis).isEqualTo(1_700_000_000_000)
        assertThat(metadata.latitude).isEqualTo(10.0)
        assertThat(metadata.longitude).isEqualTo(20.0)
        assertThat(metadata.compassHeadingDegrees).isEqualTo(45f)
    }

    private fun writeJpeg(file: File) {
        val bitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        FileOutputStream(file).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out))
        }
        bitmap.recycle()
    }
}
