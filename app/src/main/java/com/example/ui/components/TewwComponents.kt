package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import java.io.File

/**
 * Floating pill bottom bar (68dp high, AMOLED/editorial surface, soft shadow) with 5 tabs:
 * Home, Discover, Search, Library, Profile. Active tab has a soft accent pill behind it.
 */
@Composable
fun FloatingPillNavBar(
    selectedTab: TewwTab,
    onTabSelected: (TewwTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val items = listOf(
        Triple(TewwTab.HOME, "Home", "nav_home"),
        Triple(TewwTab.DISCOVER, "Discover", "nav_discover"),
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
                    elevation = if (c.isDark) 14.dp else 10.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.50f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.12f)
                )
                .clip(CircleShape)
                .background(c.card)
                .border(1.dp, c.border, CircleShape)
                .padding(horizontal = 5.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.forEach { (tab, label, tag) ->
                val isSelected = selectedTab == tab
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) c.softTint else Color.Transparent,
                    animationSpec = tween(200),
                    label = "navPillBg"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (isSelected) c.accent else c.muted,
                    animationSpec = tween(200),
                    label = "navTint"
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
                    when (tab) {
                        TewwTab.HOME -> HomeIcon(tint = contentTint, size = 19.dp)
                        TewwTab.DISCOVER -> DiscoverIcon(tint = contentTint, size = 19.dp)
                        TewwTab.SEARCH -> SearchIcon(tint = contentTint, size = 19.dp)
                        TewwTab.LIBRARY -> LibraryIcon(tint = contentTint, size = 19.dp)
                        TewwTab.PROFILE -> ProfileIcon(tint = contentTint, size = 19.dp)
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
 * Floating 64dp pill mini player shown above the nav bar whenever a song is loaded.
 */
@Composable
fun FloatingMiniPlayer(
    playbackState: PlaybackUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(64.dp)
            .shadow(
                elevation = if (c.isDark) 12.dp else 8.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.36f else 0.07f),
                spotColor = Color.Black.copy(alpha = if (c.isDark) 0.42f else 0.11f)
            )
            .clip(CircleShape)
            .background(c.card)
            .border(1.dp, c.border, CircleShape)
            .clickable(onClick = onOpenNowPlaying)
            .padding(start = 10.dp, end = 10.dp)
            .testTag("mini_player_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtThumb(
            artworkPath = song.artworkPath,
            hue = song.hue,
            size = 44.dp,
            cornerRadius = 12.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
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
                    .clip(CircleShape)
                    .background(c.accent),
                contentAlignment = Alignment.Center
            ) {
                if (playbackState.isPlaying) {
                    PauseIcon(tint = c.onAccent, size = 18.dp)
                } else {
                    PlayIcon(tint = c.onAccent, size = 18.dp)
                }
            }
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
