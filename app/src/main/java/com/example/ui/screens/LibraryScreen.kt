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
import com.example.ui.LibrarySubTab
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronLeftIcon
import com.example.ui.components.ChevronRightIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSegmentedControl
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.FolderIcon
import com.example.ui.components.HeartIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PlusIcon
import com.example.ui.components.TrashIcon
import com.example.ui.theme.LocalTewwColors

@Composable
fun LibraryScreen(
    songs: List<SongEntity>,
    likedSongs: List<SongEntity>,
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    subTab: LibrarySubTab,
    openPlaylistId: Long?,
    currentSongId: Long?,
    bottomContentPadding: Dp,
    onSelectSubTab: (LibrarySubTab) -> Unit,
    onOpenPlaylist: (Long?) -> Unit,
    onImportAudioClick: () -> Unit,
    onOpenTracklistSheet: () -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onPlayFromQueue: (List<SongEntity>, SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onSearchYouTube: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val openPlaylist = remember(playlists, openPlaylistId) {
        playlists.firstOrNull { it.id == openPlaylistId }
    }

    if (subTab == LibrarySubTab.LISTS && openPlaylist != null) {
        BackHandler { onOpenPlaylist(null) }
    }

    val songsById = remember(songs) { songs.associateBy { it.id } }
    val normalizedSongMap = remember(songs) {
        songs.associateBy { TracklistParser.normalizeForMatch(it.title) }
    }

    val songCountText = "${songs.size} ${if (songs.size == 1) "song" else "songs"} \u00B7 ${likedSongs.size} liked"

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
        // Header: "0 songs · 0 liked" above big "Library" title, with Import button at the right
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

                    Spacer(modifier = Modifier.width(12.dp))

                    EditorialPrimaryButton(
                        text = "Import",
                        onClick = onImportAudioClick,
                        leadingIcon = { PlusIcon(tint = c.onAccent, size = 16.dp) },
                        modifier = Modifier.testTag("library_import_button")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                EditorialSegmentedControl(
                    options = listOf("All songs", "Liked", "Lists"),
                    selectedIndex = when (subTab) {
                        LibrarySubTab.ALL -> 0
                        LibrarySubTab.LIKED -> 1
                        LibrarySubTab.LISTS -> 2
                    },
                    onSelect = { idx ->
                        onSelectSubTab(
                            when (idx) {
                                0 -> LibrarySubTab.ALL
                                1 -> LibrarySubTab.LIKED
                                else -> LibrarySubTab.LISTS
                            }
                        )
                    },
                    testTagPrefix = "library_segment"
                )
            }
        }

        when (subTab) {
            LibrarySubTab.ALL -> {
                if (songs.isEmpty()) {
                    item(key = "library_empty_all") {
                        LibraryEmptyStateCard(
                            icon = { FolderIcon(tint = c.accent, size = 28.dp) },
                            heading = "No songs yet",
                            body = "Tap Import, or add a link from the Search tab.",
                            footnote = "Imported songs play from this device and are never uploaded."
                        )
                    }
                } else {
                    items(songs, key = { it.id }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlayFromQueue(songs, song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
                        )
                    }
                }
            }

            LibrarySubTab.LIKED -> {
                if (likedSongs.isEmpty()) {
                    item(key = "library_empty_liked") {
                        LibraryEmptyStateCard(
                            icon = { HeartIcon(tint = c.accent, filled = false, size = 26.dp) },
                            heading = "No liked songs",
                            body = "Tap the heart on any song to keep it close.",
                            footnote = "Likes stay private on this device."
                        )
                    }
                } else {
                    items(likedSongs, key = { it.id }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlayFromQueue(likedSongs, song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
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
                                        contentDescription = "Delete list"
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
                                heading = "List is empty",
                                body = "Long-press any song in your library to add it here.",
                                footnote = "Lists are stored locally on this device."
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
                                    onRequestRemove = { onRequestRemoveSong(matchedSong) }
                                )
                            } else {
                                SavedReferenceRow(
                                    item = item,
                                    onSearchYouTube = {
                                        val q = "${item.refTitle.orEmpty()} ${item.refArtist.orEmpty()}".trim()
                                        onSearchYouTube(q)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    item(key = "lists_import_action") {
                        EditorialActionRow(
                            title = "Import a playlist",
                            subtitle = "Tracklist text, CSV, or M3U",
                            onClick = onOpenTracklistSheet,
                            leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) }
                        )
                    }

                    if (playlists.isEmpty()) {
                        item(key = "library_empty_lists") {
                            LibraryEmptyStateCard(
                                icon = { ListIcon(tint = c.accent, size = 26.dp) },
                                heading = "No lists yet",
                                body = "Import a tracklist or paste a streaming link in Search.",
                                footnote = "Lists stay on your device and match local MP3s automatically."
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
            .padding(horizontal = 24.dp, vertical = 36.dp),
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
        Spacer(modifier = Modifier.height(20.dp))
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
    onSearchYouTube: () -> Unit
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onSearchYouTube)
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
            ArrowUpRightIcon(tint = c.accent, size = 18.dp, contentDescription = "Search on YouTube")
        }
    }
}
