package com.fieldpunch.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.fieldpunch.app.AppContainer
import com.fieldpunch.app.ui.screens.CaptureCompleteViewModel
import com.fieldpunch.app.ui.screens.PhotoCaptureViewModel
import com.fieldpunch.app.ui.screens.PhotoMarkupViewModel
import com.fieldpunch.app.ui.screens.PhotoPreviewViewModel
import com.fieldpunch.app.ui.screens.ProjectDetailViewModel
import com.fieldpunch.app.ui.screens.ProjectEditViewModel
import com.fieldpunch.app.ui.screens.ProjectListViewModel
import com.fieldpunch.app.ui.screens.PunchItemEditViewModel
import com.fieldpunch.app.ui.screens.SettingsViewModel
import com.fieldpunch.app.ui.screens.WalkPhotosViewModel

class FieldPunchViewModelFactory(
    private val container: AppContainer,
    private val projectId: Long = 0L,
    private val itemId: Long = 0L,
    private val photoId: Long = 0L,
    private val walkMode: Boolean = false,
    private val attachToItemId: Long? = null,
    private val rewalkItemId: Long? = null,
    private val markupIndex: Int = 0,
    private val walkPhotoIds: List<Long> = emptyList(),
    private val sessionPhotoId: String = "",
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm = when {
            modelClass.isAssignableFrom(ProjectListViewModel::class.java) ->
                ProjectListViewModel(container.repository, container.sampleSeeder)
            modelClass.isAssignableFrom(ProjectEditViewModel::class.java) ->
                ProjectEditViewModel(container.repository, container.photoStorage, projectId)
            modelClass.isAssignableFrom(ProjectDetailViewModel::class.java) ->
                ProjectDetailViewModel(container.repository, container.exportService, container.photoStorage, projectId)
            modelClass.isAssignableFrom(PunchItemEditViewModel::class.java) ->
                PunchItemEditViewModel(
                    container.repository,
                    container.photoStorage,
                    container.captureSession,
                    projectId,
                    itemId,
                    walkPhotoIds,
                )
            modelClass.isAssignableFrom(PhotoPreviewViewModel::class.java) ->
                PhotoPreviewViewModel(container.repository, photoId)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container.settingsRepository, container.photoStorage)
            modelClass.isAssignableFrom(PhotoCaptureViewModel::class.java) ->
                PhotoCaptureViewModel(
                    container.repository,
                    container.photoStorage,
                    container.captureSession,
                    container.metadataCapture,
                    projectId,
                    walkMode,
                    attachToItemId,
                    rewalkItemId,
                    walkPhotoIds,
                )
            modelClass.isAssignableFrom(PhotoMarkupViewModel::class.java) ->
                PhotoMarkupViewModel(
                    container.repository,
                    container.photoStorage,
                    container.captureSession,
                    photoId,
                    markupIndex,
                    sessionPhotoId,
                )
            modelClass.isAssignableFrom(WalkPhotosViewModel::class.java) ->
                WalkPhotosViewModel(container.repository, projectId)
            modelClass.isAssignableFrom(CaptureCompleteViewModel::class.java) ->
                CaptureCompleteViewModel(container.repository, container.captureSession, walkPhotoIds)
            else -> error("Unknown ViewModel ${modelClass.name}")
        }
        return vm as T
    }
}
