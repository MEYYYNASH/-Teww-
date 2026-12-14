package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.data.local.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.TewwTab
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.hslColor
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

/**
 * Ambient drifting color orbs (.orb.o1/.o2/.o3) drawn on a lightweight GPU Canvas behind the glass UI.
 */
@Composable
fun AmbientOrbsBackground(
    enabled: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    if (!enabled) return

    val drift1: Float
    val drift2: Float
    val drift3: Float
    if (animationsEnabled) {
        val inf = rememberInfiniteTransition(label = "orbDrift")
        val d1 by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(15_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "o1"
        )
        val d2 by inf.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(20_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "o2"
        )
        val d3 by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "o3"
        )
        drift1 = d1
        drift2 = d2
        drift3 = d3
    } else {
        drift1 = 0.2f
        drift2 = 0.4f
        drift3 = 0.3f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val minDim = size.minDimension
        val orbAlpha = if (c.theme.isLightSurface) 0.52f else 0.44f

        val c1 = Offset(
            x = -minDim * 0.08f + drift1 * minDim * 0.14f,
            y = -minDim * 0.06f + drift1 * minDim * 0.10f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.orb1.copy(alpha = orbAlpha), Color.Transparent),
                center = c1,
                radius = minDim * 0.65f
            ),
            radius = minDim * 0.65f,
            center = c1
        )

        val c2 = Offset(
            x = size.width + minDim * 0.06f - drift2 * minDim * 0.12f,
            y = size.height * 0.36f + drift2 * minDim * 0.10f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.orb2.copy(alpha = orbAlpha), Color.Transparent),
                center = c2,
                radius = minDim * 0.58f
            ),
            radius = minDim * 0.58f,
            center = c2
        )

        val c3 = Offset(
            x = minDim * 0.26f + drift3 * minDim * 0.12f,
            y = size.height * 0.96f - drift3 * minDim * 0.08f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.orb3.copy(alpha = orbAlpha), Color.Transparent),
                center = c3,
                radius = minDim * 0.62f
            ),
            radius = minDim * 0.62f,
            center = c3
        )
    }
}

/**
 * Shared vinyl disc spin angle helper matching AURIX.html's continuous 66 deg/sec rotation.
 */
@Composable
fun rememberVinylSpinAngle(isSpinning: Boolean): Float {
    if (!isSpinning) return 0f
    val inf = rememberInfiniteTransition(label = "vinylSpin")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rot"
    )
    return angle
}

/**
 * Iconic grooved vinyl disc (.disc) with metallic conic highlight, HSL colored center label,
 * and paper spindle hole.
 */
@Composable
fun VinylDiscCanvas(
    hue: Float,
    rotationDegrees: Float,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val labelColor = remember(hue) { hslColor(hue, 62f, 55f) }
    val paperHole = c.paper

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f

        rotate(degrees = rotationDegrees, pivot = center) {
            // Base vinyl black
            drawCircle(color = Color(0xFF15110D), radius = r, center = center)

            // Concentric vinyl grooves
            val grooveCount = 14
            for (i in 1..grooveCount) {
                val frac = 0.30f + (i.toFloat() / grooveCount) * 0.67f
                drawCircle(
                    color = if (i % 2 == 0) Color(0xFF282019) else Color(0xFF1A1410),
                    radius = r * frac,
                    center = center,
                    style = Stroke(width = (r * 0.016f).coerceAtLeast(1f))
                )
            }

            // Conic glossy reflection sweep (.disc::after)
            drawCircle(
                brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.08f to Color.Transparent,
                    0.14f to Color.White.copy(alpha = 0.16f),
                    0.20f to Color.Transparent,
                    0.58f to Color.Transparent,
                    0.64f to Color.White.copy(alpha = 0.12f),
                    0.70f to Color.Transparent,
                    1.00f to Color.Transparent,
                    center = center
                ),
                radius = r,
                center = center
            )

            // Colored center label (26% radius)
            drawCircle(color = labelColor, radius = r * 0.27f, center = center)

            // Subtle label inner ring
            drawCircle(
                color = Color.Black.copy(alpha = 0.14f),
                radius = r * 0.24f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Center paper spindle hole
            drawCircle(color = paperHole, radius = r * 0.055f, center = center)
        }
    }
}

