package com.fieldpunch.app.data.repo

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.RecentlyDeleted
import com.fieldpunch.app.data.sample.SamplePhotoFactory
import com.fieldpunch.app.export.ExportService
import com.fieldpunch.app.export.pdf.PdfExportOptions
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [com.fieldpunch.app.export.pdf.ShadowPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecentlyDeletedRepositoryTest {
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
        storage.exportsDir().deleteRecursively()
    }

    @Test
    fun softDeleteExcludesItemFromActiveListCountsSearchAndExports() = runTest {
        val projectId = repository.createProject("Exclude job", "", "", "", "")
        val keepId = createOpen(projectId, "Keep me", "Lobby")
        val deleteId = createOpen(projectId, "Hide me", "Roof")
        repository.deleteItem(deleteId, now = 10L)

        assertThat(repository.getItems(projectId).map { it.id }).containsExactly(keepId)
        assertThat(repository.filteredItems(projectId, null, null, null, "Hide").map { it.id }).isEmpty()
        assertThat(repository.filteredItems(projectId, null, null, null, "Keep").map { it.id }).containsExactly(keepId)
        val counts = repository.statusCounts(projectId)
        assertThat(counts.open).isEqualTo(1)
        assertThat(counts.total).isEqualTo(1)
        assertThat(repository.getItemsWithPhotos(projectId).map { it.item.id }).containsExactly(keepId)

        val export = ExportService(context, repository, SettingsRepository(context, storage), storage)
        val csv = export.exportCsv(projectId, PdfExportOptions()).file.readText()
        assertThat(csv).contains("Keep me")
        assertThat(csv).doesNotContain("Hide me")
        val pdfItems = repository.getItemsWithPhotos(projectId)
        assertThat(pdfItems.map { it.item.title }).containsExactly("Keep me")
        val pdf = export.exportPdf(projectId, PdfExportOptions())
        assertThat(pdf.file.exists()).isTrue()
        assertThat(pdf.file.length()).isGreaterThan(0)
    }

    @Test
    fun itemNumbersStayMonotonicAcrossDeleteAddRestoreAndPermanentDelete() = runTest {
        val projectId = repository.createProject("Numbers", "", "", "", "")
        val ids = (1..15).map { index ->
            repository.createItem(
                projectId, "Item $index", "Room $index", "General",
                PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
            )
        }
        val fifteenth = repository.getItem(ids.last())!!
        assertThat(fifteenth.itemNumber).isEqualTo(15)
        repository.addGeneratedPhoto(projectId, fifteenth.id, PhotoTag.ISSUE, "mark") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "Room 15", "mark", 0xFFB91C1C.toInt())
        }
        repository.deleteItem(fifteenth.id, now = 20L)
        repeat(5) { offset ->
            repository.createItem(
                projectId, "New ${offset + 16}", "Room ${offset + 16}", "General",
                PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
            )
        }
        assertThat(repository.getItems(projectId).map { it.itemNumber }).containsExactlyElementsIn((1..14).toList() + (16..20).toList())
        assertThat(repository.getItem(fifteenth.id)!!.itemNumber).isEqualTo(15)
        repository.restoreItem(fifteenth.id, now = 30L)
        val restored = repository.getItem(fifteenth.id)!!
        assertThat(restored.itemNumber).isEqualTo(15)
        assertThat(restored.deletedAt).isNull()
        assertThat(repository.getPhotosForItem(fifteenth.id)).hasSize(1)
        assertThat(repository.getUpdates(fifteenth.id)).isNotEmpty()
        val nextId = repository.createItem(
            projectId, "Item 21", "Room 21", "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        assertThat(repository.getItem(nextId)!!.itemNumber).isEqualTo(21)

        repository.permanentlyDeleteItem(nextId)
        val afterPurge = repository.createItem(
            projectId, "Item 22", "Room 22", "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        assertThat(repository.getItem(afterPurge)!!.itemNumber).isEqualTo(22)
        assertThat(repository.getProject(projectId)!!.nextItemNumber).isEqualTo(23)
    }

    @Test
    fun autoPurgeKeepsItemsYoungerThanThirtyDaysAndRemovesExpiredRowsAndFiles() = runTest {
        val projectId = repository.createProject("Purge job", "", "", "", "")
        val keptId = createOpen(projectId, "Keep recent", "Lobby")
        val expiredId = createOpen(projectId, "Expire me", "Roof")
        repository.addGeneratedPhoto(projectId, expiredId, PhotoTag.ISSUE, "gone") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "Roof", "gone", 0xFFB91C1C.toInt())
        }
        val expiredFile = storage.photoFile(projectId, repository.getPhotosForItem(expiredId).first().fileName)
        val now = 40L * RecentlyDeleted.DAY_MS
        repository.deleteItem(keptId, now = now - (RecentlyDeleted.RETENTION_MS - 1))
        repository.deleteItem(expiredId, now = now - RecentlyDeleted.RETENTION_MS)

        val purged = repository.purgeExpiredDeletedItems(now)
        assertThat(purged).isEqualTo(1)
        assertThat(repository.getItem(keptId)).isNotNull()
        assertThat(repository.getItem(keptId)!!.deletedAt).isNotNull()
        assertThat(repository.getItem(expiredId)).isNull()
        assertThat(expiredFile.exists()).isFalse()
    }

    @Test
    fun permanentDeleteAndEmptyRecentlyDeletedCleanRowsAndFiles() = runTest {
        val projectId = repository.createProject("Empty job", "", "", "", "")
        val first = createOpen(projectId, "One", "A")
        val second = createOpen(projectId, "Two", "B")
        repository.addGeneratedPhoto(projectId, first, PhotoTag.BEFORE, "one") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "A", "one", 0xFF1D4ED8.toInt())
        }
        repository.addGeneratedPhoto(projectId, second, PhotoTag.BEFORE, "two") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "B", "two", 0xFF1D4ED8.toInt())
        }
        val firstFile = storage.photoFile(projectId, repository.getPhotosForItem(first).first().fileName)
        val secondFile = storage.photoFile(projectId, repository.getPhotosForItem(second).first().fileName)
        repository.deleteItem(first, now = 1L)
        repository.deleteItem(second, now = 2L)

        repository.permanentlyDeleteItem(first)
        assertThat(repository.getItem(first)).isNull()
        assertThat(firstFile.exists()).isFalse()
        assertThat(repository.getDeletedItems(projectId).map { it.id }).containsExactly(second)

        repository.emptyRecentlyDeleted(projectId)
        assertThat(repository.getItem(second)).isNull()
        assertThat(secondFile.exists()).isFalse()
        assertThat(repository.getDeletedItems(projectId)).isEmpty()
        assertThat(repository.getAllItems(projectId)).isEmpty()
    }

    private suspend fun createOpen(projectId: Long, title: String, location: String): Long =
        repository.createItem(
            projectId, title, location, "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
}
