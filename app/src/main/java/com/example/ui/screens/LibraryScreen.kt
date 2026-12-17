package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LyricsParser
import com.example.data.TracklistParser
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SongEntity
import com.example.ui.LibrarySortOrder
import com.example.ui.LibrarySubTab
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronLeftIcon
import com.example.ui.components.ChevronRightIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPillInput
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.FolderIcon
import com.example.ui.components.HeartIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.PlusIcon
import com.example.ui.components.SearchIcon
import com.example.ui.components.ShuffleIcon
import com.example.ui.components.TimerIcon
import com.example.ui.components.TrashIcon
import com.example.ui.theme.LocalTewwColors
import kotlinx.coroutines.launch
import java.io.File

private enum class SmartPlaylistKind(val title: String, val subtitle: String) {
    MOST_PLAYED("Most Played", "Your top repeated tracks"),
    RECENTLY_ADDED("Recently Added", "Latest imports & downloads"),
    LOSSLESS("Lossless Audio", "FLAC, WAV & ALAC files"),
    HIGH_ENERGY("High Energy", "120+ BPM upbeat tracks")
}

private data class LibraryGroupSummary(
    val key: String,
    val title: String,
    val subtitle: String,
    val artworkPath: String?,
    val hue: Float,
    val songs: List<SongEntity>
)

