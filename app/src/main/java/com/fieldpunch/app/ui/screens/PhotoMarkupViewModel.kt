package com.fieldpunch.app.ui.screens

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.files.PhotoProcessor
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.markup.MarkupEditor
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PhotoMarkupUi(
    val image: ImageBitmap? = null,
    val annotations: List<MarkupAnnotation> = emptyList(),
    val tool: MarkupTool = MarkupTool.FREEHAND,
    val color: Int = MarkupColors.red,
    val selectedId: String? = null,
    val editingTextId: String? = null,
    val textDraft: String = "",
    val textScale: Float = 1.0f,
    val sessionIndex: Int = 0,
    val sessionCount: Int = 0,
    val savedPhoto: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
)

class PhotoMarkupViewModel(
    private val repository: FieldPunchRepository,
    private val photoStorage: PhotoStorage,
    private val session: CaptureSessionStore,
    private val photoId: Long,
    startIndex: Int,
    private val sessionPhotoId: String = "",
) : ViewModel() {
    private val _ui = MutableStateFlow(
        PhotoMarkupUi(
            sessionIndex = startIndex,
            savedPhoto = photoId != 0L,
        ),
    )
    val ui: StateFlow<PhotoMarkupUi> = _ui

    init {
        viewModelScope.launch { load() }
    }

    fun setTool(tool: MarkupTool) = _ui.update { it.copy(tool = tool, selectedId = if (tool == MarkupTool.SELECT) it.selectedId else null) }
    fun setColor(color: Int) = _ui.update { it.copy(color = color) }

    fun undo() {
        _ui.update { state ->
            if (state.annotations.isEmpty()) state else state.copy(annotations = state.annotations.dropLast(1), selectedId = null)
        }
    }

    fun clear() = _ui.update { it.copy(annotations = emptyList(), selectedId = null, editingTextId = null) }

    fun addAnnotation(annotation: MarkupAnnotation) {
        _ui.update { it.copy(annotations = it.annotations + annotation, selectedId = annotation.id) }
    }

    fun tapAt(x: Float, y: Float) {
        val state = _ui.value
        val hit = MarkupEditor.hitTest(state.annotations, x, y)
        if (hit != null) {
            _ui.update { it.copy(selectedId = hit.id, editingTextId = null) }
            return
        }
        if (state.tool == MarkupTool.TEXT) {
            val annotation = MarkupAnnotation.TextCallout(state.color, x, y, "Text", scale = 1.0f)
            _ui.update {
                it.copy(
                    annotations = it.annotations + annotation,
                    selectedId = annotation.id,
                    editingTextId = annotation.id,
                    textDraft = "Text",
                    textScale = 1.0f,
                    tool = MarkupTool.SELECT,
                )
            }
        } else {
            _ui.update { it.copy(selectedId = null, editingTextId = null) }
        }
    }

    fun startEditing(annotation: MarkupAnnotation.TextCallout) {
        _ui.update {
            it.copy(
                editingTextId = annotation.id,
                textDraft = annotation.text,
                textScale = annotation.scale,
                selectedId = annotation.id,
            )
        }
    }

    fun cancelTextEdit() {
        _ui.update { it.copy(editingTextId = null) }
    }

    fun commitTextEdit(newText: String) {
        val editingId = _ui.value.editingTextId ?: return
        val text = newText.ifBlank { "Text" }
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == editingId } as? MarkupAnnotation.TextCallout
                ?: return@update state.copy(editingTextId = null)
            state.copy(
                annotations = MarkupEditor.replace(state.annotations, current.copy(text = text, scale = state.textScale)),
                editingTextId = null,
            )
        }
    }

    fun increaseScale() {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.TextCallout
                ?: return@update state
            val newScale = (current.scale + 0.2f).coerceAtMost(2.5f)
            state.copy(
                textScale = newScale,
                annotations = MarkupEditor.replace(state.annotations, current.copy(scale = newScale)),
            )
        }
    }

    fun decreaseScale() {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.TextCallout
                ?: return@update state
            val newScale = (current.scale - 0.2f).coerceAtLeast(0.6f)
            state.copy(
                textScale = newScale,
                annotations = MarkupEditor.replace(state.annotations, current.copy(scale = newScale)),
            )
        }
    }

    fun moveSelected(dx: Float, dy: Float) {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } ?: return@update state
            state.copy(annotations = MarkupEditor.replace(state.annotations, MarkupEditor.move(current, dx, dy)))
        }
    }

    fun deleteSelected() {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update {
            it.copy(
                annotations = MarkupEditor.delete(it.annotations, selectedId),
                selectedId = null,
                editingTextId = null,
            )
        }
    }

    fun commitTextEdit() {
        val editingId = _ui.value.editingTextId ?: return
        val text = _ui.value.textDraft.ifBlank { "Text" }
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == editingId } as? MarkupAnnotation.TextCallout
                ?: return@update state.copy(editingTextId = null)
            state.copy(
                annotations = MarkupEditor.replace(state.annotations, current.copy(text = text)),
                editingTextId = null,
            )
        }
    }

    fun saveMarkup(onDone: () -> Unit) {
        persistCurrent(onDone)
    }

    private fun persistCurrent(onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                commitTextEdit()
                val annotations = _ui.value.annotations
                if (photoId != 0L) {
                    repository.applyMarkup(photoId, annotations)
                    onDone()
                    return@launch
                }
                val photo = currentSessionPhoto() ?: error("Photo missing from capture session")
                photo.markup = annotations
                if (annotations.isNotEmpty()) {
                    val flattened = photoStorage.newSessionFile()
                    PhotoMarkup.flattenToJpeg(photo.originalFile, flattened, annotations)
                    photo.displayFile = flattened
                } else {
                    photo.displayFile = photo.originalFile
                }
                onDone()
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.message ?: "Unable to save markup") }
            }
        }
    }

    private fun currentSessionPhoto() =
        if (sessionPhotoId.isNotBlank()) {
            session.photos.firstOrNull { it.id == sessionPhotoId }
        } else {
            session.photos.getOrNull(_ui.value.sessionIndex)
        }

    private suspend fun load() {
        if (photoId != 0L) {
            val photo = repository.getPhoto(photoId)
            if (photo == null) {
                _ui.update { it.copy(error = "Photo not found") }
                return
            }
            val original = repository.originalPhotoFile(photo)
            val bitmap = withContext(Dispatchers.IO) {
                PhotoProcessor.decodeSampled(original, PhotoProcessor.MAX_EDGE_PX)
            }
            _ui.update {
                it.copy(
                    image = bitmap?.asImageBitmap(),
                    annotations = PhotoMarkup.decode(photo.markupJson),
                    sessionCount = 1,
                    savedPhoto = true,
                )
            }
            return
        }
        val photo = currentSessionPhoto()
        if (photo == null) {
            _ui.update { it.copy(error = "No captured photo to mark up") }
            return
        }
        val bitmap = withContext(Dispatchers.IO) {
            PhotoProcessor.decodeSampled(photo.originalFile, PhotoProcessor.MAX_EDGE_PX)
        }
        _ui.update {
            it.copy(
                image = bitmap?.asImageBitmap(),
                annotations = photo.markup,
                sessionCount = session.photos.size,
            )
        }
    }
}

fun markupFromDrag(
    tool: MarkupTool,
    color: Int,
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    freehand: List<MarkupPoint>,
): MarkupAnnotation? = when (tool) {
    MarkupTool.OVAL -> MarkupAnnotation.Oval(
        color,
        minOf(startX, endX),
        minOf(startY, endY),
        maxOf(startX, endX),
        maxOf(startY, endY),
    )
    MarkupTool.ARROW -> MarkupAnnotation.Arrow(color, startX, startY, endX, endY)
    MarkupTool.FREEHAND -> if (freehand.size >= 2) MarkupAnnotation.Freehand(color, freehand) else null
    MarkupTool.TEXT, MarkupTool.SELECT -> null
}
