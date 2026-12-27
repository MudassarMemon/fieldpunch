package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.db.StatusCounts
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.export.ExportArtifact
import com.fieldpunch.app.export.ExportKind
import com.fieldpunch.app.export.ExportService
import com.fieldpunch.app.export.pdf.PdfExportOptions
import com.fieldpunch.app.ui.ProjectLocations
import com.fieldpunch.app.ui.PunchGroupBy
import com.fieldpunch.app.ui.PunchListGroup
import com.fieldpunch.app.ui.PunchListGrouping
import com.fieldpunch.app.ui.PunchListSelection
import com.fieldpunch.app.ui.PunchTitles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class ItemFilters(
    val query: String = "",
    val status: PunchStatus? = null,
    val trade: String? = null,
    val priority: PunchPriority? = null,
    val groupBy: PunchGroupBy = PunchGroupBy.NONE,
    val showDeleted: Boolean = false,
) {
    val hasActiveFilters: Boolean
        get() = status != null || trade != null || priority != null || groupBy != PunchGroupBy.NONE || showDeleted
}

data class ProjectDetailUi(
    val project: ProjectEntity? = null,
    val items: List<PunchItemEntity> = emptyList(),
    val groups: List<PunchListGroup> = emptyList(),
    val photos: List<PhotoEntity> = emptyList(),
    val counts: StatusCounts = StatusCounts(),
    val trades: List<String> = emptyList(),
    val projectTrades: List<String> = emptyList(),
    val projectSubs: List<String> = emptyList(),
    val projectLocations: List<String> = emptyList(),
    val filters: ItemFilters = ItemFilters(),
    val exporting: Boolean = false,
    val exportError: String? = null,
    val lastExport: ExportArtifact? = null,
    val deletedCount: Int = 0,
    val activeItemCount: Int = 0,
    val undoItemId: Long? = null,
    val undoItemNumber: Int? = null,
    val selectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
) {
    val selectedCount: Int get() = selectedIds.size
}

