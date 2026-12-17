package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.AudioDeviceRoute
import com.example.data.EqSettings
import com.example.data.LyricsParser
import com.example.data.SettingsDataStore
import com.example.playback.ConnectedAudioOutput
import com.example.playback.EqHardwareInfo
import com.example.playback.REVERB_PRESET_OPTIONS
import com.example.playback.TEN_BAND_LABELS
import com.example.playback.TEWW_EQ_PRESETS
import com.example.ui.theme.LocalTewwColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

data class ArtworkGlowPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val ambientWash: Color = primaryGlow,
    val onGlow: Color = Color.White
)

/**
 * Extracts vibrant dynamic music-theme colors from BOTH local artwork files AND remote HTTP/HTTPS
 * album art URLs off the main thread, smoothly morphing colors whenever the active track changes.
 */
@Composable
fun rememberArtworkGlowPalette(
    artworkPath: String?,
    fallbackHue: Float,
    isDark: Boolean
): ArtworkGlowPalette {
    val context = LocalContext.current
    val defaultPalette = remember(fallbackHue, isDark) {
        val p = Color.hsl(
            hue = ((fallbackHue % 360f) + 360f) % 360f,
            saturation = if (isDark) 0.76f else 0.64f,
            lightness = if (isDark) 0.60f else 0.44f
        )
        val s = Color.hsl(
            hue = (((fallbackHue + 42f) % 360f) + 360f) % 360f,
            saturation = if (isDark) 0.70f else 0.58f,
            lightness = if (isDark) 0.54f else 0.50f
        )
        val wash = Color.hsl(
            hue = ((fallbackHue % 360f) + 360f) % 360f,
            saturation = if (isDark) 0.60f else 0.45f,
            lightness = if (isDark) 0.30f else 0.86f
        )
        ArtworkGlowPalette(
            primaryGlow = p,
            secondaryGlow = s,
            ambientWash = wash,
            onGlow = if (p.luminance() > 0.56f) Color(0xFF0A1020) else Color.White
        )
    }

    val extracted by produceState(
        initialValue = defaultPalette,
        key1 = artworkPath,
        key2 = fallbackHue,
        key3 = isDark
    ) {
        val path = artworkPath?.trim()
        if (path.isNullOrBlank()) {
            value = defaultPalette
            return@produceState
        }
        val sampled = withContext(Dispatchers.IO) {
            if (path.startsWith("http://", ignoreCase = true) ||
                path.startsWith("https://", ignoreCase = true)
            ) {
                extractDominantGlowFromRemoteUrl(context, path, isDark)
            } else {
                extractDominantGlowFromFile(path, isDark)
            }
        }
        value = sampled ?: defaultPalette
    }

    val colorSpec = tween<Color>(durationMillis = 650, easing = FastOutSlowInEasing)
    val animPrimary by animateColorAsState(extracted.primaryGlow, colorSpec, label = "glowPrimary")
    val animSecondary by animateColorAsState(extracted.secondaryGlow, colorSpec, label = "glowSecondary")
    val animWash by animateColorAsState(extracted.ambientWash, colorSpec, label = "glowWash")
    val animOnGlow by animateColorAsState(extracted.onGlow, tween(320), label = "glowOn")
    return ArtworkGlowPalette(animPrimary, animSecondary, animWash, animOnGlow)
}

private suspend fun extractDominantGlowFromRemoteUrl(
    context: Context,
    url: String,
    isDark: Boolean
): ArtworkGlowPalette? = runCatching {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(48)
        .allowHardware(false)
        .build()
    val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
    val bmp = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
    sampleGlowFromBitmap(bmp, isDark, recycleAfter = false)
}.getOrNull()

private fun extractDominantGlowFromFile(path: String, isDark: Boolean): ArtworkGlowPalette? = runCatching {
    val file = File(path)
    if (!file.exists()) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    val sample = (maxOf(bounds.outWidth, bounds.outHeight) / 40).coerceAtLeast(1)
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeFile(path, opts) ?: return@runCatching null
    sampleGlowFromBitmap(bmp, isDark, recycleAfter = true)
}.getOrNull()