@Composable
fun LibraryScreen(
    songs: List<SongEntity>,
    likedSongs: List<SongEntity>,
    recentlyPlayed: List<SongEntity>,
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    subTab: LibrarySubTab,
    searchQuery: String,
    sortOrder: LibrarySortOrder,
    openPlaylistId: Long?,
    currentSongId: Long?,
    bottomContentPadding: Dp,
    onSelectSubTab: (LibrarySubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSortOrder: (LibrarySortOrder) -> Unit,
    onOpenPlaylist: (Long?) -> Unit,
    onImportAudioClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onOpenTracklistSheet: () -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onPlayFromQueue: (List<SongEntity>, SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestEditMetadata: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onSearchYouTube: (String) -> Unit,
    duplicateCount: Int = 0,
    missingFileCount: Int = 0,
    onOpenDuplicateCleaner: () -> Unit = {},
    onPlayNextBatch: (List<SongEntity>) -> Unit = {},
    onFavoriteBatch: (List<SongEntity>) -> Unit = {},
    onDeleteBatch: (List<SongEntity>) -> Unit = {},
    onAddBatchToPlaylist: (List<SongEntity>) -> Unit = {}
) {
    val c = LocalTewwColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var openSmartPlaylist by remember(subTab) { mutableStateOf<SmartPlaylistKind?>(null) }
    var openGroupKey by remember(subTab) { mutableStateOf<String?>(null) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedSongIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val openPlaylist = remember(playlists, openPlaylistId) {
        playlists.firstOrNull { it.id == openPlaylistId }
    }

    if (multiSelectMode) {
        BackHandler {
            multiSelectMode = false
            selectedSongIds = emptySet()
        }
    } else if (subTab == LibrarySubTab.LISTS && (openPlaylist != null || openSmartPlaylist != null)) {
        BackHandler {
            if (openSmartPlaylist != null) openSmartPlaylist = null
            else onOpenPlaylist(null)
        }
    } else if ((subTab == LibrarySubTab.ALBUMS || subTab == LibrarySubTab.ARTISTS || subTab == LibrarySubTab.FOLDERS) && openGroupKey != null) {
        BackHandler {
            openGroupKey = null
        }
    }

    val mostPlayedSongs = remember(songs) {
        songs.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(30)
    }
    val recentlyAddedSongs = remember(songs) {
        songs.sortedByDescending { it.createdAt }.take(30)
    }
    val losslessSongs = remember(songs) {
        songs.filter {
            val fmt = it.formatLabel.uppercase()
            fmt == "FLAC" || fmt == "WAV" || fmt == "ALAC" || fmt == "AIFF"
        }
    }
    val highEnergySongs = remember(songs) {
        songs.filter {
            it.bpm >= 120 ||
                it.title.contains("sped up", true) ||
                it.title.contains("remix", true)
        }.sortedByDescending { it.bpm }
    }

    val songsById = remember(songs) { songs.associateBy { it.id } }
    val normalizedSongMap = remember(songs) {
        songs.associateBy { TracklistParser.normalizeForMatch(it.title) }
    }

    val filterAndSort: (List<SongEntity>) -> List<SongEntity> = { source ->
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) source else source.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
        when (sortOrder) {
            LibrarySortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
            LibrarySortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            LibrarySortOrder.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
            LibrarySortOrder.RECENT -> filtered.sortedByDescending { it.lastPlayedAt }
            LibrarySortOrder.DURATION -> filtered.sortedByDescending { it.durationMs }
        }
    }

    val displayedSongs = remember(songs, searchQuery, sortOrder) { filterAndSort(songs) }
    val displayedLiked = remember(likedSongs, searchQuery, sortOrder) { filterAndSort(likedSongs) }
    val allLyricsSongs = remember(songs) { songs.filter { !it.lyricsText.isNullOrBlank() } }
    val displayedLyricsSongs = remember(allLyricsSongs, searchQuery, sortOrder) {
        filterAndSort(allLyricsSongs)
    }
    val syncedLyricsCount = remember(allLyricsSongs) {
        allLyricsSongs.count { LyricsParser.hasSyncedTimestamps(it.lyricsText) }
    }
    val displayedRecent = remember(recentlyPlayed, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) recentlyPlayed else recentlyPlayed.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }
    }

    val albumGroups = remember(songs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        songs.groupBy { it.album.trim().ifBlank { "Singles & Unassigned" } }
            .entries
            .filter { (albumName, grp) ->
                q.isEmpty() || albumName.lowercase().contains(q) || grp.any { it.artist.lowercase().contains(q) }
            }
            .sortedBy { it.key.lowercase() }
            .map { (albumName, grp) ->
                val lead = grp.firstOrNull { !it.artworkPath.isNullOrBlank() } ?: grp.first()
                LibraryGroupSummary(
                    key = albumName,
                    title = albumName,
                    subtitle = "${grp.firstOrNull()?.artist ?: "Various"} · ${grp.size} ${if (grp.size == 1) "track" else "tracks"}",
                    artworkPath = lead.artworkPath,
                    hue = lead.hue,
                    songs = grp.sortedBy { it.title.lowercase() }
                )
            }
    }

    val artistGroups = remember(songs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        songs.groupBy { it.artist.trim().ifBlank { "Unknown Artist" } }
            .entries
            .filter { (artistName, _) -> q.isEmpty() || artistName.lowercase().contains(q) }
            .sortedBy { it.key.lowercase() }
            .map { (artistName, grp) ->
                val lead = grp.firstOrNull { !it.artworkPath.isNullOrBlank() } ?: grp.first()
                LibraryGroupSummary(
                    key = artistName,
                    title = artistName,
                    subtitle = "${grp.size} ${if (grp.size == 1) "song" else "songs"}",
                    artworkPath = lead.artworkPath,
                    hue = lead.hue,
                    songs = grp.sortedBy { it.title.lowercase() }
                )
            }
    }

    val folderGroups = remember(songs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        songs.groupBy { song ->
            val parent = File(song.filePath).parentFile?.name?.takeIf { it.isNotBlank() }
                ?: "Device Audio"
            parent
        }
            .entries
            .filter { (folder, _) -> q.isEmpty() || folder.lowercase().contains(q) }
            .sortedBy { it.key.lowercase() }
            .map { (folder, grp) ->
                val lead = grp.firstOrNull { !it.artworkPath.isNullOrBlank() } ?: grp.first()
                LibraryGroupSummary(
                    key = folder,
                    title = folder,
                    subtitle = "${grp.size} ${if (grp.size == 1) "file" else "files"}",
                    artworkPath = lead.artworkPath,
                    hue = lead.hue,
                    songs = grp.sortedBy { it.title.lowercase() }
                )
            }
    }

    val activeFastScrollList = when (subTab) {
        LibrarySubTab.ALL -> displayedSongs
        LibrarySubTab.LIKED -> displayedLiked
        LibrarySubTab.LYRICS -> displayedLyricsSongs
        else -> emptyList()
    }
    val showFastScroller = (subTab == LibrarySubTab.ALL || subTab == LibrarySubTab.LIKED || subTab == LibrarySubTab.LYRICS) &&
        (sortOrder == LibrarySortOrder.TITLE || sortOrder == LibrarySortOrder.ARTIST) &&
        activeFastScrollList.size > 8 &&
        !multiSelectMode

    val fastScrollIndexMap = remember(activeFastScrollList, sortOrder, subTab, duplicateCount, missingFileCount) {
        val map = linkedMapOf<String, Int>()
        val headerOffset = 1 +
            (if (subTab == LibrarySubTab.ALL && (duplicateCount > 0 || missingFileCount > 0)) 1 else 0) +
            (if (subTab == LibrarySubTab.LYRICS && displayedLyricsSongs.isNotEmpty()) 1 else 0)
        activeFastScrollList.forEachIndexed { idx, song ->
            val targetText = if (sortOrder == LibrarySortOrder.ARTIST) song.artist else song.title
            val ch = targetText.trim().firstOrNull()?.uppercaseChar()
            val label = if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
            if (!map.containsKey(label)) {
                map[label] = idx + headerOffset
            }
        }
        map
    }

    val selectedSongs = remember(songs, selectedSongIds) {
        songs.filter { it.id in selectedSongIds }
    }

    val songCountText = "${songs.size} ${if (songs.size == 1) "song" else "songs"} \u00B7 ${likedSongs.size} favorites"

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_screen"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = if (showFastScroller) 38.dp else 20.dp,
                top = 20.dp,
                bottom = bottomContentPadding + if (multiSelectMode) 76.dp else 0.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "library_header") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (multiSelectMode) "${selectedSongs.size} selected" else songCountText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (multiSelectMode) c.accent else c.muted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Library",
                                style = MaterialTheme.typography.displaySmall,
                                color = c.text
                            )
                        }

                        if (songs.isNotEmpty() && subTab != LibrarySubTab.LISTS) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(if (multiSelectMode) c.accent else c.card)
                                    .border(1.dp, if (multiSelectMode) c.accent else c.border, CircleShape)
                                    .clickable {
                                        multiSelectMode = !multiSelectMode
                                        if (!multiSelectMode) selectedSongIds = emptySet()
                                    }
                                    .padding(horizontal = 12.dp)
                                    .testTag("library_multiselect_toggle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (multiSelectMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                                        contentDescription = if (multiSelectMode) "Exit selection" else "Select multiple tracks",
                                        tint = if (multiSelectMode) c.onAccent else c.text,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (multiSelectMode) "Done" else "Select",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (multiSelectMode) c.onAccent else c.text
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(c.card)
                                .border(1.dp, c.border, CircleShape)
                                .clickable(onClick = onScanFolderClick)
                                .testTag("library_scan_folder_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Scan music folder"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            FolderIcon(tint = c.accent, size = 20.dp)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        EditorialPrimaryButton(
                            text = "Import",
                            onClick = onImportAudioClick,
                            leadingIcon = { PlusIcon(tint = c.onAccent, size = 16.dp) },
                            modifier = Modifier.testTag("library_import_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Scrollable 8-Tab Smart Library Chip Rail
                    val tabItems = listOf(
                        LibrarySubTab.ALL to "Songs",
                        LibrarySubTab.LIKED to "Favorites",
                        LibrarySubTab.RECENT to "Recent",
                        LibrarySubTab.LYRICS to if (allLyricsSongs.isNotEmpty()) "Lyrics (${allLyricsSongs.size})" else "Lyrics",
                        LibrarySubTab.ALBUMS to "Albums",
                        LibrarySubTab.ARTISTS to "Artists",
                        LibrarySubTab.FOLDERS to "Folders",
                        LibrarySubTab.LISTS to "Lists"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabItems.forEachIndexed { idx, (tabEnum, label) ->
                            val active = subTab == tabEnum
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(if (active) c.accent else c.card)
                                    .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                    .clickable { onSelectSubTab(tabEnum) }
                                    .padding(horizontal = 15.dp, vertical = 9.dp)
                                    .testTag("library_segment_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) c.onAccent else c.text
                                )
                            }
                        }
                    }

                    if (subTab != LibrarySubTab.LISTS && songs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        EditorialPillInput(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = "Filter songs, artists, albums...",
                            leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                            modifier = Modifier.testTag("library_filter_input")
                        )
                    }

                    if ((subTab == LibrarySubTab.ALL || subTab == LibrarySubTab.LIKED || subTab == LibrarySubTab.LYRICS) && songs.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LibrarySortOrder.entries, key = { it.name }) { order ->
                                val active = sortOrder == order
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) c.softTint else c.card)
                                        .border(
                                            1.dp,
                                            if (active) c.accent else c.border,
                                            CircleShape
                                        )
                                        .clickable { onSelectSortOrder(order) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = order.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (active) c.accent else c.muted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (subTab) {
                LibrarySubTab.ALL -> {
                    if (duplicateCount > 0 || missingFileCount > 0) {
                        item(key = "library_duplicate_banner") {
                            val bannerText = buildString {
                                if (duplicateCount > 0) append("$duplicateCount duplicate tracks")
                                if (duplicateCount > 0 && missingFileCount > 0) append(" · ")
                                if (missingFileCount > 0) append("$missingFileCount missing files")
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(c.softTint)
                                    .border(1.dp, c.accent.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                                    .clickable(onClick = onOpenDuplicateCleaner)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("library_duplicate_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = "Clean library hygiene issues",
                                    tint = c.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bannerText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.text,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Clean",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.accent
                                )
                            }
                        }
                    }
                    if (displayedSongs.isEmpty()) {
                        item(key = "library_empty_all") {
                            LibraryEmptyStateCard(
                                icon = { FolderIcon(tint = c.accent, size = 28.dp) },
                                heading = if (songs.isEmpty()) "No offline songs yet" else "No matching songs",
                                body = if (songs.isEmpty()) {
                                    "Tap Import to pick audio files, tap the folder icon to scan a directory, or paste a link in Search."
                                } else {
                                    "No songs matched \"$searchQuery\"."
                                },
                                footnote = "Supports MP3, FLAC, WAV, AAC, OGG, and M4A — 100% offline."
                            )
                        }
                    } else {
                        item(key = "library_play_shuffle_bar") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(CircleShape)
                                        .background(c.accent)
                                        .clickable {
                                            displayedSongs.firstOrNull()?.let { first ->
                                                onPlayFromQueue(displayedSongs, first)
                                            }
                                        }
                                        .testTag("library_play_all_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    PlayIcon(tint = c.onAccent, size = 16.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Play",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.onAccent
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(CircleShape)
                                        .background(c.segmentedBg)
                                        .border(1.dp, c.border, CircleShape)
                                        .clickable {
                                            val shuffled = displayedSongs.shuffled()
                                            shuffled.firstOrNull()?.let { first ->
                                                onPlayFromQueue(shuffled, first)
                                            }
                                        }
                                        .testTag("library_shuffle_all_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    ShuffleIcon(tint = c.text, size = 16.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Shuffle",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.text
                                    )
                                }
                            }
                        }
                        items(displayedSongs, key = { it.id }) { song ->
                            SelectableSongRowWrapper(
                                song = song,
                                queueContext = displayedSongs,
                                isCurrent = currentSongId == song.id,
                                multiSelectMode = multiSelectMode,
                                isSelected = song.id in selectedSongIds,
                                onToggleSelect = {
                                    selectedSongIds = if (song.id in selectedSongIds) {
                                        selectedSongIds - song.id
                                    } else {
                                        selectedSongIds + song.id
                                    }
                                },
                                onPlayFromQueue = onPlayFromQueue,
                                onToggleLike = onToggleLike,
                                onRequestAddToList = onRequestAddToList,
                                onRequestEditMetadata = onRequestEditMetadata,
                                onRequestRemoveSong = onRequestRemoveSong
                            )
                        }
                    }
                }

                LibrarySubTab.LIKED -> {
                    if (displayedLiked.isEmpty()) {
                        item(key = "library_empty_liked") {
                            LibraryEmptyStateCard(
                                icon = { HeartIcon(tint = c.accent, filled = false, size = 26.dp) },
                                heading = "No favorites yet",
                                body = "Tap the heart on any song to keep it close.",
                                footnote = "Favorites stay private on this device."
                            )
                        }
                    } else {
                        items(displayedLiked, key = { it.id }) { song ->
                            SelectableSongRowWrapper(
                                song = song,
                                queueContext = displayedLiked,
                                isCurrent = currentSongId == song.id,
                                multiSelectMode = multiSelectMode,
                                isSelected = song.id in selectedSongIds,
                                onToggleSelect = {
                                    selectedSongIds = if (song.id in selectedSongIds) {
                                        selectedSongIds - song.id
                                    } else {
                                        selectedSongIds + song.id
                                    }
                                },
                                onPlayFromQueue = onPlayFromQueue,
                                onToggleLike = onToggleLike,
                                onRequestAddToList = onRequestAddToList,
                                onRequestEditMetadata = onRequestEditMetadata,
                                onRequestRemoveSong = onRequestRemoveSong
                            )
                        }
                    }
                }

                LibrarySubTab.RECENT -> {
                    if (displayedRecent.isEmpty()) {
                        item(key = "library_empty_recent") {
                            LibraryEmptyStateCard(
                                icon = { TimerIcon(tint = c.accent, size = 26.dp) },
                                heading = "Nothing played yet",
                                body = "Songs you play will appear here in chronological order.",
                                footnote = "Listening history never leaves your device."
                            )
                        }
                    } else {
                        items(displayedRecent, key = { "rec_${it.id}" }) { song ->
                            SelectableSongRowWrapper(
                                song = song,
                                queueContext = displayedRecent,
                                isCurrent = currentSongId == song.id,
                                multiSelectMode = multiSelectMode,
                                isSelected = song.id in selectedSongIds,
                                onToggleSelect = {
                                    selectedSongIds = if (song.id in selectedSongIds) {
                                        selectedSongIds - song.id
                                    } else {
                                        selectedSongIds + song.id
                                    }
                                },
                                onPlayFromQueue = onPlayFromQueue,
                                onToggleLike = onToggleLike,
                                onRequestAddToList = onRequestAddToList,
                                onRequestEditMetadata = onRequestEditMetadata,
                                onRequestRemoveSong = onRequestRemoveSong
                            )
                        }
                    }
                }

                LibrarySubTab.LYRICS -> {
                    if (displayedLyricsSongs.isEmpty()) {
                        item(key = "library_empty_lyrics") {
                            LibraryEmptyStateCard(
                                icon = { ListIcon(tint = c.accent, size = 26.dp) },
                                heading = if (allLyricsSongs.isEmpty()) "No saved lyrics yet" else "No matching lyric tracks",
                                body = if (allLyricsSongs.isEmpty()) {
                                    "Songs with synced .lrc timestamps or embedded lyrics are tagged automatically so you can find them right here."
                                } else {
                                    "No tracks with lyrics matched \"$searchQuery\"."
                                },
                                footnote = "Open any track → Lyrics tab or Tools → Sync LRC to fetch or tap-sync lyrics."
                            )
                        }
                    } else {
                        item(key = "library_lyrics_summary") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(c.softTint)
                                    .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("library_lyrics_summary_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${allLyricsSongs.size} tracks with lyrics · $syncedLyricsCount synced .lrc",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.text
                                )
                                Text(
                                    text = "LRC READY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.accent
                                )
                            }
                        }
                        items(displayedLyricsSongs, key = { "lyr_${it.id}" }) { song ->
                            SelectableSongRowWrapper(
                                song = song,
                                queueContext = displayedLyricsSongs,
                                isCurrent = currentSongId == song.id,
                                multiSelectMode = multiSelectMode,
                                isSelected = song.id in selectedSongIds,
                                onToggleSelect = {
                                    selectedSongIds = if (song.id in selectedSongIds) {
                                        selectedSongIds - song.id
                                    } else {
                                        selectedSongIds + song.id
                                    }
                                },
                                onPlayFromQueue = onPlayFromQueue,
                                onToggleLike = onToggleLike,
                                onRequestAddToList = onRequestAddToList,
                                onRequestEditMetadata = onRequestEditMetadata,
                                onRequestRemoveSong = onRequestRemoveSong
                            )
                        }
                    }
                }

                LibrarySubTab.ALBUMS, LibrarySubTab.ARTISTS, LibrarySubTab.FOLDERS -> {
                    val groups = when (subTab) {
                        LibrarySubTab.ALBUMS -> albumGroups
                        LibrarySubTab.ARTISTS -> artistGroups
                        else -> folderGroups
                    }
                    val backLabel = when (subTab) {
                        LibrarySubTab.ALBUMS -> "Albums"
                        LibrarySubTab.ARTISTS -> "Artists"
                        else -> "Folders"
                    }
                    val activeGroup = openGroupKey?.let { key -> groups.firstOrNull { it.key == key } }

                    if (activeGroup != null) {
                        item(key = "group_detail_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.card)
                                        .border(1.dp, c.border, CircleShape)
                                        .clickable { openGroupKey = null }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChevronLeftIcon(tint = c.text, size = 16.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = backLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.text
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeGroup.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeGroup.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted
                                    )
                                }
                            }
                        }
                        items(activeGroup.songs, key = { "grp_${activeGroup.key}_${it.id}" }) { song ->
                            SelectableSongRowWrapper(
                                song = song,
                                queueContext = activeGroup.songs,
                                isCurrent = currentSongId == song.id,
                                multiSelectMode = multiSelectMode,
                                isSelected = song.id in selectedSongIds,
                                onToggleSelect = {
                                    selectedSongIds = if (song.id in selectedSongIds) {
                                        selectedSongIds - song.id
                                    } else {
                                        selectedSongIds + song.id
                                    }
                                },
                                onPlayFromQueue = onPlayFromQueue,
                                onToggleLike = onToggleLike,
                                onRequestAddToList = onRequestAddToList,
                                onRequestEditMetadata = onRequestEditMetadata,
                                onRequestRemoveSong = onRequestRemoveSong
                            )
                        }
                    } else if (groups.isEmpty()) {
                        item(key = "group_empty") {
                            LibraryEmptyStateCard(
                                icon = {
                                    Icon(
                                        imageVector = when (subTab) {
                                            LibrarySubTab.ALBUMS -> Icons.Rounded.Album
                                            LibrarySubTab.ARTISTS -> Icons.Rounded.Person
                                            else -> Icons.Rounded.FolderOpen
                                        },
                                        contentDescription = null,
                                        tint = c.accent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                },
                                heading = "No $backLabel found",
                                body = "Import local audio or download tracks to browse by ${backLabel.lowercase()}.",
                                footnote = "Grouped automatically from embedded audio tags."
                            )
                        }
                    } else {
                        items(groups, key = { "${subTab.name}_${it.key}" }) { group ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(c.card)
                                    .border(1.dp, c.border, RoundedCornerShape(20.dp))
                                    .clickable { openGroupKey = group.key }
                                    .padding(12.dp)
                                    .testTag("library_group_${subTab.name.lowercase()}_${group.key}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CoverArtThumb(
                                    artworkPath = group.artworkPath,
                                    hue = group.hue,
                                    size = 50.dp,
                                    cornerRadius = 14.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = group.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                ChevronRightIcon(tint = c.muted, size = 18.dp)
                            }
                        }
                    }
                }

                LibrarySubTab.LISTS -> {
                    if (openPlaylist != null) {
                        val itemsInList = playlistItems.filter { it.playlistId == openPlaylist.id }
                        val matchedSongs = itemsInList.mapNotNull { item ->
                            item.songId?.let { songsById[it] }
                                ?: item.refTitle?.let { normalizedSongMap[TracklistParser.normalizeForMatch(it)] }
                        }

                        item(key = "playlist_detail_bar") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.card)
                                        .border(1.dp, c.border, CircleShape)
                                        .clickable { onOpenPlaylist(null) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChevronLeftIcon(tint = c.text, size = 16.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Lists",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.text
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = openPlaylist.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${itemsInList.size} ${if (itemsInList.size == 1) "track" else "tracks"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeletePlaylist(openPlaylist) }
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Delete playlist"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    TrashIcon(tint = c.muted, size = 20.dp)
                                }
                            }
                        }

                        if (itemsInList.isEmpty()) {
                            item(key = "playlist_detail_empty") {
                                LibraryEmptyStateCard(
                                    icon = { ListIcon(tint = c.accent, size = 26.dp) },
                                    heading = "Playlist is empty",
                                    body = "Long-press or tap menu on any song in your library to add it here.",
                                    footnote = "Playlists are stored locally in SQLite."
                                )
                            }
                        } else {
                            items(itemsInList, key = { it.id }) { item ->
                                val matchedSong = item.songId?.let { songsById[it] }
                                    ?: item.refTitle?.let { normalizedSongMap[TracklistParser.normalizeForMatch(it)] }

                                if (matchedSong != null) {
                                    EditorialSongRow(
                                        song = matchedSong,
                                        isCurrent = currentSongId == matchedSong.id,
                                        onPlay = {
                                            val queue = matchedSongs.ifEmpty { listOf(matchedSong) }
                                            onPlayFromQueue(queue, matchedSong)
                                        },
                                        onToggleLike = { onToggleLike(matchedSong) },
                                        onRequestAddToList = { onRequestAddToList(matchedSong) },
                                        onRequestEditMetadata = { onRequestEditMetadata(matchedSong) },
                                        onRequestRemove = { onRequestRemoveSong(matchedSong) }
                                    )
                                } else {
                                    SavedReferenceRow(
                                        item = item,
                                        onOpenOriginal = {
                                            val url = item.refSourceUrl
                                            if (!url.isNullOrBlank()) {
                                                onOpenExternalUrl(url)
                                            } else {
                                                val q = "${item.refTitle.orEmpty()} ${item.refArtist.orEmpty()}".trim()
                                                onSearchYouTube(q)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else if (openSmartPlaylist != null) {
                        val activeSmart = openSmartPlaylist!!
                        val smartSongs = when (activeSmart) {
                            SmartPlaylistKind.MOST_PLAYED -> mostPlayedSongs
                            SmartPlaylistKind.RECENTLY_ADDED -> recentlyAddedSongs
                            SmartPlaylistKind.LOSSLESS -> losslessSongs
                            SmartPlaylistKind.HIGH_ENERGY -> highEnergySongs
                        }

                        item(key = "smart_playlist_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.card)
                                        .border(1.dp, c.border, CircleShape)
                                        .clickable { openSmartPlaylist = null }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChevronLeftIcon(tint = c.text, size = 16.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Lists",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.text
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeSmart.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.text
                                    )
                                    Text(
                                        text = "${smartSongs.size} ${if (smartSongs.size == 1) "song" else "songs"} · Smart Playlist",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.accent
                                    )
                                }
                            }
                        }

                        if (smartSongs.isEmpty()) {
                            item(key = "smart_playlist_empty") {
                                LibraryEmptyStateCard(
                                    icon = { ListIcon(tint = c.accent, size = 26.dp) },
                                    heading = "No tracks here yet",
                                    body = when (activeSmart) {
                                        SmartPlaylistKind.MOST_PLAYED -> "Play songs from your library and your top repeats will rank here automatically."
                                        SmartPlaylistKind.RECENTLY_ADDED -> "Download from YouTube or import audio files to populate this list."
                                        SmartPlaylistKind.LOSSLESS -> "Import FLAC or WAV audio files to see your lossless collection here."
                                        SmartPlaylistKind.HIGH_ENERGY -> "Tracks with 120+ BPM or upbeat energy will appear here automatically."
                                    },
                                    footnote = "Smart Playlists update automatically offline."
                                )
                            }
                        } else {
                            items(smartSongs, key = { "smart_${activeSmart.name}_${it.id}" }) { song ->
                                EditorialSongRow(
                                    song = song,
                                    isCurrent = currentSongId == song.id,
                                    onPlay = { onPlayFromQueue(smartSongs, song) },
                                    onToggleLike = { onToggleLike(song) },
                                    onRequestAddToList = { onRequestAddToList(song) },
                                    onRequestEditMetadata = { onRequestEditMetadata(song) },
                                    onRequestRemove = { onRequestRemoveSong(song) }
                                )
                            }
                        }
                    } else {
                        item(key = "smart_playlists_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "SMART PLAYLISTS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.accent,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val cards = listOf(
                                        SmartPlaylistKind.MOST_PLAYED to mostPlayedSongs.size,
                                        SmartPlaylistKind.RECENTLY_ADDED to recentlyAddedSongs.size,
                                        SmartPlaylistKind.HIGH_ENERGY to highEnergySongs.size,
                                        SmartPlaylistKind.LOSSLESS to losslessSongs.size
                                    )
                                    items(cards, key = { it.first.name }) { (kind, count) ->
                                        Column(
                                            modifier = Modifier
                                                .width(164.dp)
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(c.card)
                                                .border(1.dp, c.border, RoundedCornerShape(22.dp))
                                                .clickable { openSmartPlaylist = kind }
                                                .padding(16.dp)
                                                .testTag("smart_playlist_${kind.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = kind.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = c.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "$count ${if (count == 1) "song" else "songs"}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.accent
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = kind.subtitle,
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

                        item(key = "lists_create_action") {
                            EditorialActionRow(
                                title = "Create a playlist",
                                subtitle = "Organize your offline music & saved links",
                                onClick = onCreatePlaylistClick,
                                leadingIcon = { PlusIcon(tint = c.accent, size = 20.dp) },
                                modifier = Modifier.testTag("library_create_playlist_row")
                            )
                        }

                        item(key = "lists_import_action") {
                            EditorialActionRow(
                                title = "Import tracklist or CSV",
                                subtitle = "Paste songs or open a CSV / M3U file",
                                onClick = onOpenTracklistSheet,
                                leadingIcon = { ListIcon(tint = c.accentSecondary, size = 20.dp) }
                            )
                        }

                        if (playlists.isEmpty()) {
                            item(key = "library_empty_lists") {
                                LibraryEmptyStateCard(
                                    icon = { ListIcon(tint = c.accent, size = 26.dp) },
                                    heading = "No playlists yet",
                                    body = "Create a playlist, import a CSV/M3U tracklist, or save a link in Search.",
                                    footnote = "Lists stay on your device and match local audio automatically."
                                )
                            }
                        } else {
                            items(playlists, key = { it.id }) { list ->
                                val count = playlistItems.count { it.playlistId == list.id }
                                EditorialActionRow(
                                    title = list.name,
                                    subtitle = "$count ${if (count == 1) "track" else "tracks"}",
                                    onClick = { onOpenPlaylist(list.id) },
                                    leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) },
                                    trailing = { ChevronRightIcon(tint = c.muted, size = 18.dp) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // A-Z Fast Scroller Rail on right edge when sorting A-Z by Title or Artist
        if (showFastScroller && fastScrollIndexMap.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp, bottom = bottomContentPadding / 2)
                    .clip(CircleShape)
                    .background(c.cardOpaque.copy(alpha = 0.72f))
                    .border(1.dp, c.border, CircleShape)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("library_az_fast_scroller"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                fastScrollIndexMap.forEach { (letter, targetIdx) ->
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 18.dp)
                            .clip(CircleShape)
                            .clickable {
                                scope.launch {
                                    listState.animateScrollToItem(targetIdx)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = c.accent
                        )
                    }
                }
            }
        }

        // Multi-Select Batch Action Dock
        AnimatedVisibility(
            visible = multiSelectMode && selectedSongs.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = bottomContentPadding.coerceAtLeast(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.cardOpaque.copy(alpha = 0.96f))
                    .border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("library_batch_action_bar"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BatchActionButton(
                    icon = Icons.Rounded.QueuePlayNext,
                    label = "Play Next",
                    tint = c.accent,
                    onClick = {
                        onPlayNextBatch(selectedSongs)
                        multiSelectMode = false
                        selectedSongIds = emptySet()
                    }
                )
                BatchActionButton(
                    icon = Icons.Rounded.PlaylistAdd,
                    label = "Add List",
                    tint = c.accentSecondary,
                    onClick = {
                        onAddBatchToPlaylist(selectedSongs)
                    }
                )
                BatchActionButton(
                    icon = Icons.Rounded.FavoriteBorder,
                    label = "Favorite",
                    tint = c.accent,
                    onClick = {
                        onFavoriteBatch(selectedSongs)
                        multiSelectMode = false
                        selectedSongIds = emptySet()
                    }
                )
                BatchActionButton(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete",
                    tint = c.coral,
                    onClick = {
                        onDeleteBatch(selectedSongs)
                        multiSelectMode = false
                        selectedSongIds = emptySet()
                    }
                )
            }
        }
    }
}

@Composable
private fun SelectableSongRowWrapper(
    song: SongEntity,
    queueContext: List<SongEntity>,
    isCurrent: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onPlayFromQueue: (List<SongEntity>, SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestEditMetadata: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (multiSelectMode) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) c.accent else c.card)
                    .border(1.5.dp, if (isSelected) c.accent else c.border, CircleShape)
                    .clickable(onClick = onToggleSelect),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = c.onAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            EditorialSongRow(
                song = song,
                isCurrent = isCurrent,
                onPlay = {
                    if (multiSelectMode) onToggleSelect()
                    else onPlayFromQueue(queueContext, song)
                },
                onToggleLike = { onToggleLike(song) },
                onRequestAddToList = { onRequestAddToList(song) },
                onRequestEditMetadata = { onRequestEditMetadata(song) },
                onRequestRemove = { onRequestRemoveSong(song) }
            )
        }
    }
}

@Composable
private fun BatchActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun LibraryEmptyStateCard(
    icon: @Composable () -> Unit,
    heading: String,
    body: String,
    footnote: String
) {
    val c = LocalTewwColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(c.softTint),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = heading,
            style = MaterialTheme.typography.headlineMedium,
            color = c.text,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = c.muted,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = footnote,
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SavedReferenceRow(
    item: PlaylistItemEntity,
    onOpenOriginal: () -> Unit
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenOriginal)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtThumb(
            artworkPath = null,
            hue = item.refHue,
            size = 48.dp,
            cornerRadius = 12.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.refTitle?.takeIf { it.isNotBlank() } ?: "Saved track",
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val artistLabel = item.refArtist?.takeIf { it.isNotBlank() } ?: "Unknown artist"
            val providerLabel = item.refProvider?.takeIf { it.isNotBlank() } ?: "Reference"
            Text(
                text = "$artistLabel \u00B7 $providerLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(c.softTint),
            contentAlignment = Alignment.Center
        ) {
            ArrowUpRightIcon(tint = c.accent, size = 18.dp, contentDescription = "Open original platform")
        }
    }
}
