package com.fieldpunch.app.ui

import android.os.Bundle
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LaunchAndOnboardingTest {
    @Test
    fun coldStartOpensProjectsHomepage() {
        assertThat(LaunchDestination.startDestination()).isEqualTo("projects")
        assertThat(
            LaunchDestination.shouldResetOnCreate(
                savedInstanceStatePresent = false,
                changingConfigurations = false,
                pendingExternalResult = false,
            ),
        ).isFalse()
    }

    @Test
    fun launcherReopenReturnsToProjectsWithoutResettingConfigOrPickerRestores() {
        assertThat(
            LaunchDestination.shouldReturnToProjectsOnLauncherReopen(
                "android.intent.action.MAIN",
                listOf("android.intent.category.LAUNCHER"),
            ),
        ).isTrue()
        assertThat(
            LaunchDestination.shouldReturnToProjectsOnLauncherReopen(
                "android.intent.action.VIEW",
                emptyList(),
            ),
        ).isFalse()
        assertThat(
            LaunchDestination.shouldResetOnCreate(
                savedInstanceStatePresent = true,
                changingConfigurations = true,
                pendingExternalResult = false,
            ),
        ).isFalse()
        assertThat(
            LaunchDestination.shouldResetOnCreate(
                savedInstanceStatePresent = true,
                changingConfigurations = false,
                pendingExternalResult = true,
            ),
        ).isFalse()
        assertThat(
            LaunchDestination.shouldResetOnCreate(
                savedInstanceStatePresent = true,
                changingConfigurations = false,
                pendingExternalResult = false,
            ),
        ).isTrue()
    }

    @Test
    fun pendingPickerResultsAreDetectedInSavedActivityState() {
        val launched = Bundle().apply {
            putStringArrayList("KEY_COMPONENT_ACTIVITY_LAUNCHED_KEYS", arrayListOf("gallery"))
        }
        val nested = Bundle().apply {
            putBundle("android:support:activity-result", launched)
        }
        assertThat(LaunchDestination.hasPendingExternalResult(nested)).isTrue()
        assertThat(LaunchDestination.hasPendingExternalResult(Bundle())).isFalse()
        assertThat(LaunchDestination.hasPendingExternalResult(null)).isFalse()
    }

    @Test
    fun emptyHintsShowOnlyWhenListsHaveNoContent() {
        assertThat(EmptyStateHints.showProjectsHint(loaded = false, projectCount = 0)).isFalse()
        assertThat(EmptyStateHints.showProjectsHint(loaded = true, projectCount = 0)).isTrue()
        assertThat(EmptyStateHints.showProjectsHint(loaded = true, projectCount = 2)).isFalse()
        assertThat(EmptyStateHints.showPunchListHint(activeItemCount = 0)).isTrue()
        assertThat(EmptyStateHints.showPunchListHint(activeItemCount = 3)).isFalse()
    }

    @Test
    fun wizardRequiresNameAndPreservesStepNavigation() {
        assertThat(ProjectCreateWizard.canAdvance(ProjectCreateWizard.NAME, "")).isFalse()
        assertThat(ProjectCreateWizard.canAdvance(ProjectCreateWizard.NAME, "   ")).isFalse()
        assertThat(ProjectCreateWizard.canAdvance(ProjectCreateWizard.NAME, "Tower A")).isTrue()
        assertThat(ProjectCreateWizard.canAdvance(ProjectCreateWizard.DETAILS, "")).isTrue()
        assertThat(ProjectCreateWizard.canSkip(ProjectCreateWizard.DETAILS)).isTrue()
        assertThat(ProjectCreateWizard.canSkip(ProjectCreateWizard.COVER)).isTrue()
        assertThat(ProjectCreateWizard.canSkip(ProjectCreateWizard.TRADES)).isFalse()
        assertThat(ProjectCreateWizard.next(1)).isEqualTo(2)
        assertThat(ProjectCreateWizard.back(1)).isEqualTo(1)
        assertThat(ProjectCreateWizard.next(5)).isEqualTo(5)
        assertThat(ProjectCreateWizard.isLast(5)).isTrue()
        assertThat(ProjectCreateWizard.progress(1)).isEqualTo(0.2f)
        assertThat(ProjectCreateWizard.progress(5)).isEqualTo(1f)
    }

    @Test
    fun historyAuthorHidesBlankNamesAndKeepsStoredAttribution() {
        assertThat(HistoryAuthor.visibleName("")).isNull()
        assertThat(HistoryAuthor.visibleName("   ")).isNull()
        assertThat(HistoryAuthor.historyMeta("2026-05-13 12:06", "Manual", "")).isEqualTo("2026-05-13 12:06 · Manual")
        assertThat(HistoryAuthor.historyMeta("2026-05-13 12:06", "Manual", "Alex Inspector"))
            .isEqualTo("2026-05-13 12:06 · Manual · Alex Inspector")
        assertThat(HistoryAuthor.storedName("  Alex Inspector  ")).isEqualTo("Alex Inspector")
    }
}
