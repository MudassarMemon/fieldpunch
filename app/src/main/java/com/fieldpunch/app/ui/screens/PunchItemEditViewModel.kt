package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.PunchItemSubcontractorEntity
import com.fieldpunch.app.data.db.PunchUpdateWithPhotos
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchEditSnapshot
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.ui.ProjectLocations
import com.fieldpunch.app.ui.PunchItemEditorActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

data class PunchItemFormState(
    val itemId: Long = 0,
    val projectId: Long = 0,
    val title: String = "",
    val location: String = "",
    val projectLocations: List<String> = emptyList(),
    val selectedTrades: List<String> = listOf("General"),
    val selectedSubs: List<String> = emptyList(),
    val availableTrades: List<String> = emptyList(),
    val availableSubs: List<String> = emptyList(),
    val assignedSubs: List<PunchItemSubcontractorEntity> = emptyList(),
    val priority: PunchPriority = PunchPriority.MEDIUM,
    val status: PunchStatus = PunchStatus.OPEN,
    val dueDateEpochDay: Long? = null,
    val notes: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val photos: List<PhotoEntity> = emptyList(),
    val sessionPhotos: List<SessionPhoto> = emptyList(),
    val updates: List<PunchUpdateWithPhotos> = emptyList(),
    val updateNote: String = "",
    val loaded: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
)

