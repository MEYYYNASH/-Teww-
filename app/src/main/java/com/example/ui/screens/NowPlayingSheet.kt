package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.data.AudioDeviceRoute
import com.example.data.EqSettings
import com.example.data.LyricsParser
import com.example.data.UserPreferences
import com.example.data.local.SongEntity
import com.example.playback.AbLoopState
import com.example.playback.AudioSpectrumFrame
import com.example.playback.ConnectedAudioOutput
import com.example.playback.EqHardwareInfo
import com.example.playback.PlaybackUiState
import com.example.ui.LyricsFetchUiState
import com.example.ui.TewwViewModel
import com.example.ui.components.AnimatedSyncedLyricsStage
import com.example.ui.components.ArtworkGlowPalette
import com.example.ui.components.AudioOutputSwitcherSheet
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.ConcaveBezierArcScrubber
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EditIcon
import com.example.ui.components.EditorialHairlineScrubber
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.EqualizerIcon
import com.example.ui.components.HeartIcon
import com.example.ui.components.KhmerTranslationUiState
import com.example.ui.components.LiveSpectrumVisualizer
import com.example.ui.components.LrcSyncEditorSheet
import com.example.ui.components.LyricPosterMakerSheet
import com.example.ui.components.LyricsEditorDialog
import com.example.ui.components.LyricsOptionsBottomSheet
import com.example.ui.components.LyricsWebSearchDialog
import com.example.ui.components.MoodSoundPreset
import com.example.ui.components.OpticalGlassPlaybackControlsSheet
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.PlaybackSpeedAndCrossfadeSheet
import com.example.ui.components.PopStickerScrubber
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.QueueIcon
import com.example.ui.components.RepeatIcon
import com.example.ui.components.ShuffleIcon
import com.example.ui.components.SidewaysStudioPlayerLayout
import com.example.ui.components.SkinArtworkStage
import com.example.ui.components.SkinBackdropLayer
import com.example.ui.components.SkinPickerBottomSheet
import com.example.ui.components.SkinSurfacePalette
import com.example.ui.components.SkipNextIcon
import com.example.ui.components.SkipPrevIcon
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.TimerIcon
import com.example.ui.components.WaveformScrubber
import com.example.ui.components.formatDurationMs
import com.example.ui.components.rememberArtworkGlowPalette
import com.example.ui.components.resolveSkinPalette
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.LocalOpticalGlassConfig
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.khmerSafeTextStyle
import com.example.ui.theme.titleStyleForText

