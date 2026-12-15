package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tewwDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "teww_settings"
)

enum class SelfHostedServerType(val id: String, val label: String) {
    NONE("none", "Not connected"),
    SUBSONIC("subsonic", "Navidrome / Subsonic"),
    JELLYFIN("jellyfin", "Jellyfin");

    companion object {
        fun fromId(raw: String?): SelfHostedServerType =
            entries.firstOrNull { it.id == raw } ?: NONE
    }
}

data class UserPreferences(
    val darkMode: Boolean = true,
    val saveCopyToLibrary: Boolean = true,
    val keepScreenAwakeInPlayer: Boolean = true,
    val serverType: SelfHostedServerType = SelfHostedServerType.NONE,
    val serverUrl: String = "",
    val serverUsername: String = "",
    val serverSecret: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled_v2")
        val SAVE_COPY = booleanPreferencesKey("save_copy_to_library")
        val KEEP_AWAKE = booleanPreferencesKey("keep_screen_awake_in_player")
        val SERVER_TYPE = stringPreferencesKey("self_hosted_server_type")
        val SERVER_URL = stringPreferencesKey("self_hosted_server_url")
        val SERVER_USER = stringPreferencesKey("self_hosted_server_user")
        val SERVER_SECRET = stringPreferencesKey("self_hosted_server_secret")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tewwDataStore.data.map { prefs ->
        UserPreferences(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            saveCopyToLibrary = prefs[Keys.SAVE_COPY] ?: true,
            keepScreenAwakeInPlayer = prefs[Keys.KEEP_AWAKE] ?: true,
            serverType = SelfHostedServerType.fromId(prefs[Keys.SERVER_TYPE]),
            serverUrl = prefs[Keys.SERVER_URL].orEmpty(),
            serverUsername = prefs[Keys.SERVER_USER].orEmpty(),
            serverSecret = prefs[Keys.SERVER_SECRET].orEmpty()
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

    suspend fun saveServerConfig(
        type: SelfHostedServerType,
        url: String,
        username: String,
        secret: String
    ) {
        context.tewwDataStore.edit {
            it[Keys.SERVER_TYPE] = type.id
            it[Keys.SERVER_URL] = url.trim().trimEnd('/')
            it[Keys.SERVER_USER] = username.trim()
            it[Keys.SERVER_SECRET] = secret
        }
    }

    suspend fun clearServerConfig() {
        context.tewwDataStore.edit {
            it[Keys.SERVER_TYPE] = SelfHostedServerType.NONE.id
            it[Keys.SERVER_URL] = ""
            it[Keys.SERVER_USER] = ""
            it[Keys.SERVER_SECRET] = ""
        }
    }
}
