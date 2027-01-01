// Persists app settings (theme, branding, inspector) with DataStore.
package com.fieldpunch.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.fieldPunchSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fieldpunch_settings",
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val COMPANY_NAME = stringPreferencesKey("company_name")
        val INSPECTOR_NAME = stringPreferencesKey("inspector_name")
        val LOGO_PATH = stringPreferencesKey("logo_path")
        val THEME = stringPreferencesKey("theme")
    }

    val settingsFlow: Flow<AppSettings> = context.fieldPunchSettingsDataStore.data.map { prefs ->
        AppSettings(
            companyName = prefs[Keys.COMPANY_NAME] ?: "",
            inspectorName = prefs[Keys.INSPECTOR_NAME] ?: "",
            logoPath = prefs[Keys.LOGO_PATH] ?: "",
            theme = if (prefs[Keys.THEME] == ThemeMode.LIGHT.name) ThemeMode.LIGHT else ThemeMode.DARK,
        )
    }

    suspend fun getCurrent(): AppSettings = settingsFlow.first()

    suspend fun update(
        companyName: String? = null,
        inspectorName: String? = null,
        logoPath: String? = null,
        theme: ThemeMode? = null,
    ) {
        context.fieldPunchSettingsDataStore.edit { prefs ->
            if (companyName != null) prefs[Keys.COMPANY_NAME] = companyName
            if (inspectorName != null) prefs[Keys.INSPECTOR_NAME] = inspectorName
            if (logoPath != null) prefs[Keys.LOGO_PATH] = logoPath
            if (theme != null) prefs[Keys.THEME] = theme.name
        }
    }
}
