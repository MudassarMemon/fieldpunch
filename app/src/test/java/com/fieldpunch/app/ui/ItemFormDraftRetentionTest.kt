// Tests that punch item form drafts survive the photo viewer and recreation.
package com.fieldpunch.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import com.fieldpunch.app.data.PhotoTag
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchItemFormDraft
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.data.SessionPhoto
import com.fieldpunch.app.markup.MarkupAnnotation
import com.fieldpunch.app.markup.MarkupFontFamily
import com.fieldpunch.app.markup.decodeMarkup
import com.fieldpunch.app.markup.encodeMarkup
import com.fieldpunch.app.ui.screens.PunchItemEditScreen
import com.fieldpunch.app.ui.screens.SessionPhotoPreviewScreen
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ItemFormDraftRetentionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `new item form state survives navigating to session photo preview and returning`() {
        val project = ProjectEntity(id = 42L, name = "Riverside TI")
        val sessionPhoto = SessionPhoto(
            id = "sp_preview_1",
            originalPath = "/nonexistent/photo.jpg",
            displayPath = "/nonexistent/photo.jpg",
            tag = PhotoTag.ISSUE,
        )
        val draftStore = ItemFormDraftStore()
        var currentRoute by mutableStateOf("item_new")
        var currentDraft by mutableStateOf(draftStore.getNewItemDraft(project.id))

        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                AnimatedContent(targetState = currentRoute, label = "test_nav") { route ->
                    when (route) {
                        "item_new" -> {
                            PunchItemEditScreen(
                                project = project,
                                existingItem = null,
                                draft = currentDraft,
                                onDraftChange = { next ->
                                    draftStore.updateNewItemDraft(project.id, next)
                                    currentDraft = next
                                },
                                savedPhotos = emptyList(),
                                updates = emptyList(),
                                sessionPhotos = listOf(sessionPhoto),
                                projectLocations = emptyList(),
                                onBack = {},
                                onSaveNew = { _, _, _, _, _, _, _, _, _ -> },
                                onUpdateExisting = { _, _, _, _, _, _, _, _ -> },
                                onDeleteExisting = {},
                                onDiscardCreation = {},
                                onAddPhotos = {},
                                onAddRewalk = {},
                                onOpenPhoto = {},
                                onPreviewSessionPhoto = { currentRoute = "session_preview" },
                                onMarkupPhoto = {},
                                onMarkupSessionPhoto = { currentRoute = "session_markup" },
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
                        "session_preview" -> {
                            SessionPhotoPreviewScreen(
                                sessionPhoto = sessionPhoto,
                                onBack = { currentRoute = "item_new" },
                                onMarkup = { currentRoute = "session_markup" },
                                onDelete = {},
                            )
                        }
                    }
                }
            }
        }

        // Fill in title and location
        composeRule.onNodeWithTag("item_title_input").performTextInput("Cracked drywall corner")
        composeRule.onNodeWithTag("item_location_input").performTextInput("Exam Room 214")
        composeRule.waitForIdle()

        // Tap Preview (eye icon) on the session photo card -> leaves PunchItemEditScreen composition
        composeRule.onNodeWithContentDescription("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_preview_back").assertIsDisplayed()

        // Close photo preview and return to PunchItemEditScreen
        composeRule.onNodeWithTag("photo_preview_back").performClick()
        composeRule.waitForIdle()

        // Form fields must still contain the user's input
        composeRule.onNodeWithTag("item_title_input").assertTextContains("Cracked drywall corner")
        composeRule.onNodeWithTag("item_location_input").assertTextContains("Exam Room 214")
    }

    @Test
    fun `ItemFormDraftStore survives SavedStateHandle recreation and clears on discard or save`() {
        val handle = SavedStateHandle()
        val store1 = ItemFormDraftStore(handle)
        val draft = PunchItemFormDraft(
            title = "Loose handrail",
            location = "Stairwell B",
            trades = listOf("Carpentry", "Safety"),
            subcontractors = listOf("Summit Railings"),
            priority = PunchPriority.URGENT,
            status = PunchStatus.IN_PROGRESS,
            dueDateIso = "2026-12-31",
            notes = "Tighten top wall bracket",
        )
        store1.updateNewItemDraft(projectId = 9L, draft = draft)

        // Simulate process/ViewModel recreation using the same SavedStateHandle
        val store2 = ItemFormDraftStore(handle)
        assertEquals(draft, store2.getNewItemDraft(9L))

        // Clearing removes the draft
        store2.clearNewItemDraft(9L)
        assertEquals(PunchItemFormDraft(), store2.getNewItemDraft(9L))

        // Existing item edit draft retention and clear
        val existing = PunchItemEntity(
            id = 55L,
            projectId = 9L,
            itemNumber = 3,
            title = "Original title",
            location = "Lobby",
        )
        val edited = PunchItemFormDraft.fromItem(existing).copy(
            title = "Edited title before markup",
            notes = "Added details",
        )
        store2.updateEditItemDraft(existing.id, edited)
        val store3 = ItemFormDraftStore(handle)
        assertEquals(edited, store3.getEditItemDraft(existing))

        store3.clearEditItemDraft(existing.id)
        assertEquals(PunchItemFormDraft.fromItem(existing), store3.getEditItemDraft(existing))
    }

    @Test
    fun `markup text font family persists through markupJson encode and decode`() {
        assertEquals(
            listOf(MarkupFontFamily.SANS, MarkupFontFamily.SERIF, MarkupFontFamily.MONO),
            MarkupFontFamily.entries,
        )
        val defaultText = MarkupAnnotation.Text(
            id = "t_default",
            colorHex = "#FFFFFF",
            x = 0.1f,
            y = 0.1f,
            text = "Default",
        )
        assertEquals(MarkupFontFamily.SANS, defaultText.font)

        val annotations = MarkupFontFamily.entries.mapIndexed { idx, font ->
            MarkupAnnotation.Text(
                id = "t_$idx",
                colorHex = "#FFFFFF",
                x = 0.1f * (idx + 1),
                y = 0.2f,
                text = "Sample ${font.label}",
                font = font,
                bold = idx % 2 == 0,
            )
        }
        val json = encodeMarkup(annotations)
        val decoded = decodeMarkup(json).filterIsInstance<MarkupAnnotation.Text>()
        assertEquals(MarkupFontFamily.entries.size, decoded.size)
        MarkupFontFamily.entries.forEachIndexed { idx, expectedFont ->
            assertEquals(expectedFont, decoded[idx].font)
        }
    }

    @Test
    fun `legacy hand font in saved markupJson decodes cleanly to Sans`() {
        val legacyJson = """
            [
              {
                "id": "m_legacy",
                "type": "text",
                "color": "#FFFFFF",
                "x": 0.2,
                "y": 0.3,
                "text": "Legacy note",
                "scale": 1.0,
                "backgroundColor": "#CC111317",
                "bold": true,
                "italic": false,
                "underline": false,
                "font": "hand",
                "erasures": []
              }
            ]
        """.trimIndent()
        val decoded = decodeMarkup(legacyJson).filterIsInstance<MarkupAnnotation.Text>()
        assertEquals(1, decoded.size)
        assertEquals(MarkupFontFamily.SANS, decoded.first().font)
        assertEquals("Legacy note", decoded.first().text)
        assertEquals(MarkupFontFamily.SANS, MarkupFontFamily.parse("hand"))
        assertEquals(MarkupFontFamily.SANS, MarkupFontFamily.parse("unknown"))
    }
}
