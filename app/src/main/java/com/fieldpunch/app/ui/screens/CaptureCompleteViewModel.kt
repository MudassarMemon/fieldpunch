package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CaptureCompleteUi(
    val photoCount: Int = 0,
    val attachToItemId: Long? = null,
    val rewalkItemId: Long? = null,
    val note: String = "",
    val error: String? = null,
    val saving: Boolean = false,
)

class CaptureCompleteViewModel(
    private val repository: FieldPunchRepository,
    private val session: CaptureSessionStore,
    private val walkPhotoIdsToClear: List<Long>,
) : ViewModel() {
    private val _ui = MutableStateFlow(
        CaptureCompleteUi(
            photoCount = session.photos.size,
            attachToItemId = session.attachToItemId,
            rewalkItemId = session.rewalkUpdateForItemId,
        ),
    )
    val ui: StateFlow<CaptureCompleteUi> = _ui

    fun setNote(value: String) = _ui.update { it.copy(note = value, error = null) }

    fun saveDraft(onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            try {
                val id = repository.createDraftFromPhotos(session.projectId, session.photos.toList())
                clearWalkSources()
                session.photos.clear()
                onSaved(id)
            } catch (t: Throwable) {
                _ui.update { it.copy(saving = false, error = t.message ?: "Unable to save draft") }
            }
        }
    }

    fun attachToExisting(onSaved: (Long) -> Unit) {
        val itemId = session.attachToItemId ?: return
        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            try {
                session.photos.forEach { photo ->
                    repository.attachSessionPhoto(session.projectId, itemId, photo, PhotoTag.ISSUE)
                }
                session.photos.clear()
                onSaved(itemId)
            } catch (t: Throwable) {
                _ui.update { it.copy(saving = false, error = t.message ?: "Unable to attach photos") }
            }
        }
    }

    fun saveRewalk(onSaved: (Long) -> Unit) {
        val itemId = session.rewalkUpdateForItemId ?: return
        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            try {
                repository.addManualUpdate(
                    punchItemId = itemId,
                    body = _ui.value.note.ifBlank { "Re-walk photos attached" },
                    sessionPhotos = session.photos.toList(),
                    rewalk = true,
                )
                session.photos.clear()
                onSaved(itemId)
            } catch (t: Throwable) {
                _ui.update { it.copy(saving = false, error = t.message ?: "Unable to save re-walk update") }
            }
        }
    }

    private suspend fun clearWalkSources() {
        walkPhotoIdsToClear.forEach { repository.deletePhoto(it) }
    }
}
