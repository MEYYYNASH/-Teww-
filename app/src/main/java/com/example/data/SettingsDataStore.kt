package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tewwDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "teww_settings"
)

data class UserPreferences(
    val darkMode: Boolean = false,
    val saveCopyToLibrary: Boolean = true,
    val keepScreenAwakeInPlayer: Boolean = true
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled")
        val SAVE_COPY = booleanPreferencesKey("save_copy_to_library")
        val KEEP_AWAKE = booleanPreferencesKey("keep_screen_awake_in_player")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tewwDataStore.data.map { prefs ->
        UserPreferences(
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            saveCopyToLibrary = prefs[Keys.SAVE_COPY] ?: true,
            keepScreenAwakeInPlayer = prefs[Keys.KEEP_AWAKE] ?: true
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setSaveCopyToLibrary(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.SAVE_COPY] = enabled }
    }

    suspend fun setKeepScreenAwakeInPlayer(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.KEEP_AWAKE] = enabled }
    }
}
