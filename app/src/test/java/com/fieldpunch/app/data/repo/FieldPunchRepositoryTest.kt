package com.fieldpunch.app.data.repo

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.model.PhotoMetadata
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import com.fieldpunch.app.data.sample.SamplePhotoFactory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldPunchRepositoryTest {
    private lateinit var context: Context
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        repository = FieldPunchRepository(db, storage)
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
        storage.sessionDir().deleteRecursively()
    }

    @Test
    fun projectAndItemCrudPersistsAndUpdatesCounts() = runTest {
        val projectId = repository.createProject("Tower A", "100 Site Rd", "Acme GC", "TA-1", "Notes")
        val itemId = repository.createItem(
            projectId = projectId,
            title = "Missing closer",
            location = "Door 12",
            trade = "Doors & Hardware",
            priority = PunchPriority.HIGH,
            status = PunchStatus.OPEN,
            assignee = "Door Co",
            dueDateEpochDay = 20_100,
            notes = "Adjust latch",
        )
        repository.createItem(
            projectId = projectId,
            title = "Paint holiday",
            location = "Corridor",
            trade = "Drywall & Paint",
            priority = PunchPriority.LOW,
            status = PunchStatus.IN_PROGRESS,
            assignee = "Paint Co",
            dueDateEpochDay = null,
            notes = "",
        )
        repository.createItem(
            projectId = projectId,
            title = "Closed item",
            location = "Lobby",
            trade = "General",
            priority = PunchPriority.MEDIUM,
            status = PunchStatus.CLOSED,
            assignee = "",
            dueDateEpochDay = null,
            notes = "",
        )

        val counts = repository.statusCounts(projectId)
        assertThat(counts.open).isEqualTo(1)
        assertThat(counts.inProgress).isEqualTo(1)
        assertThat(counts.closed).isEqualTo(1)
        assertThat(counts.total).isEqualTo(3)

        val item = repository.getItem(itemId)!!
        repository.updateItem(item.copy(title = "Missing closer adjusted", status = PunchStatus.IN_PROGRESS.name))
        assertThat(repository.getItem(itemId)!!.title).isEqualTo("Missing closer adjusted")

        repository.cycleItemStatus(itemId)
        assertThat(repository.getItem(itemId)!!.status).isEqualTo(PunchStatus.CLOSED.name)

        val filtered = repository.filteredItems(projectId, PunchStatus.OPEN, null, null, "paint")
        assertThat(filtered).isEmpty()
        val paint = repository.filteredItems(projectId, PunchStatus.IN_PROGRESS, "Drywall & Paint", PunchPriority.LOW, "holiday")
        assertThat(paint).hasSize(1)

        repository.deleteItem(itemId)
        val deleted = repository.getItem(itemId)!!
        assertThat(deleted.deletedAt).isNotNull()
        assertThat(repository.getItems(projectId)).hasSize(2)
        assertThat(repository.getDeletedItems(projectId)).hasSize(1)
    }

    @Test
    fun cascadeDeleteRemovesItemsPhotosAndFiles() = runTest {
        val projectId = repository.createProject("Cascade", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Leak", "Mech", "Plumbing", PunchPriority.URGENT, PunchStatus.OPEN, "Plumb", null, "",
        )
        repository.addGeneratedPhoto(projectId, itemId, PhotoTag.ISSUE, "leak") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "Mech", "leak", 0xFFB91C1C.toInt())
        }
        val photos = repository.getPhotosForItem(itemId)
        assertThat(photos).hasSize(1)
        val file = storage.photoFile(projectId, photos.first().fileName)
        assertThat(file.exists()).isTrue()

        repository.deleteProject(projectId)
        assertThat(repository.getProject(projectId)).isNull()
        assertThat(repository.getItems(projectId)).isEmpty()
        assertThat(repository.getPhotosForProject(projectId)).isEmpty()
        assertThat(file.exists()).isFalse()
        assertThat(java.io.File(storage.projectsRoot(), projectId.toString()).exists()).isFalse()
    }

    @Test
    fun deletingItemKeepsPhotoFilesUntilPermanentDelete() = runTest {
        val projectId = repository.createProject("Item delete", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Crack", "Slab", "Concrete & Masonry", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        repository.addGeneratedPhoto(projectId, itemId, PhotoTag.BEFORE, "crack") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "Slab", "crack", 0xFF1D4ED8.toInt())
        }
        val fileName = repository.getPhotosForItem(itemId).first().fileName
        repository.deleteItem(itemId)
        assertThat(storage.photoFile(projectId, fileName).exists()).isTrue()
        repository.permanentlyDeleteItem(itemId)
        assertThat(storage.photoFile(projectId, fileName).exists()).isFalse()
        assertThat(repository.getItem(itemId)).isNull()
    }

    @Test
    fun multiTradeMultiSubAssignmentAndPerSubCheckoff() = runTest {
        val projectId = repository.createProject("Trade job", "", "", "", "")
        repository.addProjectSubcontractor(projectId, "Pacific Door")
        repository.addProjectSubcontractor(projectId, "Willamette Millwork")
        val itemId = repository.createItem(
            projectId = projectId,
            title = "Door binds",
            location = "Exam 214",
            trade = "Doors & Hardware",
            priority = PunchPriority.HIGH,
            status = PunchStatus.OPEN,
            assignee = "Pacific Door",
            dueDateEpochDay = null,
            notes = "",
            trades = listOf("Doors & Hardware", "Carpentry"),
            subcontractors = listOf("Pacific Door", "Willamette Millwork"),
        )
        assertThat(repository.getItemTrades(itemId)).containsExactly("Carpentry", "Doors & Hardware")
        assertThat(repository.getProjectTrades(projectId)).contains("Carpentry")
        val assigned = repository.getItemSubcontractors(itemId)
        assertThat(assigned.map { it.subcontractorName }).containsExactly("Pacific Door", "Willamette Millwork")

        repository.setSubcontractorCompleted(itemId, "Pacific Door", true, now = 50L)
        val after = repository.getItemSubcontractors(itemId)
        assertThat(after.first { it.subcontractorName == "Pacific Door" }.isCompleted).isTrue()
        assertThat(after.first { it.subcontractorName == "Pacific Door" }.completedAt).isEqualTo(50L)
        assertThat(after.first { it.subcontractorName == "Willamette Millwork" }.isCompleted).isFalse()
        assertThat(repository.getItem(itemId)!!.status).isEqualTo(PunchStatus.IN_PROGRESS.name)
        assertThat(FieldPunchRepository.partialCompletionLabel(after))
            .isEqualTo("1/2 subs done — Willamette Millwork still open")
        val history = repository.getUpdates(itemId)
        assertThat(history.any { it.kind == UpdateKind.SUB_CHECKOFF.name }).isTrue()
        assertThat(history.any { it.body == "Status changed: Open → In Progress" }).isTrue()
    }

    @Test
    fun editingExistingItemAppendsAutomaticAuditEntries() = runTest {
        val projectId = repository.createProject("Audit job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Original", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "n",
            trades = listOf("General"),
            subcontractors = listOf("Door Co"),
        )
        val existing = repository.getItem(itemId)!!
        repository.updateItem(
            existing.copy(
                title = "Updated title",
                location = "Roof",
                priority = PunchPriority.HIGH.name,
                status = PunchStatus.IN_PROGRESS.name,
                dueDateEpochDay = 20_100,
                notes = "changed",
            ),
            trades = listOf("General", "Electrical"),
            subcontractors = listOf("Door Co", "ABC Plumbing"),
        )
        val bodies = repository.getUpdates(itemId).map { it.body }
        assertThat(bodies).contains("Title updated")
        assertThat(bodies).contains("Location updated")
        assertThat(bodies).contains("Trades updated")
        assertThat(bodies).contains("Subcontractors updated: added ABC Plumbing")
        assertThat(bodies).contains("Priority updated")
        assertThat(bodies).contains("Status changed: Open → In Progress")
        assertThat(bodies).contains("Due date updated")
        assertThat(PunchStatus.entries.map { it.name }).containsExactly("DRAFT", "OPEN", "IN_PROGRESS", "CLOSED").inOrder()
        assertThat(PunchStatus.fromStorage("PARTIALLY_COMPLETED")).isEqualTo(PunchStatus.IN_PROGRESS)
    }

    @Test
    fun draftAndOpenWorkflowSavesExpectedStatus() = runTest {
        val projectId = repository.createProject("Draft job", "", "", "", "")
        val draftId = repository.createItem(
            projectId, "", "", "General",
            PunchPriority.MEDIUM, PunchStatus.DRAFT, "", null, "",
        )
        val openId = repository.createItem(
            projectId, "Open item", "Lobby", "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        assertThat(repository.getItem(draftId)!!.status).isEqualTo(PunchStatus.DRAFT.name)
        assertThat(repository.getItem(openId)!!.status).isEqualTo(PunchStatus.OPEN.name)
        assertThat(repository.statusCounts(projectId).draft).isEqualTo(1)
        assertThat(repository.statusCounts(projectId).open).isEqualTo(1)
    }

    @Test
    fun silentAutosaveDoesNotWriteHistoryUntilAuditedSave() = runTest {
        val projectId = repository.createProject("Autosave job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Original", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val existing = repository.getItem(itemId)!!
        val baseline = com.fieldpunch.app.data.model.PunchEditSnapshot(
            title = existing.title,
            location = existing.location,
            trades = listOf("General"),
            subcontractors = emptyList(),
            priority = existing.priority,
            status = existing.status,
            dueDateEpochDay = existing.dueDateEpochDay,
            notes = existing.notes,
        )
        repository.updateItem(existing.copy(title = "Typ"), recordAudit = false)
        repository.updateItem(repository.getItem(itemId)!!.copy(title = "Typing"), recordAudit = false)
        repository.updateItem(repository.getItem(itemId)!!.copy(title = "Typed title"), recordAudit = false)
        assertThat(repository.getItem(itemId)!!.title).isEqualTo("Typed title")
        assertThat(repository.getUpdates(itemId).map { it.body }).doesNotContain("Title updated")

        repository.updateItem(
            repository.getItem(itemId)!!.copy(title = "Typed title"),
            recordAudit = true,
            auditFrom = baseline,
        )
        assertThat(repository.getUpdates(itemId).count { it.body == "Title updated" }).isEqualTo(1)
    }

    @Test
    fun commaSafeTradeAndSubcontractorNamesStaySingleGroups() = runTest {
        val projectId = repository.createProject("Comma job", "", "", "", "")
        val trade = repository.addProjectTrade(projectId, "HVAC, Mechanical")
        val sub = repository.addProjectSubcontractor(projectId, "ABC Plumbing, Inc")
        assertThat(trade).isEqualTo("HVAC Mechanical")
        assertThat(sub).isEqualTo("ABC Plumbing Inc")
        val itemId = repository.createItem(
            projectId = projectId,
            title = "RTU rattle",
            location = "Roof",
            trade = trade,
            priority = PunchPriority.MEDIUM,
            status = PunchStatus.OPEN,
            assignee = sub,
            dueDateEpochDay = null,
            notes = "",
            trades = listOf(trade),
            subcontractors = listOf(sub),
        )
        val item = repository.getItem(itemId)!!
        assertThat(item.trade.split(",").map { it.trim() }).containsExactly("HVAC Mechanical")
        assertThat(item.assignee.split(",").map { it.trim() }).containsExactly("ABC Plumbing Inc")
        assertThat(repository.getItemTrades(itemId)).containsExactly("HVAC Mechanical")
        assertThat(repository.getItemSubcontractors(itemId).map { it.subcontractorName })
            .containsExactly("ABC Plumbing Inc")
    }

    @Test
    fun savingExistingDraftKeepsDraftStatus() = runTest {
        val projectId = repository.createProject("Draft save", "", "", "", "")
        val draftId = repository.createItem(
            projectId, "Draft closer", "Lobby", "General",
            PunchPriority.MEDIUM, PunchStatus.DRAFT, "", null, "needs detail",
        )
        val existing = repository.getItem(draftId)!!
        repository.updateItem(existing.copy(title = "Lobby closer draft", notes = "still drafting"))
        val saved = repository.getItem(draftId)!!
        assertThat(saved.status).isEqualTo(PunchStatus.DRAFT.name)
        assertThat(saved.title).isEqualTo("Lobby closer draft")
        assertThat(repository.statusCounts(projectId).draft).isEqualTo(1)
        assertThat(repository.statusCounts(projectId).open).isEqualTo(0)
    }

    @Test
    fun rewalkUpdateRequiresPhotosOrNoteAndDoesNotInventEmptyRewalk() = runTest {
        val projectId = repository.createProject("Rewalk job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Door", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val before = repository.getUpdates(itemId).size
        try {
            repository.addManualUpdate(itemId, "", sessionPhotos = emptyList(), rewalk = true)
            throw AssertionError("Empty re-walk should be rejected")
        } catch (error: IllegalArgumentException) {
            assertThat(error.message).contains("note or a re-walk photo")
        }
        assertThat(repository.getUpdates(itemId)).hasSize(before)
        assertThat(repository.getUpdates(itemId).none { it.body == "Re-walk photos attached" }).isTrue()
    }

    @Test
    fun photoMetadataAndMarkupPersistWithHistory() = runTest {
        val projectId = repository.createProject("Meta job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Stain", "Corridor", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val photoId = repository.addGeneratedPhoto(
            projectId = projectId,
            punchItemId = itemId,
            tag = PhotoTag.ISSUE,
            caption = "stain",
            metadata = PhotoMetadata(99L, 45.5123, -122.6784, 315f),
            markup = listOf(MarkupAnnotation.Oval(MarkupColors.red, 0.2f, 0.2f, 0.6f, 0.6f)),
        ) { dest -> SamplePhotoFactory.writeJobsitePhoto(dest, "Corridor", "stain", 0xFFB91C1C.toInt()) }
        val photo = repository.getPhoto(photoId)!!
        assertThat(photo.capturedAtMillis).isEqualTo(99L)
        assertThat(photo.latitude).isEqualTo(45.5123)
        assertThat(photo.longitude).isEqualTo(-122.6784)
        assertThat(photo.compassHeadingDegrees).isEqualTo(315f)
        assertThat(photo.markupJson).contains("oval")
        assertThat(photo.originalFileName).isNotEmpty()
        assertThat(storage.photoFile(projectId, photo.fileName).exists()).isTrue()
        assertThat(storage.photoFile(projectId, photo.originalFileName).exists()).isTrue()

        repository.addManualUpdate(itemId, "2 weeks later, still not addressed", rewalk = true, now = 200L)
        val updates = repository.getUpdates(itemId)
        assertThat(updates.any { it.body.contains("still not addressed") }).isTrue()
        assertThat(repository.getUpdateCount(itemId)).isGreaterThan(1)
    }

    @Test
    fun draftFromSessionPhotosCreatesDraftItem() = runTest {
        val projectId = repository.createProject("Session", "", "", "", "")
        val file = storage.newSessionFile()
        SamplePhotoFactory.writeJobsitePhoto(file, "Session", "shot", 0xFF1D4ED8.toInt())
        val itemId = repository.createDraftFromPhotos(
            projectId,
            listOf(
                SessionPhoto(
                    originalFile = file,
                    displayFile = file,
                    metadata = PhotoMetadata(123L, 1.0, 2.0, 45f),
                ),
            ),
        )
        val item = repository.getItem(itemId)!!
        assertThat(item.status).isEqualTo(PunchStatus.DRAFT.name)
        assertThat(item.title).isEmpty()
        assertThat(com.fieldpunch.app.ui.PunchTitles.display(item.title)).isEqualTo("Untitled draft")
        val photo = repository.getPhotosForItem(itemId).single()
        assertThat(photo.compassHeadingDegrees).isEqualTo(45f)
        assertThat(File(storage.photoFile(projectId, photo.fileName).absolutePath).exists()).isTrue()
    }

    @Test
    fun projectCoverCanBeSetDuringCreateAndRemovedLater() = runTest {
        val projectId = repository.createProject("Cover job", "", "", "", "")
        val source = storage.newCameraCaptureFile()
        SamplePhotoFactory.writeJobsitePhoto(source, "Cover", "jobsite", 0xFF0F766E.toInt())
        repository.setProjectCoverFromFile(projectId, source)
        val saved = repository.getProject(projectId)!!
        assertThat(saved.coverFileName).isEqualTo("cover.jpg")
        assertThat(repository.coverFile(saved)?.exists()).isTrue()

        repository.clearProjectCover(projectId)
        val cleared = repository.getProject(projectId)!!
        assertThat(cleared.coverFileName).isEmpty()
        assertThat(repository.coverFile(cleared)).isNull()
        assertThat(storage.coverFile(projectId).exists()).isFalse()
    }
}
