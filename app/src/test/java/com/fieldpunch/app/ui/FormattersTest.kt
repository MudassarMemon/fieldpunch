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
}
