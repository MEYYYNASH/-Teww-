package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.data.LyricsParser
import com.example.data.local.PlaylistEntity
import com.example.data.local.SongEntity
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.tewwGlassSurface
import com.example.ui.theme.tewwSpringLayout
import com.example.ui.theme.titleStyleForText

/**
 * Calm editorial song row (22dp frosted-glass row with dynamic gradient border,
 * 12dp gradient/embedded cover, Khmer-safe title, artist, and 48dp heart toggle).
 * Long-press opens row actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditorialSongRow(
    song: SongEntity,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onRequestAddToList: () -> Unit,
    onRequestRemove: () -> Unit,
    onRequestEditMetadata: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val rowShape = RoundedCornerShape(18.dp)
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tewwSpringLayout()
                .then(
                    if (isCurrent) {
                        Modifier
                            .shadow(
                                elevation = if (c.isDark) 10.dp else 6.dp,
                                shape = rowShape,
                                ambientColor = c.accent.copy(alpha = 0.14f),
                                spotColor = Color.Black.copy(alpha = if (c.isDark) 0.35f else 0.08f)
                            )
                            .clip(rowShape)
                            .background(if (c.isDark) c.cardOpaque else Color.White)
                            .border(1.dp, c.accent.copy(alpha = if (c.isDark) 0.42f else 0.22f), rowShape)
                    } else {
                        Modifier
                            .clip(rowShape)
                            .background(Color.Transparent)
                    }
                )
                .combinedClickable(
                    onClick = onPlay,
                    onLongClick = { menuExpanded = true }
                )
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                .testTag("song_row_${song.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArtThumb(
                artworkPath = song.artworkPath,
                hue = song.hue,
                size = 48.dp,
                cornerRadius = 12.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = titleStyleForText(
                        song.title,
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                        )
                    ),
                    color = if (isCurrent) c.accent else c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val subtitleText = buildString {
                        append(song.artist)
                        if (song.durationMs > 0L) append(" \u00B7 ${formatDurationMs(song.durationMs)}")
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    LyricsParser.lyricsTagLabel(song.lyricsText)?.let { lyricsTag ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.softTint)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                .testTag("song_lyrics_tag_${song.id}")
                        ) {
                            Text(
                                text = lyricsTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(2.dp))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleLike)
                    .testTag("like_song_${song.id}")
                    .semantics {
                        role = Role.Button
                        contentDescription = if (song.isLiked) "Unlike ${song.title}" else "Like ${song.title}"
                    },
                contentAlignment = Alignment.Center
            ) {
                HeartIcon(
                    tint = if (song.isLiked) c.accent else c.muted.copy(alpha = 0.72f),
                    filled = song.isLiked,
                    size = 19.dp
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { menuExpanded = true }
                    .semantics {
                        role = Role.Button
                        contentDescription = "More options for ${song.title}"
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = null,
                    tint = c.muted.copy(alpha = 0.78f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = c.cardOpaque
        ) {
            DropdownMenuItem(
                text = { Text("Edit metadata", color = c.text) },
                onClick = {
                    menuExpanded = false
                    onRequestEditMetadata()
                }
            )
            DropdownMenuItem(
                text = { Text("Add to playlist", color = c.text) },
                onClick = {
                    menuExpanded = false
                    onRequestAddToList()
                }
            )
            DropdownMenuItem(
                text = { Text("Remove song", color = c.coral) },
                onClick = {
                    menuExpanded = false
                    onRequestRemove()
                }
            )
        }
    }
}

/**
 * Clean 22dp frosted-glass action row used for "Paste a link", "Import a playlist",
 * "Import tracklist or CSV", etc.
 */
@Composable
fun EditorialActionRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {
        ChevronRightIcon(tint = LocalTewwColors.current.muted, size = 18.dp)
    },
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tewwSpringLayout()
            .tewwGlassSurface(
                colors = c,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(c.softTint),
            contentAlignment = Alignment.Center
        ) {
            leadingIcon()
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        trailing()
    }
}

/**
 * Clean editorial bottom sheet for importing a playlist (text, CSV, or M3U).
 */
