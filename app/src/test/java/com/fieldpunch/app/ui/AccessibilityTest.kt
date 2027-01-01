package com.fieldpunch.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.ui.screens.PhotoCaptureScreen
import com.fieldpunch.app.ui.screens.PhotoMarkupScreen
import com.fieldpunch.app.ui.screens.ProjectDetailScreen
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import com.fieldpunch.app.ui.theme.SafetyOrangeFilledPressed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun relativeLuminance(color: Color): Double {
        fun linearize(c: Float): Double {
            val d = c.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun wcagContrastRatio(a: Color, b: Color): Double {
        val lumA = relativeLuminance(a)
        val lumB = relativeLuminance(b)
        val lighter = maxOf(lumA, lumB)
        val darker = minOf(lumA, lumB)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `SafetyOrangeFilled meets WCAG AA 4_5 to 1 contrast with white and is wired as primary`() {
        val filledContrast = wcagContrastRatio(SafetyOrangeFilled, Color.White)
        assertTrue(
            "Expected SafetyOrangeFilled vs White contrast >= 4.5:1, got $filledContrast",
            filledContrast >= 4.5,
        )
        val pressedContrast = wcagContrastRatio(SafetyOrangeFilledPressed, Color.White)
        assertTrue(
            "Expected SafetyOrangeFilledPressed vs White contrast >= 4.5:1, got $pressedContrast",
            pressedContrast >= 4.5,
        )

        var darkPrimary: Color? = null
        var darkOnPrimary: Color? = null
        var lightPrimary: Color? = null
        var lightOnPrimary: Color? = null

        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                darkPrimary = MaterialTheme.colorScheme.primary
                darkOnPrimary = MaterialTheme.colorScheme.onPrimary
            }
            FieldPunchTheme(darkTheme = false) {
                lightPrimary = MaterialTheme.colorScheme.primary
                lightOnPrimary = MaterialTheme.colorScheme.onPrimary
            }
        }

        composeRule.waitForIdle()
        assertEquals(SafetyOrangeFilled, darkPrimary)
        assertEquals(Color.White, darkOnPrimary)
        assertEquals(SafetyOrangeFilled, lightPrimary)
        assertEquals(Color.White, lightOnPrimary)
    }

    @Test
    fun `PhotoCaptureScreen shutter button has Take photo contentDescription and key controls keep labels`() {
        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PhotoCaptureScreen(
                    sessionPhotos = emptyList(),
                    attachMode = false,
                    rewalkMode = false,
                    onAddUris = {},
                    onAddCapturedFile = { _, _ -> },
                    onRemoveSessionPhoto = {},
                    onMarkupSessionPhoto = {},
                    onBack = {},
                    onContinue = {},
                    onSaveDraftAndExit = {},
                    onDiscardAndExit = {},
                )
            }
        }

        composeRule.onNodeWithTag("camera_shutter_button")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Take photo")))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithContentDescription("Take photo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Gallery").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Continue").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    @Test
    fun `PhotoMarkupScreen style toggle chips and background swatches have at least 48dp touch targets`() {
        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PhotoMarkupScreen(
                    originalPath = "",
                    initialMarkupJson = "[]",
                    onBack = {},
                    onSave = {},
                )
            }
        }

        // Switch to Text tool to expose StyleToggleChip and BackgroundColorSwatch controls
        composeRule.onNodeWithContentDescription("Text").performClick()
        composeRule.waitForIdle()

        listOf("markup_style_bold", "markup_style_italic", "markup_style_underline").forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        listOf("none", "dark", "black", "white", "yellow", "red", "orange", "blue").forEach { name ->
            composeRule.onNodeWithTag("markup_bg_$name")
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        // Key top-bar controls keep their accessibility labels
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Undo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Redo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsDisplayed()
    }

    @Test
    fun `ProjectDetailScreen selection checkbox has at least 48dp touch target and key controls keep labels`() {
        val project = ProjectEntity(id = 1L, name = "Access Tower", nextItemNumber = 3)
        val items = listOf(
            PunchItemEntity(
                id = 1L,
                projectId = 1L,
                itemNumber = 1,
                title = "Adjust lobby closer",
                trade = "Doors",
                trades = listOf("Doors"),
                priority = PunchPriority.HIGH,
                status = PunchStatus.OPEN,
            ),
            PunchItemEntity(
                id = 2L,
                projectId = 1L,
                itemNumber = 2,
                title = "Seal tile edge",
                trade = "Flooring",
                trades = listOf("Flooring"),
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.OPEN,
            ),
        )

        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                ProjectDetailScreen(
                    project = project,
                    items = items,
                    photos = emptyList(),
                    deletedNotice = null,
                    onBack = {},
                    onEditProject = {},
                    onNewItem = {},
                    onOpenItem = {},
                    onCycleStatus = {},
                    onRestoreItems = {},
                    onDismissNotice = {},
                    onOpenRecentlyDeleted = {},
                    onBulkUpdate = { _, _, _, _, _, _, _, _ -> },
                    onBulkDelete = {},
                    onExportPdf = { null },
                    onExportCsv = { null },
                )
            }
        }

        // Key controls keep their accessibility labels
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Export").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Project Settings").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("New punch item").assertIsDisplayed()

        // Enter selection mode via long-press on card #1
        composeRule.onNodeWithTag("punch_item_card_1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()

        // Verify selection checkbox touch target >= 48dp and toggles cleanly
        composeRule.onNodeWithTag("punch_item_checkbox_1")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("punch_item_checkbox_2")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
    }
}