/**
 * Iconic AURIX Record Sleeve cover (.cov): displays embedded ID3 artwork when present,
 * or an HSL colored vinyl sleeve with a peeking black vinyl disc on the right edge.
 */
@Composable
fun RecordSleeveCover(
    artworkPath: String?,
    hue: Float,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    grayscale: Boolean = false
) {
    val c = LocalTewwColors.current
    val artFile = remember(artworkPath) {
        artworkPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val sleeveColor = remember(hue, grayscale) {
        if (grayscale) Color(0xFF9E9A92) else hslColor(hue, 55f, 64f)
    }
    val discLabel = remember(hue, grayscale) {
        if (grayscale) Color(0xFF7B776F) else hslColor(hue, 60f, 48f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(sleeveColor)
    ) {
        if (artFile != null) {
            AsyncImage(
                model = artFile,
                contentDescription = stringResource(R.string.cd_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val discRadius = size.width * 0.36f
                val discCenter = Offset(
                    x = size.width * 0.86f,
                    y = size.height * 0.50f
                )
                drawCircle(color = Color(0xFF14100C), radius = discRadius, center = discCenter)
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = discRadius * 0.72f,
                    center = discCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(color = discLabel, radius = discRadius * 0.30f, center = discCenter)
                drawCircle(color = c.paper, radius = discRadius * 0.08f, center = discCenter)
            }
        }
    }
}

/**
 * Frosted glass card (.gcard) matching AURIX.html's rounded translucent surfaces.
 */
@Composable
fun AurixGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderColor: Color? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalTewwColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = c.glass,
        border = BorderStroke(1.dp, borderColor ?: c.glassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * AURIX pill toggle switch (.tg) with white thumb and smooth spring motion.
 */
@Composable
fun AurixToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) c.acc else c.line,
        animationSpec = tween(260),
        label = "tgTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "tgThumb"
    )

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * 3-bar bouncing audio equalizer (.eq) shown in the Mini Player while playing.
 */
@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val active = isPlaying && animationsEnabled

    val h1: Float
    val h2: Float
    val h3: Float
    if (active) {
        val inf = rememberInfiniteTransition(label = "eq")
        val a by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "e1")
        val b by inf.animateFloat(1f, 0.30f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "e2")
        val d by inf.animateFloat(0.35f, 0.92f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "e3")
        h1 = a; h2 = b; h3 = d
    } else {
        h1 = 0.28f; h2 = 0.45f; h3 = 0.30f
    }

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(h1, h2, h3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.acc)
            )
        }
    }
}

/**
 * Docked floating Mini Player (#mini) matching AURIX.html:
 * spinning disc, title/artist, 3-bar EQ, Prev, glowing Play/Pause, Next, and bottom progress glow bar.
 */
@Composable
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    animationsEnabled: Boolean,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val spin = rememberVinylSpinAngle(playbackState.isPlaying && animationsEnabled)
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(12.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.35f))
                .clip(RoundedCornerShape(26.dp))
                .clickable(onClick = onOpenNowPlaying)
                .testTag("mini_player_bar"),
            shape = RoundedCornerShape(26.dp),
            color = c.glass,
            border = BorderStroke(1.dp, c.glassBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (song.artworkPath != null) {
                        RecordSleeveCover(
                            artworkPath = song.artworkPath,
                            hue = song.hue,
                            cornerRadius = 24.dp,
                            modifier = Modifier.size(46.dp)
                        )
                    } else {
                        VinylDiscCanvas(
                            hue = song.hue,
                            rotationDegrees = spin,
                            modifier = Modifier.size(46.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    EqualizerBars(
                        isPlaying = playbackState.isPlaying,
                        animationsEnabled = animationsEnabled
                    )

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPrevious)
                            .testTag("mini_prev_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "«",
                            fontSize = 20.sp,
                            color = c.ink,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .shadow(6.dp, CircleShape, spotColor = c.acc)
                            .clip(CircleShape)
                            .background(c.acc)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("mini_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (playbackState.isPlaying) "❚❚" else "▶",
                            fontSize = 14.sp,
                            color = c.onAcc,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNext)
                            .testTag("mini_next_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "»",
                            fontSize = 20.sp,
                            color = c.ink,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Bottom inset glowing progress bar (#mini .bar)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(c.line)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(RoundedCornerShape(3.dp))
                            .background(c.acc)
                    )
                }
            }
        }
    }
}

