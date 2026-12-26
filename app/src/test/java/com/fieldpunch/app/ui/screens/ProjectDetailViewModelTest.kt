package com.fieldpunch.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.repo.SettingsRepository
import com.fieldpunch.app.export.ExportService
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
class ProjectDetailViewModelTest {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var repository: FieldPunchRepository
    private lateinit var exportService: ExportService

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = FieldPunchDatabase.createInMemory(context)
        storage = PhotoStorage(context)
        repository = FieldPunchRepository(db, storage)
        exportService = ExportService(context, repository, SettingsRepository(context, storage), storage)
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
    fun showDeletedHidesDeletedItemsWhenOffAndShowsThemInlineWhenOn() = runBlocking {
        val projectId = repository.createProject("Filter job", "", "", "", "")
        val first = repository.createItem(
            projectId, "One", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val second = repository.createItem(
            projectId, "Two", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        val third = repository.createItem(
            projectId, "Three", "Roof", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "",
        )
        repository.deleteItem(second)
        val vm = ProjectDetailViewModel(repository, exportService, storage, projectId)
        val collector = launch { vm.ui.collect { } }
        waitUntil { vm.ui.value.project != null && vm.ui.value.deletedCount == 1 }

        assertThat(vm.ui.value.filters.showDeleted).isFalse()
        assertThat(vm.ui.value.items.map { it.id }).containsExactly(first, third).inOrder()
        assertThat(vm.ui.value.counts.open).isEqualTo(2)

        vm.setShowDeleted(true)
        waitUntil { vm.ui.value.filters.showDeleted && vm.ui.value.items.size == 3 }
        assertThat(vm.ui.value.items.map { it.itemNumber }).containsExactly(1, 2, 3).inOrder()
        assertThat(vm.ui.value.items[1].deletedAt).isNotNull()
        assertThat(vm.ui.value.counts.open).isEqualTo(2)

        vm.setQuery("Two")
        waitUntil { vm.ui.value.filters.query == "Two" && vm.ui.value.items.size == 1 }
        assertThat(vm.ui.value.items.single().id).isEqualTo(second)

        vm.setQuery("")
        vm.setShowDeleted(false)
        waitUntil { !vm.ui.value.filters.showDeleted && vm.ui.value.items.none { it.deletedAt != null } }
        vm.setQuery("Two")
        waitUntil { vm.ui.value.filters.query == "Two" && vm.ui.value.items.isEmpty() }
        assertThat(vm.ui.value.items).isEmpty()
        collector.cancel()
        Unit
    }

    private suspend fun waitUntil(timeoutMs: Long = 4_000, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            if (System.currentTimeMillis() - start > timeoutMs) {
                throw AssertionError("Condition not met in ${timeoutMs}ms")
            }
            delay(25)
        }
    }
}
