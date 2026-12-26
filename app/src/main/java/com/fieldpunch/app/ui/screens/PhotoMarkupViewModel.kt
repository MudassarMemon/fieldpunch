package com.fieldpunch.app.ui.screens

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.files.PhotoProcessor
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupBackgrounds
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.markup.MarkupEditor
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupStroke
import com.fieldpunch.app.data.markup.MarkupText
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
    val strokeWidth: Float = MarkupStroke.PRESETS[1].second,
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
    fun setColor(color: Int) {
        _ui.update { state ->
            val selected = state.annotations.firstOrNull { it.id == state.selectedId }
            if (selected != null) {
                state.copy(
                    color = color,
                    annotations = MarkupEditor.replace(state.annotations, MarkupEditor.withColor(selected, color)),
                )
            } else {
                state.copy(color = color)
            }
        }
    }

    fun setStrokeWidth(strokeWidth: Float) {
        _ui.update { state ->
            val selected = state.annotations.firstOrNull { it.id == state.selectedId }
            if (selected != null && selected !is MarkupAnnotation.TextCallout) {
                state.copy(
                    strokeWidth = strokeWidth,
                    annotations = MarkupEditor.replace(state.annotations, MarkupEditor.withStroke(selected, strokeWidth)),
                )
            } else {
                state.copy(strokeWidth = strokeWidth)
            }
        }
    }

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
        val imageWidth = state.image?.width?.toFloat() ?: 1000f
        val imageHeight = state.image?.height?.toFloat() ?: 1000f
        val hit = MarkupEditor.hitTest(state.annotations, x, y, imageWidth = imageWidth, imageHeight = imageHeight)
        if (hit != null) {
            _ui.update { it.copy(selectedId = hit.id, editingTextId = null) }
            return
        }
        if (state.tool == MarkupTool.TEXT) {
            val annotation = MarkupAnnotation.TextCallout(
                color = MarkupColors.white,
                x = x,
                y = y,
                text = "Text",
                scale = 1.0f,
                backgroundColor = MarkupBackgrounds.darkTranslucent,
            )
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

    fun startEditingSelected() {
        val selected = _ui.value.annotations.firstOrNull { it.id == _ui.value.selectedId } as? MarkupAnnotation.TextCallout
            ?: return
        startEditing(selected)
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

    fun increaseScale() = nudgeScale(grow = true)

    fun decreaseScale() = nudgeScale(grow = false)

    fun setTextBackground(color: Int) = updateSelectedText { it.copy(backgroundColor = color) }

    fun toggleBold() = updateSelectedText { it.copy(bold = !it.bold) }

    fun toggleItalic() = updateSelectedText { it.copy(italic = !it.italic) }

    fun toggleUnderline() = updateSelectedText { it.copy(underline = !it.underline) }

    fun growSelectedCircle() = scaleSelectedCircle(1.15f)

    fun shrinkSelectedCircle() = scaleSelectedCircle(0.87f)

    fun resizeSelectedCircle(handleX: Float, handleY: Float) {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.Oval
                ?: return@update state
            state.copy(annotations = MarkupEditor.replace(state.annotations, MarkupEditor.resizeOval(current, handleX, handleY)))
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

    private fun nudgeScale(grow: Boolean) {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.TextCallout
                ?: return@update state
            val newScale = MarkupText.nextScale(current.scale, grow)
            state.copy(
                textScale = newScale,
                annotations = MarkupEditor.replace(state.annotations, current.copy(scale = newScale)),
            )
        }
    }

    private fun updateSelectedText(transform: (MarkupAnnotation.TextCallout) -> MarkupAnnotation.TextCallout) {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.TextCallout
                ?: return@update state
            state.copy(annotations = MarkupEditor.replace(state.annotations, transform(current)))
        }
    }

    private fun scaleSelectedCircle(factor: Float) {
        val selectedId = _ui.value.selectedId ?: return
        _ui.update { state ->
            val current = state.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.Oval
                ?: return@update state
            state.copy(annotations = MarkupEditor.replace(state.annotations, MarkupEditor.scaleOval(current, factor)))
        }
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
    strokeWidth: Float = MarkupStroke.DEFAULT,
): MarkupAnnotation? = when (tool) {
    MarkupTool.OVAL -> MarkupAnnotation.Oval(
        color,
        minOf(startX, endX),
        minOf(startY, endY),
        maxOf(startX, endX),
        maxOf(startY, endY),
        strokeWidth,
    )
    MarkupTool.ARROW -> MarkupAnnotation.Arrow(color, startX, startY, endX, endY, strokeWidth)
    MarkupTool.FREEHAND -> if (freehand.size >= 2) MarkupAnnotation.Freehand(color, freehand, strokeWidth) else null
    MarkupTool.TEXT, MarkupTool.SELECT -> null
}
