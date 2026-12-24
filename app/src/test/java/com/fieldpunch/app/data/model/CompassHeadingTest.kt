package com.fieldpunch.app.data.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CompassHeadingTest {
    @Test
    fun formatsCardinalAndDegrees() {
        assertThat(CompassHeading.format(315f)).isEqualTo("NW 315°")
        assertThat(CompassHeading.format(0f)).isEqualTo("N 0°")
        assertThat(CompassHeading.format(90f)).isEqualTo("E 90°")
        assertThat(CompassHeading.format(null)).isEqualTo("Heading unavailable")
    }

    @Test
    fun normalizesNegativeAndOverflowHeadings() {
        assertThat(CompassHeading.normalize(-45f)).isEqualTo(315f)
        assertThat(CompassHeading.normalize(405f)).isEqualTo(45f)
        assertThat(CompassHeading.cardinal(44f)).isEqualTo("NE")
        assertThat(CompassHeading.format(-45f)).isEqualTo("NW 315°")
    }
}
