package com.fieldpunch.app.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProjectAvatarTest {
    @Test
    fun extractsUppercaseLetterAndFallsBackWhenBlank() {
        assertThat(ProjectAvatar.letter("harbor")).isEqualTo("H")
        assertThat(ProjectAvatar.letter("  riverside")).isEqualTo("R")
        assertThat(ProjectAvatar.letter("")).isEqualTo("P")
        assertThat(ProjectAvatar.letter("   ")).isEqualTo("P")
        assertThat(ProjectAvatar.letter("3rd Street TI")).isEqualTo("3")
    }

    @Test
    fun paletteColorStaysStableForTheSameProjectIdOrName() {
        val first = ProjectAvatar.color(42L, "Harbor TI")
        val again = ProjectAvatar.color(42L, "Renamed Harbor")
        assertThat(again).isEqualTo(first)
        assertThat(ProjectAvatar.palette).contains(first)

        val unsaved = ProjectAvatar.color(0L, "Draft Project")
        assertThat(ProjectAvatar.color(0L, "Draft Project")).isEqualTo(unsaved)
        assertThat(ProjectAvatar.color(0L, "  Draft Project  ")).isEqualTo(unsaved)
        assertThat(ProjectAvatar.palette).contains(unsaved)
    }

    @Test
    fun differentProjectIdsCanResolveDifferentPaletteSlots() {
        val colors = (1L..24L).map { ProjectAvatar.color(it, "Project $it") }.toSet()
        assertThat(colors.size).isGreaterThan(1)
        assertThat(ProjectAvatar.stableIndex("id:7", ProjectAvatar.palette.size))
            .isEqualTo(ProjectAvatar.stableIndex("id:7", ProjectAvatar.palette.size))
    }
}
