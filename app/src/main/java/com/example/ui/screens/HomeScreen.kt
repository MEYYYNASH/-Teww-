package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.DailyMix
import com.example.data.ListeningWrappedSummary
import com.example.data.local.SongEntity
import com.example.network.GitHubReleaseItem
import com.example.ui.components.ArtworkGlowPalette
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.DailyMixesShelf
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.FolderIcon
import com.example.ui.components.LinkIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.PlusIcon
import com.example.ui.components.TagReleaseIcon
import com.example.ui.components.VinylCroppedIllustration
import com.example.ui.components.WrappedStatsSnapshotCard
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.paletteForTheme
import com.example.ui.theme.tewwGlassSurface
import java.util.Calendar

@Composable
fun HomeScreen(
    songs: List<SongEntity>,
    recentlyPlayed: List<SongEntity>,
    currentSong: SongEntity?,
    isPlaying: Boolean,
    isImportingFiles: Boolean,
    availableUpdate: GitHubReleaseItem? = null,
    dynamicPalette: ArtworkGlowPalette? = null,
    bottomContentPadding: Dp,
    onImportAudioClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    onPasteLinkClick: () -> Unit,
    onImportPlaylistClick: () -> Unit,
    onOpenReleasesClick: () -> Unit,
    onJumpBackInClick: (SongEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestEditMetadata: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    dailyMixes: List<DailyMix> = emptyList(),
    wrappedSummary: ListeningWrappedSummary = ListeningWrappedSummary(),
    onOpenWrapped: () -> Unit = {},
    onPlayDailyMix: (DailyMix) -> Unit = {},
    onPreviewDailyMix: (DailyMix) -> Unit = {},
    selectedGlassTheme: GlassThemeId = GlassThemeId.MIDNIGHT,
    onSelectGlassTheme: (GlassThemeId) -> Unit = {}
) {
    val c = LocalTewwColors.current
    val greeting = remember { timeGreeting() }
    val featuredSong = currentSong ?: recentlyPlayed.firstOrNull() ?: songs.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Editorial header with floating animated wave emblem
        item(key = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "TEWW Music",
                        style = MaterialTheme.typography.displaySmall,
                        color = c.text
                    )
                }
                TewwAnimatedLogoTile(
                    size = 48.dp,
                    floatHero = true
                )
            }
        }

        if (availableUpdate != null) {
            item(key = "home_update_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(c.softTint)
                        .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenReleasesClick)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("home_update_available_banner"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        TagReleaseIcon(tint = c.onAccent, size = 18.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update available · ${availableUpdate.tagName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap to download & install the latest APK",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Update",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.accent
                    )
                }
            }
        }

        if (songs.isEmpty()) {
            // Empty-state hero card with cropped vinyl-record illustration on the right
            item(key = "home_empty_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
                        .testTag("home_empty_card")
                ) {
                    VinylCroppedIllustration(
                        modifier = Modifier.matchParentSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .padding(start = 24.dp, top = 26.dp, bottom = 26.dp, end = 12.dp)
                    ) {
                        Text(
                            text = "Your crate is empty",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "100% offline-first. Songs stay private on your device.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorialPrimaryButton(
                                text = if (isImportingFiles) "Importing..." else "Import Audio",
                                enabled = !isImportingFiles,
                                onClick = onImportAudioClick,
                                leadingIcon = { PlusIcon(tint = c.onAccent, size = 16.dp) },
                                modifier = Modifier.testTag("home_import_mp3_button")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        EditorialSecondaryButton(
                            text = "Scan Music Folder",
                            enabled = !isImportingFiles,
                            onClick = onScanFolderClick,
                            modifier = Modifier.testTag("home_scan_folder_button")
                        )
                    }
                }
            }

            item(key = "home_quick_start_theme_card") {
                val quickThemes = listOf(
                    GlassThemeId.MIDNIGHT to "Midnight",
                    GlassThemeId.AMOLED to "AMOLED",
                    GlassThemeId.ARCTIC to "Crisp Light"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tewwGlassSurface(colors = c, shape = RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .testTag("home_quick_start_theme_card")
                ) {
                    Text(
                        text = "STUDIO APPEARANCE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pick your glass backdrop while adding tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickThemes.forEach { (themeId, label) ->
                            val isSelected = selectedGlassTheme == themeId
                            val swatch = paletteForTheme(themeId)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) c.softTint else c.segmentedBg)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) c.accent else c.border,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onSelectGlassTheme(themeId) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .semantics {
                                        role = Role.RadioButton
                                        contentDescription = "$label theme"
                                    }
                                    .testTag("home_theme_pill_${themeId.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(swatch.bg)
                                        .border(2.dp, swatch.accent, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) c.accent else c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "home_other_ways_header") {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "OTHER WAYS TO ADD",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }

            item(key = "home_paste_link_row") {
                EditorialActionRow(
                    title = "Paste a link",
                    subtitle = "YouTube, Spotify, or direct audio URL",
                    onClick = onPasteLinkClick,
                    leadingIcon = { LinkIcon(tint = c.accent, size = 20.dp) },
                    modifier = Modifier.testTag("home_paste_link_row")
                )
            }

            item(key = "home_import_playlist_row") {
                EditorialActionRow(
                    title = "Import a playlist",
                    subtitle = "Tracklist text, CSV, or M3U",
                    onClick = onImportPlaylistClick,
                    leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) },
                    modifier = Modifier.testTag("home_import_playlist_row")
                )
            }

            item(key = "home_releases_shortcut_row") {
                EditorialActionRow(
                    title = "App Releases & Changelogs",
                    subtitle = "Check GitHub versions & direct APK updates",
                    onClick = onOpenReleasesClick,
                    leadingIcon = { TagReleaseIcon(tint = c.accentSecondary, size = 20.dp) },
                    modifier = Modifier.testTag("home_releases_row")
                )
            }
        } else {
            // Jump back in frosted glass hero card with dynamic music-color glow
            if (featuredSong != null) {
                item(key = "home_jump_back_in") {
                    val isFeaturedActive = currentSong?.id == featuredSong.id
                    val heroAccent = if (isFeaturedActive && dynamicPalette != null) {
                        dynamicPalette.primaryGlow
                    } else c.accent
                    val heroSecondary = if (isFeaturedActive && dynamicPalette != null) {
                        dynamicPalette.secondaryGlow
                    } else c.accentSecondary
                    val heroOnAccent = if (isFeaturedActive && dynamicPalette != null) {
                        dynamicPalette.onGlow
                    } else c.onAccent

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        heroAccent.copy(alpha = if (c.isDark) 0.16f else 0.10f),
                                        heroSecondary.copy(alpha = if (c.isDark) 0.08f else 0.05f),
                                        c.card.copy(alpha = 0f)
                                    )
                                )
                            )
                            .clickable { onJumpBackInClick(featuredSong) }
                            .padding(20.dp)
                            .testTag("home_jump_back_in_card")
                    ) {
                        Text(
                            text = if (isFeaturedActive && isPlaying) "NOW SPINNING" else "JUMP BACK IN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = heroAccent
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArtThumb(
                                artworkPath = featuredSong.artworkPath,
                                hue = featuredSong.hue,
                                size = 66.dp,
                                cornerRadius = 18.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = featuredSong.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = featuredSong.artist,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = CircleShape,
                                        ambientColor = heroAccent.copy(alpha = 0.45f),
                                        spotColor = heroSecondary.copy(alpha = 0.35f)
                                    )
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(heroAccent, heroSecondary)))
                                    .clickable {
                                        if (isFeaturedActive) {
                                            onTogglePlayPause()
                                        } else {
                                            onJumpBackInClick(featuredSong)
                                        }
                                    }
                                    .semantics {
                                        role = Role.Button
                                        contentDescription =
                                            if (isFeaturedActive && isPlaying) "Pause" else "Play"
                                    }
                                    .testTag("home_jump_back_in_play"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isFeaturedActive && isPlaying) {
                                    PauseIcon(tint = heroOnAccent, size = 20.dp)
                                } else {
                                    PlayIcon(tint = heroOnAccent, size = 20.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Listening Wrapped & Music Stats snapshot card
            item(key = "home_wrapped_snapshot") {
                WrappedStatsSnapshotCard(
                    summary = wrappedSummary,
                    dynamicPalette = dynamicPalette,
                    onClick = onOpenWrapped
                )
            }

            // Personalized Daily Mixes & Mood Playlists
            if (dailyMixes.isNotEmpty()) {
                item(key = "home_daily_mixes_shelf") {
                    DailyMixesShelf(
                        mixes = dailyMixes,
                        dynamicPalette = dynamicPalette,
                        onPlayMix = onPlayDailyMix,
                        onPreviewMix = onPreviewDailyMix
                    )
                }
            }

            // Recently Played frosted glass horizontal shelf
            if (recentlyPlayed.isNotEmpty()) {
                item(key = "home_recently_played_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "RECENTLY PLAYED",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentlyPlayed.take(10), key = { "rp_${it.id}" }) { song ->
                                val isActiveShelf = currentSong?.id == song.id
                                Column(
                                    modifier = Modifier
                                        .width(136.dp)
                                        .tewwGlassSurface(colors = c, shape = RoundedCornerShape(22.dp))
                                        .clickable { onPlaySong(song) }
                                        .padding(10.dp)
                                ) {
                                    CoverArtThumb(
                                        artworkPath = song.artworkPath,
                                        hue = song.hue,
                                        size = 116.dp,
                                        cornerRadius = 14.dp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isActiveShelf) (dynamicPalette?.primaryGlow ?: c.accent) else c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recently added list
            item(key = "home_recently_added_header") {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "RECENTLY ADDED",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            items(songs.take(8), key = { it.id }) { song ->
                EditorialSongRow(
                    song = song,
                    isCurrent = currentSong?.id == song.id,
                    onPlay = { onPlaySong(song) },
                    onToggleLike = { onToggleLike(song) },
                    onRequestAddToList = { onRequestAddToList(song) },
                    onRequestEditMetadata = { onRequestEditMetadata(song) },
                    onRequestRemove = { onRequestRemoveSong(song) }
                )
            }

            // Quick ways to add more
            item(key = "home_populated_other_ways") {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ADD MORE MUSIC",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }

            item(key = "home_populated_scan_folder") {
                EditorialActionRow(
                    title = "Scan a music folder",
                    subtitle = "Import MP3, FLAC, WAV, AAC, OGG, M4A",
                    onClick = onScanFolderClick,
                    leadingIcon = { FolderIcon(tint = c.accent, size = 20.dp) }
                )
            }

            item(key = "home_populated_import_mp3") {
                EditorialActionRow(
                    title = if (isImportingFiles) "Importing..." else "Import audio files",
                    subtitle = "Pick one or more tracks from storage",
                    onClick = onImportAudioClick,
                    leadingIcon = { PlusIcon(tint = c.accent, size = 20.dp) }
                )
            }

            item(key = "home_populated_paste_link") {
                EditorialActionRow(
                    title = "Paste a link",
                    subtitle = "YouTube, Spotify, or direct audio URL",
                    onClick = onPasteLinkClick,
                    leadingIcon = { LinkIcon(tint = c.accent, size = 20.dp) }
                )
            }
        }
    }
}

private fun timeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
}
