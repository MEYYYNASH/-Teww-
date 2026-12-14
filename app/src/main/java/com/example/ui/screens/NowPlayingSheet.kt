package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.example.data.local.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.VinylDiscCanvas
import com.example.ui.components.formatDurationMs
import com.example.ui.components.rememberVinylSpinAngle
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.hslColor
import java.io.File

private enum class NowPlayingView { DISC, LYRICS }

@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    animationsEnabled: Boolean,
    keepScreenAwake: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val context = LocalContext.current
    val c = LocalTewwColors.current
    var activeView by remember { mutableStateOf(NowPlayingView.DISC) }

    // Keep screen awake ONLY while Now Playing is open and user setting is enabled
    DisposableEffect(keepScreenAwake) {
        val window = (context as? Activity)?.window
        if (keepScreenAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(onBack = onClose)

    val spinAngle = rememberVinylSpinAngle(playbackState.isPlaying && animationsEnabled)
    val tonearmAngle by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 12f else -24f,
        animationSpec = tween(
            durationMillis = if (animationsEnabled) 900 else 1,
            easing = FastOutSlowInEasing
        ),
        label = "tonearmAngle"
    )

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }
    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val sliderValue = if (isScrubbing) {
        scrubPosition
    } else {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    val hueGlow = remember(song.hue) { hslColor(song.hue, 75f, 55f, alpha = 0.40f) }
    val sleeveDot = remember(song.hue) { hslColor(song.hue, 60f, 55f, alpha = 0.30f) }
    val artFile = remember(song.artworkPath) {
        song.artworkPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg.copy(alpha = 0.94f))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(hueGlow, Color.Transparent),
                        center = Offset(size.width * 0.50f, size.height * 0.22f),
                        radius = size.maxDimension * 0.58f
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("now_playing_sheet"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar (.nb): Close | Disc/Lyrics seg | Heart
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .testTag("now_playing_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⌄", fontSize = 26.sp, color = c.ink)
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassBorder)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        listOf(NowPlayingView.DISC to "Disc", NowPlayingView.LYRICS to "Lyrics")
                            .forEach { (viewMode, label) ->
                                val active = activeView == viewMode
                                Surface(
                                    onClick = { activeView = viewMode },
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (active) c.acc else Color.Transparent,
                                    modifier = Modifier.testTag("np_tab_${label.lowercase()}")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (active) c.onAcc else c.mute,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                    )
                                }
                            }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(enabled = song.id > 0L) { onToggleLike(song) }
                        .testTag("now_playing_like_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (song.isLiked) "♥" else "♡",
                        fontSize = 24.sp,
                        color = if (song.isLiked) c.acc else c.ink
                    )
                }
            }

            // Center Stage: Turntable Disc + Tonearm + Half Record Sleeve OR Lyrics
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (activeView == NowPlayingView.DISC) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .widthIn(max = 310.dp)
                            .aspectRatio(1f / 1.1f)
                    ) {
                        // Spinning grooved vinyl disc peeking from top of sleeve
                        VinylDiscCanvas(
                            hue = song.hue,
                            rotationDegrees = spinAngle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .align(Alignment.TopCenter)
                        )

                        // Animated Turntable Tonearm (.arm)
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                        ) {
                            val pivotX = size.width * 0.96f
                            val pivotY = size.height * 0.04f
                            val armLength = size.height * 0.54f
                            val armWidth = 6.dp.toPx()

                            rotate(degrees = tonearmAngle, pivot = Offset(pivotX, pivotY)) {
                                // Arm shaft
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(c.mute, c.ink),
                                        startY = pivotY,
                                        endY = pivotY + armLength
                                    ),
                                    topLeft = Offset(pivotX - armWidth / 2f, pivotY),
                                    size = Size(armWidth, armLength),
                                    cornerRadius = CornerRadius(armWidth, armWidth)
                                )
                                // Cartridge headshell (.arm::after)
                                val headW = 14.dp.toPx()
                                val headH = 20.dp.toPx()
                                drawRoundRect(
                                    color = c.ink,
                                    topLeft = Offset(pivotX - headW / 2f, pivotY + armLength - headH * 0.35f),
                                    size = Size(headW, headH),
                                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                )
                            }

                            // Pivot mount ring (.arm::before)
                            drawCircle(
                                color = c.bg,
                                radius = 15.dp.toPx(),
                                center = Offset(pivotX, pivotY)
                            )
                            drawCircle(
                                color = c.ink,
                                radius = 11.dp.toPx(),
                                center = Offset(pivotX, pivotY)
                            )
                        }

                        // Half-overlapping Record Sleeve (.sleeve) anchored at bottom
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxSize(0.49f)
                                .align(Alignment.BottomCenter)
                                .shadow(18.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(20.dp),
                            color = c.paper.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, c.glassBorder)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        drawCircle(
                                            color = sleeveDot,
                                            radius = size.minDimension * 0.42f,
                                            center = Offset(size.width * 0.88f, size.height * 0.22f)
                                        )
                                    }
                            ) {
                                if (artFile != null) {
                                    AsyncImage(
                                        model = artFile,
                                        contentDescription = "Album artwork",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                                                )
                                            )
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 20.dp, vertical = 16.dp)
                                ) {
                                    Text(
                                        text = "TEWW",
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontSize = 30.sp,
                                            letterSpacing = 3.sp
                                        ),
                                        color = if (artFile != null) Color.White else c.ink
                                    )
                                    Text(
                                        text = "Side A, 33⅓ rpm",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (artFile != null) Color.White.copy(alpha = 0.82f) else c.mute
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No lyrics for this song yet.",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                        color = c.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }

            // Bottom Meta + Seek + Transport
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.mute,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Seek bar (.sk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val displayPos = if (isScrubbing) (scrubPosition * durationMs).toLong() else playbackState.positionMs
                    Text(
                        text = formatDurationMs(displayPos),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                    Slider(
                        value = sliderValue,
                        onValueChange = { fraction ->
                            isScrubbing = true
                            scrubPosition = fraction
                        },
                        onValueChangeFinished = {
                            val targetMs = (scrubPosition * durationMs).toLong()
                            isScrubbing = false
                            onSeekTo(targetMs)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = c.acc,
                            activeTrackColor = c.acc,
                            inactiveTrackColor = c.line
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("now_playing_seek_slider")
                    )
                    Text(
                        text = formatDurationMs(playbackState.durationMs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Transport controls (.ctl)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleShuffle)
                            .testTag("now_playing_shuffle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⇄",
                            fontSize = 22.sp,
                            color = if (playbackState.shuffleEnabled) c.acc else c.ink
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPrevious)
                            .testTag("now_playing_previous_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("«", fontSize = 28.sp, color = c.ink)
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .shadow(14.dp, CircleShape, spotColor = c.acc)
                            .clip(CircleShape)
                            .background(c.acc)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("now_playing_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (playbackState.isPlaying) "❚❚" else "▶",
                            fontSize = 22.sp,
                            color = c.onAcc,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNext)
                            .testTag("now_playing_next_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("»", fontSize = 28.sp, color = c.ink)
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCycleRepeat)
                            .testTag("now_playing_repeat_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val isRepeat = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                        Text(
                            text = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) "↻₁" else "↻",
                            fontSize = 22.sp,
                            color = if (isRepeat) c.acc else c.ink
                        )
                    }
                }
            }
        }
    }
}