@Composable
fun TracklistImportSheet(
    listName: String,
    tracklistText: String,
    onListNameChange: (String) -> Unit,
    onTracklistTextChange: (String) -> Unit,
    onChooseCsvClick: () -> Unit,
    onAddListClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Import a playlist",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Paste one song per line (Title - Artist) or pick a CSV or M3U file. Nothing leaves your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )

                Spacer(modifier = Modifier.height(16.dp))

                EditorialPillInput(
                    value = listName,
                    onValueChange = onListNameChange,
                    placeholder = "Playlist name",
                    modifier = Modifier.testTag("tracklist_name_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.bg)
                        .border(1.dp, c.border, RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    if (tracklistText.isEmpty()) {
                        Text(
                            text = "Midnight Drive - Suly Pheng\nTime to Rise - VannDa",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    BasicTextField(
                        value = tracklistText,
                        onValueChange = onTracklistTextChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("tracklist_body_input")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = "Choose file",
                        onClick = onChooseCsvClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tracklist_pick_file_button")
                    )
                    EditorialPrimaryButton(
                        text = "Import",
                        onClick = onAddListClick,
                        enabled = tracklistText.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tracklist_add_button")
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmRemoveSongDialog(
    song: SongEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Remove song?",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            Text(
                text = "Remove \"${song.title}\" from your library and delete its saved audio file on this device.",
                style = MaterialTheme.typography.bodyLarge,
                color = c.muted
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "Remove",
                    color = c.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.muted)
            }
        }
    )
}

@Composable
fun ConfirmClearLibraryDialog(
    songCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Clear library?",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            Text(
                text = if (songCount == 0) {
                    "This removes any saved playlists and cached files from this device."
                } else {
                    "This permanently deletes $songCount saved ${if (songCount == 1) "song" else "songs"} and your local playlists from this device."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = c.muted
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_clear_library_button")
            ) {
                Text(
                    text = "Clear library",
                    color = c.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.muted)
            }
        }
    )
}

@Composable
fun AddToListDialog(
    song: SongEntity,
    playlists: List<PlaylistEntity>,
    onSelectPlaylist: (PlaylistEntity) -> Unit,
    onOpenImportTracklist: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Add to list",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (playlists.isEmpty()) {
                    Text(
                        text = "No lists yet. Create one by importing a playlist.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.muted
                    )
                } else {
                    playlists.forEach { list ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.bg)
                                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                                .clickable { onSelectPlaylist(list) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = list.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.text,
                                modifier = Modifier.weight(1f)
                            )
                            ChevronRightIcon(tint = c.muted, size = 16.dp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenImportTracklist) {
                Text("New list", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = c.muted)
            }
        }
    )
}

@Composable
fun EditMetadataDialog(
    song: SongEntity,
    onSave: (title: String, artist: String, album: String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Edit track metadata",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialPillInput(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Title",
                    modifier = Modifier.testTag("edit_meta_title")
                )
                EditorialPillInput(
                    value = artist,
                    onValueChange = { artist = it },
                    placeholder = "Artist",
                    modifier = Modifier.testTag("edit_meta_artist")
                )
                EditorialPillInput(
                    value = album,
                    onValueChange = { album = it },
                    placeholder = "Album",
                    modifier = Modifier.testTag("edit_meta_album")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, artist, album) },
                modifier = Modifier.testTag("edit_meta_save")
            ) {
                Text("Save", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.muted)
            }
        }
    )
}

@Composable
fun CreatePlaylistDialog(
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "New playlist",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            EditorialPillInput(
                value = name,
                onValueChange = { name = it },
                placeholder = "Playlist name",
                modifier = Modifier.testTag("create_playlist_input")
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name) },
                modifier = Modifier.testTag("create_playlist_confirm")
            ) {
                Text("Create", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.muted)
            }
        }
    )
}

@Composable
fun SleepTimerDialog(
    remainingSeconds: Int?,
    endOfTrackActive: Boolean = false,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val presets = listOf(5, 15, 30, 45, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardOpaque,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Text(
                    text = "Smooth 8-second exponential fade-out before pausing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (endOfTrackActive) {
                    Text(
                        text = "Active: Pausing when current track finishes",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent
                    )
                } else if (remainingSeconds != null) {
                    val mins = remainingSeconds / 60
                    val secs = remainingSeconds % 60
                    Text(
                        text = "Pausing playback in ${mins}:${secs.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent
                    )
                }

                // End of current track option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (endOfTrackActive) c.softTint else c.bg)
                        .border(
                            1.dp,
                            if (endOfTrackActive) c.accent else c.border,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            onSelectMinutes(-1)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("sleep_timer_end_of_track"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "End of current track",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (endOfTrackActive) c.accent else c.text,
                        modifier = Modifier.weight(1f)
                    )
                    ChevronRightIcon(tint = if (endOfTrackActive) c.accent else c.muted, size = 16.dp)
                }

                presets.forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.bg)
                            .border(1.dp, c.border, RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectMinutes(mins)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$mins minutes",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                            modifier = Modifier.weight(1f)
                        )
                        ChevronRightIcon(tint = c.muted, size = 16.dp)
                    }
                }
                if (remainingSeconds != null || endOfTrackActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.softTint)
                            .clickable {
                                onSelectMinutes(0)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Turn off timer",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.coral
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = c.muted)
            }
        }
    )
}

