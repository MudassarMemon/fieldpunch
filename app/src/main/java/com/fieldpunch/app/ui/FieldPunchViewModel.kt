package com.fieldpunch.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.AppSettings
import com.fieldpunch.app.data.CaptureSessionPersistence
import com.fieldpunch.app.data.CaptureSessionState
import com.fieldpunch.app.data.FieldPunchDatabase
import com.fieldpunch.app.data.FieldPunchRepository
import com.fieldpunch.app.data.PhotoEntity
import com.fieldpunch.app.data.PhotoFileStorage
import com.fieldpunch.app.data.PhotoMetadata
import com.fieldpunch.app.data.PhotoTag
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.ProjectWithCounts
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchItemFormDraft
import com.fieldpunch.app.data.PunchItemWithPhotos
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.data.PunchUpdateEntity
import com.fieldpunch.app.data.PunchUpdateWithPhotos
import com.fieldpunch.app.data.RecentlyDeletedNotice
import com.fieldpunch.app.data.SEEDED_CONSTRUCTION_TRADES
import com.fieldpunch.app.data.SessionPhoto
import com.fieldpunch.app.data.SettingsDataStore
import com.fieldpunch.app.data.ThemeMode
import com.fieldpunch.app.data.countsForItems
import com.fieldpunch.app.data.decodeFormDraft
import com.fieldpunch.app.data.encodeFormDraft
import com.fieldpunch.app.data.loadSampleJobsiteProject
import com.fieldpunch.app.data.upgradeLegacySampleProjectsIfNeeded
import com.fieldpunch.app.export.ExportOptions
import com.fieldpunch.app.export.ExportResult
import com.fieldpunch.app.export.cleanupOldExportCache
import com.fieldpunch.app.export.exportCsvReport
import com.fieldpunch.app.export.exportPdfReport
import com.fieldpunch.app.markup.MarkupAnnotation
import com.fieldpunch.app.markup.encodeMarkup
import com.fieldpunch.app.markup.renderAnnotatedBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

const val SAVE_ERROR_MESSAGE = "Couldn't save changes. Please try again."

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
    data class SessionPhotoPreview(val projectId: Long, val sessionPhotoId: String) : AppRoute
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

/**
 * Coordinates guarded write operations with double-submit protection and unified error surfacing.
 * Rethrows [CancellationException] while catching IO/SQLite errors so callers never crash.
 */
class SaveActionCoordinator(
    private val onError: (String) -> Unit,
) {
    private val inFlight = AtomicBoolean(false)
    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun launch(
        scope: CoroutineScope,
        guardDoubleSubmit: Boolean = true,
        errorMessage: String = SAVE_ERROR_MESSAGE,
        block: suspend () -> Unit,
    ): Job? {
        if (guardDoubleSubmit && !inFlight.compareAndSet(false, true)) {
            return null
        }
        if (guardDoubleSubmit) {
            _isSaving.value = true
        }
        return scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onError(errorMessage)
            } finally {
                if (guardDoubleSubmit) {
                    _isSaving.value = false
                    inFlight.set(false)
                }
            }
        }
    }
}

/**
 * Holds unsaved form drafts for new items and existing items, backed by [SavedStateHandle]
 * so drafts survive route transitions (e.g., opening photo preview/markup), rotation, and process recreation.
 */
