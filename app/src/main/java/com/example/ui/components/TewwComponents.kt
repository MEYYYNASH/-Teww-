package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.playback.PlaybackUiState
import com.example.ui.TewwTab
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.coverGradientForHue
import com.example.ui.theme.tewwGlassSurface
import java.io.File

/**
 * Floating frosted-glass pill bottom bar (68dp high) with 5 tabs and spring-animated active pill
 * that softly harmonizes with the playing track's dynamic accent color when available.
 */
@Composable
fun FloatingPillNavBar(
    selectedTab: TewwTab,
    onTabSelected: (TewwTab) -> Unit,
    dynamicAccent: Color? = null,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val activeAccent by animateColorAsState(
        targetValue = dynamicAccent ?: c.accent,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "navDynamicAccent"
    )
    val items = listOf(
        Triple(TewwTab.HOME, "Home", "nav_home"),
        Triple(TewwTab.DISCOVER, "YouTube", "nav_youtube"),
        Triple(TewwTab.SEARCH, "Search", "nav_search"),
        Triple(TewwTab.LIBRARY, "Library", "nav_library"),
        Triple(TewwTab.PROFILE, "Profile", "nav_profile")
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = if (c.isDark) 20.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = activeAccent.copy(alpha = if (c.isDark) 0.34f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.14f)
                )
                .tewwGlassSurface(colors = c, shape = CircleShape, strong = true)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.forEach { (tab, label, tag) ->
                val isSelected = selectedTab == tab
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) {
                        activeAccent.copy(alpha = if (c.isDark) 0.22f else 0.14f)
                    } else Color.Transparent,
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    label = "navPillBg"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (isSelected) activeAccent else c.muted,
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    label = "navTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.10f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "navIconScale"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable { onTabSelected(tab) }
                        .testTag(tag)
                        .semantics {
                            role = Role.Tab
                            contentDescription = label
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                    ) {
                        when (tab) {
                            TewwTab.HOME -> HomeIcon(tint = contentTint, size = 19.dp)
                            TewwTab.DISCOVER -> PlayIcon(tint = contentTint, size = 18.dp)
                            TewwTab.SEARCH -> SearchIcon(tint = contentTint, size = 19.dp)
                            TewwTab.LIBRARY -> LibraryIcon(tint = contentTint, size = 19.dp)
                            TewwTab.PROFILE -> ProfileIcon(tint = contentTint, size = 19.dp)
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = contentTint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Redesigned Floating Mini Player (68dp concentric frosted glass dock):
 * - Concentric spinning vinyl-disc circular artwork (`CircleShape`) with a live dynamic-color progress ring
 * - Smooth animated track metadata transitions + live 3-bar equalizer visualizer while playing
 * - Dynamic music-themed Play/Pause pill + Skip Next button
 */
@Composable
fun FloatingMiniPlayer(
    playbackState: PlaybackUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit = {},
    dynamicPalette: ArtworkGlowPalette? = null,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val primaryGlow = dynamicPalette?.primaryGlow ?: c.accent
    val secondaryGlow = dynamicPalette?.secondaryGlow ?: c.accentSecondary
    val onGlow = dynamicPalette?.onGlow ?: c.onAccent

    val totalMs = playbackState.durationMs.coerceAtLeast(song.durationMs).coerceAtLeast(1L)
    val progressFraction = (playbackState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    // Continuous smooth disc rotation that pauses gently in-place without snapping back
    var discRotation by remember(song.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(playbackState.isPlaying, song.id) {
        if (!playbackState.isPlaying) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            discRotation = (discRotation + dtSec * 24f) % 360f
        }
    }

    val playButtonScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "miniPlayScale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(68.dp)
            .shadow(
                elevation = if (c.isDark) 20.dp else 14.dp,
                shape = CircleShape,
                ambientColor = primaryGlow.copy(alpha = if (c.isDark) 0.42f else 0.24f),
                spotColor = primaryGlow.copy(alpha = if (c.isDark) 0.34f else 0.16f)
            )
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        c.cardOpaque.copy(alpha = if (c.isDark) 0.90f else 0.94f),
                        c.cardOpaque.copy(alpha = if (c.isDark) 0.84f else 0.90f)
                    )
                )
            )
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (c.isDark) 0.22f else 0.13f),
                        secondaryGlow.copy(alpha = if (c.isDark) 0.10f else 0.06f),
                        Color.Transparent
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (c.isDark) 0.55f else 0.42f),
                        c.glassHighlight,
                        c.border
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onOpenNowPlaying)
            .padding(start = 8.dp, end = 8.dp)
            .testTag("mini_player_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Concentric circular spinning artwork + live dynamic progress ring
        Box(
            modifier = Modifier.size(52.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 2.6.dp.toPx()
                val pad = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = primaryGlow.copy(alpha = if (c.isDark) 0.22f else 0.16f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(primaryGlow, secondaryGlow, primaryGlow)),
                    startAngle = -90f,
                    sweepAngle = 360f * progressFraction,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer { rotationZ = discRotation }
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CoverArtThumb(
                    artworkPath = song.artworkPath,
                    hue = song.hue,
                    size = 44.dp,
                    cornerRadius = 22.dp
                )
                // Subtle vinyl center pin
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(c.cardOpaque.copy(alpha = 0.88f))
                        .border(1.dp, primaryGlow.copy(alpha = 0.7f), CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Animated track title + artist + live dancing visualizer bars
        AnimatedContent(
            targetState = "${song.id}_${song.title}_${song.artist}",
            transitionSpec = {
                (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(220)))
                    .togetherWith(
                        slideOutVertically(tween(180)) { -it / 3 } + fadeOut(tween(150))
                    )
            },
            modifier = Modifier.weight(1f),
            label = "miniPlayerTrackMeta"
        ) {
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (playbackState.isPlaying) {
                        MiniEqPulseBars(tint = primaryGlow)
                    }
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        // Dynamic music-themed Play / Pause button
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("mini_player_play_pause")
                .semantics {
                    role = Role.Button
                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .graphicsLayer {
                        scaleX = playButtonScale
                        scaleY = playButtonScale
                    }
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(primaryGlow, secondaryGlow))),
                contentAlignment = Alignment.Center
            ) {
                if (playbackState.isPlaying) {
                    PauseIcon(tint = onGlow, size = 18.dp)
                } else {
                    PlayIcon(tint = onGlow, size = 18.dp)
                }
            }
        }

        // Skip Next button
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable(onClick = onNextTrack)
                .testTag("mini_player_next")
                .semantics {
                    role = Role.Button
                    contentDescription = "Next track"
                },
            contentAlignment = Alignment.Center
        ) {
            SkipNextIcon(tint = c.text.copy(alpha = 0.85f), size = 20.dp)
        }
    }
}

