package com.fieldpunch.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PhotoMarkupUi(
    val image: ImageBitmap? = null,
    val annotations: List<MarkupAnnotation> = emptyList(),
    val tool: MarkupTool = MarkupTool.OVAL,
    val color: Int = MarkupColors.red,
    val textDraft: String = "Issue",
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
) : ViewModel() {
    private val _ui = MutableStateFlow(PhotoMarkupUi(sessionIndex = startIndex, savedPhoto = photoId != 0L))
    val ui: StateFlow<PhotoMarkupUi> = _ui
    private var originalFile: File? = null

    init {
        viewModelScope.launch { load() }
    }

    fun setTool(tool: MarkupTool) = _ui.update { it.copy(tool = tool) }
    fun setColor(color: Int) = _ui.update { it.copy(color = color) }
    fun setTextDraft(value: String) = _ui.update { it.copy(textDraft = value) }

    fun undo() {
        _ui.update { state ->
            if (state.annotations.isEmpty()) state else state.copy(annotations = state.annotations.dropLast(1))
        }
    }

    fun clear() = _ui.update { it.copy(annotations = emptyList()) }

    fun addAnnotation(annotation: MarkupAnnotation) {
        _ui.update { it.copy(annotations = it.annotations + annotation) }
    }

    fun addTextAt(x: Float, y: Float) {
        val text = _ui.value.textDraft.ifBlank { "Issue" }
        addAnnotation(MarkupAnnotation.TextCallout(_ui.value.color, x, y, text))
    }

    fun skipMarkup(onSessionFinished: () -> Unit, onSavedPhoto: () -> Unit) {
        persistCurrent(flatten = false, onSessionFinished, onSavedPhoto)
    }

    fun saveMarkup(onSessionFinished: () -> Unit, onSavedPhoto: () -> Unit) {
        persistCurrent(flatten = true, onSessionFinished, onSavedPhoto)
    }

    private fun persistCurrent(flatten: Boolean, onSessionFinished: () -> Unit, onSavedPhoto: () -> Unit) {
        viewModelScope.launch {
            try {
                val annotations = if (flatten) _ui.value.annotations else emptyList()
                if (photoId != 0L) {
                    repository.applyMarkup(photoId, annotations)
                    onSavedPhoto()
                    return@launch
                }
                val index = _ui.value.sessionIndex
                val photo = session.photos.getOrNull(index) ?: error("Photo missing from capture session")
                photo.markup = annotations
                if (annotations.isNotEmpty()) {
                    val flattened = photoStorage.newSessionFile()
                    PhotoMarkup.flattenToJpeg(photo.originalFile, flattened, annotations)
                    photo.displayFile = flattened
                } else {
                    photo.displayFile = photo.originalFile
                }
                if (index + 1 < session.photos.size) {
                    _ui.update { it.copy(sessionIndex = index + 1, annotations = emptyList()) }
                    load()
                } else {
                    onSessionFinished()
                }
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.message ?: "Unable to save markup") }
            }
        }
    }

    private suspend fun load() {
        if (photoId != 0L) {
            val photo = repository.getPhoto(photoId)
            if (photo == null) {
                _ui.update { it.copy(error = "Photo not found") }
                return
            }
            originalFile = repository.originalPhotoFile(photo)
            val bitmap = BitmapFactory.decodeFile(originalFile!!.absolutePath)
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
        val index = _ui.value.sessionIndex
        val photo = session.photos.getOrNull(index)
        if (photo == null) {
            _ui.update { it.copy(error = "No captured photo to mark up") }
            return
        }
        originalFile = photo.originalFile
        val bitmap = BitmapFactory.decodeFile(photo.originalFile.absolutePath)
        _ui.update {
            it.copy(
                image = bitmap?.asImageBitmap(),
                annotations = photo.markup,
                sessionCount = session.photos.size,
                sessionIndex = index,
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
    MarkupTool.TEXT -> null
}
