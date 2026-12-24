package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WalkPhotosUi(
    val photos: List<PhotoEntity> = emptyList(),
    val items: List<PunchItemEntity> = emptyList(),
    val selected: Set<Long> = emptySet(),
    val error: String? = null,
)

class WalkPhotosViewModel(
    private val repository: FieldPunchRepository,
    private val projectId: Long,
) : ViewModel() {
    private val selected = MutableStateFlow<Set<Long>>(emptySet())
    private val error = MutableStateFlow<String?>(null)

    val ui: StateFlow<WalkPhotosUi> = combine(
        repository.observeWalkPhotos(projectId),
        repository.observeItems(projectId),
        selected,
        error,
    ) { photos, items, selectedIds, err ->
        WalkPhotosUi(photos, items, selectedIds, err)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalkPhotosUi())

    fun toggle(photoId: Long) {
        selected.value = selected.value.toMutableSet().also { set ->
            if (!set.add(photoId)) set.remove(photoId)
        }
    }

    fun photoFile(photo: PhotoEntity) = repository.photoFile(photo.projectId, photo.fileName)

    fun selectedIds(): List<Long> = selected.value.toList()

    fun attachToItem(itemId: Long, onDone: () -> Unit) {
        val ids = selectedIds()
        if (ids.isEmpty()) {
            error.value = "Select one or more walk photos first"
            return
        }
        viewModelScope.launch {
            try {
                repository.attachWalkPhotosToItem(ids, itemId)
                selected.value = emptySet()
                onDone()
            } catch (t: Throwable) {
                error.value = t.message ?: "Unable to attach walk photos"
            }
        }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            selected.value.forEach { repository.deletePhoto(it) }
            selected.value = emptySet()
        }
    }
}
