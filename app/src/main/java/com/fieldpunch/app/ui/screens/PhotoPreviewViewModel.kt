package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

data class PhotoPreviewState(
    val photo: PhotoEntity? = null,
    val file: File? = null,
    val missing: Boolean = false,
)

class PhotoPreviewViewModel(
    private val repository: FieldPunchRepository,
    private val photoId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(PhotoPreviewState())
    val state: StateFlow<PhotoPreviewState> = _state

    init {
        viewModelScope.launch {
            val photo = repository.getPhoto(photoId)
            if (photo == null) {
                _state.value = PhotoPreviewState(missing = true)
            } else {
                _state.value = PhotoPreviewState(
                    photo = photo,
                    file = repository.photoFile(photo.projectId, photo.fileName),
                )
            }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
            onDeleted()
        }
    }
}
