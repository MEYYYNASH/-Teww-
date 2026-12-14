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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.LinkIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.PlusIcon
import com.example.ui.components.VinylCroppedIllustration
import com.example.ui.theme.LocalTewwColors
import java.util.Calendar

@Composable
fun HomeScreen(
    songs: List<SongEntity>,
    currentSong: SongEntity?,
    isPlaying: Boolean,
    isImportingFiles: Boolean,
    bottomContentPadding: Dp,
    onImportAudioClick: () -> Unit,
    onPasteLinkClick: () -> Unit,
    onImportPlaylistClick: () -> Unit,
    onJumpBackInClick: (SongEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit
) {
    val c = LocalTewwColors.current
    val greeting = remember { timeGreeting() }
    val featuredSong = currentSong ?: songs.firstOrNull()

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
        // Editorial header: small greeting above big Fraunces serif title
        item(key = "home_header") {
            Column(modifier = Modifier.padding(bottom = 12.dp)) {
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
        }

        if (songs.isEmpty()) {
            // Empty-state hero card with cropped vinyl-record illustration on the right
            item(key = "home_empty_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(28.dp))
                        .testTag("home_empty_card")
                ) {
                    VinylCroppedIllustration(
                        modifier = Modifier
                            .matchParentSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .padding(start = 24.dp, top = 28.dp, bottom = 28.dp, end = 12.dp)
                    ) {
                        Text(
                            text = "Your crate is empty",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Songs you add stay on your device.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        EditorialPrimaryButton(
                            text = if (isImportingFiles) "Importing..." else "Import MP3s",
                            enabled = !isImportingFiles,
                            onClick = onImportAudioClick,
                            leadingIcon = { PlusIcon(tint = c.onAccent, size = 18.dp) },
                            modifier = Modifier.testTag("home_import_mp3_button")
                        )
                    }
                }
            }

            // OTHER WAYS TO ADD section
            item(key = "home_other_ways_header") {
                Spacer(modifier = Modifier.height(12.dp))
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
                    subtitle = "Direct audio URL or streaming link",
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
        } else {
            // Jump back in card
            if (featuredSong != null) {
                item(key = "home_jump_back_in") {
                    val isFeaturedActive = currentSong?.id == featuredSong.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(28.dp))
                            .clickable { onJumpBackInClick(featuredSong) }
                            .padding(20.dp)
                            .testTag("home_jump_back_in_card")
                    ) {
                        Text(
                            text = "JUMP BACK IN",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArtThumb(
                                artworkPath = featuredSong.artworkPath,
                                hue = featuredSong.hue,
                                size = 64.dp,
                                cornerRadius = 12.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = featuredSong.title,
                                    style = MaterialTheme.typography.titleLarge,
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
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(c.accent)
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
                                    PauseIcon(tint = c.onAccent, size = 20.dp)
                                } else {
                                    PlayIcon(tint = c.onAccent, size = 20.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Recently added list
            item(key = "home_recently_added_header") {
                Spacer(modifier = Modifier.height(8.dp))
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
                    onRequestRemove = { onRequestRemoveSong(song) }
                )
            }

            // Quick ways to add more
            item(key = "home_populated_other_ways") {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "OTHER WAYS TO ADD",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }

            item(key = "home_populated_import_mp3") {
                EditorialActionRow(
                    title = if (isImportingFiles) "Importing..." else "Import MP3s",
                    subtitle = "Add audio files from this device",
                    onClick = onImportAudioClick,
                    leadingIcon = { PlusIcon(tint = c.accent, size = 20.dp) }
                )
            }

            item(key = "home_populated_paste_link") {
                EditorialActionRow(
                    title = "Paste a link",
                    subtitle = "Direct audio URL or streaming link",
                    onClick = onPasteLinkClick,
                    leadingIcon = { LinkIcon(tint = c.accent, size = 20.dp) }
                )
            }

            item(key = "home_populated_import_playlist") {
                EditorialActionRow(
                    title = "Import a playlist",
                    subtitle = "Tracklist text, CSV, or M3U",
                    onClick = onImportPlaylistClick,
                    leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) }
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
