package com.fieldpunch.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.FieldPunchDatabase
import com.fieldpunch.app.data.FieldPunchRepository
import com.fieldpunch.app.data.PhotoFileStorage
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemFormDraft
import com.fieldpunch.app.data.SettingsDataStore
import com.fieldpunch.app.ui.screens.PunchItemEditScreen
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ViewModelErrorAndDoubleSubmitTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `SaveActionCoordinator prevents concurrent double submits and resets isSaving after completion`() = runTest {
        val errors = mutableListOf<String>()
        val coordinator = SaveActionCoordinator(onError = { errors.add(it) })
        val gate = CompletableDeferred<Unit>()
        var executionCount = 0

        assertFalse(coordinator.isSaving.value)

        val firstJob = coordinator.launch(this) {
            executionCount++
            gate.await()
        }
        assertNotNull("First save should start", firstJob)
        assertTrue("isSaving should be true while first save is in flight", coordinator.isSaving.value)

        // Second concurrent save must be ignored while first is in flight
        val secondJob = coordinator.launch(this) {
            executionCount++
        }
        assertNull("Second concurrent save should be ignored", secondJob)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, executionCount)
        assertFalse("isSaving should reset to false after save completes", coordinator.isSaving.value)
        assertTrue(errors.isEmpty())

        // After completion, a subsequent save is allowed again
        val thirdJob = coordinator.launch(this) {
            executionCount++
        }
        assertNotNull(thirdJob)
        advanceUntilIdle()
        assertEquals(2, executionCount)
        assertFalse(coordinator.isSaving.value)
    }

    @Test
    fun `SaveActionCoordinator catches DB and IO failures, surfaces user message, and recovers`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FieldPunchDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = FieldPunchRepository(
                context = context,
                db = db,
                settingsStore = SettingsDataStore(context),
                photoStorage = PhotoFileStorage(context),
            )
            // Force a SQLite failure on project insert
            db.openHelper.writableDatabase.execSQL(
                """
                CREATE TRIGGER fail_project_insert
                BEFORE INSERT ON projects
                BEGIN
                    SELECT RAISE(ABORT, 'disk full simulated');
                END;
                """.trimIndent()
            )

            val messages = mutableListOf<String>()
            val coordinator = SaveActionCoordinator(onError = { messages.add(it) })

            val dbJob = coordinator.launch(this) {
                repo.createProject(name = "Should Fail")
            }
            assertNotNull(dbJob)
            dbJob!!.join()

            assertFalse("isSaving must reset even after exception", coordinator.isSaving.value)
            assertEquals(listOf(SAVE_ERROR_MESSAGE), messages)

            // Also handles arbitrary IOException without crashing
            val ioJob = coordinator.launch(this) {
                throw IOException("Storage unavailable")
            }
            assertNotNull(ioJob)
            ioJob!!.join()
            assertEquals(2, messages.size)
            assertFalse(coordinator.isSaving.value)
        } finally {
            db.close()
        }
    }

    @Test
    fun `PunchItemEditScreen disables save and save-as-draft buttons while isSaving is true`() {
        val project = ProjectEntity(id = 1L, name = "Harbor Tower")
        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PunchItemEditScreen(
                    project = project,
                    existingItem = null,
                    draft = PunchItemFormDraft(title = "Fix exit sign"),
                    onDraftChange = {},
                    savedPhotos = emptyList(),
                    updates = emptyList(),
                    sessionPhotos = emptyList(),
                    projectLocations = emptyList(),
                    isSaving = true,
                    onBack = {},
                    onSaveNew = { _, _, _, _, _, _, _, _, _ -> },
                    onUpdateExisting = { _, _, _, _, _, _, _, _ -> },
                    onDeleteExisting = {},
                    onDiscardCreation = {},
                    onAddPhotos = {},
                    onAddRewalk = {},
                    onOpenPhoto = {},
                    onPreviewSessionPhoto = {},
                    onMarkupPhoto = {},
                    onMarkupSessionPhoto = {},
                    onUpdatePhotoMeta = { _, _, _ -> },
                    onDeletePhoto = {},
                    onUpdateSessionPhotoMeta = { _, _, _ -> },
                    onDeleteSessionPhoto = {},
                    onToggleSubCompleted = { _, _ -> },
                    onAddUpdateNote = {},
                    onAddProjectTrade = { _, _ -> },
                    onAddProjectSub = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("save_item_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("save_draft_button").assertIsNotEnabled()
    }
}
