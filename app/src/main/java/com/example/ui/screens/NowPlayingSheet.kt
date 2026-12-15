package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.data.local.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EqualizerIcon
import com.example.ui.components.HeartIcon
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.QueueIcon
import com.example.ui.components.RepeatIcon
import com.example.ui.components.ShuffleIcon
import com.example.ui.components.SkipNextIcon
import com.example.ui.components.SkipPrevIcon
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.TimerIcon
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.dynamicPlayerBackdrop

private val SPEED_STEPS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/**
 * Full-screen slide-up player with dynamic cover-matched ambient gradient background,
 * Shuffle, Repeat, Queue view, Sleep Timer, Playback Speed, and System Equalizer launcher.
 */
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    keepScreenAwake: Boolean,
    sleepTimerSeconds: Int?,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onOpenEqualizer: () -> Unit
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val view = LocalView.current

    var showQueueSheet by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = {
        when {
            showQueueSheet -> showQueueSheet = false
            showTimerDialog -> showTimerDialog = false
            else -> onClose()
        }
    })

    DisposableEffect(keepScreenAwake) {
        val window = (view.context as? Activity)?.window
        if (keepScreenAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val backdropColors = remember(song.hue, c.bg, c.isDark) {
        dynamicPlayerBackdrop(song.hue, c.bg, c.isDark)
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

    val speedLabel = if (playbackState.playbackSpeed == 1.0f) {
        "1.0\u00D7"
    } else {
        "${String.format(java.util.Locale.US, "%.2f", playbackState.playbackSpeed).trimEnd('0').trimEnd('.')}\u00D7"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backdropColors))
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
            // Top bar: down chevron, title/format, queue button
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

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted
                    )
                    if (song.formatLabel.isNotBlank()) {
                        Text(
                            text = if (song.id < 0L) "STREAM \u00B7 ${song.formatLabel}" else "OFFLINE \u00B7 ${song.formatLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { showQueueSheet = true }
                        .testTag("player_queue_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open queue"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    QueueIcon(tint = c.text, size = 22.dp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Large square cover (32dp radius)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 330.dp)
                    .aspectRatio(1f)
            ) {
                CoverArtThumb(
                    artworkPath = song.artworkPath,
                    hue = song.hue,
                    size = 330.dp,
                    cornerRadius = 32.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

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

                if (song.id > 0L) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onToggleLike(song) }
                            .testTag("player_like_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = if (song.isLiked) "Remove from favorites" else "Add to favorites"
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
            }

            Spacer(modifier = Modifier.height(18.dp))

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

            Spacer(modifier = Modifier.height(18.dp))

            // Full Transport Controls: Shuffle | Prev | 72dp Play-Pause | Next | Repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleShuffle)
                        .testTag("player_shuffle_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Toggle shuffle"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ShuffleIcon(
                        tint = if (playbackState.shuffleEnabled) c.accent else c.muted,
                        size = 21.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .size(52.dp)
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

                Box(
                    modifier = Modifier
                        .size(52.dp)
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

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCycleRepeat)
                        .testTag("player_repeat_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Cycle repeat mode"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val repeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                    RepeatIcon(
                        tint = if (repeatActive) c.accent else c.muted,
                        repeatOne = playbackState.repeatMode == Player.REPEAT_MODE_ONE,
                        size = 21.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Player Utility Pills: Speed | Sleep Timer | Equalizer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Playback Speed pill
                PlayerToolPill(
                    label = speedLabel,
                    active = playbackState.playbackSpeed != 1.0f,
                    onClick = {
                        val idx = SPEED_STEPS.indexOfFirst { kotlin.math.abs(it - playbackState.playbackSpeed) < 0.05f }
                        val next = SPEED_STEPS[(idx + 1) % SPEED_STEPS.size]
                        onSelectSpeed(next)
                    },
                    testTag = "player_speed_button"
                )

                // Sleep Timer pill
                val timerLabel = if (sleepTimerSeconds != null) {
                    val m = sleepTimerSeconds / 60
                    val s = sleepTimerSeconds % 60
                    "$m:${s.toString().padStart(2, '0')}"
                } else "Sleep"

                PlayerToolPill(
                    label = timerLabel,
                    active = sleepTimerSeconds != null,
                    leadingIcon = {
                        TimerIcon(
                            tint = if (sleepTimerSeconds != null) c.accent else c.muted,
                            size = 15.dp
                        )
                    },
                    onClick = { showTimerDialog = true },
                    testTag = "player_timer_button"
                )

                // System Equalizer pill
                PlayerToolPill(
                    label = "EQ",
                    active = false,
                    leadingIcon = { EqualizerIcon(tint = c.muted, size = 15.dp) },
                    onClick = onOpenEqualizer,
                    testTag = "player_eq_button"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showQueueSheet) {
            QueueBottomSheet(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                onSelectIndex = onSelectQueueIndex,
                onDismiss = { showQueueSheet = false }
            )
        }
    }

    if (showTimerDialog) {
        SleepTimerDialog(
            remainingSeconds = sleepTimerSeconds,
            onSelectMinutes = onSetSleepTimer,
            onDismiss = { showTimerDialog = false }
        )
    }
}

@Composable
private fun PlayerToolPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) c.softTint else c.card.copy(alpha = 0.72f))
            .border(1.dp, if (active) c.accent else c.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) leadingIcon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (active) c.accent else c.text
        )
    }
}
