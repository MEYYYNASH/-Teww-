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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.SongEntity
import com.example.network.OpenMusicTrack
import com.example.ui.DiscoverSearchUiState
import com.example.ui.LinkImportUiState
import com.example.ui.SearchSubTab
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.ChevronUpIcon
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
import com.example.ui.components.SearchIcon
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.coverGradientForHue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    subTab: SearchSubTab,
    searchQuery: String,
    discoverState: DiscoverSearchUiState,
    songs: List<SongEntity>,
    currentSongId: Long?,
    linkState: LinkImportUiState,
    saveCopyToLibrary: Boolean,
    bottomContentPadding: Dp,
    onSelectSubTab: (SearchSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onDiscoverQueryChange: (String) -> Unit,
    onSubmitDiscoverSearch: (String?) -> Unit,
    onDownloadAndPlayOpenTrack: (OpenMusicTrack) -> Unit,
    onSearchYouTube: (String) -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onLinkUrlChange: (String) -> Unit,
    onSaveCopyChange: (Boolean) -> Unit,
    onSubmitLink: () -> Unit,
    onOpenTracklistSheet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val clipboard = LocalClipboardManager.current
    var howItWorksExpanded by rememberSaveable { mutableStateOf(false) }

    val activeQuery = if (subTab == SearchSubTab.DISCOVER) discoverState.query else searchQuery
    val matchingLocalSongs = remember(activeQuery, songs) {
        val q = activeQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else songs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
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
                    text = "Search open music to download and play, or paste a link.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(18.dp))
                EditorialSegmentedControl(
                    options = listOf("Music", "Link", "YouTube"),
                    selectedIndex = when (subTab) {
                        SearchSubTab.DISCOVER -> 0
                        SearchSubTab.LINK -> 1
                        SearchSubTab.YOUTUBE -> 2
                    },
                    onSelect = { idx ->
                        onSelectSubTab(
                            when (idx) {
                                0 -> SearchSubTab.DISCOVER
                                1 -> SearchSubTab.LINK
                                else -> SearchSubTab.YOUTUBE
                            }
                        )
                    },
                    testTagPrefix = "search_segment"
                )
            }
        }

        when (subTab) {
            SearchSubTab.DISCOVER -> {
                item(key = "discover_search_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(28.dp))
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Search open music",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Free Creative Commons & public-domain audio from Internet Archive. Tap any track to download and play in-app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorialPillInput(
                                value = discoverState.query,
                                onValueChange = onDiscoverQueryChange,
                                placeholder = "Lo-fi, jazz, acoustic, classical...",
                                leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                                imeAction = ImeAction.Search,
                                onImeAction = { onSubmitDiscoverSearch(null) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("discover_search_input")
                            )
                            EditorialPrimaryButton(
                                text = if (discoverState.isSearching) "..." else "Go",
                                enabled = !discoverState.isSearching && discoverState.query.isNotBlank(),
                                onClick = { onSubmitDiscoverSearch(null) },
                                modifier = Modifier.testTag("discover_search_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val quickGenres = listOf("Lo-fi Beats", "Chill Jazz", "Acoustic Guitar", "Piano")
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickGenres.forEach { term ->
                                val active = discoverState.query.equals(term, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) c.softTint else c.bg)
                                        .border(
                                            width = 1.dp,
                                            color = if (active) c.accent else c.border,
                                            shape = CircleShape
                                        )
                                        .clickable { onSubmitDiscoverSearch(term) }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (active) c.accent else c.text
                                    )
                                }
                            }
                        }

                        discoverState.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.text
                            )
                        }
                    }
                }

                if (discoverState.isSearching) {
                    item(key = "discover_loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = c.accent,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Searching open audio catalog...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                } else if (discoverState.results.isNotEmpty()) {
                    item(key = "discover_results_header") {
                        Text(
                            text = "RESULTS (${discoverState.results.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    items(discoverState.results, key = { it.identifier }) { track ->
                        val isDownloading = discoverState.downloadingId == track.identifier
                        val anyDownloading = discoverState.downloadingId != null
                        OpenTrackResultRow(
                            track = track,
                            isDownloading = isDownloading,
                            downloadProgress = if (isDownloading) discoverState.downloadProgress else 0f,
                            enabled = !anyDownloading,
                            onDownloadAndPlay = { onDownloadAndPlayOpenTrack(track) }
                        )
                    }
                } else if (discoverState.hasSearched && discoverState.errorMessage == null) {
                    item(key = "discover_empty_results") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.card)
                                .border(1.dp, c.border, RoundedCornerShape(20.dp))
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "No open MP3 tracks matched \"${discoverState.query}\". Try another keyword or paste a direct audio link.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                }

                if (matchingLocalSongs.isNotEmpty()) {
                    item(key = "discover_local_header") {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "IN YOUR LIBRARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(matchingLocalSongs, key = { "local_${it.id}" }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlaySong(song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
                        )
                    }
                }
            }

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
                            text = "Paste a link",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        EditorialPillInput(
                            value = linkState.urlInput,
                            onValueChange = onLinkUrlChange,
                            placeholder = "https://...",
                            leadingIcon = { LinkIcon(tint = c.muted, size = 18.dp) },
                            imeAction = ImeAction.Go,
                            onImeAction = onSubmitLink,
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
                                text = if (linkState.isImporting) "Importing..." else "Import",
                                enabled = !linkState.isImporting && linkState.urlInput.isNotBlank(),
                                onClick = onSubmitLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("link_import_button")
                            )
                        }

                        if (linkState.isImporting) {
                            Spacer(modifier = Modifier.height(14.dp))
                            LinearProgressIndicator(
                                progress = { linkState.progress.coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                                color = c.accent,
                                trackColor = c.segmentedBg
                            )
                        }

                        linkState.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.text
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

                        linkState.lastStreamingReference?.let { ref ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.softTint)
                                    .clickable { onSearchYouTube("${ref.title} ${ref.artist}".trim()) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Search \"${ref.title}\" on YouTube",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                ArrowUpRightIcon(tint = c.accent, size = 16.dp)
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        HorizontalDivider(color = c.border, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Save a copy",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Keep downloaded audio in your device library.",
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

                item(key = "link_source_chips") {
                    val sources = listOf("Spotify", "YouTube", "Apple Music", "Deezer", "SoundCloud")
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
                                        onShowToast("Paste a $source link above to save its track to Lists")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = source,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
                                text = "How link import works",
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
                                    text = "Direct audio links (.mp3, .m4a, .wav, .flac, .ogg) download straight to this device so you can play them offline. Streaming links from Spotify, YouTube, Apple Music, Deezer, or SoundCloud save the track title and artist to your Lists without extracting audio.",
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
                        placeholder = "Search songs or artists",
                        leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                        imeAction = ImeAction.Search,
                        onImeAction = {
                            if (searchQuery.isNotBlank()) onSearchYouTube(searchQuery.trim())
                        },
                        modifier = Modifier.testTag("youtube_search_input")
                    )
                }

                item(key = "youtube_quick_chips") {
                    val quickChips = listOf("VannDa", "Suly Pheng", "Chill Mix")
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
                                        width = 1.dp,
                                        color = if (active) c.accent else c.border,
                                        shape = CircleShape
                                    )
                                    .clickable { onSearchQueryChange(chip) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("quick_chip_${chip.lowercase().replace(' ', '_')}")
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
                        "Search on YouTube"
                    }
                    EditorialActionRow(
                        title = rowLabel,
                        subtitle = "Opens in YouTube or your browser",
                        onClick = { onSearchYouTube(trimmed) },
                        leadingIcon = { SearchIcon(tint = c.accent, size = 20.dp) },
                        trailing = { ArrowUpRightIcon(tint = c.muted, size = 20.dp) },
                        modifier = Modifier.testTag("youtube_search_result_row")
                    )
                }

                if (matchingLocalSongs.isNotEmpty()) {
                    item(key = "local_search_header") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "IN YOUR LIBRARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    items(matchingLocalSongs, key = { it.id }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlaySong(song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenTrackResultRow(
    track: OpenMusicTrack,
    isDownloading: Boolean,
    downloadProgress: Float,
    enabled: Boolean,
    onDownloadAndPlay: () -> Unit
) {
    val c = LocalTewwColors.current
    val gradient = remember(track.hue, c.isDark) { coverGradientForHue(track.hue, c.isDark) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onDownloadAndPlay)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            .testTag("open_track_${track.identifier}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(gradient))
            ) {
                AsyncImage(
                    model = track.artworkUrl,
                    contentDescription = "Track cover artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isDownloading) c.softTint else c.accent)
                    .clickable(enabled = enabled, onClick = onDownloadAndPlay)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Download and play ${track.title}"
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = c.accent,
                        strokeWidth = 2.dp
                    )
                } else {
                    DownloadIcon(tint = c.onAccent, size = 20.dp)
                }
            }
        }

        if (isDownloading) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { downloadProgress.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = c.accent,
                trackColor = c.segmentedBg
            )
        }
    }
}
