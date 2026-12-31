package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.CaptureSessionState
import com.example.data.FieldPunchDatabase
import com.example.data.FieldPunchRepository
import com.example.data.PhotoEntity
import com.example.data.PhotoFileStorage
import com.example.data.PhotoMetadata
import com.example.data.PhotoTag
import com.example.data.ProjectEntity
import com.example.data.ProjectWithCounts
import com.example.data.PunchItemEntity
import com.example.data.PunchItemWithPhotos
import com.example.data.PunchPriority
import com.example.data.PunchStatus
import com.example.data.PunchUpdateEntity
import com.example.data.PunchUpdateWithPhotos
import com.example.data.RecentlyDeletedNotice
import com.example.data.SEEDED_CONSTRUCTION_TRADES
import com.example.data.SessionPhoto
import com.example.data.SettingsDataStore
import com.example.data.ThemeMode
import com.example.data.countsForItems
import com.example.data.loadSampleJobsiteProject
import com.example.data.upgradeLegacySampleProjectsIfNeeded
import com.example.export.ExportOptions
import com.example.export.ExportResult
import com.example.export.exportCsvReport
import com.example.export.exportPdfReport
import com.example.markup.MarkupAnnotation
import com.example.markup.encodeMarkup
import com.example.markup.renderAnnotatedBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface AppRoute {
    data object Projects : AppRoute
    data object Settings : AppRoute
    data object ProjectNew : AppRoute
    data class ProjectDetail(val projectId: Long) : AppRoute
    data class ProjectEdit(val projectId: Long) : AppRoute
    data class RecentlyDeleted(val projectId: Long) : AppRoute
    data class Capture(
        val projectId: Long,
        val attachToItemId: Long? = null,
        val rewalkItemId: Long? = null,
    ) : AppRoute
    data class ItemNew(val projectId: Long) : AppRoute
    data class ItemEdit(val projectId: Long, val itemId: Long) : AppRoute
    data class PhotoPreview(val projectId: Long, val photoId: Long) : AppRoute
    data class MarkupSaved(val projectId: Long, val photoId: Long) : AppRoute
    data class MarkupSession(val projectId: Long, val sessionPhotoId: String) : AppRoute
}

data class FieldPunchUiState(
    val loaded: Boolean = false,
    val projects: List<ProjectEntity> = emptyList(),
    val items: List<PunchItemEntity> = emptyList(),
    val photos: List<PhotoEntity> = emptyList(),
    val updates: List<PunchUpdateEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
) {
    val projectsWithCounts: List<ProjectWithCounts>
        get() = projects.map { project ->
            val projectItems = items.filter { it.projectId == project.id }
            ProjectWithCounts(project = project, counts = countsForItems(projectItems))
        }

    fun projectById(id: Long): ProjectEntity? = projects.firstOrNull { it.id == id }
    fun itemById(id: Long): PunchItemEntity? = items.firstOrNull { it.id == id }
    fun photoById(id: Long): PhotoEntity? = photos.firstOrNull { it.id == id }

    fun itemsForProject(projectId: Long): List<PunchItemEntity> =
        items.filter { it.projectId == projectId }

    fun photosForProject(projectId: Long): List<PhotoEntity> =
        photos.filter { it.projectId == projectId }

    fun primaryPhotosForItem(itemId: Long): List<PhotoEntity> =
        photos.filter { it.punchItemId == itemId && it.updateId == null }.sortedBy { it.sortOrder }

    fun updatesWithPhotosForItem(itemId: Long): List<PunchUpdateWithPhotos> =
        updates.filter { it.punchItemId == itemId }
            .sortedByDescending { it.createdAt }
            .map { upd ->
                PunchUpdateWithPhotos(
                    update = upd,
                    photos = photos.filter { it.updateId == upd.id }.sortedBy { it.sortOrder },
                )
            }

    fun exportRowsForProject(projectId: Long): List<PunchItemWithPhotos> =
        itemsForProject(projectId).map { item ->
            PunchItemWithPhotos(
                item = item,
                photos = primaryPhotosForItem(item.id),
                updates = updatesWithPhotosForItem(item.id),
            )
        }
}

class FieldPunchViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FieldPunchDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    val photoStorage = PhotoFileStorage(application)
    val repo = FieldPunchRepository(application, db, settingsStore, photoStorage)

    val uiState: StateFlow<FieldPunchUiState> = combine(
        repo.projectsFlow,
        repo.itemsFlow,
        repo.photosFlow,
        repo.updatesFlow,
        repo.settingsFlow,
    ) { projects, items, photos, updates, settings ->
        FieldPunchUiState(
            loaded = true,
            projects = projects,
            items = items,
            photos = photos,
            updates = updates,
            settings = settings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FieldPunchUiState(loaded = false),
    )

    private val _backStack = MutableStateFlow<List<AppRoute>>(listOf(AppRoute.Projects))
    val backStack: StateFlow<List<AppRoute>> = _backStack.asStateFlow()

    private val _captureSession = MutableStateFlow<CaptureSessionState?>(null)
    val captureSession: StateFlow<CaptureSessionState?> = _captureSession.asStateFlow()

    private val _deletedNotice = MutableStateFlow<RecentlyDeletedNotice?>(null)
    val deletedNotice: StateFlow<RecentlyDeletedNotice?> = _deletedNotice.asStateFlow()

    private val _seedingSample = MutableStateFlow(false)
    val seedingSample: StateFlow<Boolean> = _seedingSample.asStateFlow()

    init {
        viewModelScope.launch {
            repo.purgeExpiredDeleted()
            upgradeLegacySampleProjectsIfNeeded(repo)
        }
    }

    fun push(route: AppRoute) {
        _backStack.update { it + route }
    }

    fun pop() {
        _backStack.update { stack ->
            if (stack.size > 1) stack.dropLast(1) else stack
        }
    }

    fun popToProjects() {
        _backStack.value = listOf(AppRoute.Projects)
    }

    fun popToProject(projectId: Long) {
        _backStack.value = listOf(AppRoute.Projects, AppRoute.ProjectDetail(projectId))
    }

    fun startNewItemCapture(projectId: Long) {
        _captureSession.value = CaptureSessionState(projectId = projectId)
        push(AppRoute.Capture(projectId = projectId))
    }

    fun startAttachCapture(projectId: Long, itemId: Long) {
        _captureSession.value = CaptureSessionState(projectId = projectId, attachToItemId = itemId)
        push(AppRoute.Capture(projectId = projectId, attachToItemId = itemId))
    }

    fun startRewalkCapture(projectId: Long, itemId: Long) {
        _captureSession.value = CaptureSessionState(projectId = projectId, rewalkItemId = itemId)
        push(AppRoute.Capture(projectId = projectId, rewalkItemId = itemId))
    }

    fun continueNewItemCapture(projectId: Long) {
        if (_captureSession.value == null) {
            _captureSession.value = CaptureSessionState(projectId = projectId)
        }
        push(AppRoute.Capture(projectId = projectId))
    }

    fun addSessionPhotoFromUri(uri: Uri, metadata: PhotoMetadata) {
        viewModelScope.launch {
            val savedPath = photoStorage.importUri(uri, maxDim = 1400, prefix = "photo") ?: return@launch
            addSessionPhoto(
                SessionPhoto(
                    id = "sp_${UUID.randomUUID().toString().take(8)}",
                    originalPath = savedPath,
                    displayPath = savedPath,
                    tag = PhotoTag.ISSUE,
                    caption = "",
                    metadata = metadata,
                    markupJson = "[]",
                )
            )
        }
    }

    fun addSessionPhotoFromFile(file: File, metadata: PhotoMetadata) {
        viewModelScope.launch {
            val savedPath = photoStorage.importFile(file, maxDim = 1400, prefix = "capture") ?: return@launch
            runCatching { file.delete() }
            addSessionPhoto(
                SessionPhoto(
                    id = "sp_${UUID.randomUUID().toString().take(8)}",
                    originalPath = savedPath,
                    displayPath = savedPath,
                    tag = PhotoTag.ISSUE,
                    caption = "",
                    metadata = metadata,
                    markupJson = "[]",
                )
            )
        }
    }

    fun addSessionPhoto(photo: SessionPhoto) {
        _captureSession.update { session ->
            session?.copy(photos = session.photos + photo)
        }
    }

    fun removeSessionPhoto(sessionPhotoId: String) {
        _captureSession.update { session ->
            session?.copy(photos = session.photos.filterNot { it.id == sessionPhotoId })
        }
    }

    fun updateSessionPhotoMeta(sessionPhotoId: String, tag: PhotoTag, caption: String) {
        _captureSession.update { session ->
            session?.copy(
                photos = session.photos.map {
                    if (it.id == sessionPhotoId) it.copy(tag = tag, caption = caption.trim()) else it
                }
            )
        }
    }

    fun applySessionPhotoMarkup(sessionPhotoId: String, annotations: List<MarkupAnnotation>, onDone: () -> Unit) {
        viewModelScope.launch {
            val sp = _captureSession.value?.photos?.firstOrNull { it.id == sessionPhotoId } ?: return@launch
            val json = encodeMarkup(annotations)
            val displayPath = withContext(Dispatchers.IO) {
                if (annotations.isEmpty()) {
                    sp.originalPath
                } else {
                    val bmp = photoStorage.loadBitmap(sp.originalPath) ?: return@withContext sp.originalPath
                    val annotated = renderAnnotatedBitmap(bmp, annotations, getApplication())
                    val path = photoStorage.saveBitmap(annotated, prefix = "markup")
                    if (annotated !== bmp) annotated.recycle()
                    bmp.recycle()
                    path
                }
            }
            _captureSession.update { session ->
                session?.copy(
                    photos = session.photos.map {
                        if (it.id == sessionPhotoId) it.copy(displayPath = displayPath, markupJson = json) else it
                    }
                )
            }
            onDone()
        }
    }

    fun finishCapture(projectId: Long, attachToItemId: Long?, rewalkItemId: Long?) {
        val photos = _captureSession.value?.photos.orEmpty()
        viewModelScope.launch {
            when {
                attachToItemId != null -> {
                    if (photos.isNotEmpty()) {
                        repo.attachSessionPhotosToItem(projectId, attachToItemId, photos)
                    }
                    _captureSession.value = null
                    pop()
                }
                rewalkItemId != null -> {
                    if (photos.isNotEmpty()) {
                        repo.addManualUpdate(rewalkItemId, "", photos, isRewalk = true)
                    }
                    _captureSession.value = null
                    pop()
                }
                else -> {
                    push(AppRoute.ItemNew(projectId = projectId))
                }
            }
        }
    }

    fun saveCaptureAsDraftAndExit(projectId: Long, attachToItemId: Long?, rewalkItemId: Long?) {
        val photos = _captureSession.value?.photos.orEmpty()
        viewModelScope.launch {
            when {
                attachToItemId != null -> {
                    if (photos.isNotEmpty()) {
                        repo.attachSessionPhotosToItem(projectId, attachToItemId, photos)
                    }
                    _captureSession.value = null
                    pop()
                }
                rewalkItemId != null -> {
                    if (photos.isNotEmpty()) {
                        repo.addManualUpdate(rewalkItemId, "", photos, isRewalk = true)
                    }
                    _captureSession.value = null
                    pop()
                }
                else -> {
                    repo.createItem(
                        projectId = projectId,
                        title = "",
                        status = PunchStatus.DRAFT,
                        sessionPhotos = photos,
                    )
                    _captureSession.value = null
                    popToProject(projectId)
                }
            }
        }
    }

    fun discardCaptureAndExit(projectId: Long, attachToItemId: Long?, rewalkItemId: Long?) {
        _captureSession.value = null
        if (attachToItemId != null || rewalkItemId != null) {
            pop()
        } else {
            popToProject(projectId)
        }
    }

    fun discardItemCreation(projectId: Long) {
        _captureSession.value = null
        popToProject(projectId)
    }

    fun clearDeletedNotice() {
        _deletedNotice.value = null
    }

    fun loadSampleProject() {
        if (_seedingSample.value) return
        viewModelScope.launch {
            _seedingSample.value = true
            try {
                val projectId = loadSampleJobsiteProject(repo)
                push(AppRoute.ProjectDetail(projectId))
            } finally {
                _seedingSample.value = false
            }
        }
    }

    fun createProject(
        name: String,
        siteAddress: String,
        clientName: String,
        projectCode: String,
        notes: String,
        coverPath: String,
        trades: List<String>,
        subcontractors: List<String>,
    ) {
        viewModelScope.launch {
            val id = repo.createProject(
                name = name,
                siteAddress = siteAddress,
                clientName = clientName,
                projectCode = projectCode,
                notes = notes,
                coverPath = coverPath,
                trades = trades.ifEmpty { SEEDED_CONSTRUCTION_TRADES },
                subcontractors = subcontractors,
            )
            popToProject(id)
        }
    }

    fun updateProject(project: ProjectEntity) {
        viewModelScope.launch {
            repo.updateProject(project)
            pop()
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repo.deleteProject(projectId)
            popToProjects()
        }
    }

    fun saveNewItem(
        projectId: Long,
        title: String,
        location: String,
        trades: List<String>,
        subcontractors: List<String>,
        priority: PunchPriority,
        status: PunchStatus,
        dueDateIso: String?,
        notes: String,
        asDraft: Boolean,
    ) {
        viewModelScope.launch {
            repo.createItem(
                projectId = projectId,
                title = title,
                location = location,
                trades = trades,
                subcontractors = subcontractors,
                priority = priority,
                status = if (asDraft) PunchStatus.DRAFT else status,
                dueDateIso = dueDateIso,
                notes = notes,
                sessionPhotos = _captureSession.value?.photos.orEmpty(),
            )
            _captureSession.value = null
            popToProject(projectId)
        }
    }

    fun updateExistingItem(
        projectId: Long,
        itemId: Long,
        title: String,
        location: String,
        trades: List<String>,
        subcontractors: List<String>,
        priority: PunchPriority,
        status: PunchStatus,
        dueDateIso: String?,
        notes: String,
    ) {
        viewModelScope.launch {
            repo.updateItem(
                itemId = itemId,
                title = title,
                location = location,
                trades = trades,
                subcontractors = subcontractors,
                priority = priority,
                status = status,
                dueDateIso = dueDateIso,
                notes = notes,
            )
            popToProject(projectId)
        }
    }

    fun softDeleteItems(projectId: Long, itemIds: List<Long>, exitToProject: Boolean = false) {
        viewModelScope.launch {
            val deleted = repo.softDeleteItems(itemIds)
            if (deleted.isNotEmpty()) {
                _deletedNotice.value = RecentlyDeletedNotice(
                    projectId = projectId,
                    itemIds = deleted.map { it.id },
                    itemNumbers = deleted.map { it.itemNumber },
                )
            }
            if (exitToProject) popToProject(projectId)
        }
    }

    fun restoreItems(itemIds: List<Long>) {
        viewModelScope.launch {
            repo.restoreItems(itemIds)
            _deletedNotice.value = null
        }
    }

    fun permanentlyDeleteItem(itemId: Long) {
        viewModelScope.launch { repo.permanentlyDeleteItem(itemId) }
    }

    fun emptyRecentlyDeleted(projectId: Long) {
        viewModelScope.launch { repo.emptyRecentlyDeleted(projectId) }
    }

    fun cycleStatus(itemId: Long) {
        viewModelScope.launch { repo.cycleItemStatus(itemId) }
    }

    fun toggleSubcontractor(itemId: Long, subName: String, completed: Boolean) {
        viewModelScope.launch { repo.setSubcontractorCompleted(itemId, subName, completed) }
    }

    fun addManualNote(itemId: Long, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch { repo.addManualUpdate(itemId, body, emptyList(), isRewalk = false) }
    }

    fun addProjectTrade(projectId: Long, name: String, onAdded: (String) -> Unit) {
        viewModelScope.launch {
            val cleaned = repo.addProjectTrade(projectId, name)
            if (cleaned.isNotEmpty()) onAdded(cleaned)
        }
    }

    fun addProjectSubcontractor(projectId: Long, name: String, onAdded: (String) -> Unit) {
        viewModelScope.launch {
            val cleaned = repo.addProjectSubcontractor(projectId, name)
            if (cleaned.isNotEmpty()) onAdded(cleaned)
        }
    }

    fun updatePhotoMeta(photoId: Long, tag: PhotoTag, caption: String) {
        viewModelScope.launch { repo.updatePhotoMeta(photoId, tag, caption) }
    }

    fun deletePhoto(photoId: Long) {
        viewModelScope.launch { repo.deletePhoto(photoId) }
    }

    fun savePhotoMarkup(photoId: Long, annotations: List<MarkupAnnotation>, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.applyPhotoMarkup(photoId, annotations)
            onDone()
        }
    }

    fun bulkUpdate(
        itemIds: List<Long>,
        location: String? = null,
        priority: PunchPriority? = null,
        status: PunchStatus? = null,
        trades: List<String>? = null,
        subcontractors: List<String>? = null,
        dueDateIso: String? = null,
        updateDueDate: Boolean = false,
    ) {
        viewModelScope.launch {
            repo.bulkUpdateItems(
                itemIds = itemIds,
                location = location,
                priority = priority,
                status = status,
                trades = trades,
                subcontractors = subcontractors,
                dueDateIso = dueDateIso,
                updateDueDate = updateDueDate,
            )
        }
    }

    fun updateSettings(
        companyName: String? = null,
        inspectorName: String? = null,
        logoPath: String? = null,
        theme: ThemeMode? = null,
    ) {
        viewModelScope.launch {
            repo.updateSettings(companyName, inspectorName, logoPath, theme)
        }
    }

    suspend fun importCoverImage(uri: Uri): String? =
        photoStorage.importUri(uri, maxDim = 900, prefix = "cover")

    suspend fun importLogoImage(uri: Uri): String? =
        photoStorage.importUri(uri, maxDim = 512, prefix = "logo")

    suspend fun generatePdf(projectId: Long, options: ExportOptions): ExportResult? {
        val state = uiState.value
        val project = state.projectById(projectId) ?: return null
        return exportPdfReport(
            context = getApplication(),
            photoStorage = photoStorage,
            project = project,
            rows = state.exportRowsForProject(projectId),
            settings = state.settings,
            options = options,
        )
    }

    suspend fun generateCsv(projectId: Long, options: ExportOptions): ExportResult? {
        val state = uiState.value
        val project = state.projectById(projectId) ?: return null
        return exportCsvReport(
            context = getApplication(),
            project = project,
            rows = state.exportRowsForProject(projectId),
            options = options,
        )
    }
}
