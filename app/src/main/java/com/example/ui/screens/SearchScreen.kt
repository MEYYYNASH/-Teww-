package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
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
import com.example.data.AudioFileImporter
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.PlaylistEntity
import com.example.data.local.SongEntity
import com.example.network.LinkImportService
import com.example.network.MusicSearchFilter
import com.example.network.MusicSearchPlaylist
import com.example.network.MusicSearchTrack
import com.example.network.NewPipeMusicEngine
import com.example.network.ResolvedLinkPreview
import com.example.network.ResolvedLinkTrackItem
import com.example.ui.LinkImportUiState
import com.example.ui.SearchSubTab
import com.example.ui.SongSearchUiState
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.ChevronRightIcon
import com.example.ui.components.ChevronUpIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPillInput
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.EditorialSegmentedControl
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.LinkIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.RefreshIcon
import com.example.ui.components.SearchIcon
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalTewwColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    subTab: SearchSubTab,
    searchQuery: String,
    songSearchState: SongSearchUiState,
    songs: List<SongEntity>,
    downloads: List<DownloadRecordEntity>,
    playlists: List<PlaylistEntity>,
    currentSongId: Long?,
    linkState: LinkImportUiState,
    bottomContentPadding: Dp,
    onSelectSubTab: (SearchSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchFilter: (MusicSearchFilter) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onStreamSearchTrack: (MusicSearchTrack) -> Unit,
    onDownloadSearchTrack: (MusicSearchTrack) -> Unit,
    onOpenSearchPlaylist: (MusicSearchPlaylist) -> Unit,
    onOpenDownloadQueue: () -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestEditMetadata: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onLinkUrlChange: (String) -> Unit,
    onInspectLink: () -> Unit,
    onSelectLinkQuality: (Int) -> Unit,
    onToggleLinkTrackSelection: (String) -> Unit,
    onToggleSelectAllLinkTracks: () -> Unit,
    onPlayLinkPreview: (ResolvedLinkPreview) -> Unit,
    onDownloadLinkPreview: (ResolvedLinkPreview) -> Unit,
    onDownloadSingleCollectionTrack: (ResolvedLinkTrackItem, String?) -> Unit,
    onSaveLinkCollectionAsPlaylist: (ResolvedLinkPreview) -> Unit,
    onSaveLinkPreview: (ResolvedLinkPreview, PlaylistEntity?) -> Unit,
    onOpenTracklistSheet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val clipboard = LocalClipboardManager.current
    var showPlaylistPickerForLink by remember { mutableStateOf(false) }
    var howItWorksExpanded by rememberSaveable { mutableStateOf(false) }

    // Precompute duplicate-check lookup sets for O(1) "Downloaded" badge checks
    val downloadedKeys = remember(songs) {
        buildSet {
            songs.forEach { s ->
                add(NewPipeMusicEngine.normalizeDuplicateKey(s.title, s.artist))
                s.sourceUrl?.let { url ->
                    add(url)
                    LinkImportService.extractYouTubeVideoId(url)?.let { add("yt:$it") }
                }
            }
        }
    }

    val activeDownloadByKey = remember(downloads) {
        buildMap<String, DownloadRecordEntity> {
            downloads.forEach { d ->
                if (d.status == DownloadStatus.DOWNLOADING ||
                    d.status == DownloadStatus.QUEUED ||
                    d.status == DownloadStatus.FAILED
                ) {
                    val key = NewPipeMusicEngine.normalizeDuplicateKey(d.title, d.artist)
                    putIfAbsent(key, d)
                    if (d.sourceUrl.isNotBlank()) putIfAbsent(d.sourceUrl, d)
                    LinkImportService.extractYouTubeVideoId(d.sourceUrl)?.let {
                        putIfAbsent("yt:$it", d)
                    }
                }
            }
        }
    }

    val activeCount = remember(downloads) {
        downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    }

    val matchingLocalSongs = remember(searchQuery, songs) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else songs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    fun isTrackDownloaded(title: String, artist: String, sourceUrl: String?): Boolean {
        val key = NewPipeMusicEngine.normalizeDuplicateKey(title, artist)
        if (key in downloadedKeys) return true
        if (!sourceUrl.isNullOrBlank() && sourceUrl in downloadedKeys) return true
        val vid = sourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) }
        return vid != null && "yt:$vid" in downloadedKeys
    }

    fun findActiveDownload(title: String, artist: String, sourceUrl: String?): DownloadRecordEntity? {
        val vid = sourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) }
        if (vid != null) activeDownloadByKey["yt:$vid"]?.let { return it }
        if (!sourceUrl.isNullOrBlank()) activeDownloadByKey[sourceUrl]?.let { return it }
        return activeDownloadByKey[NewPipeMusicEngine.normalizeDuplicateKey(title, artist)]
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Search & Download",
                            style = MaterialTheme.typography.displaySmall,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Search full songs on YouTube Music or paste any music link to download offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    if (activeCount > 0 || downloads.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (activeCount > 0) c.accent else c.card)
                                .border(
                                    1.dp,
                                    if (activeCount > 0) c.accent else c.border,
                                    CircleShape
                                )
                                .clickable(onClick = onOpenDownloadQueue)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("search_open_queue_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DownloadIcon(
                                    tint = if (activeCount > 0) c.onAccent else c.accent,
                                    size = 15.dp
                                )
                                Text(
                                    text = if (activeCount > 0) "$activeCount" else "Queue",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (activeCount > 0) c.onAccent else c.text
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                EditorialSegmentedControl(
                    options = listOf("Song Search", "Paste Link"),
                    selectedIndex = if (subTab == SearchSubTab.SEARCH) 0 else 1,
                    onSelect = { idx ->
                        onSelectSubTab(if (idx == 0) SearchSubTab.SEARCH else SearchSubTab.LINK)
                    },
                    testTagPrefix = "search_segment"
                )
            }
        }

        when (subTab) {
            SearchSubTab.SEARCH -> {
                item(key = "song_search_box") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorialPillInput(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = "Search songs, artists, or paste a link...",
                                leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                                imeAction = ImeAction.Search,
                                onImeAction = { onSubmitSearch(null) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("song_search_input")
                            )
                            Box(
                                modifier = Modifier
                                    .height(50.dp)
                                    .clip(CircleShape)
                                    .background(c.accent)
                                    .clickable { onSubmitSearch(null) }
                                    .padding(horizontal = 18.dp)
                                    .testTag("song_search_go"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Go",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.onAccent
                                )
                            }
                        }

                        // Songs vs Playlists filter chips
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MusicSearchFilter.entries.forEach { filter ->
                                val active = songSearchState.filter == filter
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) c.softTint else c.card)
                                        .border(
                                            1.dp,
                                            if (active) c.accent else c.border,
                                            CircleShape
                                        )
                                        .clickable { onSelectSearchFilter(filter) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("search_filter_${filter.name.lowercase()}")
                                ) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (active) c.accent else c.muted
                                    )
                                }
                            }
                        }

                        // Quick search suggestion chips when no search yet
                        if (!songSearchState.hasSearched && !songSearchState.isLoading) {
                            val quickChips = listOf("VannDa", "Suly Pheng", "Lo-Fi Beats", "Chill Mix", "Top Hits")
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickChips.forEach { chip ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(c.card)
                                            .border(1.dp, c.border, CircleShape)
                                            .clickable { onSubmitSearch(chip) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = chip,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = c.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (songSearchState.isLoading) {
                    item(key = "song_search_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(c.card)
                                .border(1.dp, c.border, RoundedCornerShape(24.dp))
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = c.accent,
                                    strokeWidth = 2.4.dp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Searching YouTube Music...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                } else if (songSearchState.errorMessage != null) {
                    item(key = "song_search_error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(c.card)
                                .border(1.dp, c.coral.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "Search unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.text
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = songSearchState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            EditorialPrimaryButton(
                                text = "Retry Search",
                                onClick = { onSubmitSearch(null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    // Playlists results
                    if (songSearchState.playlists.isNotEmpty()) {
                        item(key = "search_playlists_label") {
                            Text(
                                text = "PLAYLISTS (${songSearchState.playlists.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        items(songSearchState.playlists, key = { "pl_${it.id}" }) { playlist ->
                            SearchPlaylistRow(
                                playlist = playlist,
                                onOpen = { onOpenSearchPlaylist(playlist) }
                            )
                        }
                    }

                    // Tracks results
                    if (songSearchState.tracks.isNotEmpty()) {
                        item(key = "search_tracks_label") {
                            Text(
                                text = "SONGS · STREAM OR DOWNLOAD (${songSearchState.tracks.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        items(songSearchState.tracks, key = { "tr_${it.id}" }) { track ->
                            val downloaded = isTrackDownloaded(track.title, track.artist, track.sourceUrl)
                            val activeDl = findActiveDownload(track.title, track.artist, track.sourceUrl)
                            SearchSongTrackRow(
                                track = track,
                                isDownloaded = downloaded,
                                activeDownload = activeDl,
                                isResolvingStream = songSearchState.resolvingTrackId == track.id,
                                onStream = { onStreamSearchTrack(track) },
                                onDownload = { onDownloadSearchTrack(track) },
                                onOpenQueue = onOpenDownloadQueue
                            )
                        }
                    } else if (songSearchState.hasSearched && songSearchState.playlists.isEmpty()) {
                        item(key = "song_search_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(c.card)
                                    .border(1.dp, c.border, RoundedCornerShape(24.dp))
                                    .padding(22.dp)
                            ) {
                                Text(
                                    text = "No results found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Try a song title, artist name, or switch to Paste Link to import any URL directly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }

                // Matching local offline songs
                if (matchingLocalSongs.isNotEmpty()) {
                    item(key = "local_search_header") {
                        Text(
                            text = "IN YOUR OFFLINE LIBRARY (${matchingLocalSongs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accentSecondary,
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
                            text = "Universal Download-by-Link",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Paste YouTube, YouTube Music, Spotify, Apple Music, Deezer, SoundCloud, direct audio links (.mp3/.m4a/.flac), or a tracklist.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        EditorialPillInput(
                            value = linkState.urlInput,
                            onValueChange = onLinkUrlChange,
                            placeholder = "Paste link or Artist - Song list...",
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
                                text = if (linkState.isInspecting) "Analyzing..." else "Analyze",
                                enabled = !linkState.isInspecting && linkState.urlInput.isNotBlank(),
                                onClick = onInspectLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("link_import_button")
                            )
                        }

                        if (linkState.isInspecting) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = c.accent,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Extracting metadata & matching audio streams...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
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
                    }
                }

                // Analyzed Link Preview Card (Single Track OR Playlist / Album / Tracklist)
                linkState.preview?.let { preview ->
                    item(key = "link_preview_card") {
                        val hue = remember(preview.title, preview.artist) {
                            AudioFileImporter.deterministicHue("${preview.title}::${preview.artist}")
                        }
                        val alreadyDownloaded = !preview.isCollection &&
                            isTrackDownloaded(preview.title, preview.artist, preview.sourceUrl)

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
                                if (alreadyDownloaded) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981).copy(alpha = 0.18f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Downloaded",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color(0xFF10B981)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoverArtThumb(
                                    artworkPath = preview.artworkUrl,
                                    hue = hue,
                                    size = 68.dp,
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
                                    val durSuffix = if (preview.durationMs > 0L) {
                                        " · ${formatDurationMs(preview.durationMs)}"
                                    } else ""
                                    Text(
                                        text = "${preview.artist}$durSuffix",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!preview.isCollection) {
                                // Audio Quality / Format Selector Chips (M4A/AAC, WebM/Opus, bitrates)
                                if (preview.streamCandidates.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "AUDIO QUALITY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.muted
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        preview.streamCandidates.forEachIndexed { idx, candidate ->
                                            val selected = idx == linkState.selectedQualityIndex
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (selected) c.accent else c.bg)
                                                    .border(
                                                        1.dp,
                                                        if (selected) c.accent else c.border,
                                                        CircleShape
                                                    )
                                                    .clickable { onSelectLinkQuality(idx) }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                                    .testTag("quality_chip_$idx")
                                            ) {
                                                Text(
                                                    text = candidate.qualityChipLabel,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) c.onAccent else c.text
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                val selectedCandidate = preview.streamCandidates
                                    .getOrNull(linkState.selectedQualityIndex)
                                    ?: preview.streamCandidates.firstOrNull()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EditorialPrimaryButton(
                                        text = if (alreadyDownloaded) {
                                            "Play Offline"
                                        } else {
                                            "Download ${selectedCandidate?.extension?.uppercase() ?: preview.formatLabel}"
                                        },
                                        onClick = {
                                            if (alreadyDownloaded) {
                                                onPlayLinkPreview(preview)
                                            } else {
                                                onDownloadLinkPreview(preview)
                                            }
                                        },
                                        leadingIcon = {
                                            if (alreadyDownloaded) {
                                                PlayIcon(tint = c.onAccent, size = 16.dp)
                                            } else {
                                                DownloadIcon(tint = c.onAccent, size = 18.dp)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1.35f)
                                            .testTag("link_download_direct_button")
                                    )
                                    if (!alreadyDownloaded && (selectedCandidate != null || preview.previewAudioUrl != null)) {
                                        EditorialSecondaryButton(
                                            text = "Play",
                                            onClick = { onPlayLinkPreview(preview) },
                                            modifier = Modifier
                                                .weight(0.75f)
                                                .testTag("link_play_preview_button")
                                        )
                                    }
                                }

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
                                            text = "Save link to playlist",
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
                            } else {
                                // Playlist / Album / Tracklist Batch Actions
                                val selectedCount = linkState.selectedTrackIds.size
                                val totalTracks = preview.playlistTracks.size
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EditorialPrimaryButton(
                                        text = if (selectedCount == totalTracks) {
                                            "Download All ($totalTracks)"
                                        } else {
                                            "Download ($selectedCount)"
                                        },
                                        enabled = selectedCount > 0,
                                        onClick = { onDownloadLinkPreview(preview) },
                                        leadingIcon = { DownloadIcon(tint = c.onAccent, size = 17.dp) },
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .testTag("link_download_all_button")
                                    )
                                    EditorialSecondaryButton(
                                        text = "Save Playlist",
                                        enabled = selectedCount > 0,
                                        onClick = { onSaveLinkCollectionAsPlaylist(preview) },
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .testTag("link_save_playlist_button")
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = c.border, thickness = 1.dp)
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "TRACKLIST ($selectedCount/$totalTracks SELECTED)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.muted
                                    )
                                    Text(
                                        text = if (selectedCount == totalTracks) "Clear all" else "Select all",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.accent,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(onClick = onToggleSelectAllLinkTracks)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Multi-select Playlist / Album tracklist rows
                    if (preview.isCollection) {
                        items(preview.playlistTracks, key = { "col_${it.id}" }) { item ->
                            val selected = item.id in linkState.selectedTrackIds
                            val downloaded = isTrackDownloaded(item.title, item.artist, item.sourceUrl)
                            val activeDl = findActiveDownload(item.title, item.artist, item.sourceUrl)
                            CollectionTrackRow(
                                item = item,
                                fallbackArt = preview.artworkUrl,
                                isSelected = selected,
                                isDownloaded = downloaded,
                                activeDownload = activeDl,
                                onToggleSelect = { onToggleLinkTrackSelection(item.id) },
                                onDownloadOne = { onDownloadSingleCollectionTrack(item, preview.artworkUrl) },
                                onOpenQueue = onOpenDownloadQueue
                            )
                        }
                    }
                }

                item(key = "link_import_tracklist_row") {
                    EditorialActionRow(
                        title = "Import tracklist or CSV file",
                        subtitle = "Open a .csv, .m3u, or .txt playlist from device",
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
                                text = "Supported links & download engine",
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
                                    text = "• YouTube & YouTube Music tracks and playlists extract ranked M4A/Opus streams via NewPipeExtractor (no API keys).\n• Spotify, Apple Music, Deezer & SoundCloud links extract title, artist & cover art and match full audio streams automatically.\n• Downloads transfer in 512 KB HTTP Range chunks with automatic mirror failover and save to Library & Music/TEWW Music.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSongTrackRow(
    track: MusicSearchTrack,
    isDownloaded: Boolean,
    activeDownload: DownloadRecordEntity?,
    isResolvingStream: Boolean,
    onStream: () -> Unit,
    onDownload: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onStream)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("search_track_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtThumb(
            artworkPath = track.artworkUrl,
            hue = track.hue,
            size = 54.dp,
            cornerRadius = 12.dp
        )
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
            val durText = if (track.durationMs > 0L) " · ${formatDurationMs(track.durationMs)}" else ""
            Text(
                text = "${track.artist}$durText",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))

        // Instant Stream Preview Button
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(c.segmentedBg)
                .clickable(enabled = !isResolvingStream, onClick = onStream)
                .semantics {
                    role = Role.Button
                    contentDescription = "Preview ${track.title}"
                },
            contentAlignment = Alignment.Center
        ) {
            if (isResolvingStream) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = c.accent,
                    strokeWidth = 2.dp
                )
            } else {
                PlayIcon(tint = c.text, size = 16.dp)
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Smart Download / Progress / Downloaded Badge Button
        DownloadActionPill(
            isDownloaded = isDownloaded,
            activeDownload = activeDownload,
            onDownload = onDownload,
            onOpenQueue = onOpenQueue,
            desc = "Download ${track.title}",
            tag = "download_search_track_${track.id}"
        )
    }
}

@Composable
private fun SearchPlaylistRow(
    playlist: MusicSearchPlaylist,
    onOpen: () -> Unit
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtThumb(
            artworkPath = playlist.artworkUrl,
            hue = playlist.hue,
            size = 54.dp,
            cornerRadius = 12.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val countLabel = if (playlist.trackCount > 0L) " · ${playlist.trackCount} tracks" else ""
            Text(
                text = "${playlist.uploader}$countLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        ChevronRightIcon(tint = c.muted, size = 18.dp)
    }
}

@Composable
private fun CollectionTrackRow(
    item: ResolvedLinkTrackItem,
    fallbackArt: String?,
    isSelected: Boolean,
    isDownloaded: Boolean,
    activeDownload: DownloadRecordEntity?,
    onToggleSelect: () -> Unit,
    onDownloadOne: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val c = LocalTewwColors.current
    val hue = remember(item.title, item.artist) {
        AudioFileImporter.deterministicHue("${item.title}::${item.artist}")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.card)
            .border(
                1.dp,
                if (isSelected) c.accent.copy(alpha = 0.4f) else c.border,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onToggleSelect)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (isSelected) "Selected" else "Not selected",
            tint = if (isSelected) c.accent else c.muted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        CoverArtThumb(
            artworkPath = item.artworkUrl ?: fallbackArt,
            hue = hue,
            size = 44.dp,
            cornerRadius = 10.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val dur = if (item.durationMs > 0L) " · ${formatDurationMs(item.durationMs)}" else ""
            Text(
                text = "${item.artist}$dur",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        DownloadActionPill(
            isDownloaded = isDownloaded,
            activeDownload = activeDownload,
            onDownload = onDownloadOne,
            onOpenQueue = onOpenQueue,
            desc = "Download ${item.title}",
            tag = "download_col_${item.id}"
        )
    }
}

@Composable
private fun DownloadActionPill(
    isDownloaded: Boolean,
    activeDownload: DownloadRecordEntity?,
    onDownload: () -> Unit,
    onOpenQueue: () -> Unit,
    desc: String,
    tag: String
) {
    val c = LocalTewwColors.current
    when {
        isDownloaded -> {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF10B981).copy(alpha = 0.16f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.45f), CircleShape)
                    .semantics {
                        contentDescription = "Already downloaded"
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Downloaded",
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        activeDownload != null && (activeDownload.status == DownloadStatus.DOWNLOADING || activeDownload.status == DownloadStatus.QUEUED) -> {
            val pct = if (activeDownload.totalBytes > 0L) {
                (activeDownload.downloadedBytes.toFloat() / activeDownload.totalBytes.toFloat()).coerceIn(0f, 1f)
            } else -1f
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.softTint)
                    .clickable(onClick = onOpenQueue)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Downloading, open queue"
                    },
                contentAlignment = Alignment.Center
            ) {
                if (pct >= 0f) {
                    CircularProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.size(24.dp),
                        color = c.accent,
                        trackColor = c.border,
                        strokeWidth = 2.6.dp
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = c.accent,
                        strokeWidth = 2.4.dp
                    )
                }
            }
        }
        activeDownload != null && activeDownload.status == DownloadStatus.FAILED -> {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.coral.copy(alpha = 0.16f))
                    .border(1.dp, c.coral.copy(alpha = 0.45f), CircleShape)
                    .clickable(onClick = onDownload)
                    .testTag(tag)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Retry $desc"
                    },
                contentAlignment = Alignment.Center
            ) {
                RefreshIcon(tint = c.coral, size = 18.dp)
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.accent)
                    .clickable(onClick = onDownload)
                    .testTag(tag)
                    .semantics {
                        role = Role.Button
                        contentDescription = desc
                    },
                contentAlignment = Alignment.Center
            ) {
                DownloadIcon(tint = c.onAccent, size = 18.dp)
            }
        }
    }
}
