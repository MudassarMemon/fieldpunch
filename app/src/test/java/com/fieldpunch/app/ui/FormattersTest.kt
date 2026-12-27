package com.fieldpunch.app.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FormattersTest {
    @Test
    fun photoCountUsesSingularAndPluralLabels() {
        assertThat(Formatters.photoCount(0)).isEqualTo("0 photos")
        assertThat(Formatters.photoCount(1)).isEqualTo("1 photo")
        assertThat(Formatters.photoCount(2)).isEqualTo("2 photos")
    }

    @Test
    fun timestampsStayLocalWithoutZoneLabels() {
        val formatted = Formatters.timestamp(1_778_000_000_000)
        assertThat(formatted).doesNotContain("EST")
        assertThat(formatted).doesNotContain("EDT")
        assertThat(formatted).doesNotContain("UTC")
        assertThat(formatted).contains("-")
    }
}