private fun sampleGlowFromBitmap(
    bmp: Bitmap,
    isDark: Boolean,
    recycleAfter: Boolean
): ArtworkGlowPalette? {
    val palette = runCatching {
        androidx.palette.graphics.Palette.from(bmp).maximumColorCount(16).generate()
    }.getOrNull()
    if (recycleAfter) bmp.recycle()
    if (palette == null) return null

    val primaryInt = if (isDark) {
        palette.getVibrantColor(
            palette.getLightVibrantColor(
                palette.getDominantColor(android.graphics.Color.rgb(111, 140, 255))
            )
        )
    } else {
        palette.getDarkVibrantColor(
            palette.getVibrantColor(
                palette.getDominantColor(android.graphics.Color.rgb(79, 108, 224))
            )
        )
    }

    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        android.graphics.Color.red(primaryInt),
        android.graphics.Color.green(primaryInt),
        android.graphics.Color.blue(primaryInt),
        hsv
    )
    val primaryHue = hsv[0]
    val primarySat = hsv[1].coerceIn(0.46f, 0.88f)
    val primary = Color.hsl(
        hue = primaryHue,
        saturation = primarySat,
        lightness = if (isDark) 0.62f else 0.42f
    )

    val secondarySwatch = palette.darkMutedSwatch
        ?: palette.mutedSwatch
        ?: palette.lightMutedSwatch
        ?: palette.dominantSwatch
    val secondaryInt = secondarySwatch?.rgb ?: primaryInt
    android.graphics.Color.RGBToHSV(
        android.graphics.Color.red(secondaryInt),
        android.graphics.Color.green(secondaryInt),
        android.graphics.Color.blue(secondaryInt),
        hsv
    )
    val secondaryHue = if (abs(hsv[0] - primaryHue) < 18f) {
        (primaryHue + 38f) % 360f
    } else {
        hsv[0]
    }
    val secondary = Color.hsl(
        hue = secondaryHue,
        saturation = hsv[1].coerceIn(0.38f, 0.82f),
        lightness = if (isDark) 0.54f else 0.48f
    )
    val wash = Color.hsl(
        hue = primaryHue,
        saturation = (primarySat * 0.72f).coerceIn(0.28f, 0.70f),
        lightness = if (isDark) 0.24f else 0.88f
    )
    val onGlow = if (primary.luminance() > 0.56f) Color(0xFF0A1020) else Color.White
    return ArtworkGlowPalette(primary, secondary, wash, onGlow)
}

/**
 * Interactive 52-bar Canvas Waveform Scrubber with deterministic per-track contour,
 * tap-to-seek, drag-to-scrub, and subtle live playback motion.
 */
