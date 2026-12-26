package com.fieldpunch.app.data.capture

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameraCompassTest {
    @Test
    fun flatPhoneUsesUnmappedAzimuthAndUprightPortraitRemaps() {
        assertThat(CameraCompass.shouldRemapForUprightPortrait(0.0)).isFalse()
        assertThat(CameraCompass.shouldRemapForUprightPortrait(-80.0)).isTrue()
        assertThat(CameraCompass.shouldRemapForUprightPortrait(80.0)).isTrue()

        val identity = floatArrayOf(
            1f, 0f, 0f,
            0f, 1f, 0f,
            0f, 0f, 1f,
        )
        val flatHeading = CameraCompass.headingDegrees(identity)
        assertThat(flatHeading).isAtLeast(0f)
        assertThat(flatHeading).isLessThan(360f)
    }
}
