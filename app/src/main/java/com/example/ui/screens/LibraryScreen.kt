package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TracklistParser
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SongEntity
import com.example.ui.LibrarySubTab
import com.example.ui.components.AurixGlassCard
import com.example.ui.components.AurixSongRow
import com.example.ui.components.RecordSleeveCover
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
    onSearchYouTube: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val songMap = remember(songs) { songs.associateBy { it.id } }

    // Helper matching AURIX.html's automatic fuzzy title match between imported MP3s & tracklist items
    fun findMatchingLocalSong(item: PlaylistItemEntity): SongEntity? {
        item.songId?.let { id -> songMap[id]?.let { return it } }
        val normTitle = TracklistParser.normalizeForMatch(item.refTitle.orEmpty())
        if (normTitle.length <= 1) return null
        return songs.firstOrNull { TracklistParser.normalizeForMatch(it.title).contains(normTitle) }
    }

    if (subTab == LibrarySubTab.LISTS && openPlaylistId != null) {
        BackHandler { onOpenPlaylist(null) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            item(key = "lib_top") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${songs.size} songs, ${likedSongs.size} liked",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute
                        )
                        Text(
                            text = "Library",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                            color = c.ink
                        )
                    }
                    Surface(
                        onClick = onImportAudioClick,
                        shape = RoundedCornerShape(99.dp),
                        color = c.acc,
                        modifier = Modifier.testTag("library_import_button")
                    ) {
                        Text(
                            text = "Import",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.onAcc,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Segmented control: All songs | Liked | Lists (.seg)
            item(key = "lib_seg") {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassBorder)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        listOf(
                            LibrarySubTab.ALL to "All songs",
                            LibrarySubTab.LIKED to "Liked",
                            LibrarySubTab.LISTS to "Lists"
                        ).forEach { (tab, label) ->
                            val active = subTab == tab
                            Surface(
                                onClick = { onSelectSubTab(tab) },
                                shape = RoundedCornerShape(99.dp),
                                color = if (active) c.acc else c.glass.copy(alpha = 0f),
                                modifier = Modifier.testTag("lib_tab_${tab.name.lowercase()}")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = if (active) c.onAcc else c.mute,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            when (subTab) {
                LibrarySubTab.ALL, LibrarySubTab.LIKED -> {
                    val displayed = if (subTab == LibrarySubTab.ALL) songs else likedSongs
                    if (displayed.isEmpty()) {
                        item(key = "lib_empty") {
                            Text(
                                text = if (songs.isNotEmpty()) {
                                    "Tap ♡ on a song to keep it here."
                                } else {
                                    "No songs yet. Tap Import, or add a link in Search."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.mute,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp)
                            )
                        }
                    } else {
                        items(items = displayed, key = { "lib_${it.id}" }) { song ->
                            AurixSongRow(
                                song = song,
                                isCurrent = song.id == currentSongId,
                                onPlay = { onPlayFromQueue(displayed, song) },
                                onToggleLike = { onToggleLike(song) },
                                onAddToList = { onRequestAddToList(song) },
                                onRemove = { onRequestRemoveSong(song) }
                            )
                        }
                    }
                }

                LibrarySubTab.LISTS -> {
                    val activePlaylist = openPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
                    if (activePlaylist != null) {
                        val itemsInList = playlistItems.filter { it.playlistId == activePlaylist.id }
                        val resolvedPairs = itemsInList.map { it to findMatchingLocalSong(it) }
                        val matchedCount = resolvedPairs.count { it.second != null }
                        val matchedQueue = resolvedPairs.mapNotNull { it.second }

                        item(key = "list_detail_actions") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    onClick = { onOpenPlaylist(null) },
                                    shape = RoundedCornerShape(99.dp),
                                    color = c.line,
                                    modifier = Modifier.testTag("list_back_button")
                                ) {
                                    Text(
                                        text = "‹ Back",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = c.ink,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                                Surface(
                                    onClick = { onDeletePlaylist(activePlaylist) },
                                    shape = RoundedCornerShape(99.dp),
                                    color = c.line,
                                    modifier = Modifier.testTag("list_remove_button")
                                ) {
                                    Text(
                                        text = "Remove list",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = c.ink,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        item(key = "list_detail_header") {
                            Column {
                                Text(
                                    text = activePlaylist.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = c.ink
                                )
                                Text(
                                    text = "$matchedCount of ${itemsInList.size} in your library. Import the missing MP3s and they match automatically.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.mute
                                )
                            }
                        }

                        items(items = resolvedPairs, key = { "plitem_${it.first.id}" }) { (item, matchedSong) ->
                            if (matchedSong != null) {
                                AurixSongRow(
                                    song = matchedSong,
                                    isCurrent = matchedSong.id == currentSongId,
                                    onPlay = { onPlayFromQueue(matchedQueue, matchedSong) },
                                    onToggleLike = { onToggleLike(matchedSong) },
                                    onAddToList = { onRequestAddToList(matchedSong) },
                                    onRemove = { onRequestRemoveSong(matchedSong) }
                                )
                            } else {
                                // Unmatched reference row (.item.miss) with external YouTube search
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(0.70f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable {
                                            val q = listOfNotNull(item.refTitle, item.refArtist)
                                                .filter { it.isNotBlank() && it != "Unknown artist" }
                                                .joinToString(" ")
                                            onSearchYouTube(q)
                                        },
                                    shape = RoundedCornerShape(18.dp),
                                    color = c.glass,
                                    border = BorderStroke(1.dp, c.glassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RecordSleeveCover(
                                            artworkPath = null,
                                            hue = 30f,
                                            cornerRadius = 10.dp,
                                            grayscale = true,
                                            modifier = Modifier.size(50.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.refTitle ?: "Untitled",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = c.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.refArtist ?: "Unknown artist"} – not in your library",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = c.mute,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Search on YouTube",
                                            tint = c.acc,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "import_spotify_btn") {
                            Surface(
                                onClick = onOpenTracklistSheet,
                                shape = RoundedCornerShape(99.dp),
                                color = c.acc,
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .testTag("import_spotify_list_button")
                            ) {
                                Text(
                                    text = "Import Spotify list",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = c.onAcc,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        }

                        if (playlists.isEmpty()) {
                            item(key = "lists_empty") {
                                Text(
                                    text = "Paste a playlist or choose a CSV exported from Spotify. TEWW matches it to the songs you import.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.mute,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp)
                                )
                            }
                        } else {
                            items(items = playlists, key = { "pl_${it.id}" }) { playlist ->
                                val listItems = playlistItems.filter { it.playlistId == playlist.id }
                                val matched = listItems.count { findMatchingLocalSong(it) != null }
                                val ratio = if (listItems.isEmpty()) 0f else matched.toFloat() / listItems.size.toFloat()

                                AurixGlassCard(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable { onOpenPlaylist(playlist.id) }
                                        .testTag("playlist_card_${playlist.id}"),
                                    contentPadding = 16.dp
                                ) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = c.ink
                                    )
                                    Text(
                                        text = "$matched of ${listItems.size} in your library",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.mute
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(c.line)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(c.acc)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "privacy_footer") {
                Text(
                    text = "Imported songs play from this device and are not uploaded anywhere.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.mute,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                )
            }
        }
    }
}