@Composable
private fun MiniEqPulseBars(tint: Color) {
    val transition = rememberInfiniteTransition(label = "miniEqBars")
    val bar1 by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(540, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        modifier = Modifier.height(11.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(bar1, bar2, bar3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((11f * frac).dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}

/**
 * Cover art thumbnail with 12dp default radius (32dp in Full Player).
 * Uses embedded artwork when available, or a calm hue-matched gradient (the only gradient in the UI).
 */
@Composable
fun CoverArtThumb(
    artworkPath: String?,
    hue: Float,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val stops = remember(hue, c.isDark) { coverGradientForHue(hue, c.isDark) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(colors = stops)),
        contentAlignment = Alignment.Center
    ) {
        if (!artworkPath.isNullOrBlank()) {
            val model: Any = if (artworkPath.startsWith("http://", ignoreCase = true) ||
                artworkPath.startsWith("https://", ignoreCase = true)
            ) {
                artworkPath
            } else {
                File(artworkPath)
            }
            AsyncImage(
                model = model,
                contentDescription = "Cover artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MusicNoteSmallIcon(
                tint = Color.White.copy(alpha = 0.72f),
                size = (size.value * 0.42f).coerceIn(16f, 44f).dp
            )
        }
    }
}

/**
 * Calm editorial vinyl-record illustration cropped on the right edge of the Home empty-state card.
 * Flat matte ink & thin concentric groove strokes — zero gradients.
 */
@Composable
fun VinylCroppedIllustration(modifier: Modifier = Modifier) {
    val c = LocalTewwColors.current
    val discFill = if (c.isDark) Color(0xFF14110D) else Color(0xFF231E18)
    val grooveStroke = if (c.isDark) Color(0xFF2E2921) else Color(0xFF3A332B)

    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.62f
        val center = Offset(x = size.width * 0.88f, y = size.height * 0.52f)

        // Outer vinyl body
        drawCircle(color = discFill, radius = radius, center = center)

        // Subtle matte grooves
        val grooveFractions = listOf(0.88f, 0.78f, 0.68f, 0.58f, 0.49f)
        grooveFractions.forEach { frac ->
            drawCircle(
                color = grooveStroke,
                radius = radius * frac,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Paper center label tinted with the single soft blue accent
        drawCircle(
            color = c.softTint,
            radius = radius * 0.34f,
            center = center
        )
        drawCircle(
            color = c.accent,
            radius = radius * 0.27f,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Spindle hole
        drawCircle(
            color = c.card,
            radius = radius * 0.065f,
            center = center
        )
    }
}

/**
 * Clean pill segmented control with warm #EDE6D6 (light) / #2B261E (dark) track.
 */
@Composable
fun EditorialSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(c.segmentedBg)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (selected) {
                            Modifier.shadow(
                                elevation = 2.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.06f),
                                spotColor = Color.Black.copy(alpha = 0.08f)
                            )
                        } else Modifier
                    )
                    .clip(CircleShape)
                    .background(if (selected) c.card else Color.Transparent)
                    .clickable { onSelect(index) }
                    .testTag("${testTagPrefix}_$index")
                    .semantics { role = Role.Tab },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) c.text else c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EditorialPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val c = LocalTewwColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.accent,
            contentColor = c.onAccent,
            disabledContainerColor = c.accent.copy(alpha = 0.45f),
            disabledContentColor = c.onAccent.copy(alpha = 0.7f)
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
        modifier = modifier.height(50.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

@Composable
fun EditorialSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = LocalTewwColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.segmentedBg,
            contentColor = c.text,
            disabledContainerColor = c.segmentedBg.copy(alpha = 0.5f),
            disabledContentColor = c.muted
        ),
        border = BorderStroke(1.dp, c.border),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
        modifier = modifier.height(50.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

@Composable
fun EditorialPillInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {}
) {
    val c = LocalTewwColors.current
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(CircleShape)
            .background(c.bg)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) c.accent else c.border,
                shape = CircleShape
            )
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(10.dp))
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(
                    onSearch = { onImeAction() },
                    onDone = { onImeAction() },
                    onGo = { onImeAction() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }

        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { onValueChange("") }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Clear text"
                    },
                contentAlignment = Alignment.Center
            ) {
                CloseIcon(tint = c.muted, size = 16.dp)
            }
        } else {
            Spacer(modifier = Modifier.width(10.dp))
        }
    }
}

@Composable
fun EditorialSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onAccent,
            checkedTrackColor = c.accent,
            checkedBorderColor = c.accent,
            uncheckedThumbColor = c.card,
            uncheckedTrackColor = c.segmentedBg,
            uncheckedBorderColor = c.border
        )
    )
}

@Composable
fun EditorialToastHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        Surface(
            shape = CircleShape,
            color = if (c.isDark) c.card else c.text,
            contentColor = if (c.isDark) c.text else c.bg,
            border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
            shadowElevation = 6.dp,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}

fun formatBytesReadable(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb < 1.0) {
        "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    } else {
        String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
