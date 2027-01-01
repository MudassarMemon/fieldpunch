// Compose UI tests for deleted-item placeholder rows.
package com.fieldpunch.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.ui.screens.ProjectDetailScreen
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class DeletedPlaceholderUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun punchItem(
        number: Int,
        deletedAt: Long? = null,
        status: PunchStatus = PunchStatus.OPEN,
        priority: PunchPriority = PunchPriority.MEDIUM,
        trade: String = "General",
    ): PunchItemEntity = PunchItemEntity(
        id = number.toLong(),
        projectId = 1L,
        itemNumber = number,
        title = "Punch item $number",
        trade = trade,
        trades = listOf(trade),
        priority = priority,
        status = status,
        deletedAt = deletedAt,
    )

    @Test
    fun `renders single and collapsed placeholders, navigates on restorable tap, shows snackbar on purged tap`() {
        val project = ProjectEntity(id = 1L, name = "Jobsite Alpha", nextItemNumber = 8)
        // #1 live, #2 soft-deleted, #3 live, #4-#6 purged, #7 live
        val items = listOf(
            punchItem(1),
            punchItem(2, deletedAt = 1_000L),
            punchItem(3),
            punchItem(7),
        )
        var recentlyDeletedOpens = 0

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
                    onOpenRecentlyDeleted = { recentlyDeletedOpens++ },
                    onBulkUpdate = { _, _, _, _, _, _, _, _ -> },
                    onBulkDelete = {},
                    onExportPdf = { null },
                    onExportCsv = { null },
                )
            }
        }

        // Summary count only counts the 3 live items
        composeRule.onNodeWithText("3 punch items").assertIsDisplayed()

        // Single restorable placeholder and collapsed purged placeholder render
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("deleted_placeholder_2_2"))
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertIsDisplayed()
        composeRule.onNodeWithText("#2 \u00B7 Deleted").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("deleted_placeholder_4_6"))
        composeRule.onNodeWithTag("deleted_placeholder_4_6").assertIsDisplayed()
        composeRule.onNodeWithText("#4\u2013#6 \u00B7 Deleted").assertIsDisplayed()

        // Tapping restorable placeholder opens Recently Deleted
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("deleted_placeholder_2_2"))
        composeRule.onNodeWithTag("deleted_placeholder_2_2").performClick()
        composeRule.waitForIdle()
        assertEquals(1, recentlyDeletedOpens)

        // Tapping purged placeholder does NOT navigate and shows snackbar message
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("deleted_placeholder_4_6"))
        composeRule.onNodeWithTag("deleted_placeholder_4_6").performClick()
        composeRule.waitForIdle()
        assertEquals(1, recentlyDeletedOpens)
        composeRule.onNodeWithText("Permanently deleted").assertIsDisplayed()
    }

    @Test
    fun `all items deleted renders placeholder instead of empty state while fresh project keeps empty state`() {
        var project by mutableStateOf(ProjectEntity(id = 1L, name = "Empty Site", nextItemNumber = 1))
        var items by mutableStateOf<List<PunchItemEntity>>(emptyList())

        composeRule.setContent {
            FieldPunchTheme(darkTheme = false) {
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

        // Brand-new project shows normal empty state
        composeRule.onNodeWithText("No punch items yet").assertIsDisplayed()

        // All items soft-deleted: placeholder renders instead of empty state
        project = project.copy(nextItemNumber = 4)
        items = listOf(
            punchItem(1, deletedAt = 1_000L),
            punchItem(2, deletedAt = 1_000L),
            punchItem(3, deletedAt = 1_000L),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No punch items yet").assertDoesNotExist()
        composeRule.onNodeWithTag("deleted_placeholder_1_3").assertIsDisplayed()
        composeRule.onNodeWithText("#1\u2013#3 \u00B7 Deleted").assertIsDisplayed()

        // All items purged: placeholder still renders instead of empty state
        items = emptyList()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No punch items yet").assertDoesNotExist()
        composeRule.onNodeWithTag("deleted_placeholder_1_3").assertIsDisplayed()
    }

    @Test
    fun `restoring an item splits placeholder run and turns it back into a live card`() {
        val project = ProjectEntity(id = 1L, name = "Restore Site", nextItemNumber = 5)
        var items by mutableStateOf(
            listOf(
                punchItem(1),
                punchItem(2, deletedAt = 1_000L),
                punchItem(3, deletedAt = 1_000L),
                punchItem(4, deletedAt = 1_000L),
            )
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

        composeRule.onNodeWithTag("deleted_placeholder_2_4").assertIsDisplayed()

        // Restore #3 -> card #3 appears, flanked by #2 and #4 placeholders
        items = items.map { if (it.itemNumber == 3) it.copy(deletedAt = null) else it }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deleted_placeholder_2_4").assertDoesNotExist()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertIsDisplayed()
        composeRule.onNodeWithTag("punch_item_card_3").assertIsDisplayed()
        composeRule.onNodeWithTag("deleted_placeholder_4_4").assertIsDisplayed()
    }

    @Test
    fun `placeholders hide during search, status filter, and showDeleted, and are inert in selection mode`() {
        val project = ProjectEntity(id = 1L, name = "Interactive Site", nextItemNumber = 5)
        val items = listOf(
            punchItem(1, status = PunchStatus.OPEN),
            punchItem(2, deletedAt = 1_000L),
            punchItem(3, status = PunchStatus.CLOSED),
            punchItem(4, deletedAt = 1_000L),
        )
        var recentlyDeletedOpens = 0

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
                    onOpenRecentlyDeleted = { recentlyDeletedOpens++ },
                    onBulkUpdate = { _, _, _, _, _, _, _, _ -> },
                    onBulkDelete = {},
                    onExportPdf = { null },
                    onExportCsv = { null },
                )
            }
        }

        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertIsDisplayed()
        composeRule.onNodeWithTag("deleted_placeholder_4_4").assertIsDisplayed()

        // Enter selection mode via long-press on live card #1
        composeRule.onNodeWithTag("punch_item_card_1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()

        // Tapping and long-pressing a placeholder in selection mode is inert
        composeRule.onNodeWithTag("deleted_placeholder_2_2").performClick()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(0, recentlyDeletedOpens)
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()

        // "Select all" selects only the 2 live items, ignoring placeholders
        composeRule.onNodeWithContentDescription("Select all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()

        // Exit selection mode
        composeRule.onNodeWithContentDescription("Exit selection").performClick()
        composeRule.waitForIdle()

        // Search hides placeholders
        composeRule.onNodeWithTag("search_items_input").performTextInput("Punch")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertDoesNotExist()
        composeRule.onNodeWithTag("deleted_placeholder_4_4").assertDoesNotExist()

        // Clearing search restores placeholders
        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertIsDisplayed()

        // Status filter hides placeholders (tap the Open status summary chip)
        composeRule.onNode(hasText("Open") and hasText("1")).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertDoesNotExist()

        // Clearing status filter restores placeholders
        composeRule.onNode(hasText("Open") and hasText("1")).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertIsDisplayed()

        // Group By hides placeholders
        composeRule.onNodeWithTag("filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Trade") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Apply Filters").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertDoesNotExist()

        // Clearing Group By restores placeholders
        composeRule.onNodeWithText("Group: Trade ×").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertIsDisplayed()

        // Show deleted ON hides placeholders and shows full deleted cards
        composeRule.onNodeWithTag("filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNodeWithText("Apply Filters").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deleted_placeholder_2_2").assertDoesNotExist()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("punch_item_card_2"))
        composeRule.onNodeWithTag("punch_item_card_2").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("punch_item_card_4"))
        composeRule.onNodeWithTag("punch_item_card_4").assertIsDisplayed()
    }
}
