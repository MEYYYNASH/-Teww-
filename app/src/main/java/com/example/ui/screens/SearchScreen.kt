package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AudioFileImporter
import com.example.data.local.PlaylistEntity
import com.example.data.local.SongEntity
import com.example.network.ResolvedLinkPreview
import com.example.ui.LinkImportUiState
import com.example.ui.SearchSubTab
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.ChevronUpIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPillInput
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.EditorialSegmentedControl
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.EditorialSwitch
import com.example.ui.components.LinkIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.SearchIcon
import com.example.ui.theme.LocalTewwColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    subTab: SearchSubTab,
    searchQuery: String,
    songs: List<SongEntity>,
    playlists: List<PlaylistEntity>,
    currentSongId: Long?,
    linkState: LinkImportUiState,
    saveCopyToLibrary: Boolean,
    bottomContentPadding: Dp,
    onSelectSubTab: (SearchSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchYouTube: (String) -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestEditMetadata: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onLinkUrlChange: (String) -> Unit,
    onSaveCopyChange: (Boolean) -> Unit,
    onInspectLink: () -> Unit,
    onPlayYouTubePreview: (ResolvedLinkPreview) -> Unit,
    onPlayAudioPreview: (ResolvedLinkPreview) -> Unit,
    onSaveLinkPreview: (ResolvedLinkPreview, PlaylistEntity?) -> Unit,
    onDownloadDirectLink: (ResolvedLinkPreview) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenTracklistSheet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val clipboard = LocalClipboardManager.current
    var howItWorksExpanded by rememberSaveable { mutableStateOf(false) }
    var showPlaylistPickerForLink by remember { mutableStateOf(false) }

    val matchingLocalSongs = remember(searchQuery, songs) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else songs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "search_header") {
            Column {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Paste YouTube, Spotify, Apple Music, or direct audio links — or search YouTube & your library.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(16.dp))
                EditorialSegmentedControl(
                    options = listOf("Link Import", "YouTube"),
                    selectedIndex = if (subTab == SearchSubTab.LINK) 0 else 1,
                    onSelect = { idx ->
                        onSelectSubTab(if (idx == 0) SearchSubTab.LINK else SearchSubTab.YOUTUBE)
                    },
                    testTagPrefix = "search_segment"
                )
            }
        }

        when (subTab) {
            SearchSubTab.LINK -> {
                item(key = "link_import_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(28.dp))
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Paste a music link",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "YouTube, YouTube Music, Spotify, Apple Music (iOS), or direct .mp3 / .flac / .m4a links.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        EditorialPillInput(
                            value = linkState.urlInput,
                            onValueChange = onLinkUrlChange,
                            placeholder = "https://youtu.be/... or Spotify / Apple Music",
                            leadingIcon = { LinkIcon(tint = c.muted, size = 18.dp) },
                            imeAction = ImeAction.Go,
                            onImeAction = onInspectLink,
                            modifier = Modifier.testTag("link_url_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EditorialSecondaryButton(
                                text = "Paste",
                                onClick = {
                                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotEmpty()) {
                                        onLinkUrlChange(pasted)
                                        onShowToast("Link pasted")
                                    } else {
                                        onShowToast("Clipboard is empty")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("link_paste_button")
                            )
                            EditorialPrimaryButton(
                                text = if (linkState.isInspecting) "Inspecting..." else "Inspect",
                                enabled = !linkState.isInspecting && linkState.urlInput.isNotBlank(),
                                onClick = onInspectLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("link_import_button")
                            )
                        }

                        linkState.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.coral
                            )
                        }

                        linkState.statusMessage?.let { status ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.accent
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = c.border, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Save downloaded copy",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text
                                )
                                Text(
                                    text = "Keep direct audio downloads in your offline library.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            EditorialSwitch(
                                checked = saveCopyToLibrary,
                                onCheckedChange = onSaveCopyChange,
                                modifier = Modifier.testTag("link_save_copy_switch")
                            )
                        }
                    }
                }

                // Inspected Link Preview Card
                linkState.preview?.let { preview ->
                    item(key = "link_preview_card") {
                        val hue = remember(preview.title, preview.artist) {
                            AudioFileImporter.deterministicHue("${preview.title}::${preview.artist}")
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(c.card)
                                .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                                .padding(18.dp)
                                .testTag("link_preview_card")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.softTint)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = preview.provider.displayName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.accent
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.segmentedBg)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = preview.contentType.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.muted
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoverArtThumb(
                                    artworkPath = preview.artworkUrl,
                                    hue = hue,
                                    size = 64.dp,
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preview.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = preview.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            if (preview.isDirectDownloadable) {
                                EditorialPrimaryButton(
                                    text = "Download ${preview.formatLabel} Offline",
                                    onClick = { onDownloadDirectLink(preview) },
                                    leadingIcon = { DownloadIcon(tint = c.onAccent, size = 18.dp) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("link_download_direct_button")
                                )
                            } else {
                                // Primary in-app playback option when permitted (YouTube official embed OR Apple Music official 30s preview)
                                if (preview.youtubeVideoId != null) {
                                    EditorialPrimaryButton(
                                        text = "Play in YouTube Player",
                                        onClick = { onPlayYouTubePreview(preview) },
                                        leadingIcon = { PlayIcon(tint = c.onAccent, size = 16.dp) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("link_play_youtube_embed_button")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                } else if (preview.previewAudioUrl != null) {
                                    EditorialPrimaryButton(
                                        text = "Play 30s Apple Music Preview",
                                        onClick = { onPlayAudioPreview(preview) },
                                        leadingIcon = { PlayIcon(tint = c.onAccent, size = 16.dp) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("link_play_apple_preview_button")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EditorialSecondaryButton(
                                        text = "Save Track",
                                        onClick = { onSaveLinkPreview(preview, null) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("link_save_reference_button")
                                    )
                                    EditorialSecondaryButton(
                                        text = "Open ${preview.provider.displayName}",
                                        onClick = { onOpenExternalUrl(preview.sourceUrl) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "${preview.provider.displayName} streams are DRM/platform-protected and cannot be downloaded as raw MP3s. Use Save Track or import your own audio files for offline playback.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )

                                if (playlists.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(CircleShape)
                                            .background(c.bg)
                                            .border(1.dp, c.border, CircleShape)
                                            .clickable { showPlaylistPickerForLink = !showPlaylistPickerForLink }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Add to a specific playlist",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = c.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (showPlaylistPickerForLink) {
                                            ChevronUpIcon(tint = c.muted, size = 16.dp)
                                        } else {
                                            ChevronDownIcon(tint = c.muted, size = 16.dp)
                                        }
                                    }
                                    AnimatedVisibility(visible = showPlaylistPickerForLink) {
                                        Column(
                                            modifier = Modifier.padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            playlists.forEach { pl ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(c.segmentedBg)
                                                        .clickable {
                                                            onSaveLinkPreview(preview, pl)
                                                            showPlaylistPickerForLink = false
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = pl.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                        color = c.text,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    ArrowUpRightIcon(tint = c.accent, size = 15.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "link_source_chips") {
                    val sources = listOf(
                        "YouTube", "YouTube Music", "Spotify", "Apple Music (iOS)", "Direct MP3/FLAC"
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sources.forEach { source ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.card)
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable {
                                        onShowToast("Paste any $source link above and tap Inspect")
                                    }
                                    .padding(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = source,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }

                item(key = "link_import_tracklist_row") {
                    EditorialActionRow(
                        title = "Import tracklist or CSV",
                        subtitle = "Paste songs or open a playlist file",
                        onClick = onOpenTracklistSheet,
                        leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) },
                        modifier = Modifier.testTag("search_import_tracklist_row")
                    )
                }

                item(key = "link_how_it_works_row") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(20.dp))
                            .clickable { howItWorksExpanded = !howItWorksExpanded }
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                            .testTag("how_link_import_works_row")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "How link import & downloads work",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.text,
                                modifier = Modifier.weight(1f)
                            )
                            if (howItWorksExpanded) {
                                ChevronUpIcon(tint = c.muted, size = 18.dp)
                            } else {
                                ChevronDownIcon(tint = c.muted, size = 18.dp)
                            }
                        }
                        AnimatedVisibility(visible = howItWorksExpanded) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "• Direct audio links (.mp3, .flac, .wav, .m4a, .aac, .ogg) download offline via the Download Manager.\n• YouTube links play in-app via YouTube's official embed and save to playlists.\n• Apple Music (iOS) links load official artwork & 30s previews via iTunes Lookup.\n• Spotify links load track info, save to playlists, and open in Spotify. Protected streams are never ripped.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }
            }

            SearchSubTab.YOUTUBE -> {
                item(key = "youtube_search_input") {
                    EditorialPillInput(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = "Search songs or artists on YouTube",
                        leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                        imeAction = ImeAction.Search,
                        onImeAction = {
                            if (searchQuery.isNotBlank()) onSearchYouTube(searchQuery.trim())
                        },
                        modifier = Modifier.testTag("youtube_search_input")
                    )
                }

                item(key = "youtube_quick_chips") {
                    val quickChips = listOf("VannDa", "Suly Pheng", "Chill Mix", "Lo-Fi")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickChips.forEach { chip ->
                            val active = searchQuery.equals(chip, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) c.softTint else c.card)
                                    .border(
                                        1.dp,
                                        if (active) c.accent else c.border,
                                        CircleShape
                                    )
                                    .clickable { onSearchQueryChange(chip) }
                                    .padding(horizontal = 15.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (active) c.accent else c.text
                                )
                            }
                        }
                    }
                }

                item(key = "youtube_result_row") {
                    val trimmed = searchQuery.trim()
                    val rowLabel = if (trimmed.isNotEmpty()) {
                        "Search \"$trimmed\" on YouTube"
                    } else {
                        "Open YouTube Music Search"
                    }
                    EditorialActionRow(
                        title = rowLabel,
                        subtitle = "Opens directly in YouTube",
                        onClick = { onSearchYouTube(trimmed) },
                        leadingIcon = { SearchIcon(tint = c.accent, size = 20.dp) },
                        trailing = { ArrowUpRightIcon(tint = c.muted, size = 20.dp) },
                        modifier = Modifier.testTag("youtube_search_result_row")
                    )
                }

                if (matchingLocalSongs.isNotEmpty()) {
                    item(key = "local_search_header") {
                        Text(
                            text = "IN YOUR OFFLINE LIBRARY (${matchingLocalSongs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accent,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }
                    items(matchingLocalSongs, key = { "loc_${it.id}" }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlaySong(song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestEditMetadata = { onRequestEditMetadata(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
                        )
                    }
                }
            }
        }
    }
}
