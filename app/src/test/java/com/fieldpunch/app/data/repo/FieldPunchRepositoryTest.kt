package com.fieldpunch.app.data.repo

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.sample.SamplePhotoFactory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
        assertThat(repository.getItem(itemId)).isNull()
        assertThat(repository.getItems(projectId)).hasSize(2)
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
    fun deletingItemRemovesItsPhotoFiles() = runTest {
        val projectId = repository.createProject("Item delete", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Crack", "Slab", "Concrete & Masonry", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        repository.addGeneratedPhoto(projectId, itemId, PhotoTag.BEFORE, "crack") { dest ->
            SamplePhotoFactory.writeJobsitePhoto(dest, "Slab", "crack", 0xFF1D4ED8.toInt())
        }
        val fileName = repository.getPhotosForItem(itemId).first().fileName
        repository.deleteItem(itemId)
        assertThat(storage.photoFile(projectId, fileName).exists()).isFalse()
    }
}
