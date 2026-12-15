package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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

data class EqSettings(
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0
)

data class UserPreferences(
    val darkMode: Boolean = true,
    val saveCopyToLibrary: Boolean = true,
    val exportToMusicFolder: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val keepScreenAwakeInPlayer: Boolean = true,
    val serverType: SelfHostedServerType = SelfHostedServerType.NONE,
    val serverUrl: String = "",
    val serverUsername: String = "",
    val serverSecret: String = "",
    val eqSettings: EqSettings = EqSettings()
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled_v2")
        val SAVE_COPY = booleanPreferencesKey("save_copy_to_library")
        val EXPORT_MUSIC_FOLDER = booleanPreferencesKey("export_to_music_folder")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val KEEP_AWAKE = booleanPreferencesKey("keep_screen_awake_in_player")
        val SERVER_TYPE = stringPreferencesKey("self_hosted_server_type")
        val SERVER_URL = stringPreferencesKey("self_hosted_server_url")
        val SERVER_USER = stringPreferencesKey("self_hosted_server_user")
        val SERVER_SECRET = stringPreferencesKey("self_hosted_server_secret")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset_name")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_mb_csv")
        val EQ_BASS = intPreferencesKey("eq_bass_boost_strength")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tewwDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.take(5)
        val bands = if (rawBands != null && rawBands.size == 5) rawBands else listOf(0, 0, 0, 0, 0)
        UserPreferences(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            saveCopyToLibrary = prefs[Keys.SAVE_COPY] ?: true,
            exportToMusicFolder = prefs[Keys.EXPORT_MUSIC_FOLDER] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
            keepScreenAwakeInPlayer = prefs[Keys.KEEP_AWAKE] ?: true,
            serverType = SelfHostedServerType.fromId(prefs[Keys.SERVER_TYPE]),
            serverUrl = prefs[Keys.SERVER_URL].orEmpty(),
            serverUsername = prefs[Keys.SERVER_USER].orEmpty(),
            serverSecret = prefs[Keys.SERVER_SECRET].orEmpty(),
            eqSettings = EqSettings(
                enabled = prefs[Keys.EQ_ENABLED] ?: false,
                presetName = prefs[Keys.EQ_PRESET] ?: "Flat",
                bandLevelsMb = bands,
                bassBoostStrength = (prefs[Keys.EQ_BASS] ?: 0).coerceIn(0, 1000)
            )
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setSaveCopyToLibrary(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.SAVE_COPY] = enabled }
    }

    suspend fun setExportToMusicFolder(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.EXPORT_MUSIC_FOLDER] = enabled }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = enabled }
    }

    suspend fun setKeepScreenAwakeInPlayer(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.KEEP_AWAKE] = enabled }
    }

    suspend fun saveEqSettings(eq: EqSettings) {
        val safeBands = List(5) { idx -> (eq.bandLevelsMb.getOrNull(idx) ?: 0).coerceIn(-1200, 1200) }
        context.tewwDataStore.edit {
            it[Keys.EQ_ENABLED] = eq.enabled
            it[Keys.EQ_PRESET] = eq.presetName
            it[Keys.EQ_BANDS_CSV] = safeBands.joinToString(",")
            it[Keys.EQ_BASS] = eq.bassBoostStrength.coerceIn(0, 1000)
        }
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
