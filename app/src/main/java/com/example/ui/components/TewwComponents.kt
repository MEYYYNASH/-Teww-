package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.ArtworkFramingEngine
import com.example.playback.AudioSpectrumFrame
import com.example.playback.PlaybackUiState
import com.example.ui.TewwTab
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.theme.LocalOpticalGlassConfig
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.NavDensity
import com.example.ui.theme.NavHighlightStyle
import com.example.ui.theme.NavLabelMode
import com.example.ui.theme.coverGradientForHue
import com.example.ui.theme.tewwOpticalBlur
import com.example.ui.theme.titleStyleForText
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Soft vertical gradient scrim sitting behind the bottom FloatingMiniPlayer + FloatingPillNavBar
 * so scrolled track lists gently fade away rather than bleeding sharply behind dock text & icons.
 */
@Composable
fun TewwBottomDockScrim(
    hasMiniPlayer: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val scrimHeight = if (hasMiniPlayer) 224.dp else 144.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(scrimHeight)
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.26f to c.bg.copy(alpha = if (c.isDark) 0.52f else 0.62f),
                    0.54f to c.bg.copy(alpha = if (c.isDark) 0.86f else 0.92f),
                    0.80f to c.bg.copy(alpha = if (c.isDark) 0.96f else 0.98f),
                    1.0f to c.bg.copy(alpha = if (c.isDark) 0.99f else 1.0f)
                )
            )
    )
}

