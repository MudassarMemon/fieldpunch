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
import com.fieldpunch.app.ui.PunchGroupBy
import com.fieldpunch.app.ui.PunchListGroup
import com.fieldpunch.app.ui.PunchListGrouping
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
    val filters: ItemFilters = ItemFilters(),
    val exporting: Boolean = false,
    val exportError: String? = null,
    val lastExport: ExportArtifact? = null,
    val deletedCount: Int = 0,
    val activeItemCount: Int = 0,
    val undoItemId: Long? = null,
    val undoItemNumber: Int? = null,
)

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

    val ui: StateFlow<ProjectDetailUi> = combine(
        combine(
            repository.observeProject(projectId),
            repository.observeAllItems(projectId),
            repository.observeProjectPhotos(projectId),
            filters,
        ) { project, items, photos, filterState ->
            Quad(project, items, photos, filterState)
        },
        exporting,
        exportError,
        lastExport,
    ) { quad, isExporting, error, artifact ->
        val activeItems = quad.items.filter { it.deletedAt == null }
        val source = if (quad.filters.showDeleted) quad.items else activeItems
        val filtered = source.filter { item ->
            val deletedVisible = item.deletedAt == null || quad.filters.showDeleted
            val statusOk = item.deletedAt != null || quad.filters.status == null || PunchStatus.fromStorage(item.status) == quad.filters.status
            val tradeOk = quad.filters.trade == null ||
                item.trade.split(",").map { it.trim() }.any { it == quad.filters.trade } ||
                item.trade == quad.filters.trade
            val priorityOk = quad.filters.priority == null || item.priority == quad.filters.priority.name
            val q = quad.filters.query.trim()
            val queryOk = q.isEmpty() || listOf(
                PunchTitles.display(item.title),
                item.location,
                item.trade,
                item.assignee,
                item.notes,
            ).any { it.contains(q, ignoreCase = true) }
            deletedVisible && statusOk && tradeOk && priorityOk && queryOk
        }.sortedBy { it.itemNumber }
        ProjectDetailUi(
            project = quad.project,
            items = filtered,
            groups = PunchListGrouping.group(filtered, quad.filters.groupBy),
            photos = quad.photos,
            counts = FieldPunchRepository.countsFor(activeItems),
            trades = activeItems.flatMap { it.trade.split(",").map { trade -> trade.trim() } }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted(),
            filters = quad.filters,
            exporting = isExporting,
            exportError = error,
            lastExport = artifact,
            deletedCount = quad.items.count { it.deletedAt != null },
            activeItemCount = activeItems.size,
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

    fun restoreItem(itemId: Long) {
        viewModelScope.launch { repository.restoreItem(itemId) }
    }

    fun cycleStatus(itemId: Long) {
        viewModelScope.launch { repository.cycleItemStatus(itemId) }
    }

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

    private data class Quad(
        val project: ProjectEntity?,
        val items: List<PunchItemEntity>,
        val photos: List<PhotoEntity>,
        val filters: ItemFilters,
    )
}