@Composable
fun WaveformScrubber(
    trackSeed: String,
    progressFraction: Float,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val barCount = 64
    val amplitudes = remember(trackSeed) {
        val baseHash = trackSeed.hashCode()
        List(barCount) { i ->
            val phase = (i * 0.38f) + ((baseHash and 0xFF) * 0.03f)
            val waveA = abs(sin(phase))
            val waveB = abs(sin(phase * 1.87f + ((baseHash ushr 8) and 0x3F) * 0.1f))
            val envelope = sin((i.toFloat() / (barCount - 1)) * Math.PI).toFloat().coerceIn(0.20f, 1f)
            (0.18f + (waveA * 0.48f + waveB * 0.34f) * envelope).coerceIn(0.14f, 1f)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "wavePulse")
    val pulsePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    var latestDragFraction by remember { mutableStateOf(progressFraction) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .pointerInput(trackSeed) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestDragFraction = frac
                    onScrubFinished(frac)
                }
            }
            .pointerInput(trackSeed) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestDragFraction = frac
                        onScrubFraction(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestDragFraction = frac
                        onScrubFraction(frac)
                    },
                    onDragEnd = {
                        onScrubFinished(latestDragFraction)
                    },
                    onDragCancel = {
                        onScrubFinished(latestDragFraction)
                    }
                )
            }
            .testTag("player_waveform_scrubber")
    ) {
        val gap = 2.2.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(1.8.dp.toPx())
        val maxBarHeight = size.height * 0.88f
        val centerY = size.height / 2f
        val activeBarIndex = (progressFraction * barCount).toInt().coerceIn(0, barCount - 1)

        for (i in 0 until barCount) {
            val played = (i.toFloat() / barCount.toFloat()) <= progressFraction
            val liveBoost = if (isPlaying && abs(i - activeBarIndex) <= 2) {
                0.10f * sin(pulsePhase + i * 0.7f)
            } else 0f
            val h = (maxBarHeight * (amplitudes[i] + liveBoost).coerceIn(0.16f, 1f))
            val x = i * (barWidth + gap)
            val y = centerY - h / 2f
            val barColor = if (played) activeColor else inactiveColor
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Clean, frameless, Apple Music–style full-canvas synced lyrics stage:
 * - ZERO card box, ZERO border, ZERO shaded pill behind active lines, ZERO timestamp clutter
 * - Large, breathable typography floating directly over the living dynamic music backdrop
 * - Silky top & bottom alpha dissolve edge masks and spring-physics line focus
 */
@Composable
fun SyncedLyricsPanel(
    rawLyrics: String?,
    positionMs: Long,
    accentColor: Color,
    secondaryColor: Color = accentColor,
    onAccentColor: Color = Color.White,
    canSaveForSong: Boolean,
    isFetchingLyrics: Boolean = false,
    lyricsStatusMessage: String? = null,
    lyricsSourceLabel: String? = null,
    onAutoFetchLyrics: () -> Unit = {},
    onOpenWebSearch: () -> Unit = {},
    onSeekTo: (Long) -> Unit,
    onPickLrcFile: () -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val parsed = remember(rawLyrics) { LyricsParser.parse(rawLyrics) }
    val activeIdx = remember(parsed, positionMs) {
        if (parsed.isSynced) LyricsParser.findActiveLineIndex(parsed.lines, positionMs) else -1
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && parsed.isSynced) {
            listState.animateScrollToItem(
                index = (activeIdx - 2).coerceAtLeast(0),
                scrollOffset = -40
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("player_lyrics_panel")
    ) {
        if (parsed.lines.isEmpty()) {
            val pulseTransition = rememberInfiniteTransition(label = "lyricsFetchPulse")
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulseAlpha"
            )
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isFetchingLyrics) "Finding lyrics..." else "No lyrics available",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.text.copy(alpha = if (isFetchingLyrics) pulseAlpha else 0.90f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = lyricsStatusMessage
                        ?: "Synced lyrics auto-load from online sources when available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    textAlign = TextAlign.Center
                )
                if (!isFetchingLyrics) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(accentColor, secondaryColor)))
                                .clickable(onClick = onAutoFetchLyrics)
                                .padding(horizontal = 20.dp, vertical = 11.dp)
                                .testTag("lyrics_empty_auto_fetch_button")
                        ) {
                            Text(
                                text = "Fetch Lyrics",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = onAccentColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.cardOpaque.copy(alpha = if (c.isDark) 0.45f else 0.72f))
                                .border(1.dp, c.glassHighlight, CircleShape)
                                .clickable(onClick = onOpenWebSearch)
                                .padding(horizontal = 18.dp, vertical = 11.dp)
                                .testTag("lyrics_empty_search_button")
                        ) {
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.text
                            )
                        }
                    }
                }
            }
        } else {
            // Pure frameless edge-to-edge typography with silky vertical dissolve masks
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 48.dp, bottom = 120.dp, start = 4.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.14f to Color.Black,
                                0.80f to Color.Black,
                                1.0f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                itemsIndexed(parsed.lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { index, line ->
                    val isActive = parsed.isSynced && index == activeIdx
                    val isPast = parsed.isSynced && activeIdx >= 0 && index < activeIdx

                    val lineScale by animateFloatAsState(
                        targetValue = when {
                            !parsed.isSynced -> 1.0f
                            isActive -> 1.0f
                            isPast -> 0.90f
                            else -> 0.93f
                        },
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "cleanLyricScale"
                    )
                    val lineAlpha by animateFloatAsState(
                        targetValue = when {
                            !parsed.isSynced -> 0.90f
                            isActive -> 1.0f
                            isPast -> 0.22f
                            else -> 0.48f
                        },
                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        label = "cleanLyricAlpha"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isActive) c.text else c.text,
                        animationSpec = tween(durationMillis = 300),
                        label = "cleanLyricColor"
                    )

                    Text(
                        text = line.text,
                        style = if (isActive || !parsed.isSynced) {
                            MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (parsed.isSynced) 27.sp else 21.sp,
                                lineHeight = if (parsed.isSynced) 36.sp else 30.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            )
                        } else {
                            MaterialTheme.typography.titleLarge.copy(
                                fontSize = 23.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        color = textColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = lineScale
                                scaleY = lineScale
                                alpha = lineAlpha
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = line.timeMs != null
                            ) {
                                line.timeMs?.let(onSeekTo)
                            }
                            .padding(vertical = 2.dp)
                    )
                }

                if (!lyricsSourceLabel.isNullOrBlank()) {
                    item(key = "lyrics_source_footer") {
                        Text(
                            text = "Source · $lyricsSourceLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted.copy(alpha = 0.65f),
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Discreet frosted-glass bottom sheet for Lyrics actions (Re-sync, Custom Search, Import .lrc, Edit)
 * so the main lyrics canvas stays 100% pure and uncluttered.
 */
@Composable
fun LyricsOptionsBottomSheet(
    sourceLabel: String?,
    canSaveForSong: Boolean,
    isFetching: Boolean,
    lyricsOffsetMs: Long = 0L,
    animationStyle: com.example.ui.theme.LyricsAnimationStyle = com.example.ui.theme.LyricsAnimationStyle.SLIDE_UP,
    inlineKhmerEnabled: Boolean = false,
    onAdjustOffsetMs: (Long) -> Unit = {},
    onSelectAnimationStyle: (com.example.ui.theme.LyricsAnimationStyle) -> Unit = {},
    onToggleInlineKhmer: (Boolean) -> Unit = {},
    onAutoFetch: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onPickLrcFile: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenLyricPoster: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
            .testTag("lyrics_options_sheet"),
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
            border = BorderStroke(1.dp, c.glassHighlight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )
                Text(
                    text = "Lyrics Options",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                if (!sourceLabel.isNullOrBlank()) {
                    Text(
                        text = "Currently loaded: $sourceLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }

                // Inline Khmer Translation Quick Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.segmentedBg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .clickable { onToggleInlineKhmer(!inlineKhmerEnabled) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inline Khmer (ខ្មែរ) Translation",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.text
                        )
                        Text(
                            text = "Translate 130+ languages underneath each line",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    EditorialSwitch(
                        checked = inlineKhmerEnabled,
                        onCheckedChange = onToggleInlineKhmer
                    )
                }

                // Manual Lyric Timing Offset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.segmentedBg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Timing Offset",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.text
                        )
                        val offsetLabel = String.format(java.util.Locale.US, "%+.2fs", lyricsOffsetMs / 1000f)
                        Text(
                            text = if (lyricsOffsetMs == 0L) "0.00s (Default)" else offsetLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (lyricsOffsetMs != 0L) c.accent else c.muted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("-0.25s" to -250L, "0s" to 0L, "+0.25s" to 250L).forEach { (label, delta) ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.cardOpaque)
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable {
                                        if (delta == 0L) onAdjustOffsetMs(0L)
                                        else onAdjustOffsetMs(lyricsOffsetMs + delta)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = c.text)
                            }
                        }
                    }
                }

                // 5 Animation Style Quick Picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.ui.theme.LyricsAnimationStyle.entries.forEach { st ->
                        val active = st == animationStyle
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.accent else c.segmentedBg)
                                .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                .clickable { onSelectAnimationStyle(st) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = st.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }

                EditorialPrimaryButton(
                    text = if (isFetching) "Searching Online..." else "Re-sync Online Lyrics",
                    enabled = !isFetching,
                    onClick = {
                        onDismiss()
                        onAutoFetch()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_auto_fetch_button")
                )
                EditorialSecondaryButton(
                    text = "Custom Title / Artist Search",
                    enabled = !isFetching,
                    onClick = {
                        onDismiss()
                        onOpenWebSearch()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_web_search_button")
                )
                if (canSaveForSong) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialSecondaryButton(
                            text = "Import .lrc",
                            onClick = {
                                onDismiss()
                                onPickLrcFile()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lyrics_pick_file_button")
                        )
                        EditorialSecondaryButton(
                            text = "Edit Lyrics",
                            onClick = {
                                onDismiss()
                                onOpenEditor()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lyrics_edit_button")
                        )
                    }
                }
                EditorialSecondaryButton(
                    text = "Create Shareable Lyric Poster",
                    onClick = {
                        onDismiss()
                        onOpenLyricPoster()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_open_poster_button")
                )
            }
        }
    }
}

@Composable
fun LyricsEditorDialog(
    initialLyrics: String,
    songTitle: String,
    onPickLrcFile: () -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    var text by remember(initialLyrics) { mutableStateOf(initialLyrics) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardOpaque,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(
                    text = "Lyrics (.lrc or text)",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Text(
                    text = songTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSecondaryButton(
                    text = "Choose .lrc or .txt file",
                    onClick = onPickLrcFile,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text(
                            text = "[00:12.50] Paste synced .lrc lines or plain lyrics...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_editor_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        cursorColor = c.accent
                    )
                )
            }
        },
        confirmButton = {
            EditorialPrimaryButton(
                text = "Save Lyrics",
                onClick = { onSave(text) },
                modifier = Modifier.testTag("lyrics_save_button")
            )
        },
        dismissButton = {
            EditorialSecondaryButton(
                text = "Cancel",
                onClick = onDismiss
            )
        }
    )
}

@Composable
fun LyricsWebSearchDialog(
    initialTitle: String,
    initialArtist: String,
    onSearch: (title: String, artist: String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    var titleQuery by remember(initialTitle) { mutableStateOf(initialTitle) }
    var artistQuery by remember(initialArtist) { mutableStateOf(initialArtist) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardOpaque,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(
                    text = "Search Online Lyrics",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Text(
                    text = "Queries LRCLIB, NetEase & Lyrics.ovh for synced .lrc",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = titleQuery,
                    onValueChange = { titleQuery = it },
                    label = { Text("Track Title", color = c.muted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_search_title_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        cursorColor = c.accent
                    )
                )
                OutlinedTextField(
                    value = artistQuery,
                    onValueChange = { artistQuery = it },
                    label = { Text("Artist (optional)", color = c.muted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_search_artist_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        cursorColor = c.accent
                    )
                )
            }
        },
        confirmButton = {
            EditorialPrimaryButton(
                text = "Fetch Lyrics",
                onClick = {
                    if (titleQuery.isNotBlank()) {
                        onSearch(titleQuery.trim(), artistQuery.trim())
                    }
                },
                modifier = Modifier.testTag("lyrics_search_submit_button")
            )
        },
        dismissButton = {
            EditorialSecondaryButton(
                text = "Cancel",
                onClick = onDismiss
            )
        }
    )
}

/**
 * In-app Adaptive 5-band hardware + 10-band interpolated Equalizer, Bass Boost,
 * 3D Surround Virtualizer, Studio Reverb, Loudness Normalization, and Per-Device Profiles.
 */
@Composable
fun EqualizerBottomSheet(
    eqSettings: EqSettings,
    hardwareInfo: EqHardwareInfo,
    onUpdateEq: (EqSettings) -> Unit,
    activeDeviceRoute: AudioDeviceRoute = AudioDeviceRoute.SPEAKER,
    savedDeviceProfiles: Map<AudioDeviceRoute, EqSettings> = emptyMap(),
    onSelectDeviceProfile: (AudioDeviceRoute) -> Unit = {},
    visualizerEnabled: Boolean = true,
    beatGlowEnabled: Boolean = true,
    onToggleVisualizer: (Boolean) -> Unit = {},
    onToggleBeatGlow: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val minMb = hardwareInfo.minLevelMb.coerceAtMost(-600)
    val maxMb = hardwareInfo.maxLevelMb.coerceAtLeast(600)
    var tenBandMode by remember {
        mutableStateOf(eqSettings.tenBandLevelsMb.size == 10 && eqSettings.tenBandLevelsMb.any { it != 0 })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(onClick = onDismiss)
            .testTag("equalizer_bottom_sheet"),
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
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Studio Equalizer & FX",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = if (hardwareInfo.isAttached) {
                                "Live DSP · ${activeDeviceRoute.label} Profile active"
                            } else {
                                "Applies automatically when playback starts"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    EditorialSwitch(
                        checked = eqSettings.enabled,
                        onCheckedChange = { enabled ->
                            onUpdateEq(eqSettings.copy(enabled = enabled))
                        },
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Per-Device EQ Profile Selector + 5/10-Band Mode Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AudioDeviceRoute.entries.forEach { route ->
                            val isSelected = route == activeDeviceRoute
                            val hasCustom = savedDeviceProfiles.containsKey(route)
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) c.softTint else c.segmentedBg)
                                    .border(
                                        1.dp,
                                        if (isSelected) c.accent else c.border,
                                        CircleShape
                                    )
                                    .clickable { onSelectDeviceProfile(route) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("eq_device_${route.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = route.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) c.accent else c.text
                                )
                                if (hasCustom) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(c.accentSecondary)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.segmentedBg)
                            .border(1.dp, c.border, CircleShape)
                            .padding(2.dp)
                    ) {
                        listOf(false to "5B", true to "10B").forEach { (isTen, tagLabel) ->
                            val active = tenBandMode == isTen
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) c.accent else Color.Transparent)
                                    .clickable { tenBandMode = isTen }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag(if (isTen) "eq_mode_10band" else "eq_mode_5band")
                            ) {
                                Text(
                                    text = tagLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) c.onAccent else c.muted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Presets row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TEWW_EQ_PRESETS.forEach { preset ->
                        val active = eqSettings.presetName == preset.name
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.accent else c.segmentedBg)
                                .clickable {
                                    onUpdateEq(
                                        eqSettings.copy(
                                            enabled = true,
                                            presetName = preset.name,
                                            bandLevelsMb = preset.bandLevelsMb,
                                            tenBandLevelsMb = preset.tenBandLevelsMb,
                                            bassBoostStrength = preset.bassBoostStrength,
                                            virtualizerStrength = preset.virtualizerStrength,
                                            reverbPreset = preset.reverbPreset
                                        )
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("eq_preset_${preset.name.lowercase().replace(' ', '_')}")
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (tenBandMode) {
                    // 10-band interpolated EQ sliders (31Hz .. 16kHz)
                    for (bandIdx in 0 until 10) {
                        val label = TEN_BAND_LABELS.getOrElse(bandIdx) { "${bandIdx + 1}" }
                        val levelMb = (eqSettings.tenBandLevelsMb.getOrNull(bandIdx) ?: 0).coerceIn(minMb, maxMb)
                        val db = levelMb / 100f
                        val dbText = if (db >= 0f) "+${String.format(java.util.Locale.US, "%.1f", db)} dB"
                        else "${String.format(java.util.Locale.US, "%.1f", db)} dB"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${label}Hz",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.text,
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = levelMb.toFloat(),
                                onValueChange = { raw ->
                                    val nextTen = eqSettings.tenBandLevelsMb.toMutableList()
                                    while (nextTen.size < 10) nextTen.add(0)
                                    nextTen[bandIdx] = raw.roundToInt()
                                    val summaryFive = listOf(nextTen[0], nextTen[2], nextTen[4], nextTen[6], nextTen[9])
                                    onUpdateEq(
                                        eqSettings.copy(
                                            enabled = true,
                                            presetName = "Custom",
                                            bandLevelsMb = summaryFive,
                                            tenBandLevelsMb = nextTen
                                        )
                                    )
                                },
                                valueRange = minMb.toFloat()..maxMb.toFloat(),
                                enabled = eqSettings.enabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = c.accent,
                                    activeTrackColor = c.accent,
                                    inactiveTrackColor = c.segmentedBg
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = dbText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (eqSettings.enabled) c.accent else c.muted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(60.dp)
                            )
                        }
                    }
                } else {
                    // 5-band sliders (synced smoothly with 10-band curve)
                    for (bandIdx in 0 until 5) {
                        val label = hardwareInfo.bandLabels.getOrElse(bandIdx) { "Band ${bandIdx + 1}" }
                        val levelMb = (eqSettings.bandLevelsMb.getOrNull(bandIdx) ?: 0).coerceIn(minMb, maxMb)
                        val db = levelMb / 100f
                        val dbText = if (db >= 0f) "+${String.format(java.util.Locale.US, "%.1f", db)} dB"
                        else "${String.format(java.util.Locale.US, "%.1f", db)} dB"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.text,
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = levelMb.toFloat(),
                                onValueChange = { raw ->
                                    val nextBands = eqSettings.bandLevelsMb.toMutableList()
                                    while (nextBands.size < 5) nextBands.add(0)
                                    nextBands[bandIdx] = raw.roundToInt()
                                    onUpdateEq(
                                        eqSettings.copy(
                                            enabled = true,
                                            presetName = "Custom",
                                            bandLevelsMb = nextBands,
                                            tenBandLevelsMb = SettingsDataStore.expandFiveToTenBands(nextBands)
                                        )
                                    )
                                },
                                valueRange = minMb.toFloat()..maxMb.toFloat(),
                                enabled = eqSettings.enabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = c.accent,
                                    activeTrackColor = c.accent,
                                    inactiveTrackColor = c.segmentedBg
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = dbText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (eqSettings.enabled) c.accent else c.muted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(60.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bass Boost slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bass",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accentSecondary,
                        modifier = Modifier.width(64.dp)
                    )
                    Slider(
                        value = eqSettings.bassBoostStrength.toFloat(),
                        onValueChange = { raw ->
                            onUpdateEq(
                                eqSettings.copy(
                                    enabled = true,
                                    presetName = "Custom",
                                    bassBoostStrength = raw.roundToInt().coerceIn(0, 1000)
                                )
                            )
                        },
                        valueRange = 0f..1000f,
                        enabled = eqSettings.enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accentSecondary,
                            activeTrackColor = c.accentSecondary,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_bass_slider")
                    )
                    Text(
                        text = "${(eqSettings.bassBoostStrength / 10)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (eqSettings.enabled) c.accentSecondary else c.muted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(60.dp)
                    )
                }

                // 3D Surround (Virtualizer) slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Surround",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent,
                        modifier = Modifier.width(64.dp)
                    )
                    Slider(
                        value = eqSettings.virtualizerStrength.toFloat(),
                        onValueChange = { raw ->
                            onUpdateEq(
                                eqSettings.copy(
                                    enabled = true,
                                    presetName = "Custom",
                                    virtualizerStrength = raw.roundToInt().coerceIn(0, 1000)
                                )
                            )
                        },
                        valueRange = 0f..1000f,
                        enabled = eqSettings.enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_virtualizer_slider")
                    )
                    Text(
                        text = "${(eqSettings.virtualizerStrength / 10)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (eqSettings.enabled) c.accent else c.muted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(60.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Loudness Normalization toggle + target gain
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.segmentedBg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .clickable {
                            onUpdateEq(
                                eqSettings.copy(
                                    loudnessNormalizationEnabled = !eqSettings.loudnessNormalizationEnabled
                                )
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Loudness Normalization",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.text
                        )
                        Text(
                            text = if (eqSettings.loudnessNormalizationEnabled) {
                                "+${String.format(java.util.Locale.US, "%.1f", eqSettings.loudnessTargetGainMb / 100f)} dB perceived balance"
                            } else {
                                "Balances quiet & loud tracks cleanly"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    EditorialSwitch(
                        checked = eqSettings.loudnessNormalizationEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateEq(eqSettings.copy(loudnessNormalizationEnabled = enabled))
                        },
                        modifier = Modifier.testTag("eq_loudness_switch")
                    )
                }

                if (eqSettings.loudnessNormalizationEnabled) {
                    Slider(
                        value = eqSettings.loudnessTargetGainMb.toFloat(),
                        onValueChange = { raw ->
                            onUpdateEq(
                                eqSettings.copy(
                                    loudnessTargetGainMb = raw.roundToInt().coerceIn(0, 900)
                                )
                            )
                        },
                        valueRange = 0f..900f,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier.testTag("eq_loudness_slider")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Studio Reverb presets
                Text(
                    text = "STUDIO REVERB",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    REVERB_PRESET_OPTIONS.forEach { option ->
                        val active = eqSettings.reverbPreset == option.presetId.toInt()
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.accentSecondary else c.segmentedBg)
                                .border(1.dp, if (active) c.accentSecondary else c.border, CircleShape)
                                .clickable {
                                    onUpdateEq(
                                        eqSettings.copy(
                                            enabled = true,
                                            reverbPreset = option.presetId.toInt()
                                        )
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("eq_reverb_${option.presetId}")
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Visualizer & Beat Glow quick toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (visualizerEnabled) c.softTint else c.segmentedBg)
                            .border(1.dp, if (visualizerEnabled) c.accent.copy(alpha = 0.45f) else c.border, RoundedCornerShape(16.dp))
                            .clickable { onToggleVisualizer(!visualizerEnabled) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("eq_toggle_visualizer"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Spectrum Bars",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (visualizerEnabled) c.accent else c.muted
                        )
                        Text(
                            text = if (visualizerEnabled) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (visualizerEnabled) c.accent else c.muted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (beatGlowEnabled) c.softTint else c.segmentedBg)
                            .border(1.dp, if (beatGlowEnabled) c.accent.copy(alpha = 0.45f) else c.border, RoundedCornerShape(16.dp))
                            .clickable { onToggleBeatGlow(!beatGlowEnabled) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("eq_toggle_beat_glow"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Beat Glow",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (beatGlowEnabled) c.accent else c.muted
                        )
                        Text(
                            text = if (beatGlowEnabled) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (beatGlowEnabled) c.accent else c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = "Reset Flat",
                        onClick = {
                            onUpdateEq(
                                EqSettings(
                                    enabled = eqSettings.enabled,
                                    presetName = "Flat",
                                    bandLevelsMb = listOf(0, 0, 0, 0, 0),
                                    tenBandLevelsMb = List(10) { 0 },
                                    bassBoostStrength = 0,
                                    virtualizerStrength = 0,
                                    reverbPreset = 0,
                                    loudnessNormalizationEnabled = eqSettings.loudnessNormalizationEnabled,
                                    loudnessTargetGainMb = eqSettings.loudnessTargetGainMb
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    EditorialPrimaryButton(
                        text = "Done",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Audio Output Switcher & Route EQ Profile Picker bottom sheet.
 * Lists connected Speakers, Wired/USB headphones, and Bluetooth audio devices.
 */
@Composable
fun AudioOutputSwitcherSheet(
    activeRoute: AudioDeviceRoute,
    connectedOutputs: List<ConnectedAudioOutput>,
    savedProfiles: Map<AudioDeviceRoute, EqSettings>,
    onSelectRouteProfile: (AudioDeviceRoute) -> Unit,
    onRefreshOutputs: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss)
            .testTag("output_switcher_sheet"),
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
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Audio Output & Profiles",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "Connected route · Auto-switches per-device EQ curves",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.softTint)
                            .clickable(onClick = onRefreshOutputs)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Refresh",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.accent
                        )
                    }
                }

                connectedOutputs.forEach { dev ->
                    val icon = when (dev.route) {
                        AudioDeviceRoute.BLUETOOTH -> Icons.Rounded.Bluetooth
                        AudioDeviceRoute.WIRED -> Icons.Rounded.Headphones
                        AudioDeviceRoute.SPEAKER -> Icons.Rounded.Speaker
                    }
                    val profilePreset = savedProfiles[dev.route]?.presetName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (dev.isActive) c.softTint else c.bg)
                            .border(
                                1.dp,
                                if (dev.isActive) c.accent else c.border,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectRouteProfile(dev.route) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("output_device_${dev.route.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = dev.typeLabel,
                            tint = if (dev.isActive) c.accent else c.muted,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dev.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (dev.isActive) c.accent else c.text
                            )
                            Text(
                                text = buildString {
                                    append(dev.typeLabel)
                                    if (!profilePreset.isNullOrBlank()) append(" · EQ: $profilePreset")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                        if (dev.isActive) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active output",
                                tint = c.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = c.border, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = "Bluetooth Settings",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    EditorialPrimaryButton(
                        text = "Done",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

