package com.fieldpunch.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.capture.FieldMetadataCapture
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PhotoMetadata
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.sample.SamplePhotoFactory
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoCaptureViewModelTest {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private lateinit var context: Context
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository
    private lateinit var session: CaptureSessionStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        repository = FieldPunchRepository(db, storage)
        session = CaptureSessionStore()
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
        storage.sessionDir().deleteRecursively()
        Dispatchers.resetMain()
        dispatcher.close()
        executor.shutdownNow()
    }

    @Test
    fun saveDraftWhileAttachingPhotosDoesNotCreateOrphanDraft() = runBlocking {
        val projectId = repository.createProject("Attach job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Existing", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        session.reset(projectId, attachToItemId = itemId)
        session.add(sessionPhoto("attach"))
        val vm = PhotoCaptureViewModel(
            repository,
            storage,
            session,
            FieldMetadataCapture(context),
            projectId,
            itemId,
            null,
        )
        var finished = false
        vm.saveDraft { finished = true }
        waitUntil { finished }
        assertThat(repository.getItems(projectId)).hasSize(1)
        assertThat(repository.getPhotosForItem(itemId)).hasSize(1)
        assertThat(repository.getItems(projectId).none { it.status == PunchStatus.DRAFT.name }).isTrue()
        assertThat(session.photos).isEmpty()
    }

    @Test
    fun nextWithZeroRewalkPhotosDoesNotLogAttachedHistory() = runBlocking {
        val projectId = repository.createProject("Rewalk job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Existing", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val before = repository.getUpdates(itemId).map { it.body }
        session.reset(projectId, rewalkUpdateForItemId = itemId)
        val vm = PhotoCaptureViewModel(
            repository,
            storage,
            session,
            FieldMetadataCapture(context),
            projectId,
            null,
            itemId,
        )
        var attached: Long? = null
        vm.finishCapture(onNewItem = {}, onAttached = { attached = it })
        waitUntil { attached != null }
        assertThat(attached).isEqualTo(itemId)
        assertThat(repository.getUpdates(itemId).map { it.body }).isEqualTo(before)
        assertThat(repository.getUpdates(itemId).none { it.body == "Re-walk photos attached" }).isTrue()
    }

    @Test
    fun removePhotoDeletesBatchItemAndTempFiles() = runBlocking {
        val projectId = repository.createProject("Filmstrip job", "", "", "", "")
        session.reset(projectId)
        val keep = sessionPhoto("keep")
        val drop = sessionPhoto("drop")
        session.add(keep)
        session.add(drop)
        val vm = PhotoCaptureViewModel(
            repository,
            storage,
            session,
            FieldMetadataCapture(context),
            projectId,
            null,
            null,
        )
        vm.removePhoto(drop.id)
        assertThat(session.photos.map { it.id }).containsExactly(keep.id)
        assertThat(drop.originalFile.exists()).isFalse()
        assertThat(keep.originalFile.exists()).isTrue()
        assertThat(vm.ui.value.photos.map { it.id }).containsExactly(keep.id)
        Unit
    }

    private fun sessionPhoto(label: String): SessionPhoto {
        val file = storage.newSessionFile()
        SamplePhotoFactory.writeJobsitePhoto(file, "Session", label, 0xFF1D4ED8.toInt())
        return SessionPhoto(
            originalFile = file,
            displayFile = file,
            metadata = PhotoMetadata(123L, 1.0, 2.0, 45f),
        )
    }

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(50) {
            if (predicate()) return
            delay(20)
        }
        error("Timed out waiting for capture ViewModel")
    }
}
