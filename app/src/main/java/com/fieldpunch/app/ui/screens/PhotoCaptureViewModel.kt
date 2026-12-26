package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.capture.FieldMetadataCapture
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.files.PhotoExif
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PhotoStamp
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PhotoCaptureUi(
    val projectId: Long = 0,
    val photos: List<SessionPhoto> = emptyList(),
    val hudLines: List<String> = emptyList(),
    val error: String? = null,
    val saving: Boolean = false,
    val attachToItemId: Long? = null,
    val rewalkItemId: Long? = null,
)

class PhotoCaptureViewModel(
    private val repository: FieldPunchRepository,
    private val photoStorage: PhotoStorage,
    private val session: CaptureSessionStore,
    private val metadataCapture: FieldMetadataCapture,
    private val projectId: Long,
    attachToItemId: Long?,
    rewalkUpdateForItemId: Long?,
) : ViewModel() {
    private val _ui = MutableStateFlow(
        PhotoCaptureUi(
            projectId = projectId,
            photos = session.photos.toList(),
            attachToItemId = attachToItemId,
            rewalkItemId = rewalkUpdateForItemId,
        ),
    )
    val ui: StateFlow<PhotoCaptureUi> = _ui

    init {
        if (session.projectId != projectId) {
            session.reset(projectId, attachToItemId, rewalkUpdateForItemId)
        } else {
            session.attachToItemId = attachToItemId
            session.rewalkUpdateForItemId = rewalkUpdateForItemId
        }
        metadataCapture.start()
        refreshHud()
        publish()
    }

    fun cameraCaptureFile(): File = photoStorage.newCameraCaptureFile()

    fun refreshHud() {
        val snap = metadataCapture.snapshot()
        _ui.update { it.copy(hudLines = PhotoStamp.hudLines(snap)) }
    }

    fun addCapturedPhoto(file: File) {
        viewModelScope.launch {
            try {
                val metadata = metadataCapture.snapshot()
                val processed = photoStorage.importSessionFromFile(file, metadata)
                file.delete()
                session.add(
                    SessionPhoto(
                        originalFile = processed,
                        displayFile = processed,
                        metadata = metadata,
                    ),
                )
                publish()
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.message ?: "Unable to keep captured photo") }
            }
        }
    }

    fun addGalleryPhotos(uris: List<Uri>) {
        viewModelScope.launch {
            try {
                uris.forEach { uri ->
                    val temp = photoStorage.copyUriToCache(uri)
                    try {
                        val metadata = PhotoExif.metadataFromFile(temp, fallback = metadataCapture.snapshot())
                        val processed = photoStorage.importSessionFromFile(temp, metadata)
                        session.add(
                            SessionPhoto(
                                originalFile = processed,
                                displayFile = processed,
                                metadata = metadata,
                            ),
                        )
                    } finally {
                        temp.delete()
                    }
                }
                publish()
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.message ?: "Unable to import gallery photos") }
            }
        }
    }

    fun refreshPhotos() {
        publish()
    }

    fun removePhoto(id: String) {
        val removed = session.remove(id) ?: return
        removed.originalFile.delete()
        if (removed.displayFile.absolutePath != removed.originalFile.absolutePath) {
            removed.displayFile.delete()
        }
        publish()
    }

    fun hasUnsavedCreation(): Boolean = session.hasUnsavedCreation()

    fun discardSession() {
        session.photos.clear()
        session.dirtyDetails = false
    }

    fun saveDraft(onSaved: () -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            try {
                val attachId = session.attachToItemId
                val rewalkId = session.rewalkUpdateForItemId
                when {
                    attachId != null -> {
                        session.photos.forEach { photo ->
                            repository.attachSessionPhoto(projectId, attachId, photo)
                        }
                    }
                    rewalkId != null -> {
                        if (session.photos.isNotEmpty()) {
                            repository.addManualUpdate(
                                punchItemId = rewalkId,
                                body = "Re-walk photos attached",
                                sessionPhotos = session.photos.toList(),
                                rewalk = true,
                            )
                        }
                    }
                    session.photos.isNotEmpty() -> {
                        repository.createDraftFromPhotos(projectId, session.photos.toList())
                    }
                }
                session.photos.clear()
                session.dirtyDetails = false
                onSaved()
            } catch (t: Throwable) {
                _ui.update { it.copy(saving = false, error = t.message ?: "Unable to save draft") }
            }
        }
    }

    fun finishCapture(onNewItem: () -> Unit, onAttached: (Long) -> Unit) {
        val attachId = session.attachToItemId
        val rewalkId = session.rewalkUpdateForItemId
        when {
            attachId != null -> viewModelScope.launch {
                _ui.update { it.copy(saving = true, error = null) }
                try {
                    session.photos.forEach { photo ->
                        repository.attachSessionPhoto(projectId, attachId, photo)
                    }
                    session.photos.clear()
                    onAttached(attachId)
                } catch (t: Throwable) {
                    _ui.update { it.copy(saving = false, error = t.message ?: "Unable to attach photos") }
                }
            }
            rewalkId != null -> viewModelScope.launch {
                _ui.update { it.copy(saving = true, error = null) }
                try {
                    if (session.photos.isNotEmpty()) {
                        repository.addManualUpdate(
                            punchItemId = rewalkId,
                            body = "Re-walk photos attached",
                            sessionPhotos = session.photos.toList(),
                            rewalk = true,
                        )
                    }
                    session.photos.clear()
                    onAttached(rewalkId)
                } catch (t: Throwable) {
                    _ui.update { it.copy(saving = false, error = t.message ?: "Unable to save re-walk photos") }
                }
            }
            else -> onNewItem()
        }
    }

    override fun onCleared() {
        metadataCapture.stop()
        super.onCleared()
    }

    private fun publish() {
        _ui.update {
            it.copy(
                photos = session.photos.toList(),
                saving = false,
                attachToItemId = session.attachToItemId,
                rewalkItemId = session.rewalkUpdateForItemId,
            )
        }
        refreshHud()
    }
}