class PunchItemEditViewModel(
    private val repository: FieldPunchRepository,
    private val photoStorage: PhotoStorage,
    private val session: CaptureSessionStore,
    private val projectId: Long,
    itemId: Long,
    private val onItemSoftDeleted: (itemId: Long, itemNumber: Int) -> Unit = { _, _ -> },
) : ViewModel() {
    private val _state = MutableStateFlow(
        PunchItemFormState(
            itemId = itemId,
            projectId = projectId,
            loaded = itemId == 0L,
            sessionPhotos = if (itemId == 0L) session.photos.toList() else emptyList(),
            status = PunchStatus.OPEN,
        ),
    )
    val state: StateFlow<PunchItemFormState> = _state
    private var autosaveJob: Job? = null
    private var photoJob: Job? = null
    private var updatesJob: Job? = null
    private var subsJob: Job? = null
    private var sessionAttached = false
    private var auditBaseline: PunchEditSnapshot? = null

    init {
        viewModelScope.launch {
            val trades = repository.getProjectTrades(projectId)
            val subs = repository.getProjectSubcontractors(projectId)
            val locations = ProjectLocations.recent(repository.getItems(projectId))
            _state.update { it.copy(availableTrades = trades, availableSubs = subs, projectLocations = locations) }
            if (itemId != 0L) {
                val item = repository.getItem(itemId)
                if (item == null) {
                    _state.update { it.copy(loaded = true, error = "Punch item not found") }
                } else if (item.deletedAt != null) {
                    _state.update { it.copy(loaded = true, error = "This item is in Recently Deleted") }
                } else {
                    val selectedTrades = repository.getItemTrades(item.id).ifEmpty { listOf(item.trade) }
                    val selectedSubs = repository.getItemSubcontractors(item.id).map { it.subcontractorName }
                    _state.value = _state.value.copy(
                        itemId = item.id,
                        projectId = item.projectId,
                        title = item.title,
                        location = item.location,
                        selectedTrades = selectedTrades,
                        selectedSubs = selectedSubs,
                        assignedSubs = repository.getItemSubcontractors(item.id),
                        priority = PunchPriority.fromStorage(item.priority),
                        status = PunchStatus.fromStorage(item.status),
                        dueDateEpochDay = item.dueDateEpochDay,
                        notes = item.notes,
                        createdAt = item.createdAt,
                        updatedAt = item.updatedAt,
                        photos = repository.getPhotosForItem(item.id),
                        updates = repository.getUpdatesWithPhotos(item.id),
                        loaded = true,
                    )
                    auditBaseline = snapshotOf(_state.value)
                    observePhotos(item.id)
                    observeUpdates(item.id)
                    observeSubs(item.id)
                }
            } else {
                refreshSessionPhotos()
            }
        }
    }

    fun update(transform: (PunchItemFormState) -> PunchItemFormState) {
        _state.update(transform)
        if (_state.value.itemId == 0L) session.dirtyDetails = hasEnteredDetails()
        scheduleAutosave()
    }

    fun photoFile(photo: PhotoEntity): File = photoStorage.photoFile(photo.projectId, photo.fileName)

    fun refreshSessionPhotos() {
        if (_state.value.itemId != 0L) return
        _state.update { it.copy(sessionPhotos = session.photos.toList()) }
    }

    fun hasUnsavedCreation(): Boolean {
        if (_state.value.itemId != 0L) return false
        return session.photos.isNotEmpty() || hasEnteredDetails()
    }

    fun discardCreation() {
        session.photos.clear()
        session.dirtyDetails = false
    }

    fun deleteSessionPhoto(id: String) {
        session.photos.removeAll { it.id == id }
        refreshSessionPhotos()
    }

    fun updateSessionPhotoMeta(id: String, tag: PhotoTag, caption: String) {
        session.photos.firstOrNull { it.id == id }?.let { photo ->
            photo.tag = tag
            photo.caption = caption.trim()
        }
        refreshSessionPhotos()
    }

    fun toggleTrade(name: String) {
        update { state ->
            val next = state.selectedTrades.toMutableList()
            if (!next.remove(name)) next += name
            state.copy(selectedTrades = next.ifEmpty { listOf("General") })
        }
    }

    fun toggleSub(name: String) {
        update { state ->
            val next = state.selectedSubs.toMutableList()
            if (!next.remove(name)) next += name
            state.copy(selectedSubs = next)
        }
    }

    fun addTrade(name: String) {
        viewModelScope.launch {
            val saved = repository.addProjectTrade(projectId, name)
            _state.update {
                it.copy(
                    availableTrades = (it.availableTrades + saved).distinct().sorted(),
                    selectedTrades = (it.selectedTrades + saved).distinct(),
                )
            }
            if (_state.value.itemId == 0L) session.dirtyDetails = true
            scheduleAutosave()
        }
    }

    fun addSub(name: String) {
        viewModelScope.launch {
            val saved = repository.addProjectSubcontractor(projectId, name)
            _state.update {
                it.copy(
                    availableSubs = (it.availableSubs + saved).distinct().sorted(),
                    selectedSubs = (it.selectedSubs + saved).distinct(),
                )
            }
            if (_state.value.itemId == 0L) session.dirtyDetails = true
            scheduleAutosave()
        }
    }

    fun setSubCompleted(name: String, completed: Boolean) {
        val itemId = _state.value.itemId
        if (itemId == 0L) return
        viewModelScope.launch {
            repository.setSubcontractorCompleted(itemId, name, completed)
            refreshItem(itemId)
        }
    }

    fun save(onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            try {
                autosaveJob?.cancel()
                val current = _state.value
                val toSave = current.copy(status = PunchItemEditorActions.statusForSave(current.itemId, current.status))
                if (toSave.title.isBlank() && toSave.status != PunchStatus.DRAFT) {
                    _state.update { it.copy(error = "Title is required") }
                    return@launch
                }
                val id = persist(toSave, recordAudit = true)
                session.photos.clear()
                session.dirtyDetails = false
                _state.update { it.copy(savedMessage = "Saved", error = null, sessionPhotos = emptyList()) }
                onSaved(id)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to save item") }
            }
        }
    }

    fun saveDraft(onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            try {
                autosaveJob?.cancel()
                val current = _state.value
                val draft = current.copy(title = current.title.trim(), status = PunchStatus.DRAFT)
                _state.update { it.copy(title = draft.title, status = PunchStatus.DRAFT) }
                val id = persist(draft, recordAudit = true)
                session.photos.clear()
                session.dirtyDetails = false
                onSaved(id)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to save draft") }
            }
        }
    }

    fun flushAutosave() {
        viewModelScope.launch {
            autosaveJob?.cancel()
            val current = _state.value
            if (current.itemId != 0L && (current.title.isNotBlank() || current.status == PunchStatus.DRAFT)) {
                try {
                    persist(current, recordAudit = true)
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun addUpdateNote() {
        val itemId = _state.value.itemId
        val note = _state.value.updateNote
        if (itemId == 0L || note.isBlank()) {
            _state.update { it.copy(error = "Save the item and enter a note first") }
            return
        }
        viewModelScope.launch {
            repository.addManualUpdate(itemId, note)
            _state.update { it.copy(updateNote = "", updates = repository.getUpdatesWithPhotos(itemId)) }
        }
    }

    fun updatePhotoMeta(photo: PhotoEntity, tag: PhotoTag, caption: String) {
        viewModelScope.launch {
            repository.updatePhoto(photo.copy(tag = tag.name, caption = caption.trim()))
            photo.punchItemId?.let { refreshPhotos(it) }
        }
    }

    fun deletePhoto(photoId: Long) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
            val itemId = _state.value.itemId
            if (itemId != 0L) refreshPhotos(itemId)
        }
    }

    fun deleteItem(onDeleted: () -> Unit) {
        val id = _state.value.itemId
        if (id == 0L) {
            discardCreation()
            onDeleted()
            return
        }
        viewModelScope.launch {
            val deleted = repository.deleteItem(id)
            if (deleted != null) {
                onItemSoftDeleted(deleted.id, deleted.itemNumber)
            }
            onDeleted()
        }
    }

    private fun hasEnteredDetails(): Boolean {
        val current = _state.value
        return current.title.isNotBlank() ||
            current.location.isNotBlank() ||
            current.notes.isNotBlank() ||
            current.selectedSubs.isNotEmpty() ||
            current.dueDateEpochDay != null ||
            current.selectedTrades != listOf("General") ||
            current.priority != PunchPriority.MEDIUM
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(400.milliseconds)
            val current = _state.value
            if (current.itemId != 0L && (current.title.isNotBlank() || current.status == PunchStatus.DRAFT)) {
                try {
                    persist(current, recordAudit = false)
                } catch (_: Throwable) {
                }
            }
        }
    }

    private suspend fun persist(current: PunchItemFormState, recordAudit: Boolean): Long {
        val id = if (current.itemId == 0L) {
            repository.createItem(
                projectId = projectId,
                title = current.title,
                location = current.location,
                trade = current.selectedTrades.firstOrNull() ?: "General",
                priority = current.priority,
                status = current.status,
                assignee = current.selectedSubs.firstOrNull().orEmpty(),
                dueDateEpochDay = current.dueDateEpochDay,
                notes = current.notes,
                trades = current.selectedTrades,
                subcontractors = current.selectedSubs,
            )
        } else {
            val existing = repository.getItem(current.itemId) ?: error("Punch item not found")
            repository.updateItem(
                existing.copy(
                    title = current.title,
                    location = current.location,
                    trade = current.selectedTrades.joinToString(", "),
                    priority = current.priority.name,
                    status = current.status.name,
                    assignee = current.selectedSubs.joinToString(", "),
                    dueDateEpochDay = current.dueDateEpochDay,
                    notes = current.notes,
                ),
                trades = current.selectedTrades,
                subcontractors = current.selectedSubs,
                recordAudit = recordAudit,
                auditFrom = if (recordAudit) auditBaseline else null,
            )
            current.itemId
        }
        attachSessionIfNeeded(id)
        val saved = repository.getItem(id)
        _state.update {
            it.copy(
                itemId = id,
                createdAt = saved?.createdAt ?: it.createdAt,
                updatedAt = saved?.updatedAt ?: it.updatedAt,
                assignedSubs = repository.getItemSubcontractors(id),
                status = saved?.let { item -> PunchStatus.fromStorage(item.status) } ?: it.status,
                error = null,
            )
        }
        if (recordAudit) {
            auditBaseline = snapshotOf(_state.value.copy(itemId = id))
        } else if (auditBaseline == null && current.itemId != 0L) {
            auditBaseline = snapshotOf(current)
        }
        if (photoJob == null) observePhotos(id)
        if (updatesJob == null) observeUpdates(id)
        if (subsJob == null) observeSubs(id)
        return id
    }

    private suspend fun attachSessionIfNeeded(itemId: Long) {
        if (sessionAttached) return
        if (session.projectId != projectId || session.photos.isEmpty()) return
        if (session.attachToItemId != null || session.rewalkUpdateForItemId != null) return
        session.photos.forEach { photo ->
            repository.attachSessionPhoto(projectId, itemId, photo, photo.tag)
        }
        session.photos.clear()
        sessionAttached = true
        _state.update { it.copy(sessionPhotos = emptyList()) }
        refreshPhotos(itemId)
    }

    private fun observePhotos(itemId: Long) {
        photoJob?.cancel()
        photoJob = viewModelScope.launch {
            repository.observePhotos(itemId).collect { photos ->
                _state.update { it.copy(photos = photos) }
            }
        }
    }

    private fun observeUpdates(itemId: Long) {
        updatesJob?.cancel()
        updatesJob = viewModelScope.launch {
            repository.observeUpdates(itemId).collect {
                _state.update { state -> state.copy(updates = repository.getUpdatesWithPhotos(itemId)) }
            }
        }
    }

    private fun observeSubs(itemId: Long) {
        subsJob?.cancel()
        subsJob = viewModelScope.launch {
            repository.observeItemSubcontractors(itemId).collect { subs ->
                _state.update { it.copy(assignedSubs = subs) }
            }
        }
    }

    private suspend fun refreshPhotos(itemId: Long) {
        _state.update { it.copy(photos = repository.getPhotosForItem(itemId)) }
    }

    private suspend fun refreshItem(itemId: Long) {
        val item = repository.getItem(itemId) ?: return
        _state.update {
            it.copy(
                status = PunchStatus.fromStorage(item.status),
                assignedSubs = repository.getItemSubcontractors(itemId),
                updates = repository.getUpdatesWithPhotos(itemId),
                updatedAt = item.updatedAt,
            )
        }
        auditBaseline = snapshotOf(_state.value)
    }

    private fun snapshotOf(state: PunchItemFormState): PunchEditSnapshot = PunchEditSnapshot(
        title = state.title,
        location = state.location,
        trades = state.selectedTrades,
        subcontractors = state.selectedSubs,
        priority = state.priority.name,
        status = state.status.name,
        dueDateEpochDay = state.dueDateEpochDay,
        notes = state.notes,
    )
}