/**
 * Full-Screen Now Playing Sheet supporting:
 * - 6 Coordinated Player Skins (Classic Glass, Pop Sticker, Full-Bleed, Arc Halo, Vinyl Analog, Editorial Mono)
 * - Automatic & Manual 3-Column Sideways / Landscape Studio Mode
 * - 5 Selectable Synced Lyrics Animations + Grapheme-Safe Khmer Typography
 * - Real-time All-Language-to-Khmer (ខ្មែរ) Inline Lyrics Translation with 1-tap floating pill
 */
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    preferences: UserPreferences,
    sleepTimerSeconds: Int?,
    sleepTimerEndOfTrack: Boolean,
    eqHardwareInfo: EqHardwareInfo,
    lyricsFetchState: LyricsFetchUiState,
    khmerTranslationState: KhmerTranslationUiState,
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
    onSelectPlayerSkin: (PlayerSkinId) -> Unit,
    onSelectAppTheme: (GlassThemeId) -> Unit,
    onToggleSyncAppTheme: (Boolean) -> Unit,
    onToggleClassicVinylMode: (Boolean) -> Unit,
    onSelectLyricsAnimation: (LyricsAnimationStyle) -> Unit,
    onAdjustLyricsOffsetMs: (Long) -> Unit,
    onToggleInlineKhmer: (Boolean) -> Unit,
    onRetryKhmerTranslation: () -> Unit,
    onFetchLyricsOnline: (SongEntity, Boolean) -> Unit,
    onSearchLyricsOnline: (SongEntity, String, String) -> Unit,
    onSaveSongLyrics: (Long, String) -> Unit,
    onPickLrcFileForSong: (Long) -> Unit,
    spectrumFrame: AudioSpectrumFrame = AudioSpectrumFrame(),
    activeDeviceRoute: AudioDeviceRoute = AudioDeviceRoute.SPEAKER,
    connectedOutputs: List<ConnectedAudioOutput> = emptyList(),
    abLoopState: AbLoopState = AbLoopState(),
    onToggleVisualizer: (Boolean) -> Unit = {},
    onToggleBeatGlow: (Boolean) -> Unit = {},
    onToggleSmartAutoplay: (Boolean) -> Unit = {},
    onToggleFloatingMiniLyrics: (Boolean) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueIndex: (Int) -> Unit = {},
    onSortUpcomingByBpm: (Boolean) -> Unit = {},
    onSelectDeviceProfile: (AudioDeviceRoute) -> Unit = {},
    onRefreshOutputs: () -> Unit = {},
    onSetAbPointA: () -> Unit = {},
    onSetAbPointB: () -> Unit = {},
    onNudgeAbA: (Long) -> Unit = {},
    onNudgeAbB: (Long) -> Unit = {},
    onToggleAbLoop: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    onChangeBackdropBlurDp: (Float) -> Unit = {},
    onChangeGlassOpacity: (Float) -> Unit = {},
    onTogglePerformanceMode: (Boolean) -> Unit = {},
    onApplyMoodPreset: (MoodSoundPreset) -> Unit = { preset ->
        onSelectSpeed(preset.speed)
        onSelectPitch(preset.pitch)
    },
    onShowToast: (String) -> Unit = {}
) {
    val song = playbackState.currentSong ?: return
    val c = LocalTewwColors.current
    val optical = LocalOpticalGlassConfig.current
    val view = LocalView.current

    val skin = preferences.playerSkin
    val eqSettings = preferences.eqSettings
    val crossfadeSeconds = preferences.crossfadeSeconds
    val gaplessPlayback = preferences.gaplessPlayback

    var showQueueSheet by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showEqSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSkinPicker by remember { mutableStateOf(false) }
    var showOpticalGlassSheet by remember { mutableStateOf(false) }
    var showOutputSwitcher by remember { mutableStateOf(false) }
    var showToolsDrawer by remember { mutableStateOf(false) }
    var showSyncLrcEditor by remember { mutableStateOf(false) }
    var showLyricsView by remember { mutableStateOf(false) }
    var showLyricsOptions by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showLyricsSearchDialog by remember { mutableStateOf(false) }
    var showLyricPosterSheet by remember { mutableStateOf(false) }
    var posterInitialLine by remember { mutableIntStateOf(0) }
    var forceStudioColumns by remember { mutableStateOf(false) }

    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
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
    val activeLyricIndex = remember(parsedLyricsPreview, playbackState.positionMs, preferences.lyricsOffsetMs) {
        if (parsedLyricsPreview.isSynced) {
            LyricsParser.findActiveLineIndex(
                parsedLyricsPreview.lines,
                playbackState.positionMs,
                preferences.lyricsOffsetMs
            )
        } else -1
    }
    val liveTickerText = remember(parsedLyricsPreview, activeLyricIndex, isFetchingLyrics) {
        when {
            parsedLyricsPreview.isSynced && activeLyricIndex >= 0 ->
                parsedLyricsPreview.lines.getOrNull(activeLyricIndex)?.text
            parsedLyricsPreview.isSynced && parsedLyricsPreview.lines.isNotEmpty() ->
                parsedLyricsPreview.lines.first().text
            isFetchingLyrics -> "Finding synced lyrics..."
            else -> null
        }
    }
    val liveTickerKhmer = remember(
        preferences.inlineKhmerTranslation,
        khmerTranslationState.translation,
        activeLyricIndex,
        liveTickerText
    ) {
        if (preferences.inlineKhmerTranslation && activeLyricIndex >= 0 && liveTickerText != null) {
            khmerTranslationState.translation?.resolveForLine(activeLyricIndex, liveTickerText)
        } else null
    }

    LaunchedEffect(showLyricsView, songLyricsKey, effectiveLyrics) {
        if (showLyricsView && effectiveLyrics.isNullOrBlank()) {
            onFetchLyricsOnline(song, false)
        }
    }

    BackHandler(onBack = {
        when {
            showSyncLrcEditor -> showSyncLrcEditor = false
            showLyricPosterSheet -> showLyricPosterSheet = false
            showOpticalGlassSheet -> showOpticalGlassSheet = false
            showSkinPicker -> showSkinPicker = false
            showOutputSwitcher -> showOutputSwitcher = false
            showLyricsSearchDialog -> showLyricsSearchDialog = false
            showLyricsEditor -> showLyricsEditor = false
            showLyricsOptions -> showLyricsOptions = false
            showSpeedSheet -> showSpeedSheet = false
            showEqSheet -> showEqSheet = false
            showQueueSheet -> showQueueSheet = false
            showTimerDialog -> showTimerDialog = false
            showToolsDrawer -> showToolsDrawer = false
            showLyricsView -> showLyricsView = false
            else -> onClose()
        }
    })

    DisposableEffect(preferences.keepScreenAwakeInPlayer) {
        val window = (view.context as? Activity)?.window
        if (preferences.keepScreenAwakeInPlayer) {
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
    val skinPal = resolveSkinPalette(
        skin = skin,
        c = c,
        dynPrimary = glowPalette.primaryGlow,
        dynSecondary = glowPalette.secondaryGlow,
        dynOnPrimary = glowPalette.onGlow,
        glassOpacity = preferences.glassOpacity
    )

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

    val playBtnScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.03f else 0.97f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "playBtnScale"
    )

    val totalMs = playbackState.durationMs.coerceAtLeast(song.durationMs).coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val sliderFraction = if (isScrubbing) {
        scrubFraction
    } else {
        (playbackState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    }
    val shownPositionMs = if (isScrubbing) (scrubFraction * totalMs).toLong() else playbackState.positionMs

    val speedLabel = if (playbackState.playbackSpeed == 1.0f && crossfadeSeconds == 0) {
        "1.0\u00D7"
    } else if (playbackState.playbackSpeed != 1.0f) {
        "${String.format(java.util.Locale.US, "%.2f", playbackState.playbackSpeed).trimEnd('0').trimEnd('.')}\u00D7"
    } else {
        "CF ${crossfadeSeconds}s"
    }

    val dragScale = (1f - (animatedDragY / 2800f)).coerceIn(0.92f, 1f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = animatedDragY.coerceAtLeast(0f)
                scaleX = dragScale
                scaleY = dragScale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("full_player_sheet")
    ) {
        val isAutoLandscapeStudio = maxWidth > maxHeight && maxWidth >= 600.dp
        val useSidewaysStudio = isAutoLandscapeStudio || (forceStudioColumns && maxWidth >= 480.dp)

        // Skin-specific full-screen backdrop
        SkinBackdropLayer(
            skin = skin,
            artworkPath = song.artworkPath,
            skinPal = skinPal,
            auraPhase = auraPhase,
            modifier = Modifier.fillMaxSize()
        )
        if (preferences.beatGlowEnabled && !preferences.reducedMotion && spectrumFrame.bassEnergy > 0.03f) {
            val beatAlpha = (spectrumFrame.bassEnergy * 0.24f).coerceIn(0f, 0.26f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                skinPal.accent.copy(alpha = beatAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (useSidewaysStudio) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Top Bar for 3-Column Studio Mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onClose)
                                    .testTag("player_close_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                ChevronDownIcon(tint = skinPal.textPrimary, size = 22.dp)
                            }
                            Text(
                                text = "STUDIO 3-COL · ${skin.displayName.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = skinPal.accent
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!isAutoLandscapeStudio) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable { forceStudioColumns = false },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.ViewColumn, contentDescription = "Exit 3-column studio", tint = skinPal.accent, modifier = Modifier.size(20.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { showSkinPicker = true }
                                    .testTag("player_skin_picker_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = "Player skins", tint = skinPal.textPrimary, modifier = Modifier.size(20.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { showLyricsOptions = true }
                                    .testTag("lyrics_options_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = "Lyrics options", tint = skinPal.textPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    SidewaysStudioPlayerLayout(
                        song = song,
                        playbackState = playbackState,
                        skin = skin,
                        skinPal = skinPal,
                        classicGlassVinylMode = preferences.classicGlassVinylMode,
                        sliderFraction = sliderFraction,
                        shownPositionMs = shownPositionMs,
                        totalMs = totalMs,
                        effectiveLyrics = effectiveLyrics,
                        lyricsOffsetMs = preferences.lyricsOffsetMs,
                        animationStyle = preferences.lyricsAnimationStyle,
                        khmerFontOption = preferences.khmerFontOption,
                        reducedMotionPref = preferences.reducedMotion,
                        inlineKhmerEnabled = preferences.inlineKhmerTranslation,
                        khmerTranslationState = khmerTranslationState,
                        isFetchingLyrics = isFetchingLyrics,
                        lyricsStatusMessage = lyricsStatusMessage,
                        lyricsSourceLabel = lyricsSourceLabel,
                        onToggleClassicVinylMode = { onToggleClassicVinylMode(!preferences.classicGlassVinylMode) },
                        onToggleKhmerTranslate = { onToggleInlineKhmer(!preferences.inlineKhmerTranslation) },
                        onRetryKhmerTranslate = onRetryKhmerTranslation,
                        onAutoFetchLyrics = { onFetchLyricsOnline(song, true) },
                        onOpenWebSearch = { showLyricsSearchDialog = true },
                        onSeekTo = onSeekTo,
                        onScrubFraction = { f -> isScrubbing = true; scrubFraction = f },
                        onScrubFinished = { f -> isScrubbing = false; onSeekTo((f * totalMs).toLong()) },
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onSelectQueueIndex = onSelectQueueIndex,
                        onOpenSkinPicker = { showSkinPicker = true },
                        onOpenEq = { showEqSheet = true },
                        onOpenSpeed = { showSpeedSheet = true },
                        onOpenSleep = { showTimerDialog = true },
                        spectrumFrame = spectrumFrame,
                        visualizerEnabled = preferences.visualizerEnabled,
                        onShareLyricPoster = { lineIdx ->
                            posterInitialLine = lineIdx
                            showLyricPosterSheet = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // Portrait Coordinated 6-Skin Player (Cover Mode <-> Full-Canvas Lyrics Mode)
                AnimatedContent(
                    targetState = showLyricsView,
                    transitionSpec = {
                        (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 340f)))
                            .togetherWith(
                                fadeOut(tween(200)) + scaleOut(targetScale = 0.97f, animationSpec = tween(220))
                            )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 540.dp),
                    label = "nowPlayingModeMorph"
                ) { lyricsMode ->
                    if (lyricsMode) {
                        // ===== FULL-CANVAS SYNCED LYRICS MODE (ALL 6 SKINS + INLINE KHMER) =====
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 22.dp, vertical = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures(
                                            onVerticalDrag = { _, dragAmount ->
                                                dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                                            },
                                            onDragEnd = {
                                                if (dragOffsetPx > 150f) {
                                                    dragOffsetPx = 0f
                                                    onClose()
                                                } else dragOffsetPx = 0f
                                            },
                                            onDragCancel = { dragOffsetPx = 0f }
                                        )
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(38.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(skinPal.textMuted.copy(alpha = 0.42f))
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CoverArtThumb(
                                        artworkPath = song.artworkPath,
                                        hue = song.hue,
                                        size = 46.dp,
                                        cornerRadius = if (skin == PlayerSkinId.EDITORIAL_MONO) 2.dp else 13.dp,
                                        modifier = Modifier.clickable { showLyricsView = false }
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = titleStyleForText(song.title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)),
                                            color = skinPal.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${song.artist} · ${skin.displayName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = skinPal.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable { showSkinPicker = true }
                                            .testTag("player_skin_picker_button")
                                            .semantics { role = Role.Button; contentDescription = "Choose player skin" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Palette, contentDescription = "Choose skin", tint = skinPal.textPrimary, modifier = Modifier.size(20.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable { showLyricsOptions = true }
                                            .testTag("lyrics_options_button")
                                            .semantics { role = Role.Button; contentDescription = "Lyrics options" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Lyrics options", tint = skinPal.textPrimary, modifier = Modifier.size(22.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onClose)
                                            .testTag("player_close_button")
                                            .semantics { role = Role.Button; contentDescription = "Close player" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ChevronDownIcon(tint = skinPal.textPrimary, size = 22.dp)
                                    }
                                }
                            }

                            AnimatedSyncedLyricsStage(
                                rawLyrics = effectiveLyrics,
                                positionMs = playbackState.positionMs,
                                lyricsOffsetMs = preferences.lyricsOffsetMs,
                                skin = skin,
                                animationStyle = preferences.lyricsAnimationStyle,
                                khmerFontOption = preferences.khmerFontOption,
                                reducedMotionPref = preferences.reducedMotion,
                                inlineKhmerEnabled = preferences.inlineKhmerTranslation,
                                khmerTranslationState = khmerTranslationState,
                                accentColor = skinPal.accent,
                                secondaryColor = skinPal.secondary,
                                onAccentColor = skinPal.onAccent,
                                primaryTextColor = skinPal.textPrimary,
                                mutedTextColor = skinPal.textMuted,
                                isFetchingLyrics = isFetchingLyrics,
                                lyricsStatusMessage = lyricsStatusMessage,
                                lyricsSourceLabel = lyricsSourceLabel,
                                onToggleKhmerTranslate = { onToggleInlineKhmer(!preferences.inlineKhmerTranslation) },
                                onRetryKhmerTranslate = onRetryKhmerTranslation,
                                onAutoFetchLyrics = { onFetchLyricsOnline(song, true) },
                                onOpenWebSearch = { showLyricsSearchDialog = true },
                                onSeekTo = onSeekTo,
                                onShareLyricPoster = { lineIdx ->
                                    posterInitialLine = lineIdx
                                    showLyricPosterSheet = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )

                            // Clean compact bottom transport bar
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp, bottom = 4.dp)
                            ) {
                                Slider(
                                    value = sliderFraction,
                                    onValueChange = { frac ->
                                        isScrubbing = true
                                        scrubFraction = frac
                                    },
                                    onValueChangeFinished = {
                                        isScrubbing = false
                                        onSeekTo((scrubFraction * totalMs).toLong())
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = skinPal.accent,
                                        activeTrackColor = skinPal.accent,
                                        inactiveTrackColor = skinPal.textPrimary.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(formatDurationMs(shownPositionMs), style = MaterialTheme.typography.labelSmall, color = skinPal.textMuted)
                                    Text(formatDurationMs(totalMs), style = MaterialTheme.typography.labelSmall, color = skinPal.textMuted)
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SkinToolPill(
                                        label = "Cover",
                                        active = true,
                                        skin = skin,
                                        skinPal = skinPal,
                                        onClick = { showLyricsView = false },
                                        testTag = "player_lyrics_button"
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onPrevious)
                                                .testTag("player_prev_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SkipPrevIcon(tint = skinPal.textPrimary, size = 23.dp)
                                        }
                                        SkinPlayPauseButton(
                                            isPlaying = playbackState.isPlaying,
                                            playBtnScale = playBtnScale,
                                            skin = skin,
                                            skinPal = skinPal,
                                            sizeDp = 56,
                                            onClick = onTogglePlayPause
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onNext)
                                                .testTag("player_next_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SkipNextIcon(tint = skinPal.textPrimary, size = 23.dp)
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .clickable { showQueueSheet = true }
                                            .testTag("player_queue_button")
                                            .semantics { role = Role.Button; contentDescription = "Open queue" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        QueueIcon(tint = skinPal.textPrimary.copy(alpha = 0.85f), size = 20.dp)
                                    }
                                }
                            }
                        }
                    } else {
                        // ===== SKIN-COORDINATED FULL COVER / TURNTABLE MODE =====
                        // Adaptive vertical balance: on standard & tall phones, push the artwork and
                        // lower control deck comfortably lower into the ergonomic thumb zone with zero
                        // dead bottom void; on compact/split-screen heights, stay safely scrollable.
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isCompactHeight = maxHeight < 650.dp
                            val useScrollLayout = isCompactHeight
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (useScrollLayout) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                            // Swipe-down grab handle + Top Bar with Skin Picker & Queue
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
                                                } else dragOffsetPx = 0f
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
                                        .background(skinPal.textMuted.copy(alpha = 0.44f))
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
                                            .semantics { role = Role.Button; contentDescription = "Close player" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ChevronDownIcon(tint = skinPal.textPrimary, size = 24.dp)
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { showSkinPicker = true }
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        if (skin == PlayerSkinId.CLASSIC_GLASS) {
                                            Text(
                                                text = "Now Playing",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = skinPal.textPrimary
                                            )
                                        } else {
                                            Text(
                                                text = skin.displayName.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = if (skin == PlayerSkinId.EDITORIAL_MONO) FontFamily.Monospace else null
                                                ),
                                                color = skinPal.textMuted
                                            )
                                            val metaBadge = buildString {
                                                append(if (song.id < 0L) "STREAM" else "OFFLINE")
                                                if (song.formatLabel.isNotBlank()) append(" \u00B7 ${song.formatLabel}")
                                                if (crossfadeSeconds > 0) append(" \u00B7 CF ${crossfadeSeconds}s")
                                            }
                                            Text(
                                                text = metaBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (skin == PlayerSkinId.POP_STICKER) skinPal.textPrimary else skinPal.accent
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (skin != PlayerSkinId.CLASSIC_GLASS) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable { showOpticalGlassSheet = true }
                                                    .testTag("player_glass_controls_button")
                                                    .semantics { role = Role.Button; contentDescription = "Optical Liquid Glass sliders" },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.BlurOn,
                                                    contentDescription = "Optical Liquid Glass",
                                                    tint = skinPal.accent,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable { showSkinPicker = true }
                                                .testTag("player_skin_picker_button")
                                                .semantics { role = Role.Button; contentDescription = "Switch player skin" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Palette, contentDescription = "Player skins", tint = skinPal.textPrimary, modifier = Modifier.size(21.dp))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable { showQueueSheet = true }
                                                .testTag("player_queue_button")
                                                .semantics { role = Role.Button; contentDescription = "Open queue" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            QueueIcon(tint = skinPal.textPrimary, size = 21.dp)
                                        }
                                    }
                                }
                            }

                            if (useScrollLayout) {
                                Spacer(modifier = Modifier.height(10.dp))
                            } else {
                                Spacer(modifier = Modifier.weight(if (skin == PlayerSkinId.FULL_BLEED) 0.90f else 0.32f))
                            }

                            // Skin-tailored Artwork / Vinyl Turntable / Arch Portrait Stage
                            if (!(skin == PlayerSkinId.FULL_BLEED && !isCompactHeight)) {
                                SkinArtworkStage(
                                    skin = skin,
                                    song = song,
                                    isPlaying = playbackState.isPlaying,
                                    progressFraction = sliderFraction,
                                    classicGlassVinylMode = preferences.classicGlassVinylMode,
                                    skinPal = skinPal,
                                    onToggleClassicVinylMode = { onToggleClassicVinylMode(!preferences.classicGlassVinylMode) }
                                )
                            }

                            if (useScrollLayout) {
                                Spacer(modifier = Modifier.height(10.dp))
                            } else if (skin != PlayerSkinId.FULL_BLEED) {
                                Spacer(modifier = Modifier.weight(0.28f))
                            }

                            // Live Synced Lyric Ticker (with optional inline Khmer translation preview!)
                            if (liveTickerText != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                val tickerShape = if (skin == PlayerSkinId.EDITORIAL_MONO) RoundedCornerShape(4.dp) else RoundedCornerShape(20.dp)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (skin == PlayerSkinId.POP_STICKER) {
                                                Modifier
                                                    .drawBehind {
                                                        drawRoundRect(
                                                            color = Color(0xFF14121F),
                                                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                                                            size = size,
                                                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                                                        )
                                                    }
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color(0xFFD8FF48))
                                                    .border(2.dp, Color(0xFF14121F), RoundedCornerShape(16.dp))
                                            } else {
                                                Modifier
                                                    .clip(tickerShape)
                                                    .background(skinPal.pillBg)
                                                    .border(1.dp, skinPal.pillBorder, tickerShape)
                                            }
                                        )
                                        .clickable { showLyricsView = true }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("player_live_lyric_ticker"),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F) else skinPal.accent)
                                        )
                                        AnimatedContent(
                                            targetState = liveTickerText,
                                            transitionSpec = {
                                                (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)))
                                                    .togetherWith(slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150)))
                                            },
                                            modifier = Modifier.weight(1f),
                                            label = "liveTickerLine"
                                        ) { line ->
                                            Text(
                                                text = line,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isFetchingLyrics) skinPal.textMuted else skinPal.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (!liveTickerKhmer.isNullOrBlank()) {
                                        Text(
                                            text = liveTickerKhmer,
                                            style = khmerSafeTextStyle(
                                                fontOption = preferences.khmerFontOption,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = if (skin == PlayerSkinId.POP_STICKER) Color(0xFF2B2740) else skinPal.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 15.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            } else {
                                Spacer(modifier = Modifier.height(18.dp))
                            }

                            // Title (Dangrek auto-selected for Khmer titles!), Artist, Tag Editor, Heart
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = titleStyleForText(song.title, MaterialTheme.typography.headlineLarge),
                                        color = skinPal.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val subLine = buildString {
                                        append(song.artist)
                                        if (song.album.isNotBlank() && !song.album.equals("TEWW Music", ignoreCase = true)) {
                                            append(" \u00B7 ${song.album}")
                                        }
                                        if (song.year.isNotBlank()) append(" (${song.year})")
                                    }
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = skinPal.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (song.id > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .clickable { onRequestEditTags(song) }
                                            .testTag("player_edit_tags_button")
                                            .semantics { role = Role.Button; contentDescription = "Edit tags and cover art" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        EditIcon(tint = skinPal.textMuted, size = 19.dp)
                                    }

                                    val heartTint by animateColorAsState(
                                        targetValue = if (song.isLiked) {
                                            if (skin == PlayerSkinId.POP_STICKER) Color(0xFFFF3E7F) else skinPal.accent
                                        } else skinPal.textMuted,
                                        animationSpec = tween(240),
                                        label = "heartTint"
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
                                        HeartIcon(tint = heartTint, filled = song.isLiked, size = 24.dp)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Optical Liquid Glass Playback Control Deck (Scrubber + Transport + Utility Pills)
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
                            val useOpticalDeck = skin != PlayerSkinId.CLASSIC_GLASS &&
                                skin != PlayerSkinId.POP_STICKER &&
                                skin != PlayerSkinId.EDITORIAL_MONO
                            val deckAlpha = optical.controlSurfaceAlpha(skinPal.isDarkCanvas, strong = false)
                            val deckBaseColor = if (skinPal.isDarkCanvas) {
                                Color(0xFF101320).copy(alpha = deckAlpha)
                            } else {
                                c.cardOpaque.copy(alpha = deckAlpha)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (useOpticalDeck) {
                                            Modifier
                                                .clip(RoundedCornerShape(28.dp))
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            deckBaseColor,
                                                            deckBaseColor.copy(alpha = (deckAlpha * 0.88f).coerceIn(0.22f, 0.94f))
                                                        )
                                                    )
                                                )
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            Color.White.copy(alpha = if (skinPal.isDarkCanvas) 0.08f else 0.22f),
                                                            Color.Transparent
                                                        )
                                                    )
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.verticalGradient(
                                                        listOf(
                                                            Color.White.copy(alpha = optical.specularRimAlpha),
                                                            skinPal.accent.copy(alpha = 0.28f),
                                                            skinPal.pillBorder
                                                        )
                                                    ),
                                                    shape = RoundedCornerShape(28.dp)
                                                )
                                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                            AnimatedVisibility(
                                visible = skin != PlayerSkinId.CLASSIC_GLASS && preferences.visualizerEnabled && playbackState.isPlaying,
                                enter = fadeIn(tween(180)) + expandVertically(),
                                exit = fadeOut(tween(150)) + shrinkVertically()
                            ) {
                                LiveSpectrumVisualizer(
                                    spectrumFrame = spectrumFrame,
                                    skin = skin,
                                    primaryColor = skinPal.accent,
                                    secondaryColor = skinPal.secondary,
                                    reduceMotion = preferences.reducedMotion,
                                    compact = true,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }

                            // Skin-specific Scrubber (Concave Bezier Arc for Arc Halo, Hairline for Editorial Mono, Waveform for others)
                            when (skin) {
                                PlayerSkinId.ARC_HALO -> {
                                    ConcaveBezierArcScrubber(
                                        progressFraction = sliderFraction,
                                        activeColor = skinPal.accent,
                                        secondaryColor = skinPal.secondary,
                                        trackColor = Color.White.copy(alpha = 0.20f),
                                        onScrubFraction = { frac -> isScrubbing = true; scrubFraction = frac },
                                        onScrubFinished = { frac -> isScrubbing = false; onSeekTo((frac * totalMs).toLong()) }
                                    )
                                }
                                PlayerSkinId.POP_STICKER -> {
                                    PopStickerScrubber(
                                        progressFraction = sliderFraction,
                                        onScrubFraction = { frac -> isScrubbing = true; scrubFraction = frac },
                                        onScrubFinished = { frac -> isScrubbing = false; onSeekTo((frac * totalMs).toLong()) }
                                    )
                                }
                                PlayerSkinId.EDITORIAL_MONO -> {
                                    EditorialHairlineScrubber(
                                        progressFraction = sliderFraction,
                                        accentColor = skinPal.accent,
                                        trackColor = skinPal.textPrimary.copy(alpha = 0.22f),
                                        onScrubFraction = { frac -> isScrubbing = true; scrubFraction = frac },
                                        onScrubFinished = { frac -> isScrubbing = false; onSeekTo((frac * totalMs).toLong()) }
                                    )
                                }
                                else -> {
                                    WaveformScrubber(
                                        trackSeed = "${song.id}_${song.title}_${song.artist}",
                                        progressFraction = sliderFraction,
                                        isPlaying = playbackState.isPlaying,
                                        activeColor = skinPal.accent,
                                        inactiveColor = skinPal.textPrimary.copy(alpha = 0.16f),
                                        onScrubFraction = { frac -> isScrubbing = true; scrubFraction = frac },
                                        onScrubFinished = { frac -> isScrubbing = false; onSeekTo((frac * totalMs).toLong()) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatDurationMs(shownPositionMs),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = if (skin == PlayerSkinId.EDITORIAL_MONO) FontFamily.Monospace else null
                                    ),
                                    color = skinPal.textMuted
                                )
                                Text(
                                    text = formatDurationMs(totalMs),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = if (skin == PlayerSkinId.EDITORIAL_MONO) FontFamily.Monospace else null
                                    ),
                                    color = skinPal.textMuted
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Full Transport Controls styled for active skin (compact vertical rhythm)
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
                                        .testTag("player_shuffle_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ShuffleIcon(
                                        tint = if (playbackState.shuffleEnabled) {
                                            if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F) else skinPal.accent
                                        } else skinPal.textMuted,
                                        size = 20.dp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onPrevious)
                                        .testTag("player_prev_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SkipPrevIcon(tint = skinPal.textPrimary, size = 25.dp)
                                }

                                SkinPlayPauseButton(
                                    isPlaying = playbackState.isPlaying,
                                    playBtnScale = playBtnScale,
                                    skin = skin,
                                    skinPal = skinPal,
                                    sizeDp = 66,
                                    onClick = onTogglePlayPause
                                )

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onNext)
                                        .testTag("player_next_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SkipNextIcon(tint = skinPal.textPrimary, size = 25.dp)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onCycleRepeat)
                                        .testTag("player_repeat_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val repeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                                    RepeatIcon(
                                        tint = if (repeatActive) {
                                            if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F) else skinPal.accent
                                        } else skinPal.textMuted,
                                        repeatOne = playbackState.repeatMode == Player.REPEAT_MODE_ONE,
                                        size = 20.dp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Prioritized Utility Pills Row: Output | EQ | Queue | Tools
                            val routeLabel = when (activeDeviceRoute) {
                                AudioDeviceRoute.BLUETOOTH -> "BT Audio"
                                AudioDeviceRoute.WIRED -> "Wired"
                                AudioDeviceRoute.SPEAKER -> "Speaker"
                            }
                            val toolsHasActiveState = abLoopState.isReady || timerActive ||
                                playbackState.playbackSpeed != 1.0f || playbackState.playbackPitch != 1.0f ||
                                crossfadeSeconds > 0 || preferences.floatingMiniLyricsEnabled

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SkinToolPill(
                                    label = routeLabel,
                                    active = activeDeviceRoute != AudioDeviceRoute.SPEAKER,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        val devIcon = when (activeDeviceRoute) {
                                            AudioDeviceRoute.BLUETOOTH -> Icons.Rounded.Bluetooth
                                            AudioDeviceRoute.WIRED -> Icons.Rounded.Headphones
                                            AudioDeviceRoute.SPEAKER -> Icons.Rounded.Speaker
                                        }
                                        Icon(
                                            imageVector = devIcon,
                                            contentDescription = null,
                                            tint = if (activeDeviceRoute != AudioDeviceRoute.SPEAKER) skinPal.accent else skinPal.textMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    onClick = {
                                        onRefreshOutputs()
                                        showOutputSwitcher = true
                                    },
                                    testTag = "player_output_button"
                                )
                                SkinToolPill(
                                    label = if (eqSettings.enabled) "EQ \u00B7 ${eqSettings.presetName}" else "EQ",
                                    active = eqSettings.enabled,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        EqualizerIcon(
                                            tint = if (eqSettings.enabled) skinPal.accent else skinPal.textMuted,
                                            size = 15.dp
                                        )
                                    },
                                    onClick = { showEqSheet = true },
                                    testTag = "player_eq_button"
                                )
                                SkinToolPill(
                                    label = "Lyrics",
                                    active = !effectiveLyrics.isNullOrBlank(),
                                    skin = skin,
                                    skinPal = skinPal,
                                    onClick = { showLyricsView = true },
                                    testTag = "player_lyrics_button"
                                )
                                SkinToolPill(
                                    label = "Tools",
                                    active = showToolsDrawer || toolsHasActiveState,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreHoriz,
                                            contentDescription = null,
                                            tint = if (showToolsDrawer || toolsHasActiveState) skinPal.accent else skinPal.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    onClick = { showToolsDrawer = !showToolsDrawer },
                                    testTag = "player_tools_button"
                                )
                            }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        }
                    }
                }
            }

            // Clean Modal Bottom Sheet for Studio Tools, Audio FX & A-B Loop (never squashes player!)
            if (showToolsDrawer) {
                val timerActiveModal = sleepTimerEndOfTrack || sleepTimerSeconds != null
                val timerLabelModal = when {
                    sleepTimerEndOfTrack -> "End"
                    sleepTimerSeconds != null -> "${sleepTimerSeconds / 60}:${(sleepTimerSeconds % 60).toString().padStart(2, '0')}"
                    else -> "Sleep"
                }
                val metaSummary = buildString {
                    append(if (song.id < 0L) "STREAM" else "OFFLINE")
                    if (song.formatLabel.isNotBlank()) append(" \u00B7 ${song.formatLabel}")
                    if (crossfadeSeconds > 0) append(" \u00B7 Crossfade ${crossfadeSeconds}s")
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.54f))
                        .clickable { showToolsDrawer = false }
                        .testTag("player_tools_modal"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            ),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = c.cardOpaque,
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .width(40.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(c.border)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Player Tools",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.text
                                    )
                                    Text(
                                        text = metaSummary,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.muted
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.softTint)
                                        .clickable { showToolsDrawer = false }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text("Done", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SkinToolPill(
                                    label = "Queue",
                                    active = playbackState.queue.size > 1,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        QueueIcon(
                                            tint = if (playbackState.queue.size > 1) skinPal.accent else skinPal.textMuted,
                                            size = 14.dp
                                        )
                                    },
                                    onClick = { showToolsDrawer = false; showQueueSheet = true },
                                    testTag = "player_queue_pill_button"
                                )
                                SkinToolPill(
                                    label = speedLabel,
                                    active = playbackState.playbackSpeed != 1.0f ||
                                        playbackState.playbackPitch != 1.0f ||
                                        crossfadeSeconds > 0,
                                    skin = skin,
                                    skinPal = skinPal,
                                    onClick = { showToolsDrawer = false; showSpeedSheet = true },
                                    testTag = "player_speed_button"
                                )
                                SkinToolPill(
                                    label = timerLabelModal,
                                    active = timerActiveModal,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        TimerIcon(
                                            tint = if (timerActiveModal) skinPal.accent else skinPal.textMuted,
                                            size = 14.dp
                                        )
                                    },
                                    onClick = { showToolsDrawer = false; showTimerDialog = true },
                                    testTag = "player_timer_button"
                                )
                                SkinToolPill(
                                    label = "Glass FX",
                                    active = !preferences.performanceModeEnabled,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.BlurOn,
                                            contentDescription = null,
                                            tint = skinPal.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    onClick = { showToolsDrawer = false; showOpticalGlassSheet = true },
                                    testTag = "player_glass_fx_pill"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SkinToolPill(
                                    label = "Beat",
                                    active = preferences.visualizerEnabled,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = if (preferences.visualizerEnabled) skinPal.accent else skinPal.textMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    onClick = { onToggleVisualizer(!preferences.visualizerEnabled) },
                                    testTag = "player_visualizer_button"
                                )
                                SkinToolPill(
                                    label = "PiP Lyrics",
                                    active = preferences.floatingMiniLyricsEnabled,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureInPictureAlt,
                                            contentDescription = null,
                                            tint = if (preferences.floatingMiniLyricsEnabled) skinPal.accent else skinPal.textMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    onClick = {
                                        val next = !preferences.floatingMiniLyricsEnabled
                                        onToggleFloatingMiniLyrics(next)
                                        onShowToast(if (next) "Floating Mini-Lyrics enabled" else "Floating Mini-Lyrics hidden")
                                    },
                                    testTag = "player_mini_lyrics_button"
                                )
                                if (song.id > 0L) {
                                    SkinToolPill(
                                        label = "Sync LRC",
                                        active = false,
                                        skin = skin,
                                        skinPal = skinPal,
                                        onClick = { showToolsDrawer = false; showSyncLrcEditor = true },
                                        testTag = "player_sync_lrc_button"
                                    )
                                }
                                SkinToolPill(
                                    label = "Studio",
                                    active = false,
                                    skin = skin,
                                    skinPal = skinPal,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = skinPal.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    onClick = {
                                        showToolsDrawer = false
                                        posterInitialLine = activeLyricIndex.coerceAtLeast(0)
                                        showLyricPosterSheet = true
                                    },
                                    testTag = "player_poster_studio_button"
                                )
                            }

                            // A-B Loop Practice Bar
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(c.segmentedBg)
                                    .border(
                                        1.dp,
                                        if (abLoopState.isReady) skinPal.accent.copy(alpha = 0.65f) else c.border,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = Icons.Rounded.Repeat,
                                            contentDescription = null,
                                            tint = if (abLoopState.isReady) skinPal.accent else c.muted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "A-B Loop Practice",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (abLoopState.isReady) skinPal.accent else c.text
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (abLoopState.pointAMs != null && abLoopState.pointBMs != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (abLoopState.isEnabled) skinPal.accent else c.card)
                                                    .clickable(onClick = onToggleAbLoop)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    .testTag("ab_loop_toggle_button")
                                            ) {
                                                Text(
                                                    text = if (abLoopState.isEnabled) "Active" else "Paused",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (abLoopState.isEnabled) skinPal.onAccent else c.text
                                                )
                                            }
                                        }
                                        if (abLoopState.pointAMs != null || abLoopState.pointBMs != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(c.card)
                                                    .clickable(onClick = onClearAbLoop)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    .testTag("ab_loop_clear_button")
                                            ) {
                                                Text("Clear", style = MaterialTheme.typography.labelSmall, color = c.muted)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SkinToolPill(
                                        label = abLoopState.pointAMs?.let { "A ${formatDurationMs(it)}" } ?: "Set A",
                                        active = abLoopState.pointAMs != null,
                                        skin = skin,
                                        skinPal = skinPal,
                                        onClick = onSetAbPointA,
                                        testTag = "ab_loop_set_a"
                                    )
                                    if (abLoopState.pointAMs != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(c.card)
                                                .clickable { onNudgeAbA(-250L) }
                                                .padding(horizontal = 7.dp, vertical = 6.dp)
                                        ) {
                                            Text("-.25", style = MaterialTheme.typography.labelSmall, color = c.text)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(c.card)
                                                .clickable { onNudgeAbA(250L) }
                                                .padding(horizontal = 7.dp, vertical = 6.dp)
                                        ) {
                                            Text("+.25", style = MaterialTheme.typography.labelSmall, color = c.text)
                                        }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    if (abLoopState.pointBMs != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(c.card)
                                                .clickable { onNudgeAbB(-250L) }
                                                .padding(horizontal = 7.dp, vertical = 6.dp)
                                        ) {
                                            Text("-.25", style = MaterialTheme.typography.labelSmall, color = c.text)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(c.card)
                                                .clickable { onNudgeAbB(250L) }
                                                .padding(horizontal = 7.dp, vertical = 6.dp)
                                        ) {
                                            Text("+.25", style = MaterialTheme.typography.labelSmall, color = c.text)
                                        }
                                    }
                                    SkinToolPill(
                                        label = abLoopState.pointBMs?.let { "B ${formatDurationMs(it)}" } ?: "Set B",
                                        active = abLoopState.pointBMs != null,
                                        skin = skin,
                                        skinPal = skinPal,
                                        onClick = onSetAbPointB,
                                        testTag = "ab_loop_set_b"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Overlays & Sheets
            if (showSkinPicker) {
                SkinPickerBottomSheet(
                    selectedSkin = skin,
                    selectedAppTheme = preferences.glassTheme,
                    syncAppThemeWithAlbumArt = preferences.syncAppThemeWithAlbumArt,
                    primaryGlow = glowPalette.primaryGlow,
                    secondaryGlow = glowPalette.secondaryGlow,
                    onSelectSkin = onSelectPlayerSkin,
                    onSelectAppTheme = onSelectAppTheme,
                    onToggleSyncAppTheme = onToggleSyncAppTheme,
                    onDismiss = { showSkinPicker = false }
                )
            }

            if (showOutputSwitcher) {
                AudioOutputSwitcherSheet(
                    activeRoute = activeDeviceRoute,
                    connectedOutputs = connectedOutputs,
                    savedProfiles = preferences.perDeviceEqProfiles,
                    onSelectRouteProfile = { route ->
                        onSelectDeviceProfile(route)
                        showOutputSwitcher = false
                    },
                    onRefreshOutputs = onRefreshOutputs,
                    onDismiss = { showOutputSwitcher = false }
                )
            }

            if (showQueueSheet) {
                QueueBottomSheet(
                    queue = playbackState.queue,
                    currentIndex = playbackState.currentIndex,
                    onSelectIndex = onSelectQueueIndex,
                    smartAutoplayEnabled = preferences.smartAutoplayEnabled,
                    onToggleSmartAutoplay = onToggleSmartAutoplay,
                    onMoveQueueItem = onMoveQueueItem,
                    onRemoveQueueIndex = onRemoveQueueIndex,
                    onSortUpcomingByBpm = onSortUpcomingByBpm,
                    onDismiss = { showQueueSheet = false }
                )
            }

            if (showEqSheet) {
                EqualizerBottomSheet(
                    eqSettings = eqSettings,
                    hardwareInfo = eqHardwareInfo,
                    onUpdateEq = onUpdateEqSettings,
                    activeDeviceRoute = activeDeviceRoute,
                    savedDeviceProfiles = preferences.perDeviceEqProfiles,
                    onSelectDeviceProfile = onSelectDeviceProfile,
                    visualizerEnabled = preferences.visualizerEnabled,
                    beatGlowEnabled = preferences.beatGlowEnabled,
                    onToggleVisualizer = onToggleVisualizer,
                    onToggleBeatGlow = onToggleBeatGlow,
                    onDismiss = { showEqSheet = false }
                )
            }

            if (showOpticalGlassSheet) {
                OpticalGlassPlaybackControlsSheet(
                    songTitle = song.title,
                    songArtist = song.artist,
                    artworkPath = song.artworkPath,
                    accentColor = skinPal.accent,
                    secondaryColor = skinPal.secondary,
                    backdropBlurDp = preferences.backdropBlurDp,
                    glassOpacity = preferences.glassOpacity,
                    performanceModeEnabled = preferences.performanceModeEnabled,
                    onChangeBackdropBlurDp = onChangeBackdropBlurDp,
                    onChangeGlassOpacity = onChangeGlassOpacity,
                    onTogglePerformanceMode = onTogglePerformanceMode,
                    onDismiss = { showOpticalGlassSheet = false }
                )
            }

            if (showSpeedSheet) {
                PlaybackSpeedAndCrossfadeSheet(
                    playbackSpeed = playbackState.playbackSpeed,
                    playbackPitch = playbackState.playbackPitch,
                    crossfadeSeconds = crossfadeSeconds,
                    gaplessPlayback = gaplessPlayback,
                    reverbPreset = eqSettings.reverbPreset,
                    onSelectSpeed = onSelectSpeed,
                    onSelectPitch = onSelectPitch,
                    onSelectCrossfadeSeconds = onSelectCrossfadeSeconds,
                    onToggleGapless = onToggleGapless,
                    onApplyMoodPreset = onApplyMoodPreset,
                    onDismiss = { showSpeedSheet = false }
                )
            }

            if (showLyricsOptions) {
                LyricsOptionsBottomSheet(
                    sourceLabel = lyricsSourceLabel,
                    canSaveForSong = song.id > 0L,
                    isFetching = isFetchingLyrics,
                    lyricsOffsetMs = preferences.lyricsOffsetMs,
                    animationStyle = preferences.lyricsAnimationStyle,
                    inlineKhmerEnabled = preferences.inlineKhmerTranslation,
                    onAdjustOffsetMs = onAdjustLyricsOffsetMs,
                    onSelectAnimationStyle = onSelectLyricsAnimation,
                    onToggleInlineKhmer = onToggleInlineKhmer,
                    onAutoFetch = { onFetchLyricsOnline(song, true) },
                    onOpenWebSearch = { showLyricsSearchDialog = true },
                    onPickLrcFile = { onPickLrcFileForSong(song.id) },
                    onOpenEditor = { showSyncLrcEditor = true },
                    onOpenLyricPoster = {
                        posterInitialLine = activeLyricIndex.coerceAtLeast(0)
                        showLyricPosterSheet = true
                    },
                    onDismiss = { showLyricsOptions = false }
                )
            }

            if (showLyricPosterSheet) {
                LyricPosterMakerSheet(
                    song = song,
                    rawLyrics = effectiveLyrics,
                    khmerTranslation = khmerTranslationState.translation,
                    khmerFontOption = preferences.khmerFontOption,
                    initialLineIndex = posterInitialLine,
                    primaryGlow = glowPalette.primaryGlow,
                    secondaryGlow = glowPalette.secondaryGlow,
                    onShowToast = onShowToast,
                    onDismiss = { showLyricPosterSheet = false }
                )
            }

            if (showSyncLrcEditor && song.id > 0L) {
                LrcSyncEditorSheet(
                    songTitle = song.title,
                    initialLyrics = effectiveLyrics,
                    currentPositionMs = playbackState.positionMs,
                    isPlaying = playbackState.isPlaying,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeekTo = onSeekTo,
                    onSaveLyrics = { updated -> onSaveSongLyrics(song.id, updated) },
                    onDismiss = { showSyncLrcEditor = false }
                )
            }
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
private fun SkinPlayPauseButton(
    isPlaying: Boolean,
    playBtnScale: Float,
    skin: PlayerSkinId,
    skinPal: SkinSurfacePalette,
    sizeDp: Int,
    onClick: () -> Unit
) {
    val shape = if (skin == PlayerSkinId.EDITORIAL_MONO) RoundedCornerShape(4.dp) else CircleShape
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .graphicsLayer {
                scaleX = playBtnScale
                scaleY = playBtnScale
            }
            .then(
                when (skin) {
                    PlayerSkinId.POP_STICKER -> Modifier
                        .drawBehind {
                            drawCircle(
                                color = Color(0xFF14121F),
                                radius = size.minDimension / 2f,
                                center = Offset(size.width / 2f + 4.dp.toPx(), size.height / 2f + 4.dp.toPx())
                            )
                        }
                        .clip(CircleShape)
                        .background(Color(0xFFD8FF48))
                        .border(2.5.dp, Color(0xFF14121F), CircleShape)

                    PlayerSkinId.CLASSIC_GLASS,
                    PlayerSkinId.EDITORIAL_MONO -> Modifier
                        .shadow(
                            elevation = if (isPlaying) 16.dp else 8.dp,
                            shape = shape,
                            ambientColor = skinPal.accent.copy(alpha = 0.28f),
                            spotColor = Color.Black.copy(alpha = 0.25f)
                        )
                        .clip(shape)
                        .background(skinPal.accent)

                    else -> Modifier
                        .shadow(
                            elevation = if (isPlaying) 20.dp else 10.dp,
                            shape = CircleShape,
                            ambientColor = skinPal.accent.copy(alpha = 0.65f),
                            spotColor = skinPal.secondary.copy(alpha = 0.55f)
                        )
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(skinPal.accent, skinPal.secondary)))
                }
            )
            .clickable(onClick = onClick)
            .testTag("player_play_pause_button")
            .semantics {
                role = Role.Button
                contentDescription = if (isPlaying) "Pause" else "Play"
            },
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            PauseIcon(tint = skinPal.onAccent, size = (sizeDp * 0.38f).dp)
        } else {
            PlayIcon(tint = skinPal.onAccent, size = (sizeDp * 0.38f).dp)
        }
    }
}