/**
 * Customizable Floating Bottom Navigation Dock supporting:
 * - New Style (`SPLIT_PILL`): 4-tab frosted pill (Home, YouTube, Library, Profile) + detached Search circle
 * - Old Style (`CLASSIC_PILL`): Full-width 5-tab labeled frosted bar
 * Supports customizable Labels (`AUTO`, `ALWAYS`, `ICONS_ONLY`), Active Highlight (`LIQUID_CIRCLE`, `ALBUM_GLOW`),
 * Bar Height (`STANDARD`, `COMPACT`), and long-press to launch the Navigation Studio customizer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingPillNavBar(
    selectedTab: TewwTab,
    onTabSelected: (TewwTab) -> Unit,
    dynamicAccent: Color? = null,
    navBarStyle: NavBarStyle = NavBarStyle.SPLIT_PILL,
    navLabelMode: NavLabelMode = NavLabelMode.AUTO,
    navHighlightStyle: NavHighlightStyle = NavHighlightStyle.LIQUID_CIRCLE,
    navDensity: NavDensity = NavDensity.STANDARD,
    onLongPressCustomize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val optical = LocalOpticalGlassConfig.current
    val activeAccent by animateColorAsState(
        targetValue = dynamicAccent ?: c.accent,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "navDynamicAccent"
    )
    val barHeight = when {
        navDensity == NavDensity.COMPACT -> 58.dp
        navBarStyle == NavBarStyle.SPLIT_PILL && navLabelMode != NavLabelMode.ALWAYS -> 62.dp
        else -> 66.dp
    }
    val showLabels = when (navLabelMode) {
        NavLabelMode.ALWAYS -> true
        NavLabelMode.ICONS_ONLY -> false
        NavLabelMode.AUTO -> navBarStyle == NavBarStyle.CLASSIC_PILL
    }

    val dockBaseAlpha = optical.controlSurfaceAlpha(c.isDark, strong = true)
    val dockFillTop = c.cardOpaque.copy(alpha = dockBaseAlpha)
    val dockFillBottom = c.cardOpaque.copy(
        alpha = (dockBaseAlpha - 0.03f).coerceIn(if (c.isDark) 0.64f else 0.78f, 0.98f)
    )
    val specularAlpha = optical.specularRimAlpha
    val dockBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (c.isDark) specularAlpha * 0.85f else specularAlpha),
            activeAccent.copy(alpha = if (c.isDark) 0.28f else 0.20f),
            c.border
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = if (navBarStyle == NavBarStyle.SPLIT_PILL) 16.dp else 12.dp)
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (navBarStyle == NavBarStyle.SPLIT_PILL) {
            val mainTabs = listOf(
                Triple(TewwTab.HOME, "Home", "nav_home"),
                Triple(TewwTab.DISCOVER, "YouTube", "nav_youtube"),
                Triple(TewwTab.LIBRARY, "Library", "nav_library"),
                Triple(TewwTab.PROFILE, "Profile", "nav_profile")
            )
            val mainSelectedIdx = mainTabs.indexOfFirst { it.first == selectedTab }
            val hasMainSelection = mainSelectedIdx >= 0
            val isSearchSelected = selectedTab == TewwTab.SEARCH

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_style_split_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left rounded frosted pill containing the 4 core hubs
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .shadow(
                            elevation = if (c.isDark) 20.dp else 14.dp,
                            shape = CircleShape,
                            ambientColor = activeAccent.copy(alpha = if (c.isDark) 0.30f else 0.14f),
                            spotColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.14f)
                        )
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(dockFillTop, dockFillBottom)))
                        .border(1.dp, dockBorderBrush, CircleShape)
                        .padding(horizontal = 5.dp, vertical = 5.dp)
                ) {
                    val slotWidth = maxWidth / mainTabs.size
                    val clampedIdx = mainSelectedIdx.coerceAtLeast(0)
                    var isDraggingLens by remember { mutableStateOf(false) }
                    var dragSlotFloat by remember { mutableFloatStateOf(clampedIdx.toFloat()) }
                    val springOffsetX by animateDpAsState(
                        targetValue = slotWidth * clampedIdx,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 430f),
                        label = "splitNavPillX"
                    )
                    val activeOffsetX = if (isDraggingLens) {
                        slotWidth * dragSlotFloat.coerceIn(0f, (mainTabs.size - 1).toFloat())
                    } else {
                        springOffsetX
                    }
                    val indicatorAlpha by animateFloatAsState(
                        targetValue = if (hasMainSelection || isDraggingLens) 1f else 0f,
                        animationSpec = tween(220),
                        label = "splitNavPillAlpha"
                    )

                    if (indicatorAlpha > 0.01f) {
                        NavActiveCapsule(
                            activeAccent = activeAccent,
                            highlightStyle = navHighlightStyle,
                            modifier = Modifier
                                .offset(x = activeOffsetX)
                                .width(slotWidth)
                                .fillMaxHeight()
                                .alpha(indicatorAlpha)
                                .graphicsLayer {
                                    val s = if (isDraggingLens) 1.04f else 1f
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(mainTabs.size) {
                                detectHorizontalDragGestures(
                                    onDragStart = { startOffset ->
                                        isDraggingLens = true
                                        val w = (size.width / mainTabs.size.toFloat()).coerceAtLeast(1f)
                                        dragSlotFloat = ((startOffset.x / w) - 0.5f)
                                            .coerceIn(0f, (mainTabs.size - 1).toFloat())
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val w = (size.width / mainTabs.size.toFloat()).coerceAtLeast(1f)
                                        dragSlotFloat = (dragSlotFloat + dragAmount / w)
                                            .coerceIn(0f, (mainTabs.size - 1).toFloat())
                                    },
                                    onDragEnd = {
                                        val targetIdx = dragSlotFloat.roundToInt()
                                            .coerceIn(0, mainTabs.lastIndex)
                                        isDraggingLens = false
                                        onTabSelected(mainTabs[targetIdx].first)
                                    },
                                    onDragCancel = {
                                        isDraggingLens = false
                                    }
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val previewHoveredIdx = if (isDraggingLens) {
                            dragSlotFloat.roundToInt().coerceIn(0, mainTabs.lastIndex)
                        } else {
                            mainSelectedIdx
                        }
                        mainTabs.forEachIndexed { idx, (tab, label, tag) ->
                            val isSelected = previewHoveredIdx == idx
                            NavTabSlot(
                                tab = tab,
                                label = label,
                                testTag = tag,
                                isSelected = isSelected,
                                showLabel = showLabels,
                                activeAccent = activeAccent,
                                highlightStyle = navHighlightStyle,
                                iconSize = if (showLabels) 18.dp else 21.dp,
                                onClick = { onTabSelected(tab) },
                                onLongClick = onLongPressCustomize,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // Right detached circular Search button
                val searchBgBrush = when {
                    isSearchSelected && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE -> {
                        val fillColor = if (c.isDark) Color.White.copy(alpha = 0.22f) else Color.White
                        Brush.verticalGradient(listOf(fillColor, fillColor.copy(alpha = 0.92f)))
                    }
                    isSearchSelected -> {
                        Brush.verticalGradient(
                            listOf(
                                activeAccent.copy(alpha = if (c.isDark) 0.42f else 0.28f),
                                activeAccent.copy(alpha = if (c.isDark) 0.26f else 0.16f)
                            )
                        )
                    }
                    else -> Brush.verticalGradient(listOf(dockFillTop, dockFillBottom))
                }
                val searchBorderColor = if (isSearchSelected) {
                    activeAccent.copy(alpha = if (c.isDark) 0.72f else 0.52f)
                } else {
                    c.border
                }
                val searchTint by animateColorAsState(
                    targetValue = when {
                        isSearchSelected && navHighlightStyle == NavHighlightStyle.LIQUID_CIRCLE && !c.isDark ->
                            c.text
                        isSearchSelected -> activeAccent
                        else -> c.text.copy(alpha = 0.80f)
                    },
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    label = "detachedSearchTint"
                )
                val searchScale by animateFloatAsState(
                    targetValue = if (isSearchSelected) 1.06f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "detachedSearchScale"
                )

                Box(
                    modifier = Modifier
                        .size(barHeight)
                        .graphicsLayer {
                            scaleX = searchScale
                            scaleY = searchScale
                        }
                        .shadow(
                            elevation = if (c.isDark) 20.dp else 14.dp,
                            shape = CircleShape,
                            ambientColor = activeAccent.copy(alpha = if (isSearchSelected) 0.42f else 0.16f),
                            spotColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.14f)
                        )
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(dockFillTop, dockFillBottom)))
                        .background(searchBgBrush)
                        .border(1.dp, searchBorderColor, CircleShape)
                        .combinedClickable(
                            onClick = { onTabSelected(TewwTab.SEARCH) },
                            onLongClick = onLongPressCustomize
                        )
                        .testTag("nav_search")
                        .semantics {
                            role = Role.Tab
                            contentDescription = "Search (long-press to customize navigation)"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SearchIcon(
                            tint = searchTint,
                            size = if (showLabels) 19.dp else 22.dp,
                            filled = isSearchSelected
                        )
                        if (showLabels) {
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 9.sp,
                                    fontWeight = if (isSearchSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = searchTint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else {
            // Classic Dock (Old Style): Full-width 5-tab frosted capsule
            val items = listOf(
                Triple(TewwTab.HOME, "Home", "nav_home"),
                Triple(TewwTab.DISCOVER, "YouTube", "nav_youtube"),
                Triple(TewwTab.SEARCH, "Search", "nav_search"),
                Triple(TewwTab.LIBRARY, "Library", "nav_library"),
                Triple(TewwTab.PROFILE, "Profile", "nav_profile")
            )
            val selectedIdx = items.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .shadow(
                        elevation = if (c.isDark) 20.dp else 14.dp,
                        shape = CircleShape,
                        ambientColor = activeAccent.copy(alpha = if (c.isDark) 0.34f else 0.16f),
                        spotColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.14f)
                    )
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(dockFillTop, dockFillBottom)))
                    .border(1.dp, dockBorderBrush, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("nav_style_classic_pill")
            ) {
                val slotWidth = maxWidth / items.size
                var isDraggingClassic by remember { mutableStateOf(false) }
                var classicDragFloat by remember { mutableFloatStateOf(selectedIdx.toFloat()) }
                val springClassicOffsetX by animateDpAsState(
                    targetValue = slotWidth * selectedIdx,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = 430f
                    ),
                    label = "navSlidingPillX"
                )
                val activeClassicOffsetX = if (isDraggingClassic) {
                    slotWidth * classicDragFloat.coerceIn(0f, (items.size - 1).toFloat())
                } else {
                    springClassicOffsetX
                }

                NavActiveCapsule(
                    activeAccent = activeAccent,
                    highlightStyle = navHighlightStyle,
                    modifier = Modifier
                        .offset(x = activeClassicOffsetX)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val s = if (isDraggingClassic) 1.04f else 1f
                            scaleX = s
                            scaleY = s
                        }
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(items.size) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDraggingClassic = true
                                    val w = (size.width / items.size.toFloat()).coerceAtLeast(1f)
                                    classicDragFloat = ((startOffset.x / w) - 0.5f)
                                        .coerceIn(0f, (items.size - 1).toFloat())
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val w = (size.width / items.size.toFloat()).coerceAtLeast(1f)
                                    classicDragFloat = (classicDragFloat + dragAmount / w)
                                        .coerceIn(0f, (items.size - 1).toFloat())
                                },
                                onDragEnd = {
                                    val targetIdx = classicDragFloat.roundToInt()
                                        .coerceIn(0, items.lastIndex)
                                    isDraggingClassic = false
                                    onTabSelected(items[targetIdx].first)
                                },
                                onDragCancel = {
                                    isDraggingClassic = false
                                }
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activePreviewIdx = if (isDraggingClassic) {
                        classicDragFloat.roundToInt().coerceIn(0, items.lastIndex)
                    } else {
                        selectedIdx
                    }
                    items.forEachIndexed { idx, (tab, label, tag) ->
                        val isSelected = activePreviewIdx == idx
                        NavTabSlot(
                            tab = tab,
                            label = label,
                            testTag = tag,
                            isSelected = isSelected,
                            showLabel = showLabels,
                            activeAccent = activeAccent,
                            highlightStyle = navHighlightStyle,
                            iconSize = if (showLabels) 19.dp else 21.dp,
                            onClick = { onTabSelected(tab) },
                            onLongClick = onLongPressCustomize,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavActiveCapsule(
    activeAccent: Color,
    highlightStyle: NavHighlightStyle,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val fillBrush = if (highlightStyle == NavHighlightStyle.LIQUID_CIRCLE) {
        if (c.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.12f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White,
                    Color.White.copy(alpha = 0.94f)
                )
            )
        }
    } else {
        Brush.verticalGradient(
            listOf(
                activeAccent.copy(alpha = if (c.isDark) 0.30f else 0.20f),
                activeAccent.copy(alpha = if (c.isDark) 0.15f else 0.09f)
            )
        )
    }
    val borderColor = if (highlightStyle == NavHighlightStyle.LIQUID_CIRCLE) {
        if (c.isDark) Color.White.copy(alpha = 0.34f) else c.border.copy(alpha = 0.85f)
    } else {
        activeAccent.copy(alpha = if (c.isDark) 0.44f else 0.30f)
    }
    Box(
        modifier = modifier
            .then(
                if (highlightStyle == NavHighlightStyle.LIQUID_CIRCLE && !c.isDark) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.10f)
                    )
                } else Modifier
            )
            .clip(CircleShape)
            .background(fillBrush)
            .border(width = 0.85.dp, color = borderColor, shape = CircleShape)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NavTabSlot(
    tab: TewwTab,
    label: String,
    testTag: String,
    isSelected: Boolean,
    showLabel: Boolean,
    activeAccent: Color,
    highlightStyle: NavHighlightStyle,
    iconSize: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val contentTint by animateColorAsState(
        targetValue = when {
            isSelected && highlightStyle == NavHighlightStyle.LIQUID_CIRCLE && !c.isDark -> c.text
            isSelected && highlightStyle == NavHighlightStyle.LIQUID_CIRCLE && c.isDark -> Color.White
            isSelected -> activeAccent
            else -> c.muted
        },
        animationSpec = tween(220, easing = FastOutSlowInEasing),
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
        modifier = modifier
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag(testTag)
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
                TewwTab.HOME -> HomeIcon(tint = contentTint, size = iconSize, filled = isSelected)
                TewwTab.DISCOVER -> PlayIcon(tint = contentTint, size = iconSize - 1.dp, filled = isSelected)
                TewwTab.SEARCH -> SearchIcon(tint = contentTint, size = iconSize, filled = isSelected)
                TewwTab.LIBRARY -> LibraryIcon(tint = contentTint, size = iconSize, filled = isSelected)
                TewwTab.PROFILE -> ProfileIcon(tint = contentTint, size = iconSize, filled = isSelected)
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isSelected && highlightStyle == NavHighlightStyle.LIQUID_CIRCLE) contentTint else contentTint,
                maxLines = 1
            )
        }
    }
}

/**
 * Interactive Floating Mini Player (66dp concentric frosted glass dock):
 * - Swipe UP to smoothly lift & expand into the Full Cover Now Playing screen
 * - Swipe LEFT / RIGHT with physical finger-tracking glide to switch Next / Previous song
 * - Spinning concentric vinyl-disc circular artwork + animated dynamic progress ring
 * - Direction-aware spring track transitions + Khmer-safe title typography
 */
