package com.fieldpunch.app.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.RecentlyDeletedNotices
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.repo.SettingsRepository
import com.fieldpunch.app.export.ExportService
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PunchListBulkActionsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var settings: SettingsRepository
    private lateinit var repository: FieldPunchRepository
    private lateinit var exportService: ExportService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        settings = SettingsRepository(context, storage)
        repository = FieldPunchRepository(db, storage) { settings.current().inspectorName }
        exportService = ExportService(context, repository, settings, storage)
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
    }

    @Test
    fun selectionModeShowsBulkActionsOnAPhoneScreenAndOpensPickers() {
        val projectId = runBlocking {
            val id = repository.createProject("Phone job", "", "", "", "")
            repository.addProjectTrade(id, "Electrical")
            repository.addProjectSubcontractor(id, "Pacific Door")
            repository.createItem(id, "Lobby door", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "")
            repeat(8) { index ->
                repository.createItem(
                    id,
                    "Item ${index + 2}",
                    "Floor ${index + 2}",
                    "General",
                    PunchPriority.LOW,
                    PunchStatus.OPEN,
                    "",
                    null,
                    "",
                )
            }
            repository.createItem(id, "Roof hatch", "Roof", "General", PunchPriority.HIGH, PunchStatus.OPEN, "", null, "")
            id
        }
        val viewModel = ProjectDetailViewModel(repository, exportService, storage, projectId)
        composeRule.setContent {
            FieldPunchTheme {
                ProjectDetailScreen(
                    viewModel = viewModel,
                    notices = RecentlyDeletedNotices(),
                    onBack = {},
                    onOpenSettings = {},
                    onAddItem = {},
                    onOpenItem = {},
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Lobby door", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Lobby door", substring = true).performTouchInput { longClick() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("1 selected").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("bulk-action-bar").assertIsDisplayed()
        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add punch item").assertDoesNotExist()

        val root = composeRule.onRoot().getBoundsInRoot()
        val bar = composeRule.onNodeWithTag("bulk-action-bar").getBoundsInRoot()
        val update = composeRule.onNodeWithText("Update").getBoundsInRoot()
        val delete = composeRule.onNodeWithText("Delete").getBoundsInRoot()
        assertThat(bar.top.value).isGreaterThan(root.top.value)
        assertThat(bar.bottom.value).isAtMost(root.bottom.value + 0.5f)
        assertThat(update.bottom.value).isAtMost(root.bottom.value + 0.5f)
        assertThat(delete.bottom.value).isAtMost(root.bottom.value + 0.5f)
        assertThat(bar.bottom.value - bar.top.value).isGreaterThan(24f)

        composeRule.onNode(hasTestTag("punch-list")).performScrollToNode(hasText("Roof hatch", substring = true))
        composeRule.onNodeWithText("Roof hatch", substring = true).assertIsDisplayed()
        val lastItem = composeRule.onNodeWithText("Roof hatch", substring = true).getBoundsInRoot()
        assertThat(lastItem.bottom.value).isAtMost(bar.top.value + 0.5f)

        composeRule.onNodeWithText("Update").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Update selected").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Location").assertIsDisplayed()
        composeRule.onNodeWithText("Priority").assertIsDisplayed()
        composeRule.onNodeWithText("Status").assertIsDisplayed()
        composeRule.onNodeWithText("Trades").assertIsDisplayed()
        composeRule.onNodeWithText("Subcontractors").assertIsDisplayed()
        composeRule.onNodeWithText("Due date").assertIsDisplayed()

        composeRule.onNodeWithText("Priority").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Set priority").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Set priority").assertIsDisplayed()
        composeRule.onNodeWithText("Urgent").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Delete 1 item?").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Delete 1 item?").assertIsDisplayed()
    }
}
