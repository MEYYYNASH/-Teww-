package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.ListeningWrappedSummary
import com.example.data.SelfHostedServerType
import com.example.data.UserPreferences
import com.example.ui.ReleasesUiState
import com.example.ui.components.ChevronRightIcon
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialSwitch
import com.example.ui.components.FolderIcon
import com.example.ui.components.GlassThemePickerSection
import com.example.ui.components.LyricsStudioSettingsCard
import com.example.ui.components.NavigationStudioSettingsCard
import com.example.ui.components.OpticalGlassAndBehaviorSettingsCard
import com.example.ui.components.ServerIcon
import com.example.ui.components.TagReleaseIcon
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.NavDensity
import com.example.ui.theme.NavHighlightStyle
import com.example.ui.theme.NavLabelMode
import com.example.ui.theme.tewwGlassSurface

@Composable
fun ProfileScreen(
    preferences: UserPreferences,
    trackCount: Int,
    likedCount: Int,
    activeDownloadCount: Int,
    storageBytes: Long,
    releasesState: ReleasesUiState,
    bottomContentPadding: Dp,
    onOpenReleases: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSelfHosted: () -> Unit,
    onOpenSkinPicker: () -> Unit,
    onScanFolder: () -> Unit,
    onSelectGlassTheme: (GlassThemeId) -> Unit,
    onToggleAutoFetchLyrics: (Boolean) -> Unit,
    onToggleInlineKhmer: (Boolean) -> Unit,
    onSelectLyricsAnimation: (LyricsAnimationStyle) -> Unit,
    onSelectKhmerFont: (KhmerFontOption) -> Unit,
    onAdjustLyricsOffsetMs: (Long) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onToggleGaplessPlayback: (Boolean) -> Unit,
    onSelectCrossfadeSeconds: (Int) -> Unit,
    onPinMiniPlayerWidget: () -> Unit,
    onToggleSaveCopy: (Boolean) -> Unit,
    onToggleExportToMusicFolder: (Boolean) -> Unit,
    onToggleWifiOnlyDownloads: (Boolean) -> Unit,
    onReplaySplash: () -> Unit,
    onReplayWelcome: () -> Unit = {},
    onOpenLicenses: () -> Unit,
    onRequestClearLibrary: () -> Unit,
    wrappedSummary: ListeningWrappedSummary = ListeningWrappedSummary(),
    duplicateGroupsCount: Int = 0,
    onOpenWrapped: () -> Unit = {},
    onOpenDuplicateCleaner: () -> Unit = {},
    onToggleVisualizer: (Boolean) -> Unit = {},
    onToggleBeatGlow: (Boolean) -> Unit = {},
    onToggleSmartAutoplay: (Boolean) -> Unit = {},
    onSelectNavBarStyle: (NavBarStyle) -> Unit = {},
    onSelectNavLabelMode: (NavLabelMode) -> Unit = {},
    onSelectNavHighlightStyle: (NavHighlightStyle) -> Unit = {},
    onSelectNavDensity: (NavDensity) -> Unit = {},
    onOpenNavCustomizerSheet: () -> Unit = {},
    onChangeBackdropBlurDp: (Float) -> Unit = {},
    onChangeGlassOpacity: (Float) -> Unit = {},
    onTogglePerformanceMode: (Boolean) -> Unit = {},
    onToggleAutoPlayOnHeadsetConnect: (Boolean) -> Unit = {},
    onToggleFloatingMiniLyrics: (Boolean) -> Unit = {},
    onPinWidgetVariant: (String) -> Unit = { onPinMiniPlayerWidget() }
) {
    val c = LocalTewwColors.current
    val hasNewRelease = releasesState.releases.any { it.isNewerThanInstalled }
    val latestTag = releasesState.releases.firstOrNull { it.isLatest }?.tagName
    val crossfadePresets = listOf(0, 2, 4, 6, 8)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "profile_header") {
            Column {
                Text(
                    text = "STUDIO EDITION · v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Profile & Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.text
                )
            }
        }

        // Brand hero + device library summary
        item(key = "profile_brand_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TewwAnimatedLogoTile(
                        size = 62.dp,
                        floatHero = true
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TEWW Music",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} \u00B7 ${preferences.playerSkin.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileStatBox(
                        value = trackCount.toString(),
                        label = "Songs",
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatBox(
                        value = likedCount.toString(),
                        label = "Favorites",
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatBox(
                        value = formatBytesReadable(storageBytes),
                        label = "Storage",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // App Themes Picker (Light, Dark, AMOLED True Black, Dynamic Art + Glass Editions)
        item(key = "profile_glass_themes") {
            GlassThemePickerSection(
                selectedTheme = preferences.glassTheme,
                onSelectTheme = onSelectGlassTheme
            )
        }

        // Optical Liquid Glass (Backdrop Blur, Opacity, Performance Mode, Headset Auto-Play, Floating Lyrics)
        item(key = "profile_optical_glass_settings") {
            OpticalGlassAndBehaviorSettingsCard(
                backdropBlurDp = preferences.backdropBlurDp,
                glassOpacity = preferences.glassOpacity,
                performanceModeEnabled = preferences.performanceModeEnabled,
                autoPlayOnHeadsetConnect = preferences.autoPlayOnHeadsetConnect,
                floatingMiniLyricsEnabled = preferences.floatingMiniLyricsEnabled,
                onChangeBackdropBlurDp = onChangeBackdropBlurDp,
                onChangeGlassOpacity = onChangeGlassOpacity,
                onTogglePerformanceMode = onTogglePerformanceMode,
                onToggleAutoPlayOnHeadsetConnect = onToggleAutoPlayOnHeadsetConnect,
                onToggleFloatingMiniLyrics = onToggleFloatingMiniLyrics
            )
        }

        // 6 Now Playing Player Skins Entry Row
        item(key = "profile_player_skins_row") {
            EditorialActionRow(
                title = "Now Playing Player Skins",
                subtitle = "${preferences.playerSkin.displayName} · 6 studio skins & Dynamic Album Glow",
                onClick = onOpenSkinPicker,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Player skins",
                        tint = c.accent
                    )
                },
                modifier = Modifier.testTag("profile_open_skin_picker_row")
            )
        }

        // Navigation Dock Studio (New Split Liquid Pill vs Old Classic Dock)
        item(key = "profile_navigation_studio") {
            NavigationStudioSettingsCard(
                preferences = preferences,
                onSelectStyle = onSelectNavBarStyle,
                onSelectLabelMode = onSelectNavLabelMode,
                onSelectHighlightStyle = onSelectNavHighlightStyle,
                onSelectDensity = onSelectNavDensity,
                onOpenQuickSheet = onOpenNavCustomizerSheet
            )
        }

        // Dedicated Settings > Lyrics Section (5 Animations, Khmer Fonts, Inline Khmer Translation, Offset, Reduced Motion)
        item(key = "profile_lyrics_header") {
            Text(
                text = "SETTINGS · LYRICS & ខ្មែរ TRANSLATION",
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item(key = "profile_lyrics_studio_card") {
            LyricsStudioSettingsCard(
                preferences = preferences,
                onToggleAutoFetchLyrics = onToggleAutoFetchLyrics,
                onToggleInlineKhmer = onToggleInlineKhmer,
                onSelectAnimationStyle = onSelectLyricsAnimation,
                onSelectKhmerFont = onSelectKhmerFont,
                onAdjustLyricsOffsetMs = onAdjustLyricsOffsetMs,
                onToggleReducedMotion = onToggleReducedMotion
            )
        }

        item(key = "profile_tools_header") {
            Text(
                text = "HUB & TOOLS",
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Listening Wrapped & Personal Music Stats
        item(key = "profile_wrapped_row") {
            val streakLabel = if (wrappedSummary.currentStreakDays > 0) " · ${wrappedSummary.currentStreakDays}d streak" else ""
            EditorialActionRow(
                title = "Listening Wrapped & Stats",
                subtitle = "${wrappedSummary.totalMinutes}m total · ${wrappedSummary.totalPlays} plays$streakLabel",
                onClick = onOpenWrapped,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = "Listening stats",
                        tint = c.accent
                    )
                },
                modifier = Modifier.testTag("profile_open_wrapped_row")
            )
        }

        // Duplicate Track Cleaner
        item(key = "profile_duplicate_cleaner_row") {
            EditorialActionRow(
                title = "Duplicate Track Cleaner",
                subtitle = if (duplicateGroupsCount > 0) {
                    "$duplicateGroupsCount duplicate groups ready to review"
                } else {
                    "Scan library for duplicate songs & lower-bitrate copies"
                },
                onClick = onOpenDuplicateCleaner,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "Duplicate cleaner",
                        tint = c.accentSecondary
                    )
                },
                modifier = Modifier.testTag("profile_open_duplicate_cleaner_row")
            )
        }

        // Dedicated Releases Screen Entry
        item(key = "profile_releases_row") {
            EditorialActionRow(
                title = "Releases & Updates",
                subtitle = if (hasNewRelease && latestTag != null) {
                    "New version $latestTag ready to download"
                } else {
                    "v${BuildConfig.VERSION_NAME} changelog & direct APK releases"
                },
                onClick = onOpenReleases,
                leadingIcon = { TagReleaseIcon(tint = c.accent, size = 20.dp) },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasNewRelease) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.accent)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "NEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        ChevronRightIcon(tint = c.muted, size = 18.dp)
                    }
                },
                modifier = Modifier.testTag("profile_open_releases_row")
            )
        }

        // Download Manager Screen Entry
        item(key = "profile_downloads_row") {
            EditorialActionRow(
                title = "Download Manager",
                subtitle = if (activeDownloadCount > 0) {
                    "$activeDownloadCount active · Pause, resume & history"
                } else {
                    "Manage offline audio downloads & storage"
                },
                onClick = onOpenDownloads,
                leadingIcon = { DownloadIcon(tint = c.accentSecondary, size = 20.dp) },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeDownloadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.softTint)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = activeDownloadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.accent
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        ChevronRightIcon(tint = c.muted, size = 18.dp)
                    }
                },
                modifier = Modifier.testTag("profile_open_downloads_row")
            )
        }

        // Self-Hosted Music Server Entry
        item(key = "profile_self_hosted_row") {
            val serverDesc = when {
                preferences.serverType == SelfHostedServerType.SUBSONIC && preferences.serverUrl.isNotBlank() ->
                    "Navidrome / Subsonic connected"
                preferences.serverType == SelfHostedServerType.JELLYFIN && preferences.serverUrl.isNotBlank() ->
                    "Jellyfin server connected"
                else -> "Optional Navidrome, Subsonic, or Jellyfin"
            }
            EditorialActionRow(
                title = "Self-Hosted Server",
                subtitle = serverDesc,
                onClick = onOpenSelfHosted,
                leadingIcon = { ServerIcon(tint = c.accent, size = 20.dp) },
                modifier = Modifier.testTag("profile_open_server_row")
            )
        }

        // Scan Device Music Folder
        item(key = "profile_scan_folder_row") {
            EditorialActionRow(
                title = "Scan Music Folder",
                subtitle = "Import MP3, FLAC, WAV, AAC, OGG, M4A offline",
                onClick = onScanFolder,
                leadingIcon = { FolderIcon(tint = c.accentSecondary, size = 20.dp) },
                modifier = Modifier.testTag("profile_scan_folder_row")
            )
        }

        item(key = "profile_audio_header") {
            Text(
                text = "AUDIO, WIDGET & PLAYBACK",
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item(key = "profile_audio_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
            ) {
                ProfileToggleRow(
                    title = "Live Spectrum Visualizer",
                    subtitle = "20-band real-time FFT spectrum bars across all player skins",
                    checked = preferences.visualizerEnabled,
                    onCheckedChange = onToggleVisualizer,
                    switchTag = "settings_visualizer_switch"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileToggleRow(
                    title = "Beat-Reactive Ambient Glow",
                    subtitle = "Pulse frosted glass backdrop gently with bass energy",
                    checked = preferences.beatGlowEnabled,
                    onCheckedChange = onToggleBeatGlow,
                    switchTag = "settings_beat_glow_switch"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileToggleRow(
                    title = "Smart Queue Autoplay",
                    subtitle = "Auto-queue 4 similar tracks when your queue reaches the end",
                    checked = preferences.smartAutoplayEnabled,
                    onCheckedChange = onToggleSmartAutoplay,
                    switchTag = "settings_smart_autoplay_switch"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileToggleRow(
                    title = "Gapless Playback",
                    subtitle = "Seamless track transitions with zero silence gap",
                    checked = preferences.gaplessPlayback,
                    onCheckedChange = onToggleGaplessPlayback,
                    switchTag = "settings_gapless_switch"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Crossfade",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = if (preferences.crossfadeSeconds == 0) "Off" else "${preferences.crossfadeSeconds}s smooth fade",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (preferences.crossfadeSeconds > 0) c.accent else c.muted
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        crossfadePresets.forEach { sec ->
                            val active = preferences.crossfadeSeconds == sec
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (active) c.accent else c.segmentedBg)
                                    .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                    .clickable { onSelectCrossfadeSeconds(sec) }
                                    .padding(vertical = 8.dp)
                                    .testTag("profile_crossfade_$sec"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (sec == 0) "Off" else "${sec}s",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (active) c.onAccent else c.text
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileSimpleRow(
                    title = "Home Screen Glass Widgets (5 Sizes)",
                    subtitle = "Tap any layout below to pin it to your Android launcher",
                    onClick = onPinMiniPlayerWidget,
                    tag = "settings_pin_widget_row"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val widgetOptions = listOf(
                        "mini_2x2" to "2×2 Mini",
                        "compact_4x1" to "4×1 Compact",
                        "player_4x2" to "4×2 Music",
                        "lyrics_4x2" to "4×2 Lyrics",
                        "large_4x4" to "4×4 Large"
                    )
                    widgetOptions.forEach { (id, label) ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.softTint)
                                .border(1.dp, c.accent.copy(alpha = 0.45f), CircleShape)
                                .clickable { onPinWidgetVariant(id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("pin_widget_$id"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent
                            )
                        }
                    }
                }
            }
        }

        item(key = "profile_prefs_header") {
            Text(
                text = "DOWNLOADS & SYSTEM",
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item(key = "profile_prefs_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
            ) {
                ProfileToggleRow(
                    title = "Save to Music/TEWW Music",
                    subtitle = "Export downloaded tracks to your phone's Music folder via MediaStore",
                    checked = preferences.exportToMusicFolder,
                    onCheckedChange = onToggleExportToMusicFolder,
                    switchTag = "settings_export_music_switch"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileToggleRow(
                    title = "Wi-Fi only downloads",
                    subtitle = "Prevent audio downloads over cellular data",
                    checked = preferences.wifiOnlyDownloads,
                    onCheckedChange = onToggleWifiOnlyDownloads,
                    switchTag = "settings_wifi_only_switch"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileSimpleRow(
                    title = "Preview animated splash",
                    subtitle = "Replay the TEWW wave animation",
                    onClick = onReplaySplash,
                    tag = "settings_replay_splash_row"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileSimpleRow(
                    title = "Preview welcome tour (8.5s)",
                    subtitle = "Replay the new-user Optical Liquid Glass welcome experience",
                    onClick = onReplayWelcome,
                    tag = "settings_replay_welcome_row"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileSimpleRow(
                    title = "Open-source stack & licenses",
                    subtitle = "NewPipeExtractor, Media3, LRCLIB, zero tracking",
                    onClick = onOpenLicenses,
                    tag = "settings_licenses_row"
                )
                HorizontalDivider(
                    color = c.border,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                ProfileSimpleRow(
                    title = "Clear local library",
                    subtitle = "Remove all imported songs and local playlists",
                    onClick = onRequestClearLibrary,
                    tag = "settings_clear_library_row",
                    isDestructive = true
                )
            }
        }
    }
}

@Composable
private fun ProfileStatBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(c.bg.copy(alpha = 0.55f))
            .border(1.dp, c.border, RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = c.text,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = c.muted,
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        EditorialSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Composable
private fun ProfileSimpleRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String,
    isDestructive: Boolean = false
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isDestructive) c.coral else c.text
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        ChevronRightIcon(tint = c.muted, size = 18.dp)
    }
}