@Composable
fun FloatingMiniPlayer(
    playbackState: PlaybackUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit = {},
    onPreviousTrack: () -> Unit = {},
    dynamicPalette: ArtworkGlowPalette? = null,
    spectrumFrame: AudioSpectrumFrame = AudioSpectrumFrame(),
    visualizerEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val optical = LocalOpticalGlassConfig.current
    val density = LocalDensity.current
    val primaryGlow = dynamicPalette?.primaryGlow ?: c.accent
    val secondaryGlow = dynamicPalette?.secondaryGlow ?: c.accentSecondary
    val onGlow = dynamicPalette?.onGlow ?: c.onAccent
    val miniGlassAlpha = optical.controlSurfaceAlpha(c.isDark, strong = true)
    val miniBlurDp = (optical.effectiveBlurDp * 0.9f).coerceIn(0f, 40f)

    val totalMs = playbackState.durationMs.coerceAtLeast(song.durationMs).coerceAtLeast(1L)
    val rawProgress = (playbackState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "miniProgressSweep"
    )

    // Gesture & Direction states
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    // 0 = undecided, 1 = horizontal track swipe, 2 = vertical expand up
    var gestureAxis by remember { mutableIntStateOf(0) }
    var lastTrackDirection by remember { mutableIntStateOf(1) } // +1 next (left swipe), -1 prev (right swipe)

    val animDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "miniDragX"
    )
    val animDragY by animateFloatAsState(
        targetValue = rawDragY,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "miniDragY"
    )

    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val expandThresholdPx = with(density) { 42.dp.toPx() }

    val pullUpFraction = (-animDragY / expandThresholdPx).coerceIn(0f, 1.3f)
    val containerScale = 1f + (pullUpFraction * 0.036f)
    val horizontalProgress = (abs(animDragX) / swipeThresholdPx).coerceIn(0f, 1f)

    // Continuous smooth disc rotation that pauses gently in-place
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .graphicsLayer {
                translationY = (animDragY * 0.52f).coerceAtMost(8f)
                scaleX = containerScale
                scaleY = containerScale
            }
    ) {
        // Subtle glowing pull-up hint bar right above mini player while dragging upward
        if (pullUpFraction > 0.12f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-8).dp)
                    .width((28f + 16f * pullUpFraction.coerceAtMost(1f)).dp)
                    .height(3.dp)
                    .alpha(pullUpFraction.coerceIn(0f, 0.9f))
                    .clip(CircleShape)
                    .background(primaryGlow)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (optical.performanceMode) 10.dp else if (c.isDark) 20.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = primaryGlow.copy(alpha = if (c.isDark) 0.44f else 0.25f),
                    spotColor = primaryGlow.copy(alpha = if (c.isDark) 0.34f else 0.16f)
                )
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            c.cardOpaque.copy(alpha = miniGlassAlpha),
                            c.cardOpaque.copy(
                                alpha = (miniGlassAlpha - 0.03f).coerceIn(if (c.isDark) 0.64f else 0.78f, 0.98f)
                            )
                        )
                    )
                )
        ) {
            if (!optical.performanceMode && !song.artworkPath.isNullOrBlank()) {
                val context = LocalContext.current
                val artModel: Any = if (song.artworkPath.startsWith("http", ignoreCase = true)) {
                    song.artworkPath
                } else {
                    File(song.artworkPath)
                }
                val bgRequest = remember(artModel, context) {
                    ImageRequest.Builder(context)
                        .data(artModel)
                        .transformations(ArtworkFramingEngine.BorderlessTransformation)
                        .build()
                }
                AsyncImage(
                    model = bgRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (c.isDark) 0.24f else 0.16f)
                        .tewwOpticalBlur(radiusDp = miniBlurDp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                c.cardOpaque.copy(alpha = (miniGlassAlpha * 0.94f).coerceIn(if (c.isDark) 0.60f else 0.76f, 0.97f)),
                                c.cardOpaque.copy(alpha = (miniGlassAlpha * 0.88f).coerceIn(if (c.isDark) 0.56f else 0.72f, 0.95f))
                            )
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (c.isDark) 0.09f else 0.20f),
                                Color.Transparent
                            )
                        )
                    )
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = (if (c.isDark) 0.22f else 0.13f) + pullUpFraction * 0.10f),
                                secondaryGlow.copy(alpha = if (c.isDark) 0.10f else 0.06f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = (if (c.isDark) 0.55f else 0.42f) + pullUpFraction * 0.30f),
                                Color.White.copy(alpha = optical.specularRimAlpha),
                                c.border
                            )
                        ),
                        shape = CircleShape
                    )
                    .pointerInput(song.id) {
                        detectDragGestures(
                            onDragStart = {
                                gestureAxis = 0
                                rawDragX = 0f
                                rawDragY = 0f
                            },
                            onDragEnd = {
                                when (gestureAxis) {
                                    2 -> {
                                        if (rawDragY < -expandThresholdPx) {
                                            onOpenNowPlaying()
                                        }
                                    }
                                    1 -> {
                                        when {
                                            rawDragX < -swipeThresholdPx -> {
                                                lastTrackDirection = 1
                                                onNextTrack()
                                            }
                                            rawDragX > swipeThresholdPx -> {
                                                lastTrackDirection = -1
                                                onPreviousTrack()
                                            }
                                        }
                                    }
                                }
                                gestureAxis = 0
                                rawDragX = 0f
                                rawDragY = 0f
                            },
                            onDragCancel = {
                                gestureAxis = 0
                                rawDragX = 0f
                                rawDragY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                if (gestureAxis == 0) {
                                    val nextX = rawDragX + dragAmount.x
                                    val nextY = rawDragY + dragAmount.y
                                    if (abs(nextX) > 10f || abs(nextY) > 10f) {
                                        gestureAxis = if (abs(nextX) >= abs(nextY)) 1 else 2
                                    }
                                }
                                change.consume()
                                when (gestureAxis) {
                                    1 -> {
                                        rawDragX = (rawDragX + dragAmount.x).coerceIn(-swipeThresholdPx * 1.4f, swipeThresholdPx * 1.4f)
                                    }
                                    2 -> {
                                        rawDragY = (rawDragY + dragAmount.y).coerceIn(-expandThresholdPx * 1.6f, 12f)
                                    }
                                    else -> {
                                        rawDragX += dragAmount.x
                                        rawDragY += dragAmount.y
                                    }
                                }
                            }
                        )
                    }
                    .clickable(onClick = onOpenNowPlaying)
                    .padding(start = 8.dp, end = 6.dp)
                    .testTag("mini_player_bar"),
                verticalAlignment = Alignment.CenterVertically
            ) {
            // Directional swipe hint pill on left side when dragging right (Previous)
            if (animDragX > 14f) {
                Box(
                    modifier = Modifier
                        .width((24f * horizontalProgress).dp)
                        .alpha(horizontalProgress),
                    contentAlignment = Alignment.Center
                ) {
                    SkipPrevIcon(tint = primaryGlow, size = 18.dp)
                }
            }

            // Concentric circular spinning artwork + live dynamic progress ring + swipe-track slide
            AnimatedContent(
                targetState = "${song.id}_${song.artworkPath}",
                transitionSpec = {
                    val dir = lastTrackDirection
                    (slideInHorizontally(spring(dampingRatio = 0.80f, stiffness = 420f)) { (it * 0.45f * dir).toInt() } +
                        scaleIn(initialScale = 0.84f, animationSpec = spring(dampingRatio = 0.78f)) +
                        fadeIn(tween(200)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { (-it * 0.45f * dir).toInt() } +
                                scaleOut(targetScale = 0.84f, animationSpec = tween(160)) +
                                fadeOut(tween(140))
                        )
                },
                label = "miniDiscTransition"
            ) { _ ->
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .graphicsLayer {
                            translationX = animDragX * 0.25f
                            rotationZ = animDragX * 0.12f
                        },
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
                            sweepAngle = 360f * smoothProgress,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .graphicsLayer { rotationZ = discRotation }
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        CoverArtThumb(
                            artworkPath = song.artworkPath,
                            hue = song.hue,
                            size = 42.dp,
                            cornerRadius = 21.dp
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(c.cardOpaque.copy(alpha = 0.88f))
                                .border(1.dp, primaryGlow.copy(alpha = 0.7f), CircleShape)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(11.dp))

            // Animated track title + artist following finger drag horizontally
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = animDragX * 0.40f
                        alpha = (1f - horizontalProgress * 0.25f).coerceIn(0.65f, 1f)
                    }
            ) {
                AnimatedContent(
                    targetState = "${song.id}_${song.title}_${song.artist}",
                    transitionSpec = {
                        val dir = lastTrackDirection
                        (slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = 400f)) { (it * 0.28f * dir).toInt() } +
                            fadeIn(tween(210)))
                            .togetherWith(
                                slideOutHorizontally(tween(180)) { (-it * 0.24f * dir).toInt() } +
                                    fadeOut(tween(140))
                            )
                    },
                    label = "miniPlayerTrackMeta"
                ) { _ ->
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = song.title,
                            style = titleStyleForText(
                                song.title,
                                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            ),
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
                                MiniEqPulseBars(
                                    tint = primaryGlow,
                                    spectrumFrame = spectrumFrame,
                                    visualizerEnabled = visualizerEnabled
                                )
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
            }

            // Directional swipe hint icon on right side when dragging left (Next)
            if (animDragX < -14f) {
                Box(
                    modifier = Modifier
                        .width((24f * horizontalProgress).dp)
                        .alpha(horizontalProgress),
                    contentAlignment = Alignment.Center
                ) {
                    SkipNextIcon(tint = primaryGlow, size = 18.dp)
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Dynamic music-themed Play / Pause button (48dp interactive target)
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
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = playButtonScale
                            scaleY = playButtonScale
                        }
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(primaryGlow, secondaryGlow))),
                    contentAlignment = Alignment.Center
                ) {
                    if (playbackState.isPlaying) {
                        PauseIcon(tint = onGlow, size = 17.dp)
                    } else {
                        PlayIcon(tint = onGlow, size = 17.dp)
                    }
                }
            }

            // Skip Next button (48dp interactive target)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        lastTrackDirection = 1
                        onNextTrack()
                    }
                    .testTag("mini_player_next")
                    .semantics {
                        role = Role.Button
                        contentDescription = "Next track"
                    },
                contentAlignment = Alignment.Center
            ) {
                SkipNextIcon(tint = c.text.copy(alpha = 0.85f), size = 19.dp)
            }
            }
        }
    }
}

