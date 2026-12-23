package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.ConstructionTrades
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PunchItemFormState(
    val itemId: Long = 0,
    val projectId: Long = 0,
    val title: String = "",
    val location: String = "",
    val trade: String = "General",
    val customTrade: String = "",
    val useCustomTrade: Boolean = false,
    val priority: PunchPriority = PunchPriority.MEDIUM,
    val status: PunchStatus = PunchStatus.OPEN,
    val assignee: String = "",
    val dueDateEpochDay: Long? = null,
    val notes: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val photos: List<PhotoEntity> = emptyList(),
    val pendingTag: PhotoTag = PhotoTag.ISSUE,
    val pendingCaption: String = "",
    val loaded: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
)

class PunchItemEditViewModel(
    private val repository: FieldPunchRepository,
    private val photoStorage: PhotoStorage,
    private val projectId: Long,
    itemId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(
        PunchItemFormState(itemId = itemId, projectId = projectId, loaded = itemId == 0L),
    )
    val state: StateFlow<PunchItemFormState> = _state
    private var autosaveJob: Job? = null
    private var photoJob: Job? = null

    init {
        if (itemId != 0L) {
            viewModelScope.launch {
                val item = repository.getItem(itemId)
                if (item == null) {
                    _state.update { it.copy(loaded = true, error = "Punch item not found") }
                } else {
                    val custom = item.trade !in ConstructionTrades.seeded
                    _state.value = PunchItemFormState(
                        itemId = item.id,
                        projectId = item.projectId,
                        title = item.title,
                        location = item.location,
                        trade = if (custom) "General" else item.trade,
                        customTrade = if (custom) item.trade else "",
                        useCustomTrade = custom,
                        priority = PunchPriority.fromStorage(item.priority),
                        status = PunchStatus.fromStorage(item.status),
                        assignee = item.assignee,
                        dueDateEpochDay = item.dueDateEpochDay,
                        notes = item.notes,
                        createdAt = item.createdAt,
                        updatedAt = item.updatedAt,
                        photos = repository.getPhotosForItem(item.id),
                        loaded = true,
                    )
                    observePhotos(item.id)
                }
            }
        }
    }

    fun update(transform: (PunchItemFormState) -> PunchItemFormState) {
        _state.update(transform)
        scheduleAutosave()
    }

    fun photoFile(photo: PhotoEntity): File = photoStorage.photoFile(photo.projectId, photo.fileName)

    fun cameraCaptureFile(): File = photoStorage.newCameraCaptureFile()

    suspend fun ensureItemSaved(): Long {
        val current = _state.value
        if (current.title.isBlank()) {
            _state.update { it.copy(error = "Title is required before saving or attaching photos") }
            error("Title is required")
        }
        return persist(current)
    }

    fun save(onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            try {
                val id = ensureItemSaved()
                _state.update { it.copy(savedMessage = "Saved", error = null) }
                onSaved(id)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to save item") }
            }
        }
    }

    fun flushAutosave() {
        viewModelScope.launch {
            val current = _state.value
            if (current.title.isNotBlank()) {
                runCatching { persist(current) }
            }
        }
    }

    fun addCapturedPhoto(file: File) {
        viewModelScope.launch {
            try {
                val itemId = ensureItemSaved()
                val current = _state.value
                repository.addPhotoFromFile(projectId, itemId, file, current.pendingTag, current.pendingCaption)
                file.delete()
                refreshPhotos(itemId)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to attach camera photo") }
            }
        }
    }

    fun addGalleryPhotos(uris: List<Uri>) {
        viewModelScope.launch {
            try {
                val itemId = ensureItemSaved()
                val current = _state.value
                uris.forEach { uri ->
                    repository.addPhotoFromUri(projectId, itemId, uri, current.pendingTag, current.pendingCaption)
                }
                refreshPhotos(itemId)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to attach gallery photos") }
            }
        }
    }

    fun updatePhotoMeta(photo: PhotoEntity, tag: PhotoTag, caption: String) {
        viewModelScope.launch {
            repository.updatePhoto(photo.copy(tag = tag.name, caption = caption.trim()))
            refreshPhotos(photo.punchItemId)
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
            onDeleted()
            return
        }
        viewModelScope.launch {
            repository.deleteItem(id)
            onDeleted()
        }
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(400)
            val current = _state.value
            if (current.itemId != 0L && current.title.isNotBlank()) {
                runCatching { persist(current) }
            }
        }
    }

    private suspend fun persist(current: PunchItemFormState): Long {
        val trade = if (current.useCustomTrade) current.customTrade.trim().ifBlank { "General" } else current.trade
        val id = if (current.itemId == 0L) {
            repository.createItem(
                projectId = projectId,
                title = current.title,
                location = current.location,
                trade = trade,
                priority = current.priority,
                status = current.status,
                assignee = current.assignee,
                dueDateEpochDay = current.dueDateEpochDay,
                notes = current.notes,
            )
        } else {
            val existing = repository.getItem(current.itemId) ?: error("Punch item not found")
            repository.updateItem(
                existing.copy(
                    title = current.title,
                    location = current.location,
                    trade = trade,
                    priority = current.priority.name,
                    status = current.status.name,
                    assignee = current.assignee,
                    dueDateEpochDay = current.dueDateEpochDay,
                    notes = current.notes,
                ),
            )
            current.itemId
        }
        val saved = repository.getItem(id)
        _state.update {
            it.copy(
                itemId = id,
                createdAt = saved?.createdAt ?: it.createdAt,
                updatedAt = saved?.updatedAt ?: it.updatedAt,
                error = null,
            )
        }
        if (photoJob == null) observePhotos(id)
        return id
    }

    private fun observePhotos(itemId: Long) {
        photoJob?.cancel()
        photoJob = viewModelScope.launch {
            repository.observePhotos(itemId).collect { photos ->
                _state.update { it.copy(photos = photos) }
            }
        }
    }

    private suspend fun refreshPhotos(itemId: Long) {
        _state.update { it.copy(photos = repository.getPhotosForItem(itemId)) }
    }
}