@Composable
private fun SkinToolPill(
    label: String,
    active: Boolean,
    skin: PlayerSkinId,
    skinPal: SkinSurfacePalette,
    onClick: () -> Unit,
    testTag: String,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val shape = if (skin == PlayerSkinId.EDITORIAL_MONO) RoundedCornerShape(4.dp) else CircleShape
    val bgColor = when {
        skin == PlayerSkinId.POP_STICKER && active -> Color(0xFFD8FF48)
        skin == PlayerSkinId.POP_STICKER -> Color(0xFFFBF6EA)
        active -> skinPal.accent.copy(alpha = 0.22f)
        else -> skinPal.pillBg
    }
    val borderColor = when {
        skin == PlayerSkinId.POP_STICKER -> Color(0xFF14121F)
        active -> skinPal.accent.copy(alpha = 0.72f)
        else -> skinPal.pillBorder
    }
    val labelColor = when {
        skin == PlayerSkinId.POP_STICKER -> Color(0xFF14121F)
        active -> skinPal.accent
        else -> skinPal.textPrimary
    }

    Row(
        modifier = Modifier
            .then(
                if (skin == PlayerSkinId.POP_STICKER) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = Color(0xFF14121F),
                            topLeft = Offset(2.5.dp.toPx(), 2.5.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                } else Modifier
            )
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bgColor)
            .border(if (skin == PlayerSkinId.POP_STICKER) 2.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingIcon != null) leadingIcon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = labelColor,
            maxLines = 1
        )
    }
}