class ItemFormDraftStore(
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) {
    private val _newItemDrafts = MutableStateFlow(restoreMap(KEY_NEW_DRAFTS))
    val newItemDrafts: StateFlow<Map<Long, PunchItemFormDraft>> = _newItemDrafts.asStateFlow()

    private val _editItemDrafts = MutableStateFlow(restoreMap(KEY_EDIT_DRAFTS))
    val editItemDrafts: StateFlow<Map<Long, PunchItemFormDraft>> = _editItemDrafts.asStateFlow()

    fun getNewItemDraft(projectId: Long): PunchItemFormDraft =
        _newItemDrafts.value[projectId] ?: PunchItemFormDraft()

    fun updateNewItemDraft(projectId: Long, draft: PunchItemFormDraft) {
        _newItemDrafts.update { current ->
            val next = current + (projectId to draft)
            persistMap(KEY_NEW_DRAFTS, next)
            next
        }
    }

    fun clearNewItemDraft(projectId: Long? = null) {
        _newItemDrafts.update { current ->
            val next = if (projectId == null) emptyMap() else current - projectId
            persistMap(KEY_NEW_DRAFTS, next)
            next
        }
    }

    fun getEditItemDraft(item: PunchItemEntity): PunchItemFormDraft =
        _editItemDrafts.value[item.id] ?: PunchItemFormDraft.fromItem(item)

    fun updateEditItemDraft(itemId: Long, draft: PunchItemFormDraft) {
        _editItemDrafts.update { current ->
            val next = current + (itemId to draft)
            persistMap(KEY_EDIT_DRAFTS, next)
            next
        }
    }

    fun clearEditItemDraft(itemId: Long) {
        _editItemDrafts.update { current ->
            val next = current - itemId
            persistMap(KEY_EDIT_DRAFTS, next)
            next
        }
    }

    private fun persistMap(key: String, map: Map<Long, PunchItemFormDraft>) {
        val root = JSONObject()
        for ((id, draft) in map) {
            root.put(id.toString(), encodeFormDraft(draft))
        }
        savedStateHandle[key] = root.toString()
    }

    private fun restoreMap(key: String): Map<Long, PunchItemFormDraft> {
        val raw = savedStateHandle.get<String>(key) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = LinkedHashMap<Long, PunchItemFormDraft>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val id = k.toLongOrNull() ?: continue
                val draft = decodeFormDraft(root.optString(k)) ?: continue
                result[id] = draft
            }
            result
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val KEY_NEW_DRAFTS = "item_form_new_drafts"
        private const val KEY_EDIT_DRAFTS = "item_form_edit_drafts"
    }
}

class FieldPunchViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : AndroidViewModel(application) {
    private val db = FieldPunchDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    val photoStorage = PhotoFileStorage(application)
    val repo = FieldPunchRepository(application, db, settingsStore, photoStorage)
    val draftStore = ItemFormDraftStore(savedStateHandle)
    val sessionPersistence = CaptureSessionPersistence(application)

    private val sessionPersistMutex = Mutex()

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

    private val _recoveredSession = MutableStateFlow<CaptureSessionState?>(null)
    val recoveredSession: StateFlow<CaptureSessionState?> = _recoveredSession.asStateFlow()

    private val _deletedNotice = MutableStateFlow<RecentlyDeletedNotice?>(null)
    val deletedNotice: StateFlow<RecentlyDeletedNotice?> = _deletedNotice.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    private val _seedingSample = MutableStateFlow(false)
    val seedingSample: StateFlow<Boolean> = _seedingSample.asStateFlow()

    private val saveCoordinator = SaveActionCoordinator(onError = ::showUserMessage)
    val isSaving: StateFlow<Boolean> = saveCoordinator.isSaving

    val newItemDrafts: StateFlow<Map<Long, PunchItemFormDraft>> = draftStore.newItemDrafts
    val editItemDrafts: StateFlow<Map<Long, PunchItemFormDraft>> = draftStore.editItemDrafts

