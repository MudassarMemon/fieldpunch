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
import com.fieldpunch.app.export.pdf.PdfExportOptions
import com.fieldpunch.app.ui.PunchGroupBy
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
class PunchListBulkActionsTest {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private lateinit var db: FieldPunchDatabase
    private lateinit var storage: PhotoStorage
    private lateinit var settings: SettingsRepository
    private lateinit var repository: FieldPunchRepository
    private lateinit var exportService: ExportService

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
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
        Dispatchers.resetMain()
        dispatcher.close()
        executor.shutdownNow()
    }

    @Test
    fun longPressToggleSelectAllAndDeletedItemsFollowVisibleFilters() = runBlocking {
        settings.setInspectorName("Alex Inspector")
        val projectId = repository.createProject("Select job", "", "", "", "")
        val lobby = repository.createItem(projectId, "Lobby door", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "")
        val roof = repository.createItem(projectId, "Roof hatch", "Roof", "General", PunchPriority.HIGH, PunchStatus.OPEN, "", null, "")
        val deleted = repository.createItem(projectId, "Deleted item", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "")
        repository.deleteItem(deleted)
        val vm = ProjectDetailViewModel(repository, exportService, storage, projectId)
        val collector = launch { vm.ui.collect { } }
        waitUntil { vm.ui.value.items.size == 2 }

        vm.enterSelection(vm.ui.value.items.first { it.id == lobby })
        waitUntil { vm.ui.value.selectionMode && vm.ui.value.selectedIds == setOf(lobby) }

        vm.toggleSelection(vm.ui.value.items.first { it.id == roof })
        waitUntil { vm.ui.value.selectedIds == setOf(lobby, roof) }
        vm.toggleSelection(vm.ui.value.items.first { it.id == lobby })
        waitUntil { vm.ui.value.selectedIds == setOf(roof) }

        vm.setShowDeleted(true)
        waitUntil { vm.ui.value.items.size == 3 }
        vm.toggleSelection(vm.ui.value.items.first { it.id == deleted })
        waitUntil { vm.ui.value.selectedIds == setOf(roof) }

        vm.setQuery("Lobby")
        waitUntil { vm.ui.value.filters.query == "Lobby" && vm.ui.value.items.any { it.id == lobby } }
        vm.selectAllVisible()
        waitUntil { vm.ui.value.selectedIds == setOf(lobby) }
        assertThat(vm.ui.value.selectedIds).doesNotContain(deleted)

        vm.setGroupBy(PunchGroupBy.LOCATION)
        waitUntil { vm.ui.value.groups.size >= 1 }
        vm.selectAllVisible()
        waitUntil { vm.ui.value.selectedIds == setOf(lobby) }

        vm.exitSelection()
        waitUntil { !vm.ui.value.selectionMode && vm.ui.value.selectedIds.isEmpty() }
        collector.cancel()
        Unit
    }

    @Test
    fun bulkDeleteMovesItemsToRecentlyDeletedUpdatesCountsAndUndoRestoresThem() = runBlocking {
        val projectId = repository.createProject("Delete job", "", "", "", "")
        val first = repository.createItem(projectId, "One", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "")
        val second = repository.createItem(projectId, "Two", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.CLOSED, "", null, "")
        val keep = repository.createItem(projectId, "Keep", "Roof", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "")
        val vm = ProjectDetailViewModel(repository, exportService, storage, projectId)
        val collector = launch { vm.ui.collect { } }
        waitUntil { vm.ui.value.items.size == 3 && vm.ui.value.counts.open == 2 }

        vm.enterSelection(vm.ui.value.items.first { it.id == first })
        waitUntil { vm.ui.value.selectionMode }
        vm.toggleSelection(vm.ui.value.items.first { it.id == second })
        waitUntil { vm.ui.value.selectedIds == setOf(first, second) }

        val deleted = vm.deleteSelected()
        assertThat(deleted.map { it.id }).containsExactly(first, second)
        waitUntil { vm.ui.value.items.map { it.id } == listOf(keep) && vm.ui.value.deletedCount == 2 }
        assertThat(vm.ui.value.counts.open).isEqualTo(1)
        assertThat(vm.ui.value.counts.closed).isEqualTo(0)
        assertThat(repository.getItems(projectId).map { it.id }).containsExactly(keep)
        assertThat(repository.getDeletedItems(projectId).map { it.id }).containsExactly(first, second)

        vm.restoreItems(listOf(first, second))
        waitUntil { vm.ui.value.items.size == 3 && vm.ui.value.deletedCount == 0 }
        assertThat(vm.ui.value.counts.open).isEqualTo(2)
        assertThat(vm.ui.value.counts.closed).isEqualTo(1)
        collector.cancel()
        Unit
    }

    @Test
    fun bulkEditsWriteAuthorHistoryAndKeepExportsConsistent() = runBlocking {
        settings.setInspectorName("Jordan PM")
        val projectId = repository.createProject("Bulk job", "", "", "", "")
        repository.addProjectTrade(projectId, "Electrical")
        repository.addProjectSubcontractor(projectId, "Pacific Door")
        val first = repository.createItem(projectId, "One", "Lobby", "General", PunchPriority.MEDIUM, PunchStatus.OPEN, "", null, "")
        val second = repository.createItem(projectId, "Two", "Roof", "General", PunchPriority.LOW, PunchStatus.OPEN, "", null, "")
        val vm = ProjectDetailViewModel(repository, exportService, storage, projectId)
        val collector = launch { vm.ui.collect { } }
        waitUntil { vm.ui.value.items.size == 2 }

        vm.enterSelection(vm.ui.value.items.first { it.id == first })
        waitUntil { vm.ui.value.selectionMode }
        vm.selectAllVisible()
        waitUntil { vm.ui.value.selectedIds == setOf(first, second) }

        vm.setSelectedLocation("Corridor")
        vm.setSelectedPriority(PunchPriority.URGENT)
        vm.setSelectedStatus(PunchStatus.IN_PROGRESS)
        vm.setSelectedDueDate(20_200)
        vm.setSelectedTrades(listOf("Electrical"))
        vm.setSelectedSubcontractors(listOf("Pacific Door"))

        waitUntil {
            vm.ui.value.items.all {
                it.location == "Corridor" &&
                    it.priority == PunchPriority.URGENT.name &&
                    it.status == PunchStatus.IN_PROGRESS.name &&
                    it.dueDateEpochDay == 20_200L &&
                    it.trade.contains("Electrical") &&
                    it.assignee.contains("Pacific Door")
            }
        }
        assertThat(vm.ui.value.counts.inProgress).isEqualTo(2)
        assertThat(vm.ui.value.counts.open).isEqualTo(0)

        listOf(first, second).forEach { id ->
            val updates = repository.getUpdates(id)
            assertThat(updates.any { it.body == "Location updated" && it.authorName == "Jordan PM" }).isTrue()
            assertThat(updates.any { it.body == "Priority updated" && it.authorName == "Jordan PM" }).isTrue()
            assertThat(updates.any { it.body.startsWith("Status changed") && it.authorName == "Jordan PM" }).isTrue()
            assertThat(updates.any { it.body == "Due date updated" && it.authorName == "Jordan PM" }).isTrue()
            assertThat(updates.any { it.body == "Trades updated" && it.authorName == "Jordan PM" }).isTrue()
            assertThat(updates.any { it.body.startsWith("Subcontractors updated") && it.authorName == "Jordan PM" }).isTrue()
            assertThat(repository.getItemTrades(id)).containsExactly("Electrical")
            assertThat(repository.getItemSubcontractors(id).map { it.subcontractorName }).containsExactly("Pacific Door")
        }

        val csv = exportService.exportCsv(projectId, PdfExportOptions())
        val csvText = csv.file.readText()
        assertThat(csvText).contains("Corridor")
        assertThat(csvText).contains("Electrical")
        assertThat(csvText).contains("Pacific Door")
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