@Composable
private fun MiniEqPulseBars(
    tint: Color,
    spectrumFrame: AudioSpectrumFrame = AudioSpectrumFrame(),
    visualizerEnabled: Boolean = true
) {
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
    val useLiveFft = visualizerEnabled && spectrumFrame.isActive && spectrumFrame.bands.size >= 14
    val levels = if (useLiveFft) {
        listOf(
            spectrumFrame.bands[2].coerceIn(0.20f, 1.0f),
            spectrumFrame.bands[7].coerceIn(0.20f, 1.0f),
            spectrumFrame.bands[13].coerceIn(0.20f, 1.0f)
        )
    } else {
        listOf(bar1, bar2, bar3)
    }
    Row(
        modifier = Modifier.height(11.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        levels.forEach { frac ->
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
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    trimLetterbox: Boolean = true,
    fillContainer: Boolean = false,
    onImageAspectRatio: ((Float) -> Unit)? = null
) {
    val c = LocalTewwColors.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    val hasArtwork = !artworkPath.isNullOrBlank()
    val stops = remember(hue, c.isDark) { coverGradientForHue(hue, c.isDark) }

    Box(
        modifier = modifier
            .then(if (fillContainer) Modifier else Modifier.size(size))
            .clip(shape)
            .then(
                if (hasArtwork) {
                    Modifier.background(Color.Transparent)
                } else {
                    Modifier.background(Brush.linearGradient(colors = stops))
                }
            ),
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
            val request = remember(model, trimLetterbox, context) {
                ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(180)
                    .apply {
                        if (trimLetterbox) {
                            transformations(ArtworkFramingEngine.BorderlessTransformation)
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "Cover artwork",
                contentScale = contentScale,
                onSuccess = { state ->
                    val d = state.result.drawable
                    if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                        onImageAspectRatio?.invoke(
                            d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
                        )
                    }
                },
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
