package com.fieldpunch.app.ui.theme

import com.fieldpunch.app.data.model.PunchStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class JobsiteColorsTest {
    @Test
    fun paletteTokensMatchHighVisDarkSpec() {
        assertThat(JobsiteColors.CanvasArgb).isEqualTo(0xFF111317.toInt())
        assertThat(JobsiteColors.CardArgb).isEqualTo(0xFF1B1F26.toInt())
        assertThat(JobsiteColors.InputArgb).isEqualTo(0xFF15181F.toInt())
        assertThat(JobsiteColors.HairlineArgb).isEqualTo(0xFF2A303C.toInt())
        assertThat(JobsiteColors.SafetyOrangeArgb).isEqualTo(0xFFF97316.toInt())
        assertThat(JobsiteColors.SafetyOrangePressedArgb).isEqualTo(0xFFEA580C.toInt())
    }

    @Test
    fun statusColorsStayMappedToSemanticTokens() {
        assertThat(JobsiteColors.statusArgb(PunchStatus.DRAFT)).isEqualTo(0xFF6B7280.toInt())
        assertThat(JobsiteColors.statusArgb(PunchStatus.OPEN)).isEqualTo(0xFFEF4444.toInt())
        assertThat(JobsiteColors.statusArgb(PunchStatus.IN_PROGRESS)).isEqualTo(0xFF3B82F6.toInt())
        assertThat(JobsiteColors.statusArgb(PunchStatus.CLOSED)).isEqualTo(0xFF22C55E.toInt())
    }
}
