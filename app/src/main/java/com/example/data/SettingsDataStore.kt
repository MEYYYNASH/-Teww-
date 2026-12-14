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

data class UserPreferences(
    val theme: TewwTheme = TewwTheme.VINYL,
    val animationsEnabled: Boolean = true,
    val songColorsEnabled: Boolean = true,
    val ambientGlowEnabled: Boolean = true,
    val glassBlurAmount: Int = 22,
    val keepScreenAwakeInPlayer: Boolean = true,
    val seenBannerVersion: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("selected_theme")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val SONG_COLORS = booleanPreferencesKey("song_colors_enabled")
        val AMBIENT_GLOW = booleanPreferencesKey("ambient_glow_enabled")
        val GLASS_BLUR = intPreferencesKey("glass_blur_amount")
        val KEEP_AWAKE = booleanPreferencesKey("keep_screen_awake_in_player")
        val SEEN_VERSION = stringPreferencesKey("seen_banner_version")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tewwDataStore.data.map { prefs ->
        UserPreferences(
            theme = TewwTheme.fromId(prefs[Keys.THEME]),
            animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
            songColorsEnabled = prefs[Keys.SONG_COLORS] ?: true,
            ambientGlowEnabled = prefs[Keys.AMBIENT_GLOW] ?: true,
            glassBlurAmount = (prefs[Keys.GLASS_BLUR] ?: 22).coerceIn(0, 40),
            keepScreenAwakeInPlayer = prefs[Keys.KEEP_AWAKE] ?: true,
            seenBannerVersion = prefs[Keys.SEEN_VERSION] ?: ""
        )
    }

    suspend fun setTheme(theme: TewwTheme) {
        context.tewwDataStore.edit { it[Keys.THEME] = theme.id }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.ANIMATIONS] = enabled }
    }

    suspend fun setSongColorsEnabled(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.SONG_COLORS] = enabled }
    }

    suspend fun setAmbientGlowEnabled(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.AMBIENT_GLOW] = enabled }
    }

    suspend fun setGlassBlurAmount(amount: Int) {
        context.tewwDataStore.edit { it[Keys.GLASS_BLUR] = amount.coerceIn(0, 40) }
    }

    suspend fun setKeepScreenAwakeInPlayer(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.KEEP_AWAKE] = enabled }
    }

    suspend fun setSeenBannerVersion(version: String) {
        context.tewwDataStore.edit { it[Keys.SEEN_VERSION] = version }
    }
}
