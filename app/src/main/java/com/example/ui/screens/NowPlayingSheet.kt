package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.data.EqSettings
import com.example.data.LyricsParser
import com.example.data.local.SongEntity
import com.example.playback.EqHardwareInfo
import com.example.playback.PlaybackUiState
import com.example.ui.LyricsFetchUiState
import com.example.ui.TewwViewModel
import com.example.ui.components.ArtworkGlowPalette
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EditIcon
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.EqualizerIcon
import com.example.ui.components.HeartIcon
import com.example.ui.components.LyricsEditorDialog
import com.example.ui.components.LyricsWebSearchDialog
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.PlaybackSpeedAndCrossfadeSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.QueueIcon
import com.example.ui.components.RepeatIcon
import com.example.ui.components.ShuffleIcon
import com.example.ui.components.SkipNextIcon
import com.example.ui.components.SkipPrevIcon
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SyncedLyricsPanel
import com.example.ui.components.TimerIcon
import com.example.ui.components.WaveformScrubber
import com.example.ui.components.formatDurationMs
import com.example.ui.components.rememberArtworkGlowPalette
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.tewwGlassSurface
import kotlin.math.cos
import kotlin.math.sin

/**
 * Redesigned Full-Screen Dynamic Glass Player:
 * - Living multi-orb ambient backdrop and unified controls dynamically colored by the playing track's artwork
 * - Swipe-down to dismiss physics, spring-scaled cover art, and silky track/lyrics cross-transitions
 * - Frameless, fade-masked synced lyrics stage + live lyric ticker pill
 */
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    keepScreenAwake: Boolean,
    sleepTimerSeconds: Int?,
    sleepTimerEndOfTrack: Boolean,
    crossfadeSeconds: Int,
    gaplessPlayback: Boolean,
    eqSettings: EqSettings,
    eqHardwareInfo: EqHardwareInfo,
    lyricsFetchState: LyricsFetchUiState,
    dynamicPaletteOverride: ArtworkGlowPalette? = null,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestEditTags: (SongEntity) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectPitch: (Float) -> Unit,
    onSelectCrossfadeSeconds: (Int) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onUpdateEqSettings: (EqSettings) -> Unit,
    onFetchLyricsOnline: (SongEntity, Boolean) -> Unit,
    onSearchLyricsOnline: (SongEntity, String, String) -> Unit,
    onSaveSongLyrics: (Long, String) -> Unit,
    onPickLrcFileForSong: (Long) -> Unit
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val view = LocalView.current

    var showQueueSheet by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showEqSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showLyricsView by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showLyricsSearchDialog by remember { mutableStateOf(false) }

    // Smooth swipe-down-to-dismiss state on header
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sheetDragY"
    )

    val songLyricsKey = TewwViewModel.songLyricsKey(song)
    val effectiveLyrics = lyricsFetchState.liveLyricsBySongKey[songLyricsKey]
        ?.takeIf { it.isNotBlank() }
        ?: song.lyricsText?.takeIf { it.isNotBlank() }
    val isFetchingLyrics = lyricsFetchState.isFetchingFor(songLyricsKey)
    val lyricsStatusMessage = lyricsFetchState.statusFor(songLyricsKey)
    val lyricsSourceLabel = lyricsFetchState.sourceFor(songLyricsKey)
    val parsedLyricsPreview = remember(effectiveLyrics) { LyricsParser.parse(effectiveLyrics) }
    val activeLyricIndex = remember(parsedLyricsPreview, playbackState.positionMs) {
        if (parsedLyricsPreview.isSynced) {
            LyricsParser.findActiveLineIndex(parsedLyricsPreview.lines, playbackState.positionMs)
        } else -1
    }
    val liveTickerText = remember(parsedLyricsPreview, activeLyricIndex, isFetchingLyrics) {
        when {
            parsedLyricsPreview.isSynced && activeLyricIndex >= 0 ->
                parsedLyricsPreview.lines.getOrNull(activeLyricIndex)?.text
            parsedLyricsPreview.isSynced && parsedLyricsPreview.lines.isNotEmpty() ->
                parsedLyricsPreview.lines.first().text
            isFetchingLyrics -> "Syncing live lyrics..."
            else -> null
        }
    }

    LaunchedEffect(showLyricsView, songLyricsKey, effectiveLyrics) {
        if (showLyricsView && effectiveLyrics.isNullOrBlank()) {
            onFetchLyricsOnline(song, false)
        }
    }

    BackHandler(onBack = {
        when {
            showLyricsSearchDialog -> showLyricsSearchDialog = false
            showLyricsEditor -> showLyricsEditor = false
            showSpeedSheet -> showSpeedSheet = false
            showEqSheet -> showEqSheet = false
            showQueueSheet -> showQueueSheet = false
            showTimerDialog -> showTimerDialog = false
            showLyricsView -> showLyricsView = false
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

    val glowPalette = dynamicPaletteOverride ?: rememberArtworkGlowPalette(
        artworkPath = song.artworkPath,
        fallbackHue = song.hue,
        isDark = c.isDark
    )
    val dynPrimary = glowPalette.primaryGlow
    val dynSecondary = glowPalette.secondaryGlow
    val dynOnPrimary = glowPalette.onGlow

    // Living ambient aura orbs that drift softly while music plays
    val auraTransition = rememberInfiniteTransition(label = "auraLiving")
    val auraPhase by auraTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(12_000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Restart
        ),
        label = "auraPhase"
    )
    val auraScale by auraTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(4600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraScale"
    )

    // Apple-Music style cover breathing: expands smoothly when playing, settles softly when paused
    val artPresenceScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.93f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow
        ),
        label = "artPresenceScale"
    )
    val playBtnScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.03f else 0.97f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "playBtnScale"
    )

    val backdropGradient = remember(dynPrimary, dynSecondary, glowPalette.ambientWash, c.bg, c.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                dynPrimary.copy(alpha = if (c.isDark) 0.34f else 0.22f),
                glowPalette.ambientWash.copy(alpha = if (c.isDark) 0.24f else 0.14f),
                dynSecondary.copy(alpha = if (c.isDark) 0.14f else 0.08f),
                c.bg
            )
        )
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

    val speedLabel = if (playbackState.playbackSpeed == 1.0f && crossfadeSeconds == 0) {
        "1.0\u00D7"
    } else if (playbackState.playbackSpeed != 1.0f) {
        "${String.format(java.util.Locale.US, "%.2f", playbackState.playbackSpeed).trimEnd('0').trimEnd('.')}\u00D7"
    } else {
        "CF ${crossfadeSeconds}s"
    }

    val dragScale = (1f - (animatedDragY / 2800f)).coerceIn(0.92f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = animatedDragY.coerceAtLeast(0f)
                scaleX = dragScale
                scaleY = dragScale
            }
            .background(c.bg)
            .background(backdropGradient)
            .drawBehind {
                // Living dynamic color orbs drifting smoothly behind the player
                val driftX = cos(auraPhase) * size.width * 0.08f
                val driftY = sin(auraPhase) * size.height * 0.04f
                val topOrbCenter = Offset(size.width * 0.24f + driftX, size.height * 0.18f + driftY)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            dynPrimary.copy(alpha = if (c.isDark) 0.36f else 0.24f),
                            Color.Transparent
                        ),
                        center = topOrbCenter,
                        radius = size.maxDimension * 0.56f
                    ),
                    radius = size.maxDimension * 0.56f,
                    center = topOrbCenter
                )
                val bottomOrbCenter = Offset(size.width * 0.80f - driftX, size.height * 0.72f - driftY)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            dynSecondary.copy(alpha = if (c.isDark) 0.28f else 0.18f),
                            Color.Transparent
                        ),
                        center = bottomOrbCenter,
                        radius = size.maxDimension * 0.52f
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = bottomOrbCenter
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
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
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Swipe-down grab handle + Top Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (dragOffsetPx > 160f) {
                                    dragOffsetPx = 0f
                                    onClose()
                                } else {
                                    dragOffsetPx = 0f
                                }
                            },
                            onDragCancel = { dragOffsetPx = 0f }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.muted.copy(alpha = 0.42f))
                )
                Spacer(modifier = Modifier.height(6.dp))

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
                        val metaBadge = buildString {
                            append(if (song.id < 0L) "STREAM" else "OFFLINE")
                            if (song.formatLabel.isNotBlank()) append(" \u00B7 ${song.formatLabel}")
                            if (crossfadeSeconds > 0) append(" \u00B7 CF ${crossfadeSeconds}s")
                        }
                        Text(
                            text = metaBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = dynPrimary
                        )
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
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Cover Art OR Clean Dynamic-Themed Synced Lyrics Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 336.dp)
                    .aspectRatio(1f)
                    .drawBehind {
                        val radius = (size.minDimension * 0.74f) * if (playbackState.isPlaying) auraScale else 0.96f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    dynPrimary.copy(alpha = if (c.isDark) 0.46f else 0.26f),
                                    dynSecondary.copy(alpha = if (c.isDark) 0.20f else 0.10f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.52f),
                                radius = radius
                            ),
                            radius = radius,
                            center = Offset(size.width * 0.5f, size.height * 0.52f)
                        )
                    }
            ) {
                AnimatedContent(
                    targetState = showLyricsView,
                    transitionSpec = {
                        (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.94f, animationSpec = tween(300, easing = FastOutSlowInEasing)))
                            .togetherWith(
                                fadeOut(tween(180)) +
                                    scaleOut(targetScale = 0.96f, animationSpec = tween(200))
                            )
                    },
                    label = "coverLyricsToggle"
                ) { lyricsMode ->
                    if (lyricsMode) {
                        SyncedLyricsPanel(
                            rawLyrics = effectiveLyrics,
                            positionMs = playbackState.positionMs,
                            accentColor = dynPrimary,
                            secondaryColor = dynSecondary,
                            onAccentColor = dynOnPrimary,
                            canSaveForSong = song.id > 0L,
                            isFetchingLyrics = isFetchingLyrics,
                            lyricsStatusMessage = lyricsStatusMessage,
                            lyricsSourceLabel = lyricsSourceLabel,
                            onAutoFetchLyrics = { onFetchLyricsOnline(song, true) },
                            onOpenWebSearch = { showLyricsSearchDialog = true },
                            onSeekTo = onSeekTo,
                            onPickLrcFile = { onPickLrcFileForSong(song.id) },
                            onOpenEditor = { showLyricsEditor = true }
                        )
                    } else {
                        AnimatedContent(
                            targetState = "${song.id}_${song.artworkPath}",
                            transitionSpec = {
                                (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.92f, animationSpec = tween(320, easing = FastOutSlowInEasing)))
                                    .togetherWith(
                                        fadeOut(tween(200)) + scaleOut(targetScale = 1.03f, animationSpec = tween(220))
                                    )
                            },
                            label = "coverArtTrackSwitch"
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = artPresenceScale
                                        scaleY = artPresenceScale
                                    }
                                    .shadow(
                                        elevation = if (playbackState.isPlaying) 26.dp else 10.dp,
                                        shape = RoundedCornerShape(32.dp),
                                        ambientColor = dynPrimary.copy(alpha = 0.55f),
                                        spotColor = dynPrimary.copy(alpha = 0.45f)
                                    )
                                    .clip(RoundedCornerShape(32.dp))
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = if (c.isDark) 0.24f else 0.65f),
                                                dynPrimary.copy(alpha = 0.22f)
                                            )
                                        ),
                                        shape = RoundedCornerShape(32.dp)
                                    )
                            ) {
                                CoverArtThumb(
                                    artworkPath = song.artworkPath,
                                    hue = song.hue,
                                    size = 336.dp,
                                    cornerRadius = 32.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // Live Synced Lyric Ticker Pill (harmonized with dynamic music palette)
            if (!showLyricsView && liveTickerText != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    dynPrimary.copy(alpha = if (c.isDark) 0.20f else 0.12f),
                                    c.cardOpaque.copy(alpha = if (c.isDark) 0.56f else 0.72f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    dynPrimary.copy(alpha = 0.45f),
                                    c.glassHighlight
                                )
                            ),
                            shape = CircleShape
                        )
                        .clickable { showLyricsView = true }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("player_live_lyric_ticker"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(dynPrimary.copy(alpha = if (c.isDark) 0.28f else 0.18f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isFetchingLyrics) "SYNC" else "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = dynPrimary
                        )
                    }
                    AnimatedContent(
                        targetState = liveTickerText,
                        transitionSpec = {
                            (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)))
                                .togetherWith(
                                    slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150))
                                )
                        },
                        modifier = Modifier.weight(1f),
                        label = "liveTickerLine"
                    ) { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (isFetchingLyrics) c.muted else c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                Spacer(modifier = Modifier.height(22.dp))
            }

            // Title, artist/album/year subtitle, Tag Editor button, and Heart button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = "${song.id}_${song.title}_${song.artist}",
                    transitionSpec = {
                        (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(240)))
                            .togetherWith(
                                slideOutVertically(tween(180)) { -it / 4 } + fadeOut(tween(150))
                            )
                    },
                    modifier = Modifier.weight(1f),
                    label = "playerTrackMeta"
                ) {
                    Column {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = c.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val subLine = buildString {
                            append(song.artist)
                            if (song.album.isNotBlank() && !song.album.equals("TEWW Music", ignoreCase = true)) {
                                append(" \u00B7 ${song.album}")
                            }
                            if (song.year.isNotBlank()) {
                                append(" (${song.year})")
                            }
                        }
                        Text(
                            text = subLine,
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (song.id > 0L) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onRequestEditTags(song) }
                            .testTag("player_edit_tags_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = "Edit tags and cover art"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        EditIcon(tint = c.muted, size = 19.dp)
                    }

                    val heartTint by animateColorAsState(
                        targetValue = if (song.isLiked) dynPrimary else c.muted,
                        animationSpec = tween(240),
                        label = "heartTint"
                    )
                    val heartScale by animateFloatAsState(
                        targetValue = if (song.isLiked) 1.12f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "heartScale"
                    )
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
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = heartScale
                                scaleY = heartScale
                            }
                        ) {
                            HeartIcon(
                                tint = heartTint,
                                filled = song.isLiked,
                                size = 24.dp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interactive Canvas Waveform Scrubber dynamically colored by the song
            WaveformScrubber(
                trackSeed = "${song.id}_${song.title}_${song.artist}",
                progressFraction = sliderFraction,
                isPlaying = playbackState.isPlaying,
                activeColor = dynPrimary,
                inactiveColor = c.text.copy(alpha = if (c.isDark) 0.14f else 0.12f),
                onScrubFraction = { frac ->
                    isScrubbing = true
                    scrubFraction = frac
                },
                onScrubFinished = { frac ->
                    isScrubbing = false
                    onSeekTo((frac * totalMs).toLong())
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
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

            // Full Transport Controls harmonized with the track's dynamic colors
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
                        tint = if (playbackState.shuffleEnabled) dynPrimary else c.muted,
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

                // Dynamic-color Play / Pause hero orb with luminous shadow
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .graphicsLayer {
                            scaleX = playBtnScale
                            scaleY = playBtnScale
                        }
                        .shadow(
                            elevation = if (playbackState.isPlaying) 20.dp else 10.dp,
                            shape = CircleShape,
                            ambientColor = dynPrimary.copy(alpha = 0.65f),
                            spotColor = dynSecondary.copy(alpha = 0.55f)
                        )
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(dynPrimary, dynSecondary)))
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = playbackState.isPlaying,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.65f)) + fadeIn(tween(150)))
                                .togetherWith(scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120)))
                        },
                        label = "playPauseIcon"
                    ) { playing ->
                        if (playing) {
                            PauseIcon(tint = dynOnPrimary, size = 28.dp)
                        } else {
                            PlayIcon(tint = dynOnPrimary, size = 28.dp)
                        }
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
                        tint = if (repeatActive) dynPrimary else c.muted,
                        repeatOne = playbackState.repeatMode == Player.REPEAT_MODE_ONE,
                        size = 21.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Dynamic-Colored Frosted Glass Player Utility Pills: Lyrics | EQ | Speed & CF | Sleep
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerToolPill(
                    label = if (showLyricsView) "Cover" else "Lyrics",
                    active = showLyricsView || !effectiveLyrics.isNullOrBlank(),
                    dynamicAccent = dynPrimary,
                    onClick = { showLyricsView = !showLyricsView },
                    testTag = "player_lyrics_button"
                )

                PlayerToolPill(
                    label = if (eqSettings.enabled) "EQ \u00B7 ${eqSettings.presetName}" else "EQ",
                    active = eqSettings.enabled,
                    dynamicAccent = dynPrimary,
                    leadingIcon = {
                        EqualizerIcon(
                            tint = if (eqSettings.enabled) dynPrimary else c.muted,
                            size = 15.dp
                        )
                    },
                    onClick = { showEqSheet = true },
                    testTag = "player_eq_button"
                )

                PlayerToolPill(
                    label = speedLabel,
                    active = playbackState.playbackSpeed != 1.0f ||
                        playbackState.playbackPitch != 1.0f ||
                        crossfadeSeconds > 0,
                    dynamicAccent = dynPrimary,
                    onClick = { showSpeedSheet = true },
                    testTag = "player_speed_button"
                )

                val timerActive = sleepTimerEndOfTrack || sleepTimerSeconds != null
                val timerLabel = when {
                    sleepTimerEndOfTrack -> "End"
                    sleepTimerSeconds != null -> {
                        val m = sleepTimerSeconds / 60
                        val s = sleepTimerSeconds % 60
                        "$m:${s.toString().padStart(2, '0')}"
                    }
                    else -> "Sleep"
                }

                PlayerToolPill(
                    label = timerLabel,
                    active = timerActive,
                    dynamicAccent = dynPrimary,
                    leadingIcon = {
                        TimerIcon(
                            tint = if (timerActive) dynPrimary else c.muted,
                            size = 15.dp
                        )
                    },
                    onClick = { showTimerDialog = true },
                    testTag = "player_timer_button"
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

        if (showEqSheet) {
            EqualizerBottomSheet(
                eqSettings = eqSettings,
                hardwareInfo = eqHardwareInfo,
                onUpdateEq = onUpdateEqSettings,
                onDismiss = { showEqSheet = false }
            )
        }

        if (showSpeedSheet) {
            PlaybackSpeedAndCrossfadeSheet(
                playbackSpeed = playbackState.playbackSpeed,
                playbackPitch = playbackState.playbackPitch,
                crossfadeSeconds = crossfadeSeconds,
                gaplessPlayback = gaplessPlayback,
                onSelectSpeed = onSelectSpeed,
                onSelectPitch = onSelectPitch,
                onSelectCrossfadeSeconds = onSelectCrossfadeSeconds,
                onToggleGapless = onToggleGapless,
                onDismiss = { showSpeedSheet = false }
            )
        }
    }

    if (showTimerDialog) {
        SleepTimerDialog(
            remainingSeconds = sleepTimerSeconds,
            endOfTrackActive = sleepTimerEndOfTrack,
            onSelectMinutes = onSetSleepTimer,
            onDismiss = { showTimerDialog = false }
        )
    }

    if (showLyricsEditor && song.id > 0L) {
        LyricsEditorDialog(
            initialLyrics = effectiveLyrics.orEmpty(),
            songTitle = song.title,
            onPickLrcFile = {
                showLyricsEditor = false
                onPickLrcFileForSong(song.id)
            },
            onSave = { updated ->
                onSaveSongLyrics(song.id, updated)
                showLyricsEditor = false
            },
            onDismiss = { showLyricsEditor = false }
        )
    }

    if (showLyricsSearchDialog) {
        LyricsWebSearchDialog(
            initialTitle = song.title,
            initialArtist = song.artist,
            onSearch = { customTitle, customArtist ->
                showLyricsSearchDialog = false
                onSearchLyricsOnline(song, customTitle, customArtist)
            },
            onDismiss = { showLyricsSearchDialog = false }
        )
    }
}

@Composable
private fun PlayerToolPill(
    label: String,
    active: Boolean,
    dynamicAccent: Color,
    onClick: () -> Unit,
    testTag: String,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val c = LocalTewwColors.current
    val bgTint by animateColorAsState(
        targetValue = if (active) {
            dynamicAccent.copy(alpha = if (c.isDark) 0.22f else 0.14f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(240),
        label = "toolPillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) dynamicAccent.copy(alpha = 0.72f) else c.border,
        animationSpec = tween(240),
        label = "toolPillBorder"
    )
    Row(
        modifier = Modifier
            .then(
                if (active) {
                    Modifier
                        .clip(CircleShape)
                        .background(bgTint)
                        .border(1.dp, borderColor, CircleShape)
                } else {
                    Modifier.tewwGlassSurface(colors = c, shape = CircleShape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingIcon != null) leadingIcon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (active) dynamicAccent else c.text,
            maxLines = 1
        )
    }
}
