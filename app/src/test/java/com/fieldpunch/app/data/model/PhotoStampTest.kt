package com.fieldpunch.app.data.model

import android.graphics.Bitmap
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoStampTest {
    @Test
    fun formatsHumanReadableLocalTimestampWithoutZoneAbbreviation() {
        val zone = ZoneId.of("America/New_York")
        val millis = LocalDateTime.of(2026, 5, 13, 12, 6).atZone(zone).toInstant().toEpochMilli()
        val formatted = PhotoStamp.formatTimestamp(millis, zone, Locale.US)
        assertThat(formatted).isEqualTo("May 13, 2026 at 12:06 PM")
        assertThat(formatted).doesNotContain("EDT")
        assertThat(formatted).doesNotContain("EST")
    }

    @Test
    fun omitsGpsAndHeadingWhenUnavailable() {
        val metadata = PhotoMetadata(capturedAtMillis = 1_778_000_000_000)
        val lines = PhotoStamp.lines(metadata, ZoneId.of("UTC"), Locale.US)
        assertThat(lines).hasSize(1)
        assertThat(lines.single()).contains(" at ")
    }

    @Test
    fun includesGpsAndCompassWhenPresent() {
        val metadata = PhotoMetadata(
            capturedAtMillis = 1_778_000_000_000,
            latitude = 45.51234,
            longitude = -122.67891,
            compassHeadingDegrees = 315f,
        )
        val lines = PhotoStamp.lines(metadata, ZoneId.of("UTC"), Locale.US)
        assertThat(lines).hasSize(3)
        assertThat(lines[1]).isEqualTo("45.51234, -122.67891")
        assertThat(lines[2]).isEqualTo("NW 315°")
    }

    @Test
    fun burnWritesVisibleStampPixels() {
        val source = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val stamped = PhotoStamp.burn(
            source,
            PhotoMetadata(1_778_000_000_000, 45.5, -122.6, 90f),
        )
        val changed = (200 until 320).any { x ->
            (160 until 240).any { y -> stamped.getPixel(x, y) != Color.WHITE }
        }
        assertThat(changed).isTrue()
        source.recycle()
        stamped.recycle()
    }
}
