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
import androidx.compose.material3.AlertDialog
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
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.EqSettings
import com.example.data.LyricsParser
import com.example.playback.EqHardwareInfo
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
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    var bestSat = -1f
    var vibrantColor = android.graphics.Color.rgb(111, 140, 255)
    val hsv = FloatArray(3)

    val w = bmp.width
    val h = bmp.height
    for (y in 0 until h step 2) {
        for (x in 0 until w step 2) {
            val px = bmp.getPixel(x, y)
            val r = android.graphics.Color.red(px)
            val g = android.graphics.Color.green(px)
            val b = android.graphics.Color.blue(px)
            rSum += r
            gSum += g
            bSum += b
            count++
            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val score = hsv[1] * (1f - abs(hsv[2] - 0.56f))
            if (score > bestSat && hsv[2] > 0.16f && hsv[2] < 0.94f) {
                bestSat = score
                vibrantColor = px
            }
        }
    }
    if (recycleAfter) bmp.recycle()
    if (count == 0L) return null

    val avgR = (rSum / count).toInt()
    val avgG = (gSum / count).toInt()
    val avgB = (bSum / count).toInt()

    android.graphics.Color.RGBToHSV(
        android.graphics.Color.red(vibrantColor),
        android.graphics.Color.green(vibrantColor),
        android.graphics.Color.blue(vibrantColor),
        hsv
    )
    val primaryHue = hsv[0]
    val primarySat = hsv[1].coerceIn(0.48f, 0.88f)
    val primary = Color.hsl(
        hue = primaryHue,
        saturation = primarySat,
        lightness = if (isDark) 0.62f else 0.44f
    )

    android.graphics.Color.RGBToHSV(avgR, avgG, avgB, hsv)
    val secondaryHue = if (abs(hsv[0] - primaryHue) < 18f) {
        (primaryHue + 38f) % 360f
    } else {
        hsv[0]
    }
    val secondary = Color.hsl(
        hue = secondaryHue,
        saturation = hsv[1].coerceIn(0.40f, 0.82f),
        lightness = if (isDark) 0.54f else 0.50f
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
    val barCount = 52
    val amplitudes = remember(trackSeed) {
        val baseHash = trackSeed.hashCode()
        List(barCount) { i ->
            val phase = (i * 0.42f) + ((baseHash and 0xFF) * 0.03f)
            val waveA = abs(sin(phase))
            val waveB = abs(sin(phase * 1.93f + ((baseHash ushr 8) and 0x3F) * 0.1f))
            val envelope = sin((i.toFloat() / (barCount - 1)) * Math.PI).toFloat().coerceIn(0.25f, 1f)
            (0.22f + (waveA * 0.48f + waveB * 0.30f) * envelope).coerceIn(0.18f, 1f)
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
            .height(52.dp)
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
        val gap = 3.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2.dp.toPx())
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
 * Clean, frameless synced `.lrc` & plain lyrics stage inside the Full Player:
 * - Translucent music-tinted frosted glass surface (no harsh heavy card box)
 * - Silky top & bottom fade-out edge masks so lines melt into the dynamic music backdrop
 * - Spring-animated active lyric focus (scale, glow bar, smooth center scroll) & tap-to-seek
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
                scrollOffset = -18
            )
        }
    }

    val panelBrush = remember(accentColor, secondaryColor, c.cardOpaque, c.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = if (c.isDark) 0.16f else 0.11f),
                c.cardOpaque.copy(alpha = if (c.isDark) 0.36f else 0.44f),
                secondaryColor.copy(alpha = if (c.isDark) 0.14f else 0.09f)
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(32.dp))
            .background(panelBrush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        c.glassHighlight.copy(alpha = if (c.isDark) 0.45f else 0.75f),
                        accentColor.copy(alpha = 0.22f)
                    )
                ),
                shape = RoundedCornerShape(32.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("player_lyrics_panel")
    ) {
        // Minimal clean floating header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Column {
                    Text(
                        text = when {
                            isFetchingLyrics -> "SYNCING LYRICS..."
                            parsed.isSynced -> "SYNCED LYRICS"
                            parsed.lines.isNotEmpty() -> "LYRICS"
                            else -> "ONLINE LYRICS"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = accentColor,
                        maxLines = 1
                    )
                    val badge = lyricsSourceLabel?.takeIf { it.isNotBlank() && !isFetchingLyrics }
                    if (badge != null) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = c.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                        .clickable(enabled = !isFetchingLyrics, onClick = onAutoFetchLyrics)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("lyrics_auto_fetch_button")
                ) {
                    Text(
                        text = if (isFetchingLyrics) "..." else "Sync",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.cardOpaque.copy(alpha = if (c.isDark) 0.55f else 0.72f))
                        .clickable(enabled = !isFetchingLyrics, onClick = onOpenWebSearch)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                        .testTag("lyrics_web_search_button")
                ) {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.text
                    )
                }
                if (canSaveForSong) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.cardOpaque.copy(alpha = if (c.isDark) 0.55f else 0.72f))
                            .clickable(onClick = onPickLrcFile)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("lyrics_pick_file_button")
                    ) {
                        Text(
                            text = ".lrc",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.text
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.cardOpaque.copy(alpha = if (c.isDark) 0.55f else 0.72f))
                            .clickable(onClick = onOpenEditor)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("lyrics_edit_button")
                    ) {
                        Text(
                            text = if (parsed.lines.isEmpty()) "Add" else "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.text
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (parsed.lines.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = if (isFetchingLyrics) "Finding synced lyrics..." else "No lyrics yet",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = c.text
                    )
                    Text(
                        text = lyricsStatusMessage
                            ?: "Auto-fetches live synced lyrics from LRCLIB, NetEase, and Lyrics.ovh.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                        textAlign = TextAlign.Center
                    )
                    if (!isFetchingLyrics) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(accentColor, secondaryColor)))
                                    .clickable(onClick = onAutoFetchLyrics)
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("lyrics_empty_auto_fetch_button")
                            ) {
                                Text(
                                    text = "Auto-Fetch",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = onAccentColor
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.cardOpaque.copy(alpha = if (c.isDark) 0.65f else 0.80f))
                                    .clickable(onClick = onOpenWebSearch)
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("lyrics_empty_search_button")
                            ) {
                                Text(
                                    text = "Custom Search",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.text
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Smooth vertical edge fade mask so lyrics gracefully emerge & dissolve
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.11f to Color.Black,
                                0.86f to Color.Black,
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
                            isActive -> 1.03f
                            isPast -> 0.94f
                            else -> 0.96f
                        },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "lyricScale"
                    )
                    val lineAlpha by animateFloatAsState(
                        targetValue = when {
                            !parsed.isSynced -> 0.92f
                            isActive -> 1.0f
                            isPast -> 0.36f
                            else -> 0.64f
                        },
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "lyricAlpha"
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (isActive) {
                            accentColor.copy(alpha = if (c.isDark) 0.22f else 0.16f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        label = "lyricPillBg"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isActive) c.text else c.text.copy(alpha = 0.85f),
                        animationSpec = tween(durationMillis = 280),
                        label = "lyricColor"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = lineScale
                                scaleY = lineScale
                                alpha = lineAlpha
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .background(pillBg)
                            .clickable(enabled = line.timeMs != null) {
                                line.timeMs?.let(onSeekTo)
                            }
                            .padding(horizontal = 12.dp, vertical = if (isActive) 10.dp else 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(listOf(accentColor, secondaryColor))
                                    )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = line.text,
                            style = if (isActive) {
                                MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 27.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                        if (line.timeMs != null && isActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatDurationMs(line.timeMs),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accentColor
                            )
                        }
                    }
                }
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
 * In-app 5-band Equalizer and Bass Boost bottom sheet backed by native Android DSP effects.
 */
@Composable
fun EqualizerBottomSheet(
    eqSettings: EqSettings,
    hardwareInfo: EqHardwareInfo,
    onUpdateEq: (EqSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val minMb = hardwareInfo.minLevelMb.coerceAtMost(-600)
    val maxMb = hardwareInfo.maxLevelMb.coerceAtLeast(600)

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
                            text = "5-Band Equalizer",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = if (hardwareInfo.isAttached) {
                                "Live DSP active on audio output"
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

                Spacer(modifier = Modifier.height(14.dp))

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
                                        EqSettings(
                                            enabled = true,
                                            presetName = preset.name,
                                            bandLevelsMb = preset.bandLevelsMb,
                                            bassBoostStrength = preset.bassBoostStrength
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

                Spacer(modifier = Modifier.height(16.dp))

                // 5-band sliders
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
                            modifier = Modifier.width(56.dp)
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
                                        bandLevelsMb = nextBands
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

                Spacer(modifier = Modifier.height(10.dp))

                // Bass Boost slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bass",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accentSecondary,
                        modifier = Modifier.width(56.dp)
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

                Spacer(modifier = Modifier.height(10.dp))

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
                                    bassBoostStrength = 0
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