/**
 * Floating translucent glass navigation pill with interactive draggable & holdable glass lens
 * matching AURIX.html's <nav><i class="lens"></i>...</nav>.
 */
@Composable
fun DraggableGlassNavBar(
    selectedTab: TewwTab,
    onTabSelected: (TewwTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val items = remember {
        listOf(
            NavItem(TewwTab.HOME, "Home", Icons.Outlined.Home, "nav_home"),
            NavItem(TewwTab.SEARCH, "Search", Icons.Outlined.Search, "nav_search"),
            NavItem(TewwTab.LIBRARY, "Library", Icons.Outlined.Folder, "nav_library"),
            NavItem(TewwTab.SETTINGS, "Settings", Icons.Outlined.Tune, "nav_settings")
        )
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(66.dp)
                .shadow(16.dp, RoundedCornerShape(99.dp), ambientColor = Color.Black.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(99.dp),
            color = c.glass,
            border = BorderStroke(1.dp, c.glassBorder)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (c.theme.isLightSurface) 0.28f else 0.14f),
                                    Color.White.copy(alpha = 0.02f)
                                )
                            )
                        )
                    }
                    .padding(6.dp)
            ) {
                val density = LocalDensity.current
                val tabWidthDp = maxWidth / items.size
                val tabWidthPx = with(density) { tabWidthDp.toPx() }

                val animatedOffsetDp by animateDpAsState(
                    targetValue = tabWidthDp * selectedTab.index,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    label = "lensOffset"
                )
                val lensScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.09f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                    label = "lensScale"
                )

                val displayOffsetDp = if (isDragging) {
                    with(density) { dragOffsetPx.toDp() }
                } else {
                    animatedOffsetDp
                }

                // Sliding, holdable, draggable frosted glass lens (.lens)
                Box(
                    modifier = Modifier
                        .offset(x = displayOffsetDp)
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .scale(lensScale)
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (c.theme.isLightSurface) 0.55f else 0.24f),
                                    c.acc.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = if (c.theme.isLightSurface) 0.30f else 0.14f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (c.theme.isLightSurface) 0.7f else 0.36f),
                            shape = RoundedCornerShape(99.dp)
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(selectedTab, tabWidthPx) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    isDragging = true
                                    dragOffsetPx = selectedTab.index * tabWidthPx
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    val maxX = tabWidthPx * (items.size - 1)
                                    dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxX)
                                },
                                onDragEnd = {
                                    val targetIdx = (dragOffsetPx / tabWidthPx)
                                        .roundToInt()
                                        .coerceIn(0, items.lastIndex)
                                    isDragging = false
                                    onTabSelected(items[targetIdx].tab)
                                },
                                onDragCancel = { isDragging = false }
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeIdx = if (isDragging) {
                        (dragOffsetPx / tabWidthPx).roundToInt().coerceIn(0, items.lastIndex)
                    } else {
                        selectedTab.index
                    }

                    items.forEachIndexed { idx, item ->
                        val isActive = idx == activeIdx
                        val tint = if (isActive) c.ink else c.mute

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onTabSelected(item.tab) }
                                )
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class NavItem(
    val tab: TewwTab,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun ConfirmRemoveSongDialog(
    song: SongEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.paper,
        titleContentColor = c.ink,
        textContentColor = c.mute,
        title = {
            Text(
                text = "Remove from library?",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = "“${song.title}” and its saved audio file will be deleted from this device.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_remove_song_button")
            ) {
                Text("Remove", color = c.danger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.ink)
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
        containerColor = c.paper,
        titleContentColor = c.ink,
        textContentColor = c.mute,
        title = { Text("Add to list", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (playlists.isEmpty()) {
                    Text(
                        text = "No lists yet. Import a tracklist or paste a song link first.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    playlists.forEach { playlist ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPlaylist(playlist) },
                            color = c.glass,
                            border = BorderStroke(1.dp, c.line),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenImportTracklist) {
                Text("Import tracklist", color = c.acc, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.ink)
            }
        }
    )
}
