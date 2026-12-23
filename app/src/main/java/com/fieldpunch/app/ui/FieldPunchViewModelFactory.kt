package com.fieldpunch.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.fieldpunch.app.AppContainer
import com.fieldpunch.app.ui.screens.PhotoPreviewViewModel
import com.fieldpunch.app.ui.screens.ProjectDetailViewModel
import com.fieldpunch.app.ui.screens.ProjectEditViewModel
import com.fieldpunch.app.ui.screens.ProjectListViewModel
import com.fieldpunch.app.ui.screens.PunchItemEditViewModel
import com.fieldpunch.app.ui.screens.SettingsViewModel

class FieldPunchViewModelFactory(
    private val container: AppContainer,
    private val projectId: Long = 0L,
    private val itemId: Long = 0L,
    private val photoId: Long = 0L,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm = when {
            modelClass.isAssignableFrom(ProjectListViewModel::class.java) ->
                ProjectListViewModel(container.repository, container.sampleSeeder)
            modelClass.isAssignableFrom(ProjectEditViewModel::class.java) ->
                ProjectEditViewModel(container.repository, projectId)
            modelClass.isAssignableFrom(ProjectDetailViewModel::class.java) ->
                ProjectDetailViewModel(container.repository, container.exportService, projectId)
            modelClass.isAssignableFrom(PunchItemEditViewModel::class.java) ->
                PunchItemEditViewModel(container.repository, container.photoStorage, projectId, itemId)
            modelClass.isAssignableFrom(PhotoPreviewViewModel::class.java) ->
                PhotoPreviewViewModel(container.repository, photoId)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container.settingsRepository, container.photoStorage)
            else -> error("Unknown ViewModel ${modelClass.name}")
        }
        return vm as T
    }
}
