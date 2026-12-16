package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.EditorialSegmentedControl
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.FolderIcon
import com.example.ui.components.HeartIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PlusIcon
import com.example.ui.components.SearchIcon
import com.example.ui.components.TimerIcon
import com.example.ui.components.TrashIcon
import com.example.ui.theme.LocalTewwColors

private enum class SmartPlaylistKind(val title: String, val subtitle: String) {
    MOST_PLAYED("Most Played", "Your top repeated tracks"),
    RECENTLY_ADDED("Recently Added", "Latest imports & downloads"),
    LOSSLESS("Lossless Audio", "FLAC, WAV & ALAC files")
}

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
    onOpenDuplicateCleaner: () -> Unit = {}
) {
    val c = LocalTewwColors.current
    var openSmartPlaylist by remember(subTab) { mutableStateOf<SmartPlaylistKind?>(null) }
    val openPlaylist = remember(playlists, openPlaylistId) {
        playlists.firstOrNull { it.id == openPlaylistId }
    }

    if (subTab == LibrarySubTab.LISTS && (openPlaylist != null || openSmartPlaylist != null)) {
        BackHandler {
            if (openSmartPlaylist != null) openSmartPlaylist = null
            else onOpenPlaylist(null)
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
    val displayedRecent = remember(recentlyPlayed, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) recentlyPlayed else recentlyPlayed.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }
    }

    val songCountText = "${songs.size} ${if (songs.size == 1) "song" else "songs"} \u00B7 ${likedSongs.size} favorites"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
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
                            text = songCountText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Library",
                            style = MaterialTheme.typography.displaySmall,
                            color = c.text
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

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

                Spacer(modifier = Modifier.height(16.dp))

                EditorialSegmentedControl(
                    options = listOf("All", "Favorites", "Recent", "Lists"),
                    selectedIndex = when (subTab) {
                        LibrarySubTab.ALL -> 0
                        LibrarySubTab.LIKED -> 1
                        LibrarySubTab.RECENT -> 2
                        LibrarySubTab.LISTS -> 3
                    },
                    onSelect = { idx ->
                        onSelectSubTab(
                            when (idx) {
                                0 -> LibrarySubTab.ALL
                                1 -> LibrarySubTab.LIKED
                                2 -> LibrarySubTab.RECENT
                                else -> LibrarySubTab.LISTS
                            }
                        )
                    },
                    testTagPrefix = "library_segment"
                )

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

                if ((subTab == LibrarySubTab.ALL || subTab == LibrarySubTab.LIKED) && songs.size > 1) {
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
                if (duplicateCount > 0) {
                    item(key = "library_duplicate_banner") {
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
                                contentDescription = "Clean duplicate tracks",
                                tint = c.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "$duplicateCount duplicate tracks found",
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
                    items(displayedSongs, key = { it.id }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlayFromQueue(displayedSongs, song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestEditMetadata = { onRequestEditMetadata(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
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
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlayFromQueue(displayedLiked, song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestEditMetadata = { onRequestEditMetadata(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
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
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlayFromQueue(displayedRecent, song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestEditMetadata = { onRequestEditMetadata(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
                        )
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
                                body = "Long-press any song in your library to add it here.",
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
                                    SmartPlaylistKind.RECENTLY_ADDED -> "Download from Open Music or import audio files to populate this list."
                                    SmartPlaylistKind.LOSSLESS -> "Import FLAC or WAV audio files to see your lossless collection here."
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
