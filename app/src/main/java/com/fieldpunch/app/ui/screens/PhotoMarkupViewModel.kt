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
import com.fieldpunch.app.data.markup.MarkupAction
import com.fieldpunch.app.data.markup.MarkupDeleteHit
import com.fieldpunch.app.data.markup.MarkupEditor
import com.fieldpunch.app.data.markup.MarkupEraser
import com.fieldpunch.app.data.markup.MarkupFit
import com.fieldpunch.app.data.markup.MarkupFonts
import com.fieldpunch.app.data.markup.MarkupHandle
import com.fieldpunch.app.data.markup.MarkupHistory
import com.fieldpunch.app.data.markup.MarkupInteraction
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupShape
import com.fieldpunch.app.data.markup.MarkupStroke
import com.fieldpunch.app.data.markup.MarkupText
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.MarkupTools
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class PhotoMarkupUi(
    val image: ImageBitmap? = null,
    val annotations: List<MarkupAnnotation> = emptyList(),
    val tool: MarkupTool? = null,
    val optionsOpen: Boolean = false,
    val shape: MarkupShape = MarkupShape.CIRCLE,
    val color: Int = MarkupColors.red,
    val strokeWidth: Float = MarkupStroke.PRESETS[1].second,
    val eraserRadius: Float = MarkupEraser.DEFAULT_RADIUS,
    val selectedId: String? = null,
    val editingTextId: String? = null,
    val textDraft: String = "",
    val textScale: Float = 1.0f,
    val textFont: String = MarkupFonts.SANS,
    val textBold: Boolean = false,
    val textItalic: Boolean = false,
    val textUnderline: Boolean = false,
    val textBackground: Int = MarkupBackgrounds.darkTranslucent,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val dirty: Boolean = false,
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
    private val history = MarkupHistory()
    private var baseline: List<MarkupAnnotation> = emptyList()
    private var gestureBaseline: List<MarkupAnnotation>? = null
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

    fun toggleTool(tool: MarkupTool) {
        _ui.update { state ->
            val (nextTool, optionsOpen) = MarkupTools.toggle(state.tool, state.optionsOpen, tool)
            val leavingSelect = state.tool == MarkupTool.SELECT && nextTool != MarkupTool.SELECT
            state.copy(
                tool = nextTool,
                optionsOpen = optionsOpen,
                selectedId = if (nextTool == MarkupTool.SELECT) state.selectedId else null,
                editingTextId = if (leavingSelect || nextTool != MarkupTool.SELECT && nextTool != MarkupTool.TEXT) {
                    null
                } else {
                    state.editingTextId
                },
            )
        }
    }

    fun setEraserRadius(radius: Float) = _ui.update {
        it.copy(eraserRadius = radius.coerceIn(MarkupEraser.MIN_RADIUS, MarkupEraser.MAX_RADIUS))
    }

    fun setShape(shape: MarkupShape) = _ui.update { it.copy(shape = shape) }

    fun setColor(color: Int) {
        val state = _ui.value
        val selected = state.annotations.firstOrNull { it.id == state.selectedId }
        if (selected != null) {
            commit(MarkupEditor.replace(state.annotations, MarkupEditor.withColor(selected, color)), state.copy(color = color))
        } else {
            _ui.update { it.copy(color = color) }
        }
    }

    fun setStrokeWidth(strokeWidth: Float) {
        val state = _ui.value
        val selected = state.annotations.firstOrNull { it.id == state.selectedId }
        if (selected != null && selected !is MarkupAnnotation.TextCallout) {
            commit(
                MarkupEditor.replace(state.annotations, MarkupEditor.withStroke(selected, strokeWidth)),
                state.copy(strokeWidth = strokeWidth),
            )
        } else {
            _ui.update { it.copy(strokeWidth = strokeWidth) }
        }
    }

    fun setTextScale(scale: Float) {
        _ui.update { it.copy(textScale = scale) }
        updateSelectedText { it.copy(scale = scale) }
    }

    fun setTextFont(font: String) {
        val normalized = MarkupFonts.normalize(font)
        _ui.update { it.copy(textFont = normalized) }
        updateSelectedText { it.copy(font = normalized) }
    }

    fun setTextBackground(color: Int) {
        _ui.update { it.copy(textBackground = color) }
        updateSelectedText { it.copy(backgroundColor = color) }
    }

    fun toggleBold() {
        _ui.update { it.copy(textBold = !it.textBold) }
        updateSelectedText { it.copy(bold = !it.bold) }
    }

    fun toggleItalic() {
        _ui.update { it.copy(textItalic = !it.textItalic) }
        updateSelectedText { it.copy(italic = !it.italic) }
    }

    fun toggleUnderline() {
        _ui.update { it.copy(textUnderline = !it.textUnderline) }
        updateSelectedText { it.copy(underline = !it.underline) }
    }

    fun undo() {
        val restored = history.undo() ?: return
        publish(restored, selectedId = null, editingTextId = null)
    }

    fun redo() {
        val restored = history.redo() ?: return
        publish(restored, selectedId = null, editingTextId = null)
    }

    fun clearAll() {
        if (_ui.value.annotations.isEmpty()) return
        history.clearAll()
        publish(history.current, selectedId = null, editingTextId = null)
    }

    fun beginGesture() {
        gestureBaseline = _ui.value.annotations
    }

    fun restoreGesture() {
        val start = gestureBaseline ?: return
        _ui.update { it.copy(annotations = start, selectedId = null, dirty = start != baseline) }
    }

    fun endGesture() {
        val start = gestureBaseline
        gestureBaseline = null
        val current = _ui.value.annotations
        if (start != null && start != current) {
            history.commit(current)
            publish(current)
        }
    }

    fun addAnnotation(annotation: MarkupAnnotation) {
        val next = _ui.value.annotations + annotation
        history.commit(next)
        publish(next, selectedId = if (_ui.value.tool == MarkupTool.SELECT) annotation.id else null)
    }

    fun tapAt(x: Float, y: Float) {
        val state = _ui.value
        val imageWidth = state.image?.width?.toFloat() ?: 1000f
        val imageHeight = state.image?.height?.toFloat() ?: 1000f
        val selected = state.annotations.firstOrNull { it.id == state.selectedId }
        val canSelect = state.tool == MarkupTool.SELECT || state.editingTextId != null
        val handle = if (canSelect) {
            selected?.let {
                MarkupEditor.handleAt(it, x, y, imageWidth = imageWidth, imageHeight = imageHeight)
            }
        } else {
            null
        }
        val hit = MarkupEditor.hitTest(state.annotations, x, y, imageWidth = imageWidth, imageHeight = imageHeight)
        when (
            MarkupInteraction.action(
                state.tool,
                hit?.id,
                state.selectedId,
                handle,
                dragged = false,
                editingText = state.editingTextId != null,
            )
        ) {
            MarkupAction.ERASE -> eraseAt(x, y)
            MarkupAction.DELETE -> deleteSelected()
            MarkupAction.SELECT -> select(hit ?: selected)
            MarkupAction.EDIT_TEXT -> {
                val text = (hit as? MarkupAnnotation.TextCallout) ?: (selected as? MarkupAnnotation.TextCallout)
                if (text != null) startEditing(text) else select(hit ?: selected)
            }
            MarkupAction.PLACE_TEXT -> placeText(x, y)
            MarkupAction.DESELECT -> deselect()
            else -> Unit
        }
    }

    fun deleteIfHit(screenX: Float, screenY: Float, canvasWidth: Float, canvasHeight: Float, zoom: Float, panX: Float, panY: Float, touchRadiusPx: Float): Boolean {
        val state = _ui.value
        if (state.tool != MarkupTool.SELECT && state.editingTextId == null) return false
        val selected = state.annotations.firstOrNull { it.id == state.selectedId } ?: return false
        val imageWidth = state.image?.width?.toFloat() ?: 1000f
        val imageHeight = state.image?.height?.toFloat() ?: 1000f
        if (!MarkupDeleteHit.hitsScreen(
                selected,
                screenX,
                screenY,
                canvasWidth,
                canvasHeight,
                imageWidth,
                imageHeight,
                zoom,
                panX,
                panY,
                touchRadiusPx,
            )
        ) {
            return false
        }
        val rect = MarkupFit.fitCenter(canvasWidth, canvasHeight, imageWidth, imageHeight)
        val mapped = MarkupFit.toNormalizedThroughViewportUnclamped(
            screenX,
            screenY,
            rect,
            canvasWidth,
            canvasHeight,
            zoom,
            panX,
            panY,
        )
        val handle = mapped?.let {
            MarkupEditor.handleAt(selected, it.first, it.second, imageWidth = imageWidth, imageHeight = imageHeight)
        }
        if (MarkupDeleteHit.nearerHandle(
                selected,
                handle,
                screenX,
                screenY,
                canvasWidth,
                canvasHeight,
                imageWidth,
                imageHeight,
                zoom,
                panX,
                panY,
            )
        ) {
            return false
        }
        deleteSelected()
        return true
    }

    fun eraseAt(x: Float, y: Float) {
        val state = _ui.value
        val imageWidth = state.image?.width?.toFloat() ?: 1000f
        val imageHeight = state.image?.height?.toFloat() ?: 1000f
        val next = MarkupEditor.eraseAt(
            state.annotations,
            x,
            y,
            radius = state.eraserRadius,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
        )
        if (next != state.annotations) {
            _ui.update { it.copy(annotations = next, selectedId = null, dirty = next != baseline) }
        }
    }

    fun select(annotation: MarkupAnnotation?) {
        if (annotation == null) {
            deselect()
            return
        }
        if (annotation is MarkupAnnotation.TextCallout) {
            _ui.update {
                it.copy(
                    selectedId = annotation.id,
                    textScale = annotation.scale,
                    textFont = annotation.font,
                    textBold = annotation.bold,
                    textItalic = annotation.italic,
                    textUnderline = annotation.underline,
                    textBackground = annotation.backgroundColor,
                    color = annotation.color,
                    editingTextId = if (it.editingTextId == annotation.id) it.editingTextId else null,
                )
            }
        } else {
            if (_ui.value.editingTextId != null) commitTextEdit()
            _ui.update { it.copy(selectedId = annotation.id, editingTextId = null, color = annotation.color) }
        }
    }

    fun deselect() {
        if (_ui.value.editingTextId != null) commitTextEdit()
        _ui.update { it.copy(selectedId = null, editingTextId = null) }
    }

    fun placeText(x: Float, y: Float) {
        val state = _ui.value
        val annotation = MarkupAnnotation.TextCallout(
            color = state.color,
            x = x,
            y = y,
            text = "Text",
            scale = state.textScale,
            backgroundColor = state.textBackground,
            bold = state.textBold,
            italic = state.textItalic,
            underline = state.textUnderline,
            font = state.textFont,
        )
        history.commit(state.annotations + annotation)
        publish(
            history.current,
            selectedId = annotation.id,
            editingTextId = annotation.id,
            textDraft = "Text",
        )
    }

    fun updateTextDraft(text: String) {
        val editingId = _ui.value.editingTextId ?: return
        val current = _ui.value.annotations.firstOrNull { it.id == editingId } as? MarkupAnnotation.TextCallout ?: return
        val next = MarkupEditor.replace(_ui.value.annotations, current.copy(text = text.ifBlank { " " }))
        _ui.update { it.copy(annotations = next, textDraft = text, dirty = next != baseline) }
    }

    fun startEditing(annotation: MarkupAnnotation.TextCallout) {
        _ui.update {
            it.copy(
                editingTextId = annotation.id,
                textDraft = annotation.text,
                textScale = annotation.scale,
                textFont = annotation.font,
                textBold = annotation.bold,
                textItalic = annotation.italic,
                textUnderline = annotation.underline,
                textBackground = annotation.backgroundColor,
                selectedId = annotation.id,
                color = annotation.color,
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
        val current = _ui.value.annotations.firstOrNull { it.id == editingId } as? MarkupAnnotation.TextCallout
        if (current == null) {
            _ui.update { it.copy(editingTextId = null) }
            return
        }
        val next = MarkupEditor.replace(_ui.value.annotations, current.copy(text = text, scale = _ui.value.textScale))
        history.commit(next)
        publish(next, selectedId = editingId, editingTextId = null)
    }

    fun commitTextEdit() {
        val editingId = _ui.value.editingTextId ?: return
        commitTextEdit(_ui.value.textDraft)
    }

    fun increaseScale() = scaleSelected(1.15f)

    fun decreaseScale() = scaleSelected(0.87f)

    fun resizeSelected(handleX: Float, handleY: Float) {
        resizeSelectedHandle(MarkupHandle.BOTTOM_RIGHT, handleX, handleY)
    }

    fun resizeSelectedHandle(handle: MarkupHandle, handleX: Float, handleY: Float) {
        val selectedId = _ui.value.selectedId ?: return
        val current = _ui.value.annotations.firstOrNull { it.id == selectedId } ?: return
        val imageWidth = _ui.value.image?.width?.toFloat() ?: 1000f
        val imageHeight = _ui.value.image?.height?.toFloat() ?: 1000f
        val next = MarkupEditor.replace(
            _ui.value.annotations,
            MarkupEditor.resizeHandle(current, handle, handleX, handleY, imageWidth, imageHeight),
        )
        _ui.update { it.copy(annotations = next, dirty = next != baseline) }
    }

    fun moveSelected(dx: Float, dy: Float) {
        val selectedId = _ui.value.selectedId ?: return
        val current = _ui.value.annotations.firstOrNull { it.id == selectedId } ?: return
        val next = MarkupEditor.replace(_ui.value.annotations, MarkupEditor.move(current, dx, dy))
        _ui.update { it.copy(annotations = next, dirty = next != baseline) }
    }

    fun deleteSelected() {
        val selectedId = _ui.value.selectedId ?: return
        val next = MarkupEditor.delete(_ui.value.annotations, selectedId)
        history.commit(next)
        publish(next, selectedId = null, editingTextId = null)
    }

    fun hasUnsavedChanges(): Boolean = _ui.value.annotations != baseline || _ui.value.editingTextId != null

    fun saveMarkup(onDone: () -> Unit) {
        persistCurrent(onDone)
    }

    private fun scaleSelected(factor: Float) {
        val selectedId = _ui.value.selectedId ?: return
        val current = _ui.value.annotations.firstOrNull { it.id == selectedId } ?: return
        val updated = MarkupEditor.scale(current, factor)
        val next = MarkupEditor.replace(_ui.value.annotations, updated)
        history.commit(next)
        publish(
            next,
            selectedId = selectedId,
            textScale = (updated as? MarkupAnnotation.TextCallout)?.scale ?: _ui.value.textScale,
        )
    }

    private fun updateSelectedText(transform: (MarkupAnnotation.TextCallout) -> MarkupAnnotation.TextCallout) {
        val selectedId = _ui.value.selectedId ?: return
        val current = _ui.value.annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.TextCallout ?: return
        val next = MarkupEditor.replace(_ui.value.annotations, transform(current))
        history.commit(next)
        publish(next, selectedId = selectedId)
    }

    private fun commit(next: List<MarkupAnnotation>, state: PhotoMarkupUi) {
        history.commit(next)
        _ui.value = state.copy(
            annotations = next,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            dirty = next != baseline,
        )
    }

    private fun publish(
        annotations: List<MarkupAnnotation>,
        selectedId: String? = _ui.value.selectedId,
        editingTextId: String? = _ui.value.editingTextId,
        textDraft: String = _ui.value.textDraft,
        textScale: Float = _ui.value.textScale,
    ) {
        _ui.update {
            it.copy(
                annotations = annotations,
                selectedId = selectedId,
                editingTextId = editingTextId,
                textDraft = textDraft,
                textScale = textScale,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                dirty = annotations != baseline,
            )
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
            val annotations = PhotoMarkup.decode(photo.markupJson)
            baseline = annotations
            history.reset(annotations)
            _ui.update {
                it.copy(
                    image = bitmap?.asImageBitmap(),
                    annotations = annotations,
                    sessionCount = 1,
                    savedPhoto = true,
                    dirty = false,
                    canUndo = false,
                    canRedo = false,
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
        baseline = photo.markup
        history.reset(photo.markup)
        _ui.update {
            it.copy(
                image = bitmap?.asImageBitmap(),
                annotations = photo.markup,
                sessionCount = session.photos.size,
                dirty = false,
                canUndo = false,
                canRedo = false,
            )
        }
    }
}

fun markupFromDrag(
    tool: MarkupTool?,
    shape: MarkupShape,
    color: Int,
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    freehand: List<MarkupPoint>,
    strokeWidth: Float = MarkupStroke.DEFAULT,
): MarkupAnnotation? = when (tool) {
    MarkupTool.SHAPES -> when (shape) {
        MarkupShape.CIRCLE -> MarkupAnnotation.Oval(
            color,
            min(startX, endX),
            min(startY, endY),
            max(startX, endX),
            max(startY, endY),
            strokeWidth,
        )
        MarkupShape.RECTANGLE -> MarkupAnnotation.Rect(
            color,
            min(startX, endX),
            min(startY, endY),
            max(startX, endX),
            max(startY, endY),
            strokeWidth,
        )
        MarkupShape.TRIANGLE -> MarkupAnnotation.Triangle(
            color,
            min(startX, endX),
            min(startY, endY),
            max(startX, endX),
            max(startY, endY),
            strokeWidth,
        )
        MarkupShape.CLOUD -> MarkupAnnotation.Cloud(
            color,
            min(startX, endX),
            min(startY, endY),
            max(startX, endX),
            max(startY, endY),
            strokeWidth,
        )
        MarkupShape.ARROW -> MarkupAnnotation.Arrow(color, startX, startY, endX, endY, strokeWidth)
    }
    MarkupTool.DRAW -> if (freehand.size >= 2) MarkupAnnotation.Freehand(color, freehand, strokeWidth) else null
    else -> null
}
