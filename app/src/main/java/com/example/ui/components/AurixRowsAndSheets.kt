package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SongEntity
import com.example.ui.theme.LocalTewwColors

/**
 * AURIX song row (.item) with frosted glass pill, left accent indicator bar when playing,
 * RecordSleeveCover thumbnail, Artist – duration, animated heart button, and swipe/long-press removal.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AurixSongRow(
    song: SongEntity,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToList: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
            }
            false
        }
    )
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.reset()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val bg by animateColorAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    c.danger.copy(alpha = 0.22f)
                } else Color.Transparent,
                label = "swipeDel"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(bg)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Remove song",
                    tint = c.danger
                )
            }
        }
    ) {
        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .combinedClickable(
                        onClick = onPlay,
                        onLongClick = { menuExpanded = true }
                    )
                    .testTag("song_row_${song.id}"),
                shape = RoundedCornerShape(18.dp),
                color = c.glass,
                border = BorderStroke(1.dp, c.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (isCurrent) {
                                drawRect(
                                    color = c.acc,
                                    topLeft = Offset.Zero,
                                    size = Size(3.5.dp.toPx(), size.height)
                                )
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RecordSleeveCover(
                        artworkPath = song.artworkPath,
                        hue = song.hue,
                        cornerRadius = 10.dp,
                        modifier = Modifier.size(50.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = if (isCurrent) c.acc else c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${song.artist} – ${formatDurationMs(song.durationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleLike)
                            .testTag("like_button_${song.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (song.isLiked) "♥" else "♡",
                            fontSize = 22.sp,
                            color = if (song.isLiked) c.acc else c.ink
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = c.paper
            ) {
                DropdownMenuItem(
                    text = { Text("Add to list", color = c.ink) },
                    leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null, tint = c.acc) },
                    onClick = {
                        menuExpanded = false
                        onAddToList()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Remove song", color = c.danger) },
                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = c.danger) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}

/**
 * Exact AURIX.html bottom sheet (#sheet) for importing tracklists ("Title - Artist"),
 * Spotify CSV exports, or .m3u/.m3u8 playlist files.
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
            .background(Color(0x730A0C18))
            .clickable(onClick = onDismiss)
            .testTag("tracklist_import_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .imePadding()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = c.paper.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, c.glassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "Import tracklist",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Paste songs one per line as Title - Artist, or choose a CSV exported from Spotify or an .m3u playlist file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.mute
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = listName,
                    onValueChange = onListNameChange,
                    singleLine = true,
                    placeholder = { Text("List name", color = c.mute) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.bg.copy(alpha = 0.65f),
                        unfocusedContainerColor = c.bg.copy(alpha = 0.65f),
                        focusedBorderColor = c.acc,
                        unfocusedBorderColor = c.line,
                        focusedTextColor = c.ink,
                        unfocusedTextColor = c.ink
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracklist_name_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = tracklistText,
                    onValueChange = onTracklistTextChange,
                    minLines = 5,
                    maxLines = 7,
                    placeholder = { Text("Song title - Artist", color = c.mute) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.bg.copy(alpha = 0.65f),
                        unfocusedContainerColor = c.bg.copy(alpha = 0.65f),
                        focusedBorderColor = c.acc,
                        unfocusedBorderColor = c.line,
                        focusedTextColor = c.ink,
                        unfocusedTextColor = c.ink
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracklist_body_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onChooseCsvClick,
                        shape = RoundedCornerShape(99.dp),
                        color = c.line,
                        modifier = Modifier.testTag("tracklist_choose_csv_button")
                    ) {
                        Text(
                            text = "Choose CSV",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.ink,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        onClick = onAddListClick,
                        shape = RoundedCornerShape(99.dp),
                        color = c.acc,
                        modifier = Modifier.testTag("tracklist_add_button")
                    ) {
                        Text(
                            text = "Add list",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.onAcc,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
