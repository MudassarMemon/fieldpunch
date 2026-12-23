package com.fieldpunch.app.data.repo

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fieldpunch.app.data.files.PhotoStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.settingsStore by preferencesDataStore(name = "fieldpunch_settings")

data class AppSettings(
    val companyName: String = "",
    val inspectorName: String = "",
    val hasLogo: Boolean = false,
)

class SettingsRepository(
    private val context: Context,
    private val photoStorage: PhotoStorage,
) {
    private val companyKey = stringPreferencesKey("company_name")
    private val inspectorKey = stringPreferencesKey("inspector_name")

    val settings: Flow<AppSettings> = context.settingsStore.data.map { prefs ->
        AppSettings(
            companyName = prefs[companyKey].orEmpty(),
            inspectorName = prefs[inspectorKey].orEmpty(),
            hasLogo = photoStorage.logoFile().exists(),
        )
    }

    suspend fun setCompanyName(value: String) {
        context.settingsStore.edit { it[companyKey] = value.trim() }
    }

    suspend fun setInspectorName(value: String) {
        context.settingsStore.edit { it[inspectorKey] = value.trim() }
    }

    fun logoFileOrNull(): File? = photoStorage.logoFile().takeIf { it.exists() }

    suspend fun current(): AppSettings = settings.first()
}
