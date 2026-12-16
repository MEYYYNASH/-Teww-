package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.NavDensity
import com.example.ui.theme.NavHighlightStyle
import com.example.ui.theme.NavLabelMode
import com.example.ui.theme.PlayerSkinId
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
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val reverbPreset: Int = 0
)

data class UserPreferences(
    val glassTheme: GlassThemeId = GlassThemeId.MIDNIGHT,
    val playerSkin: PlayerSkinId = PlayerSkinId.CLASSIC_GLASS,
    val syncAppThemeWithAlbumArt: Boolean = true,
    val classicGlassVinylMode: Boolean = false,
    val lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
    val khmerFontOption: KhmerFontOption = KhmerFontOption.KANTUMRUY_PRO,
    val inlineKhmerTranslation: Boolean = false,
    val lyricsOffsetMs: Long = 0L,
    val reducedMotion: Boolean = false,
    val visualizerEnabled: Boolean = true,
    val beatGlowEnabled: Boolean = true,
    val smartAutoplayEnabled: Boolean = true,
    val navBarStyle: NavBarStyle = NavBarStyle.SPLIT_PILL,
    val navLabelMode: NavLabelMode = NavLabelMode.AUTO,
    val navHighlightStyle: NavHighlightStyle = NavHighlightStyle.LIQUID_CIRCLE,
    val navDensity: NavDensity = NavDensity.STANDARD,
    val darkMode: Boolean = true,
    val saveCopyToLibrary: Boolean = true,
    val exportToMusicFolder: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val keepScreenAwakeInPlayer: Boolean = true,
    val autoFetchLyrics: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val playbackPitch: Float = 1.0f,
    val serverType: SelfHostedServerType = SelfHostedServerType.NONE,
    val serverUrl: String = "",
    val serverUsername: String = "",
    val serverSecret: String = "",
    val eqSettings: EqSettings = EqSettings()
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val GLASS_THEME = stringPreferencesKey("glass_theme_id_v1")
        val PLAYER_SKIN = stringPreferencesKey("player_skin_id_v1")
        val SYNC_APP_THEME_ART = booleanPreferencesKey("sync_app_theme_album_art_v1")
        val CLASSIC_VINYL_MODE = booleanPreferencesKey("classic_glass_vinyl_mode_v1")
        val LYRICS_ANIMATION = stringPreferencesKey("lyrics_animation_style_v1")
        val KHMER_FONT = stringPreferencesKey("khmer_lyrics_font_v1")
        val INLINE_KHMER_TRANSLATION = booleanPreferencesKey("inline_khmer_translation_v1")
        val LYRICS_OFFSET_MS = longPreferencesKey("lyrics_timing_offset_ms_v1")
        val REDUCED_MOTION = booleanPreferencesKey("lyrics_reduced_motion_v1")
        val VISUALIZER_ENABLED = booleanPreferencesKey("live_spectrum_visualizer_v1")
        val BEAT_GLOW_ENABLED = booleanPreferencesKey("beat_reactive_glow_v1")
        val SMART_AUTOPLAY_ENABLED = booleanPreferencesKey("smart_queue_autoplay_v1")
        val NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style_v1")
        val NAV_LABEL_MODE = stringPreferencesKey("nav_label_mode_v1")
        val NAV_HIGHLIGHT_STYLE = stringPreferencesKey("nav_highlight_style_v1")
        val NAV_DENSITY = stringPreferencesKey("nav_density_v1")
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled_v2")
        val SAVE_COPY = booleanPreferencesKey("save_copy_to_library")
        val EXPORT_MUSIC_FOLDER = booleanPreferencesKey("export_to_music_folder")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val KEEP_AWAKE = booleanPreferencesKey("keep_screen_awake_in_player")
        val AUTO_FETCH_LYRICS = booleanPreferencesKey("auto_fetch_synced_lyrics")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val SERVER_TYPE = stringPreferencesKey("self_hosted_server_type")
        val SERVER_URL = stringPreferencesKey("self_hosted_server_url")
        val SERVER_USER = stringPreferencesKey("self_hosted_server_user")
        val SERVER_SECRET = stringPreferencesKey("self_hosted_server_secret")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset_name")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_mb_csv")
        val EQ_BASS = intPreferencesKey("eq_bass_boost_strength")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer_strength_v1")
        val EQ_REVERB = intPreferencesKey("eq_reverb_preset_v1")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tewwDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.take(5)
        val bands = if (rawBands != null && rawBands.size == 5) rawBands else listOf(0, 0, 0, 0, 0)
        val legacyDark = prefs[Keys.DARK_MODE] ?: true
        val resolvedTheme = prefs[Keys.GLASS_THEME]?.let { GlassThemeId.fromId(it) }
            ?: if (legacyDark) GlassThemeId.MIDNIGHT else GlassThemeId.ARCTIC

        UserPreferences(
            glassTheme = resolvedTheme,
            playerSkin = PlayerSkinId.fromId(prefs[Keys.PLAYER_SKIN]),
            syncAppThemeWithAlbumArt = prefs[Keys.SYNC_APP_THEME_ART] ?: true,
            classicGlassVinylMode = prefs[Keys.CLASSIC_VINYL_MODE] ?: false,
            lyricsAnimationStyle = LyricsAnimationStyle.fromId(prefs[Keys.LYRICS_ANIMATION]),
            khmerFontOption = KhmerFontOption.fromId(prefs[Keys.KHMER_FONT]),
            inlineKhmerTranslation = prefs[Keys.INLINE_KHMER_TRANSLATION] ?: false,
            lyricsOffsetMs = (prefs[Keys.LYRICS_OFFSET_MS] ?: 0L).coerceIn(-5000L, 5000L),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            visualizerEnabled = prefs[Keys.VISUALIZER_ENABLED] ?: true,
            beatGlowEnabled = prefs[Keys.BEAT_GLOW_ENABLED] ?: true,
            smartAutoplayEnabled = prefs[Keys.SMART_AUTOPLAY_ENABLED] ?: true,
            navBarStyle = NavBarStyle.fromId(prefs[Keys.NAV_BAR_STYLE]),
            navLabelMode = NavLabelMode.fromId(prefs[Keys.NAV_LABEL_MODE]),
            navHighlightStyle = NavHighlightStyle.fromId(prefs[Keys.NAV_HIGHLIGHT_STYLE]),
            navDensity = NavDensity.fromId(prefs[Keys.NAV_DENSITY]),
            darkMode = resolvedTheme.isDark,
            saveCopyToLibrary = prefs[Keys.SAVE_COPY] ?: true,
            exportToMusicFolder = prefs[Keys.EXPORT_MUSIC_FOLDER] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
            keepScreenAwakeInPlayer = prefs[Keys.KEEP_AWAKE] ?: true,
            autoFetchLyrics = prefs[Keys.AUTO_FETCH_LYRICS] ?: true,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 8),
            playbackPitch = (prefs[Keys.PLAYBACK_PITCH] ?: 1.0f).coerceIn(0.75f, 1.25f),
            serverType = SelfHostedServerType.fromId(prefs[Keys.SERVER_TYPE]),
            serverUrl = prefs[Keys.SERVER_URL].orEmpty(),
            serverUsername = prefs[Keys.SERVER_USER].orEmpty(),
            serverSecret = prefs[Keys.SERVER_SECRET].orEmpty(),
            eqSettings = EqSettings(
                enabled = prefs[Keys.EQ_ENABLED] ?: false,
                presetName = prefs[Keys.EQ_PRESET] ?: "Flat",
                bandLevelsMb = bands,
                bassBoostStrength = (prefs[Keys.EQ_BASS] ?: 0).coerceIn(0, 1000),
                virtualizerStrength = (prefs[Keys.EQ_VIRTUALIZER] ?: 0).coerceIn(0, 1000),
                reverbPreset = (prefs[Keys.EQ_REVERB] ?: 0).coerceIn(0, 6)
            )
        )
    }

    suspend fun setGlassTheme(themeId: GlassThemeId) {
        context.tewwDataStore.edit {
            it[Keys.GLASS_THEME] = themeId.id
            it[Keys.DARK_MODE] = themeId.isDark
        }
    }

    suspend fun setPlayerSkin(skinId: PlayerSkinId) {
        context.tewwDataStore.edit { it[Keys.PLAYER_SKIN] = skinId.id }
    }

    suspend fun setSyncAppThemeWithAlbumArt(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.SYNC_APP_THEME_ART] = enabled }
    }

    suspend fun setClassicGlassVinylMode(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.CLASSIC_VINYL_MODE] = enabled }
    }

    suspend fun setLyricsAnimationStyle(style: LyricsAnimationStyle) {
        context.tewwDataStore.edit { it[Keys.LYRICS_ANIMATION] = style.id }
    }

    suspend fun setKhmerFontOption(option: KhmerFontOption) {
        context.tewwDataStore.edit { it[Keys.KHMER_FONT] = option.id }
    }

    suspend fun setInlineKhmerTranslation(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.INLINE_KHMER_TRANSLATION] = enabled }
    }

    suspend fun setLyricsOffsetMs(offsetMs: Long) {
        context.tewwDataStore.edit { it[Keys.LYRICS_OFFSET_MS] = offsetMs.coerceIn(-5000L, 5000L) }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setVisualizerEnabled(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.VISUALIZER_ENABLED] = enabled }
    }

    suspend fun setBeatGlowEnabled(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.BEAT_GLOW_ENABLED] = enabled }
    }

    suspend fun setSmartAutoplayEnabled(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.SMART_AUTOPLAY_ENABLED] = enabled }
    }

    suspend fun setNavBarStyle(style: NavBarStyle) {
        context.tewwDataStore.edit { it[Keys.NAV_BAR_STYLE] = style.id }
    }

    suspend fun setNavLabelMode(mode: NavLabelMode) {
        context.tewwDataStore.edit { it[Keys.NAV_LABEL_MODE] = mode.id }
    }

    suspend fun setNavHighlightStyle(style: NavHighlightStyle) {
        context.tewwDataStore.edit { it[Keys.NAV_HIGHLIGHT_STYLE] = style.id }
    }

    suspend fun setNavDensity(density: NavDensity) {
        context.tewwDataStore.edit { it[Keys.NAV_DENSITY] = density.id }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        val nextTheme = if (enabled) GlassThemeId.MIDNIGHT else GlassThemeId.ARCTIC
        setGlassTheme(nextTheme)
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

    suspend fun setAutoFetchLyrics(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.AUTO_FETCH_LYRICS] = enabled }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.tewwDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.tewwDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 8) }
    }

    suspend fun setPlaybackPitch(pitch: Float) {
        context.tewwDataStore.edit { it[Keys.PLAYBACK_PITCH] = pitch.coerceIn(0.75f, 1.25f) }
    }

    suspend fun saveEqSettings(eq: EqSettings) {
        val safeBands = List(5) { idx -> (eq.bandLevelsMb.getOrNull(idx) ?: 0).coerceIn(-1200, 1200) }
        context.tewwDataStore.edit {
            it[Keys.EQ_ENABLED] = eq.enabled
            it[Keys.EQ_PRESET] = eq.presetName
            it[Keys.EQ_BANDS_CSV] = safeBands.joinToString(",")
            it[Keys.EQ_BASS] = eq.bassBoostStrength.coerceIn(0, 1000)
            it[Keys.EQ_VIRTUALIZER] = eq.virtualizerStrength.coerceIn(0, 1000)
            it[Keys.EQ_REVERB] = eq.reverbPreset.coerceIn(0, 6)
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