class ProjectDetailViewModel(
    private val repository: FieldPunchRepository,
    private val exportService: ExportService,
    private val photoStorage: PhotoStorage,
    private val projectId: Long,
) : ViewModel() {
    private val filters = MutableStateFlow(ItemFilters())
    private val exporting = MutableStateFlow(false)
    private val exportError = MutableStateFlow<String?>(null)
    private val lastExport = MutableStateFlow<ExportArtifact?>(null)
    private val selectionMode = MutableStateFlow(false)
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())

    val ui: StateFlow<ProjectDetailUi> = combine(
        combine(
            repository.observeProject(projectId),
            repository.observeAllItems(projectId),
            repository.observeProjectPhotos(projectId),
            filters,
            combine(selectionMode, selectedIds) { mode, ids -> mode to ids },
        ) { project, items, photos, filterState, selection ->
            Quint(project, items, photos, filterState, selection.first, selection.second)
        },
        combine(
            exporting,
            exportError,
            lastExport,
            repository.observeProjectTrades(projectId),
            repository.observeProjectSubcontractors(projectId),
        ) { isExporting, error, artifact, trades, subs ->
            ExportAndLists(isExporting, error, artifact, trades.map { it.name }, subs.map { it.name })
        },
    ) { quint, extras ->
        val activeItems = quint.items.filter { it.deletedAt == null }
        val source = if (quint.filters.showDeleted) quint.items else activeItems
        val filtered = source.filter { item ->
            val deletedVisible = item.deletedAt == null || quint.filters.showDeleted
            val statusOk = item.deletedAt != null || quint.filters.status == null || PunchStatus.fromStorage(item.status) == quint.filters.status
            val tradeOk = quint.filters.trade == null ||
                item.trade.split(",").map { it.trim() }.any { it == quint.filters.trade } ||
                item.trade == quint.filters.trade
            val priorityOk = quint.filters.priority == null || item.priority == quint.filters.priority.name
            val q = quint.filters.query.trim()
            val queryOk = q.isEmpty() || listOf(
                PunchTitles.display(item.title),
                item.location,
                item.trade,
                item.assignee,
                item.notes,
            ).any { it.contains(q, ignoreCase = true) }
            deletedVisible && statusOk && tradeOk && priorityOk && queryOk
        }.sortedBy { it.itemNumber }
        val selected = if (quint.selectionMode) PunchListSelection.prune(quint.selectedIds, filtered) else emptySet()
        ProjectDetailUi(
            project = quint.project,
            items = filtered,
            groups = PunchListGrouping.group(filtered, quint.filters.groupBy),
            photos = quint.photos,
            counts = FieldPunchRepository.countsFor(activeItems),
            trades = activeItems.flatMap { it.trade.split(",").map { trade -> trade.trim() } }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted(),
            projectTrades = extras.trades.ifEmpty { listOf("General") }.distinct().sorted(),
            projectSubs = extras.subs.distinct().sorted(),
            projectLocations = ProjectLocations.recent(activeItems),
            filters = quint.filters,
            exporting = extras.exporting,
            exportError = extras.error,
            lastExport = extras.artifact,
            deletedCount = quint.items.count { it.deletedAt != null },
            activeItemCount = activeItems.size,
            selectionMode = quint.selectionMode,
            selectedIds = selected,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProjectDetailUi())

    init {
        viewModelScope.launch {
            repository.purgeExpiredDeletedItems()
            repository.cleanupProjectOrphans(projectId)
        }
    }

    fun leadPhotoFile(itemId: Long, photos: List<PhotoEntity>): File? {
        val photo = photos.filter { it.punchItemId == itemId && it.updateId == null }.minByOrNull { it.sortOrder }
            ?: return null
        return photoStorage.photoFile(photo.projectId, photo.fileName)
    }

    fun setQuery(value: String) {
        filters.value = filters.value.copy(query = value)
    }

    fun setStatus(status: PunchStatus?) {
        filters.value = filters.value.copy(status = status)
    }

    fun setTrade(trade: String?) {
        filters.value = filters.value.copy(trade = trade)
    }

    fun setPriority(priority: PunchPriority?) {
        filters.value = filters.value.copy(priority = priority)
    }

    fun setGroupBy(groupBy: PunchGroupBy) {
        filters.value = filters.value.copy(groupBy = groupBy)
    }

    fun setShowDeleted(showDeleted: Boolean) {
        filters.value = filters.value.copy(showDeleted = showDeleted)
    }

    fun enterSelection(item: PunchItemEntity) {
        val next = PunchListSelection.enter(item)
        if (next.isEmpty()) return
        selectionMode.value = true
        selectedIds.value = next
    }

    fun toggleSelection(item: PunchItemEntity) {
        if (!selectionMode.value) return
        selectedIds.value = PunchListSelection.toggle(selectedIds.value, item)
    }

    fun selectAllVisible() {
        if (!selectionMode.value) return
        selectedIds.value = PunchListSelection.selectVisible(ui.value.items)
    }

    fun exitSelection() {
        selectionMode.value = false
        selectedIds.value = emptySet()
    }

    fun restoreItem(itemId: Long) {
        viewModelScope.launch { repository.restoreItem(itemId) }
    }

    fun restoreItems(itemIds: List<Long>) {
        viewModelScope.launch { repository.restoreItems(itemIds) }
    }

    fun cycleStatus(itemId: Long) {
        if (selectionMode.value) return
        viewModelScope.launch { repository.cycleItemStatus(itemId) }
    }

    suspend fun deleteSelected(): List<PunchItemEntity> {
        val ids = ui.value.selectedIds.toList()
        if (ids.isEmpty()) return emptyList()
        val deleted = repository.deleteItems(ids)
        exitSelection()
        return deleted
    }

    suspend fun setSelectedLocation(location: String) {
        repository.updateItems(ui.value.selectedIds.toList()) { it.copy(location = location) }
    }

    suspend fun setSelectedPriority(priority: PunchPriority) {
        repository.updateItems(ui.value.selectedIds.toList()) { it.copy(priority = priority.name) }
    }

    suspend fun setSelectedStatus(status: PunchStatus) {
        repository.updateItems(ui.value.selectedIds.toList()) { it.copy(status = status.name) }
    }

    suspend fun setSelectedDueDate(dueDateEpochDay: Long?) {
        repository.updateItems(ui.value.selectedIds.toList()) { it.copy(dueDateEpochDay = dueDateEpochDay) }
    }

    suspend fun setSelectedTrades(trades: List<String>) {
        repository.updateItems(ui.value.selectedIds.toList(), trades = trades) { it }
    }

    suspend fun setSelectedSubcontractors(subcontractors: List<String>) {
        repository.updateItems(ui.value.selectedIds.toList(), subcontractors = subcontractors) { it }
    }

    suspend fun addProjectTrade(name: String): String = repository.addProjectTrade(projectId, name)

    suspend fun addProjectSubcontractor(name: String): String = repository.addProjectSubcontractor(projectId, name)

    fun export(kind: ExportKind, options: PdfExportOptions) {
        viewModelScope.launch {
            exporting.value = true
            exportError.value = null
            try {
                lastExport.value = when (kind) {
                    ExportKind.PDF -> exportService.exportPdf(projectId, options)
                    ExportKind.CSV -> exportService.exportCsv(projectId, options)
                }
            } catch (t: Throwable) {
                exportError.value = t.message ?: "Export failed"
            } finally {
                exporting.value = false
            }
        }
    }

    fun clearExport() {
        lastExport.value = null
        exportError.value = null
    }

    fun shareUri(file: java.io.File) = exportService.shareUri(file)

    suspend fun copyExport(destination: android.net.Uri) {
        val file = lastExport.value?.file ?: return
        exportService.copyToUri(file, destination)
    }

    private data class Quint(
        val project: ProjectEntity?,
        val items: List<PunchItemEntity>,
        val photos: List<PhotoEntity>,
        val filters: ItemFilters,
        val selectionMode: Boolean,
        val selectedIds: Set<Long>,
    )

    private data class ExportAndLists(
        val exporting: Boolean,
        val error: String?,
        val artifact: ExportArtifact?,
        val trades: List<String>,
        val subs: List<String>,
    )
}
