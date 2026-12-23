package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.repo.AppSettings
import com.fieldpunch.app.data.repo.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val photoStorage: PhotoStorage,
) : ViewModel() {
    private val logoTick = MutableStateFlow(0)

    val settings: StateFlow<AppSettings> =
        combine(settingsRepository.settings, logoTick) { stored, _ ->
            stored.copy(hasLogo = photoStorage.logoFile().exists())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setCompanyName(value: String) {
        viewModelScope.launch { settingsRepository.setCompanyName(value) }
    }

    fun setInspectorName(value: String) {
        viewModelScope.launch { settingsRepository.setInspectorName(value) }
    }

    fun importLogo(uri: Uri) {
        viewModelScope.launch {
            photoStorage.importLogo(uri)
            logoTick.value = logoTick.value + 1
        }
    }

    fun removeLogo() {
        photoStorage.deleteLogo()
        logoTick.value = logoTick.value + 1
    }

    fun logoFile(): File? = photoStorage.logoFile().takeIf { it.exists() }
}