@Composable
fun QueueBottomSheet(
    queue: List<SongEntity>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    smartAutoplayEnabled: Boolean = true,
    onToggleSmartAutoplay: (Boolean) -> Unit = {},
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onRemoveQueueIndex: (Int) -> Unit = {},
    onSortUpcomingByBpm: (ascending: Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val density = LocalDensity.current
    var bpmSortAsc by remember { mutableStateOf(true) }
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss)
            .testTag("queue_bottom_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Up next (${queue.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "Drag handle to reorder · Swipe to remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.segmentedBg)
                                .border(1.dp, c.border, CircleShape)
                                .clickable {
                                    onSortUpcomingByBpm(bpmSortAsc)
                                    bpmSortAsc = !bpmSortAsc
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("queue_sort_bpm_button")
                        ) {
                            Text(
                                text = if (bpmSortAsc) "↑ BPM" else "↓ BPM",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accentSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (smartAutoplayEnabled) c.softTint else c.segmentedBg)
                                .border(
                                    1.dp,
                                    if (smartAutoplayEnabled) c.accent.copy(alpha = 0.5f) else c.border,
                                    CircleShape
                                )
                                .clickable { onToggleSmartAutoplay(!smartAutoplayEnabled) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("queue_autoplay_toggle")
                        ) {
                            Text(
                                text = if (smartAutoplayEnabled) "Autoplay On" else "Autoplay Off",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (smartAutoplayEnabled) c.accent else c.muted
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                val swipeRemovePx = with(density) { 82.dp.toPx() }
                val dragRowStepPx = with(density) { 56.dp.toPx() }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(queue.size, key = { idx -> "${queue[idx].id}_$idx" }) { index ->
                        val item = queue[index]
                        val active = index == currentIndex
                        var swipeX by remember(item.id, index) { mutableFloatStateOf(0f) }
                        var dragAccumY by remember(item.id, index) { mutableFloatStateOf(0f) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(swipeX.roundToInt(), 0) }
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) c.softTint else c.bg)
                                .border(
                                    1.dp,
                                    if (active) c.accent.copy(alpha = 0.4f) else c.border,
                                    RoundedCornerShape(16.dp)
                                )
                                .pointerInput(index, queue.size) {
                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            swipeX = (swipeX + dragAmount).coerceIn(-swipeRemovePx * 1.4f, swipeRemovePx * 1.4f)
                                        },
                                        onDragEnd = {
                                            if (abs(swipeX) > swipeRemovePx) {
                                                onRemoveQueueIndex(index)
                                            }
                                            swipeX = 0f
                                        },
                                        onDragCancel = { swipeX = 0f }
                                    )
                                }
                                .clickable {
                                    onSelectIndex(index)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("queue_item_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .pointerInput(index, queue.size) {
                                        detectVerticalDragGestures(
                                            onDragStart = { dragAccumY = 0f },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumY += dragAmount
                                                if (dragAccumY > dragRowStepPx && index < queue.lastIndex) {
                                                    onMoveQueueItem(index, index + 1)
                                                    dragAccumY = 0f
                                                } else if (dragAccumY < -dragRowStepPx && index > 0) {
                                                    onMoveQueueItem(index, index - 1)
                                                    dragAccumY = 0f
                                                }
                                            },
                                            onDragEnd = { dragAccumY = 0f },
                                            onDragCancel = { dragAccumY = 0f }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Drag to reorder",
                                    tint = c.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            CoverArtThumb(
                                artworkPath = item.artworkPath,
                                hue = item.hue,
                                size = 40.dp,
                                cornerRadius = 10.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (active) c.accent else c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (item.bpm > 0) {
                                        Text(
                                            text = "${item.bpm} BPM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.accentSecondary
                                        )
                                    }
                                    LyricsParser.lyricsTagLabel(item.lyricsText)?.let { lyricsTag ->
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(c.softTint)
                                                .border(1.dp, c.accent.copy(alpha = 0.4f), CircleShape)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = lyricsTag,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.accent
                                            )
                                        }
                                    }
                                }
                            }
                            if (index > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { onMoveQueueItem(index, index - 1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = c.muted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (index < queue.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { onMoveQueueItem(index, index + 1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = c.muted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { onRemoveQueueIndex(index) }
                                    .testTag("queue_remove_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove from queue",
                                    tint = c.muted,
                                    modifier = Modifier.size(15.dp)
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
fun OpenSourceLicensesDialog(
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val items = listOf(
        "NewPipeExtractor" to "GPL-3.0 · Open-source YouTube, YouTube Music & SoundCloud search and stream extraction (zero API keys)",
        "AndroidX Media3 ExoPlayer & Session" to "Apache 2.0 · Offline & streaming audio engine",
        "Jetpack Compose & Material 3" to "Apache 2.0 · Declarative Android UI",
        "Room & SQLite" to "Apache 2.0 · Local offline music & download database",
        "AndroidX DataStore" to "Apache 2.0 · Local theme, download & server preferences",
        "OkHttp" to "Apache 2.0 · 512 KB chunked Range downloads, redirects & HTTP",
        "Coil" to "Apache 2.0 · Embedded & remote artwork rendering",
        "Kotlinx Coroutines" to "Apache 2.0 · Structured concurrency",
        "Fraunces & Inter Typefaces" to "SIL Open Font License 1.1",
        "Public oEmbed, iTunes Lookup & Deezer API" to "Zero-key public track & playlist metadata lookup",
        "Navidrome / Subsonic & Jellyfin APIs" to "Optional self-hosted personal music streaming"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Open-source stack",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "TEWW Music uses 100% open-source libraries, zero paid APIs, zero mandatory API keys, and zero cloud tracking.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.accent
                    )
                }
                items(items.size) { idx ->
                    val (name, desc) = items[idx]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.bg)
                            .border(1.dp, c.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

