package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.capture.CaptureSessionStore
import com.fieldpunch.app.data.capture.FieldMetadataCapture
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.CompassHeading
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PhotoCaptureUi(
    val projectId: Long = 0,
    val walkMode: Boolean = false,
    val photos: List<SessionPhoto> = emptyList(),
    val headingLabel: String = "Heading unavailable",
    val gpsLabel: String = "GPS waiting for fix or permission",
    val error: String? = null,
    val saving: Boolean = false,
    val ready: Boolean = true,
)

class PhotoCaptureViewModel(
    private val repository: FieldPunchRepository,
    private val photoStorage: PhotoStorage,
    private val session: CaptureSessionStore,
    private val metadataCapture: FieldMetadataCapture,
    private val projectId: Long,
    walkMode: Boolean,
    attachToItemId: Long?,
    rewalkUpdateForItemId: Long?,
    seedWalkPhotoIds: List<Long>,
) : ViewModel() {
    private val _ui = MutableStateFlow(
        PhotoCaptureUi(projectId = projectId, walkMode = walkMode, photos = session.photos.toList()),
    )
    val ui: StateFlow<PhotoCaptureUi> = _ui

    init {
        if (session.projectId != projectId || session.photos.isEmpty()) {
            session.reset(projectId, walkMode, attachToItemId, rewalkUpdateForItemId)
        } else {
            session.walkMode = walkMode
            session.attachToItemId = attachToItemId
            session.rewalkUpdateForItemId = rewalkUpdateForItemId
        }
        if (seedWalkPhotoIds.isNotEmpty()) {
            _ui.update { it.copy(ready = false) }
            viewModelScope.launch {
                seedFromWalkPhotos(seedWalkPhotoIds)
                _ui.update { it.copy(ready = true) }
            }
        }
        metadataCapture.start()
        refreshLiveLabels()
        publish()
    }

    fun cameraCaptureFile(): File = photoStorage.newCameraCaptureFile()

    fun refreshLiveLabels() {
        val snap = metadataCapture.snapshot()
        _ui.update {
            it.copy(
                headingLabel = CompassHeading.format(snap.compassHeadingDegrees),
                gpsLabel = if (snap.latitude != null && snap.longitude != null) {
                    String.format("%.5f, %.5f", snap.latitude, snap.longitude)
                } else {
                    "GPS unavailable until permission and a location fix"
                },
            )
        }
    }

    fun addCapturedPhoto(file: File) {
        viewModelScope.launch {
            try {
                val processed = photoStorage.importSessionFromFile(file)
                file.delete()
                session.add(
                    SessionPhoto(
                        originalFile = processed,
                        displayFile = processed,
                        metadata = metadataCapture.snapshot(),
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
                    val processed = photoStorage.importSessionFromUri(uri)
                    session.add(
                        SessionPhoto(
                            originalFile = processed,
                            displayFile = processed,
                            metadata = metadataCapture.snapshot(),
                        ),
                    )
                }
                publish()
            } catch (t: Throwable) {
                _ui.update { it.copy(error = t.message ?: "Unable to import gallery photos") }
            }
        }
    }

    fun removePhoto(id: String) {
        session.photos.removeAll { it.id == id }
        publish()
    }

    fun saveWalkQueue(onSaved: () -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            try {
                repository.saveWalkSession(projectId, session.photos.toList())
                session.photos.clear()
                onSaved()
            } catch (t: Throwable) {
                _ui.update { it.copy(saving = false, error = t.message ?: "Unable to save walk photos") }
            }
        }
    }

    override fun onCleared() {
        metadataCapture.stop()
        super.onCleared()
    }

    private suspend fun seedFromWalkPhotos(ids: List<Long>) {
        session.photos.clear()
        ids.forEach { id ->
            val photo = repository.getPhoto(id) ?: return@forEach
            val source = repository.originalPhotoFile(photo)
            val copy = photoStorage.importSessionFromFile(source)
            session.add(
                SessionPhoto(
                    originalFile = copy,
                    displayFile = copy,
                    metadata = com.fieldpunch.app.data.model.PhotoMetadata(
                        capturedAtMillis = photo.capturedAtMillis,
                        latitude = photo.latitude,
                        longitude = photo.longitude,
                        compassHeadingDegrees = photo.compassHeadingDegrees,
                    ),
                    markup = com.fieldpunch.app.data.markup.PhotoMarkup.decode(photo.markupJson),
                    caption = photo.caption,
                ),
            )
        }
        publish()
    }

    private fun publish() {
        _ui.update { it.copy(photos = session.photos.toList(), saving = false) }
        refreshLiveLabels()
    }
}
