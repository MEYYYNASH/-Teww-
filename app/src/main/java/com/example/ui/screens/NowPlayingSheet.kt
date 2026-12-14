package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.HeartIcon
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.SkipNextIcon
import com.example.ui.components.SkipPrevIcon
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalTewwColors

/**
 * Full-screen slide-up player:
 * down chevron, large square cover (32dp radius), Fraunces serif title with artist below,
 * heart toggle, seek slider with times, and prev / 72dp accent play-pause / next controls.
 */
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    keepScreenAwake: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLike: (SongEntity) -> Unit
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val view = LocalView.current

    BackHandler(onBack = onClose)

    DisposableEffect(keepScreenAwake) {
        val window = (view.context as? Activity)?.window
        if (keepScreenAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val totalMs = playbackState.durationMs.coerceAtLeast(song.durationMs).coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val sliderFraction = if (isScrubbing) {
        scrubFraction
    } else {
        (playbackState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    }
    val shownPositionMs = if (isScrubbing) {
        (scrubFraction * totalMs).toLong()
    } else {
        playbackState.positionMs
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("full_player_sheet"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with down chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .testTag("player_close_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Close player"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ChevronDownIcon(tint = c.text, size = 24.dp)
                }

                Text(
                    text = "NOW PLAYING",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted
                )

                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Large square cover (32dp radius)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 342.dp)
                    .aspectRatio(1f)
            ) {
                CoverArtThumb(
                    artworkPath = song.artworkPath,
                    hue = song.hue,
                    size = 342.dp,
                    cornerRadius = 32.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Serif title, muted artist below, and heart button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyLarge,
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
                        .clickable { onToggleLike(song) }
                        .testTag("player_like_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = if (song.isLiked) "Remove from liked" else "Add to liked"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    HeartIcon(
                        tint = if (song.isLiked) c.accent else c.muted,
                        filled = song.isLiked,
                        size = 24.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Seek slider with elapsed / total times
            Slider(
                value = sliderFraction,
                onValueChange = { value ->
                    isScrubbing = true
                    scrubFraction = value.coerceIn(0f, 1f)
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    onSeekTo((scrubFraction * totalMs).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.segmentedBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(shownPositionMs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
                Text(
                    text = formatDurationMs(totalMs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Transport controls: prev / 72dp accent play-pause / next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("player_prev_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Previous track"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SkipPrevIcon(tint = c.text, size = 26.dp)
                }

                Spacer(modifier = Modifier.width(28.dp))

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (playbackState.isPlaying) {
                        PauseIcon(tint = c.onAccent, size = 28.dp)
                    } else {
                        PlayIcon(tint = c.onAccent, size = 28.dp)
                    }
                }

                Spacer(modifier = Modifier.width(28.dp))

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("player_next_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Next track"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SkipNextIcon(tint = c.text, size = 26.dp)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
