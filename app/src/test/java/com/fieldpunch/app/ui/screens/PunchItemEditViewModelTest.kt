package com.fieldpunch.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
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
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PunchItemEditViewModelTest {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        repository = FieldPunchRepository(db, storage)
    }

    @After
    fun tearDown() {
        db.close()
        storage.projectsRoot().deleteRecursively()
        Dispatchers.resetMain()
        dispatcher.close()
        executor.shutdownNow()
    }

    @Test
    fun typingTitleDoesNotSpamHistoryUntilSave() = runBlocking {
        val projectId = repository.createProject("Edit job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Original title", "Lobby", "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val vm = PunchItemEditViewModel(
            repository,
            storage,
            CaptureSessionStore(),
            projectId,
            itemId,
        )
        waitUntil { vm.state.value.loaded }
        vm.update { it.copy(title = "O") }
        vm.update { it.copy(title = "Or") }
        vm.update { it.copy(title = "Edited title") }
        delay(500)
        assertThat(repository.getItem(itemId)!!.title).isEqualTo("Edited title")
        assertThat(repository.getUpdates(itemId).map { it.body }).doesNotContain("Title updated")

        var saved = false
        vm.save { saved = true }
        waitUntil { saved }
        assertThat(repository.getUpdates(itemId).count { it.body == "Title updated" }).isEqualTo(1)
    }

    @Test
    fun newItemLoadsRecentProjectLocationsForAutocomplete() = runBlocking {
        val projectId = repository.createProject("Walk job", "", "", "", "")
        repository.createItem(
            projectId, "Older room", "Room 203", "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
            now = 10,
        )
        repository.createItem(
            projectId, "Latest room", "Lobby", "General",
            PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
            now = 20,
        )
        val vm = PunchItemEditViewModel(
            repository,
            storage,
            CaptureSessionStore(),
            projectId,
            0L,
        )
        waitUntil { vm.state.value.projectLocations.isNotEmpty() }
        assertThat(vm.state.value.projectLocations).containsExactly("Lobby", "Room 203").inOrder()
    }

    @Test
    fun saveOnExistingDraftKeepsDraftStatus() = runBlocking {
        val projectId = repository.createProject("Draft job", "", "", "", "")
        val itemId = repository.createItem(
            projectId, "Draft item", "Lobby", "General",
            PunchPriority.MEDIUM, PunchStatus.DRAFT, "", null, "",
        )
        val vm = PunchItemEditViewModel(
            repository,
            storage,
            CaptureSessionStore(),
            projectId,
            itemId,
        )
        waitUntil { vm.state.value.loaded }
        vm.update { it.copy(notes = "still a draft") }
        var saved = false
        vm.save { saved = true }
        waitUntil { saved }
        assertThat(repository.getItem(itemId)!!.status).isEqualTo(PunchStatus.DRAFT.name)
        assertThat(repository.getItem(itemId)!!.notes).isEqualTo("still a draft")
    }

    @Test
    fun untitledDraftSavesBlankTitleAndReopensEmpty() = runBlocking {
        val projectId = repository.createProject("Untitled job", "", "", "", "")
        val vm = PunchItemEditViewModel(
            repository,
            storage,
            CaptureSessionStore(),
            projectId,
            0L,
        )
        waitUntil { vm.state.value.loaded }
        vm.update { it.copy(location = "Lobby") }
        var savedId: Long? = null
        vm.saveDraft { savedId = it }
        waitUntil { savedId != null }
        val saved = repository.getItem(savedId!!)!!
        assertThat(saved.title).isEmpty()
        assertThat(saved.status).isEqualTo(PunchStatus.DRAFT.name)
        assertThat(com.fieldpunch.app.ui.PunchTitles.display(saved.title)).isEqualTo("Untitled draft")

        val reopen = PunchItemEditViewModel(
            repository,
            storage,
            CaptureSessionStore(),
            projectId,
            saved.id,
        )
        waitUntil { reopen.state.value.loaded }
        assertThat(reopen.state.value.title).isEmpty()
    }

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(50) {
            if (predicate()) return
            delay(20)
        }
        error("Timed out waiting for punch item ViewModel")
    }
}