    init {
        viewModelScope.launch {
            try {
                repo.purgeExpiredDeleted()
                upgradeLegacySampleProjectsIfNeeded(repo)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Non-fatal startup maintenance error
            }

            val recovered = try {
                withContext(Dispatchers.IO) {
                    val loaded = sessionPersistence.loadValid()
                    if (loaded != null) {
                        val projectExists = db.projectDao().getById(loaded.projectId) != null
                        if (projectExists) {
                            loaded
                        } else {
                            loaded.photos.forEach { sp ->
                                photoStorage.deleteFileQuietly(sp.displayPath)
                                photoStorage.deleteFileQuietly(sp.originalPath)
                            }
                            sessionPersistence.clear()
                            null
                        }
                    } else null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (recovered != null && _captureSession.value == null) {
                _recoveredSession.value = recovered
            }

            try {
                val protectedPaths = buildSet {
                    _captureSession.value?.photos?.forEach { sp ->
                        add(sp.originalPath)
                        add(sp.displayPath)
                    }
                    _recoveredSession.value?.photos?.forEach { sp ->
                        add(sp.originalPath)
                        add(sp.displayPath)
                    }
                }
                repo.cleanupOrphanPhotos(protectedPaths = protectedPaths)
                withContext(Dispatchers.IO) {
                    cleanupOldExportCache(getApplication())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Non-fatal startup cleanup error
            }
        }
    }

    private fun launchWrite(
        guardDoubleSubmit: Boolean = true,
        errorMessage: String = SAVE_ERROR_MESSAGE,
        block: suspend () -> Unit,
    ) {
        saveCoordinator.launch(
            scope = viewModelScope,
            guardDoubleSubmit = guardDoubleSubmit,
            errorMessage = errorMessage,
            block = block,
        )
    }

    private fun persistSessionAsync(session: CaptureSessionState?) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionPersistMutex.withLock {
                runCatching { sessionPersistence.save(session) }
            }
        }
    }

    private fun setCaptureSession(next: CaptureSessionState?) {
        _captureSession.value = next
        persistSessionAsync(next)
    }

    private fun updateCaptureSession(transform: (CaptureSessionState?) -> CaptureSessionState?) {
        var updated: CaptureSessionState? = null
        _captureSession.update { current ->
            val next = transform(current)
            updated = next
            next
        }
        persistSessionAsync(updated)
    }

    private fun deleteSessionPhotoFiles(photos: List<SessionPhoto>) {
        if (photos.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            photos.forEach { sp ->
                photoStorage.deleteFileQuietly(sp.displayPath)
                if (sp.originalPath != sp.displayPath) {
                    photoStorage.deleteFileQuietly(sp.originalPath)
                }
            }
        }
    }

    fun resumeRecoveredSession() {
        val recovered = _recoveredSession.value ?: return
        _recoveredSession.value = null
        setCaptureSession(recovered)
        val projectId = recovered.projectId
        when {
            recovered.attachToItemId != null -> {
                _backStack.value = listOf(
                    AppRoute.Projects,
                    AppRoute.ProjectDetail(projectId),
                    AppRoute.ItemEdit(projectId, recovered.attachToItemId),
                    AppRoute.Capture(projectId = projectId, attachToItemId = recovered.attachToItemId),
                )
            }
            recovered.rewalkItemId != null -> {
                _backStack.value = listOf(
                    AppRoute.Projects,
                    AppRoute.ProjectDetail(projectId),
                    AppRoute.ItemEdit(projectId, recovered.rewalkItemId),
                    AppRoute.Capture(projectId = projectId, rewalkItemId = recovered.rewalkItemId),
                )
            }
            else -> {
                _backStack.value = listOf(
                    AppRoute.Projects,
                    AppRoute.ProjectDetail(projectId),
                    AppRoute.ItemNew(projectId = projectId),
                )
            }
        }
    }

    fun discardRecoveredSession() {
        val recovered = _recoveredSession.value ?: return
        _recoveredSession.value = null
        persistSessionAsync(null)
        deleteSessionPhotoFiles(recovered.photos)
    }

    fun showUserMessage(message: String) {
        _userMessage.value = message
    }

    fun clearUserMessage() {
        _userMessage.value = null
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

    fun updateNewItemDraft(projectId: Long, draft: PunchItemFormDraft) {
        draftStore.updateNewItemDraft(projectId, draft)
    }

    fun updateEditItemDraft(itemId: Long, draft: PunchItemFormDraft) {
        draftStore.updateEditItemDraft(itemId, draft)
    }

    fun discardItemEdit(itemId: Long) {
        draftStore.clearEditItemDraft(itemId)
        pop()
    }

    fun startNewItemCapture(projectId: Long) {
        draftStore.clearNewItemDraft(projectId)
        _recoveredSession.value = null
        setCaptureSession(CaptureSessionState(projectId = projectId))
        push(AppRoute.Capture(projectId = projectId))
    }

    fun startAttachCapture(projectId: Long, itemId: Long) {
        _recoveredSession.value = null
        setCaptureSession(CaptureSessionState(projectId = projectId, attachToItemId = itemId))
        push(AppRoute.Capture(projectId = projectId, attachToItemId = itemId))
    }

    fun startRewalkCapture(projectId: Long, itemId: Long) {
        _recoveredSession.value = null
        setCaptureSession(CaptureSessionState(projectId = projectId, rewalkItemId = itemId))
        push(AppRoute.Capture(projectId = projectId, rewalkItemId = itemId))
    }

    fun continueNewItemCapture(projectId: Long) {
        if (_captureSession.value == null) {
            setCaptureSession(CaptureSessionState(projectId = projectId))
        }
        push(AppRoute.Capture(projectId = projectId))
    }

    fun addSessionPhotoFromUri(uri: Uri) {
        addSessionPhotosFromUris(listOf(uri))
    }

    fun addSessionPhotosFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            try {
                var failedCount = 0
                for (uri in uris) {
                    val metadata = photoStorage.readExifMetadata(uri)
                    val savedPath = photoStorage.importUri(uri, maxDim = 1400, prefix = "photo")
                    if (savedPath == null) {
                        failedCount++
                    } else {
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
                if (failedCount > 0) {
                    val total = uris.size
                    val msg = when {
                        total == 1 -> "Couldn't save the photo. Please try again."
                        failedCount == total -> "Couldn't import the selected photos ($failedCount failed). Please try again."
                        else -> "Imported ${total - failedCount} of $total photos ($failedCount failed)."
                    }
                    showUserMessage(msg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showUserMessage("Couldn't import photos. Please try again.")
            }
        }
    }

    fun addSessionPhotoFromFile(file: File, metadata: PhotoMetadata) {
        viewModelScope.launch {
            try {
                val savedPath = photoStorage.importFile(file, maxDim = 1400, prefix = "capture")
                runCatching { file.delete() }
                if (savedPath == null) {
                    showUserMessage("Couldn't save the photo. Please try again.")
                    return@launch
                }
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
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                runCatching { file.delete() }
                showUserMessage("Couldn't save the photo. Please try again.")
            }
        }
    }

    fun addSessionPhoto(photo: SessionPhoto) {
        updateCaptureSession { session ->
            session?.copy(photos = session.photos + photo)
        }
    }

    fun removeSessionPhoto(sessionPhotoId: String) {
        val removed = _captureSession.value?.photos?.firstOrNull { it.id == sessionPhotoId }
        updateCaptureSession { session ->
            session?.copy(photos = session.photos.filterNot { it.id == sessionPhotoId })
        }
        if (removed != null) {
            deleteSessionPhotoFiles(listOf(removed))
        }
    }

    fun updateSessionPhotoMeta(sessionPhotoId: String, tag: PhotoTag, caption: String) {
        updateCaptureSession { session ->
            session?.copy(
                photos = session.photos.map {
                    if (it.id == sessionPhotoId) it.copy(tag = tag, caption = caption.trim()) else it
                }
            )
        }
    }

    fun applySessionPhotoMarkup(sessionPhotoId: String, annotations: List<MarkupAnnotation>, onDone: () -> Unit) {
        launchWrite(errorMessage = "Couldn't save photo markup. Please try again.") {
            val sp = _captureSession.value?.photos?.firstOrNull { it.id == sessionPhotoId }
            if (sp == null) {
                showUserMessage("Couldn't save photo markup. Please try again.")
                return@launchWrite
            }
            val oldDisplay = if (sp.displayPath != sp.originalPath) sp.displayPath else null
            val json = encodeMarkup(annotations)
            val displayPath = withContext(Dispatchers.IO) {
                if (annotations.isEmpty()) {
                    sp.originalPath
                } else {
                    val bmp = photoStorage.loadBitmap(sp.originalPath) ?: return@withContext null
                    runCatching {
                        val annotated = renderAnnotatedBitmap(bmp, annotations, getApplication())
                        try {
                            photoStorage.saveBitmap(annotated, prefix = "markup")
                        } finally {
                            if (annotated !== bmp) annotated.recycle()
                        }
                    }.also {
                        bmp.recycle()
                    }.getOrNull()
                }
            }
            if (displayPath == null) {
                showUserMessage("Couldn't save photo markup. Please try again.")
                return@launchWrite
            }
            updateCaptureSession { session ->
                session?.copy(
                    photos = session.photos.map {
                        if (it.id == sessionPhotoId) it.copy(displayPath = displayPath, markupJson = json) else it
                    }
                )
            }
            if (oldDisplay != null && oldDisplay != displayPath) {
                photoStorage.deleteFileQuietly(oldDisplay)
            }
            onDone()
        }
    }

    fun finishCapture(projectId: Long, attachToItemId: Long?, rewalkItemId: Long?) {
        val photos = _captureSession.value?.photos.orEmpty()
        when {
            attachToItemId != null -> {
                launchWrite {
                    if (photos.isNotEmpty()) {
                        repo.attachSessionPhotosToItem(projectId, attachToItemId, photos)
                    }
                    setCaptureSession(null)
                    pop()
                }
            }
            rewalkItemId != null -> {
                launchWrite {
                    if (photos.isNotEmpty()) {
                        repo.addManualUpdate(rewalkItemId, "", photos, isRewalk = true)
                    }
                    setCaptureSession(null)
                    pop()
                }
            }
            else -> {
                val stack = _backStack.value
                val previousRoute = stack.getOrNull(stack.size - 2)
                if (previousRoute == AppRoute.ItemNew(projectId)) {
                    pop()
                } else {
                    push(AppRoute.ItemNew(projectId = projectId))
                }
            }
        }
    }

    fun saveCaptureAsDraftAndExit(projectId: Long, attachToItemId: Long?, rewalkItemId: Long?) {
        val photos = _captureSession.value?.photos.orEmpty()
        launchWrite {
            when {
                attachToItemId != null -> {
                    if (photos.isNotEmpty()) {
                        repo.attachSessionPhotosToItem(projectId, attachToItemId, photos)
                    }
                    setCaptureSession(null)
                    pop()
                }
                rewalkItemId != null -> {
                    if (photos.isNotEmpty()) {
                        repo.addManualUpdate(rewalkItemId, "", photos, isRewalk = true)
                    }
                    setCaptureSession(null)
                    pop()
                }
                else -> {
                    val draft = draftStore.getNewItemDraft(projectId)
                    repo.createItem(
                        projectId = projectId,
                        title = draft.title,
                        location = draft.location,
                        trades = draft.trades,
                        subcontractors = draft.subcontractors,
                        priority = draft.priority,
                        status = PunchStatus.DRAFT,
                        dueDateIso = draft.dueDateIso,
                        notes = draft.notes,
                        sessionPhotos = photos,
                    )
                    draftStore.clearNewItemDraft(projectId)
                    setCaptureSession(null)
                    popToProject(projectId)
                }
            }
        }
    }

    fun discardCaptureAndExit(projectId: Long, attachToItemId: Long?, rewalkItemId: Long?) {
        val photosToDelete = _captureSession.value?.photos.orEmpty()
        setCaptureSession(null)
        deleteSessionPhotoFiles(photosToDelete)
        if (attachToItemId != null || rewalkItemId != null) {
            pop()
        } else {
            draftStore.clearNewItemDraft(projectId)
            popToProject(projectId)
        }
    }

    fun discardItemCreation(projectId: Long) {
        val photosToDelete = _captureSession.value?.photos.orEmpty()
        draftStore.clearNewItemDraft(projectId)
        setCaptureSession(null)
        deleteSessionPhotoFiles(photosToDelete)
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
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showUserMessage("Couldn't load sample project. Please try again.")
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
        launchWrite {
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
        launchWrite {
            repo.updateProject(project)
            pop()
        }
    }

    fun deleteProject(projectId: Long) {
        launchWrite {
            if (_recoveredSession.value?.projectId == projectId) {
                discardRecoveredSession()
            }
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
        launchWrite {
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
            draftStore.clearNewItemDraft(projectId)
            setCaptureSession(null)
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
        pendingUpdateNote: String = "",
    ) {
        launchWrite {
            if (pendingUpdateNote.isNotBlank()) {
                repo.addManualUpdate(itemId, pendingUpdateNote.trim(), emptyList(), isRewalk = false)
            }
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
            draftStore.clearEditItemDraft(itemId)
            popToProject(projectId)
        }
    }

    fun softDeleteItems(projectId: Long, itemIds: List<Long>, exitToProject: Boolean = false) {
        launchWrite {
            val deleted = repo.softDeleteItems(itemIds)
            itemIds.forEach { draftStore.clearEditItemDraft(it) }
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
        launchWrite {
            repo.restoreItems(itemIds)
            _deletedNotice.value = null
        }
    }

    fun permanentlyDeleteItem(itemId: Long) {
        launchWrite { repo.permanentlyDeleteItem(itemId) }
    }

    fun emptyRecentlyDeleted(projectId: Long) {
        launchWrite { repo.emptyRecentlyDeleted(projectId) }
    }

    fun cycleStatus(itemId: Long) {
        launchWrite(guardDoubleSubmit = false) { repo.cycleItemStatus(itemId) }
    }

    fun toggleSubcontractor(itemId: Long, subName: String, completed: Boolean) {
        launchWrite(guardDoubleSubmit = false) { repo.setSubcontractorCompleted(itemId, subName, completed) }
    }

    fun addManualNote(itemId: Long, body: String) {
        if (body.isBlank()) return
        launchWrite { repo.addManualUpdate(itemId, body, emptyList(), isRewalk = false) }
    }

    fun addProjectTrade(projectId: Long, name: String, onAdded: (String) -> Unit) {
        launchWrite(guardDoubleSubmit = false) {
            val cleaned = repo.addProjectTrade(projectId, name)
            if (cleaned.isNotEmpty()) onAdded(cleaned)
        }
    }

    fun addProjectSubcontractor(projectId: Long, name: String, onAdded: (String) -> Unit) {
        launchWrite(guardDoubleSubmit = false) {
            val cleaned = repo.addProjectSubcontractor(projectId, name)
            if (cleaned.isNotEmpty()) onAdded(cleaned)
        }
    }

    fun updatePhotoMeta(photoId: Long, tag: PhotoTag, caption: String) {
        launchWrite(guardDoubleSubmit = false) { repo.updatePhotoMeta(photoId, tag, caption) }
    }

    fun deletePhoto(photoId: Long) {
        launchWrite(guardDoubleSubmit = false) { repo.deletePhoto(photoId) }
    }

    fun savePhotoMarkup(photoId: Long, annotations: List<MarkupAnnotation>, onDone: () -> Unit) {
        launchWrite(errorMessage = "Couldn't save photo markup. Please try again.") {
            val ok = repo.applyPhotoMarkup(photoId, annotations)
            if (ok) {
                onDone()
            } else {
                showUserMessage("Couldn't save photo markup. Please try again.")
            }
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
        launchWrite {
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
        launchWrite {
            repo.updateSettings(companyName, inspectorName, logoPath, theme)
        }
    }

    suspend fun importCoverImage(uri: Uri): String? {
        val saved = photoStorage.importUri(uri, maxDim = 900, prefix = "cover")
        if (saved == null) showUserMessage("Couldn't import cover photo. Please try again.")
        return saved
    }

    suspend fun importLogoImage(uri: Uri): String? {
        val saved = photoStorage.importUri(uri, maxDim = 512, prefix = "logo")
        if (saved == null) showUserMessage("Couldn't import company logo. Please try again.")
        return saved
    }

    suspend fun generatePdf(projectId: Long, options: ExportOptions): ExportResult? {
        val state = uiState.value
        val project = state.projectById(projectId) ?: return null
        return try {
            exportPdfReport(
                context = getApplication(),
                photoStorage = photoStorage,
                project = project,
                rows = state.exportRowsForProject(projectId),
                settings = state.settings,
                options = options,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            showUserMessage("Couldn't generate PDF file. Please try again.")
            null
        }
    }

    suspend fun generateCsv(projectId: Long, options: ExportOptions): ExportResult? {
        val state = uiState.value
        val project = state.projectById(projectId) ?: return null
        return try {
            exportCsvReport(
                context = getApplication(),
                project = project,
                rows = state.exportRowsForProject(projectId),
                options = options,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            showUserMessage("Couldn't generate CSV file. Please try again.")
            null
        }
    }
}
