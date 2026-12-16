package com.example.ui.components

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LyricLine
import com.example.data.LyricsParser
import com.example.network.KhmerLyricsTranslation
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.containsKhmerScript
import com.example.ui.theme.khmerSafeTextStyle
import kotlin.math.abs
import kotlin.math.ceil

data class KhmerTranslationUiState(
    val songKey: String? = null,
    val isTranslating: Boolean = false,
    val translation: KhmerLyricsTranslation? = null,
    val alreadyInKhmer: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Unified Synced Lyrics Stage powering ALL 6 Now Playing Player Skins and 3-Column Sideways Mode.
 * Features:
 * - 5 Selectable Synced Lyrics Animations (Slide Up, Blur Fade, Karaoke Fill, Typewriter, Pop Zoom)
 * - Automatic Reduced Motion support (system animator scale + user toggle)
 * - Skin-coordinated visual treatments (Glass morphing box, Pop Sticker neon-lime box,
 *   Full-Bleed glow, Arc Halo centered glow, Vinyl brushed-gold, Editorial Mono Swiss contrast)
 * - Inline All-Language-to-Khmer translation right below every original line in chosen Khmer font
 * - Floating 1-tap `ខ្មែរ` Translate pill button + Offline Retry banner + "Already in Khmer" notice
 */
@Composable
fun AnimatedSyncedLyricsStage(
    rawLyrics: String?,
    positionMs: Long,
    lyricsOffsetMs: Long,
    skin: PlayerSkinId,
    animationStyle: LyricsAnimationStyle,
    khmerFontOption: KhmerFontOption,
    reducedMotionPref: Boolean,
    inlineKhmerEnabled: Boolean,
    khmerTranslationState: KhmerTranslationUiState,
    accentColor: Color,
    secondaryColor: Color,
    onAccentColor: Color,
    primaryTextColor: Color,
    mutedTextColor: Color,
    isFetchingLyrics: Boolean,
    lyricsStatusMessage: String?,
    lyricsSourceLabel: String?,
    onToggleKhmerTranslate: () -> Unit,
    onRetryKhmerTranslate: () -> Unit,
    onAutoFetchLyrics: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onShareLyricPoster: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val systemReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val reduceMotion = reducedMotionPref || systemReducedMotion

    val parsed = remember(rawLyrics) { LyricsParser.parse(rawLyrics) }
    val activeIdx = remember(parsed, positionMs, lyricsOffsetMs) {
        if (parsed.isSynced) {
            LyricsParser.findActiveLineIndex(parsed.lines, positionMs, lyricsOffsetMs)
        } else -1
    }
    val activeLineProgress = remember(parsed, activeIdx, positionMs, lyricsOffsetMs) {
        if (parsed.isSynced && activeIdx >= 0) {
            LyricsParser.computeLineProgress(parsed.lines, activeIdx, positionMs, lyricsOffsetMs)
        } else 1f
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && parsed.isSynced) {
            listState.animateScrollToItem(
                index = (activeIdx - 2).coerceAtLeast(0),
                scrollOffset = -32
            )
        }
    }

    val textAlign = when (skin) {
        PlayerSkinId.ARC_HALO, PlayerSkinId.FULL_BLEED -> TextAlign.Center
        else -> TextAlign.Start
    }

    val activeTranslation = khmerTranslationState.translation

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("player_lyrics_panel")
    ) {
        if (parsed.lines.isEmpty()) {
            EmptyLyricsCanvas(
                isFetchingLyrics = isFetchingLyrics,
                lyricsStatusMessage = lyricsStatusMessage,
                primaryTextColor = primaryTextColor,
                mutedTextColor = mutedTextColor,
                accentColor = accentColor,
                secondaryColor = secondaryColor,
                onAccentColor = onAccentColor,
                onAutoFetchLyrics = onAutoFetchLyrics,
                onOpenWebSearch = onOpenWebSearch,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Status banners (Already in Khmer / Offline Retry)
                AnimatedVisibility(
                    visible = inlineKhmerEnabled && khmerTranslationState.alreadyInKhmer,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(180))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Lyrics are already in Khmer (ខ្មែរ)",
                            style = khmerSafeTextStyle(
                                fontOption = khmerFontOption,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = mutedTextColor,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primaryTextColor.copy(alpha = 0.08f))
                                .border(1.dp, primaryTextColor.copy(alpha = 0.14f), CircleShape)
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                                .testTag("khmer_already_notice")
                        )
                    }
                }

                AnimatedVisibility(
                    visible = inlineKhmerEnabled && !khmerTranslationState.errorMessage.isNullOrBlank(),
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(180))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x33FF5E5E))
                            .border(1.dp, Color(0x66FF7A7A), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("khmer_retry_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = khmerTranslationState.errorMessage ?: "Translation offline",
                            style = MaterialTheme.typography.bodyMedium,
                            color = primaryTextColor,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentColor)
                                .clickable(onClick = onRetryKhmerTranslate)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("khmer_retry_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Retry translation",
                                tint = onAccentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onAccentColor
                            )
                        }
                    }
                }

                // Synced Lyrics List with silky vertical alpha dissolve masks
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 34.dp, bottom = 120.dp, start = 4.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(if (skin == PlayerSkinId.POP_STICKER) 14.dp else 18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            if (skin != PlayerSkinId.POP_STICKER) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.11f to Color.Black,
                                        0.84f to Color.Black,
                                        1.0f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                ) {
                    itemsIndexed(parsed.lines, key = { idx, line -> "${idx}_${line.timeMs}_${line.text.hashCode()}" }) { index, line ->
                        val isActive = parsed.isSynced && index == activeIdx
                        val isPast = parsed.isSynced && activeIdx >= 0 && index < activeIdx
                        val distance = if (activeIdx >= 0) abs(index - activeIdx) else 0
                        val inlineKhmerLine = if (inlineKhmerEnabled) {
                            activeTranslation?.resolveForLine(index, line.text)
                        } else null

                        AnimatedLyricRow(
                            line = line,
                            inlineKhmer = inlineKhmerLine,
                            isSynced = parsed.isSynced,
                            isActive = isActive,
                            isPast = isPast,
                            distanceFromActive = distance,
                            lineProgress = if (isActive) activeLineProgress else if (isPast) 1f else 0f,
                            skin = skin,
                            animationStyle = animationStyle,
                            khmerFontOption = khmerFontOption,
                            reduceMotion = reduceMotion,
                            textAlign = textAlign,
                            accentColor = accentColor,
                            secondaryColor = secondaryColor,
                            primaryTextColor = primaryTextColor,
                            mutedTextColor = mutedTextColor,
                            onSeek = {
                                line.timeMs?.let { rawTs ->
                                    onSeekTo((rawTs - lyricsOffsetMs).coerceAtLeast(0L))
                                }
                            },
                            onLongPress = {
                                onShareLyricPoster(index)
                            }
                        )
                    }

                    if (!lyricsSourceLabel.isNullOrBlank()) {
                        item(key = "lyrics_source_footer") {
                            val cacheSuffix = if (inlineKhmerEnabled && activeTranslation?.fromCache == true) {
                                " · ខ្មែរ offline cache"
                            } else ""
                            Text(
                                text = "Source · $lyricsSourceLabel$cacheSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedTextColor.copy(alpha = 0.65f),
                                textAlign = textAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            )
                        }
                    }
                }
            }

            // Floating Share Lyric Poster + 1-tap `ខ្មែរ` Translate Pill Buttons
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (skin == PlayerSkinId.POP_STICKER) Color(0xFFFBF6EA)
                            else primaryTextColor.copy(alpha = 0.12f)
                        )
                        .border(
                            width = if (skin == PlayerSkinId.POP_STICKER) 2.dp else 1.dp,
                            color = if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F)
                            else primaryTextColor.copy(alpha = 0.24f),
                            shape = CircleShape
                        )
                        .clickable {
                            val targetIdx = if (activeIdx >= 0) activeIdx else 0
                            onShareLyricPoster(targetIdx)
                        }
                        .testTag("lyrics_floating_poster_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share lyric poster card",
                        tint = if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F) else primaryTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                FloatingKhmerTranslatePill(
                    enabled = inlineKhmerEnabled,
                    isTranslating = khmerTranslationState.isTranslating,
                    skin = skin,
                    khmerFontOption = khmerFontOption,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    primaryTextColor = primaryTextColor,
                    onClick = onToggleKhmerTranslate
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnimatedLyricRow(
    line: LyricLine,
    inlineKhmer: String?,
    isSynced: Boolean,
    isActive: Boolean,
    isPast: Boolean,
    distanceFromActive: Int,
    lineProgress: Float,
    skin: PlayerSkinId,
    animationStyle: LyricsAnimationStyle,
    khmerFontOption: KhmerFontOption,
    reduceMotion: Boolean,
    textAlign: TextAlign,
    accentColor: Color,
    secondaryColor: Color,
    primaryTextColor: Color,
    mutedTextColor: Color,
    onSeek: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val effectiveStyle = if (reduceMotion) LyricsAnimationStyle.SLIDE_UP else animationStyle

    // Animation parameters per style
    val targetScale = when {
        !isSynced || reduceMotion -> 1f
        effectiveStyle == LyricsAnimationStyle.POP_ZOOM && isActive -> 1.07f
        effectiveStyle == LyricsAnimationStyle.POP_ZOOM -> 0.90f
        isActive -> 1.0f
        isPast -> 0.91f
        else -> 0.94f
    }
    val scaleSpec = if (effectiveStyle == LyricsAnimationStyle.POP_ZOOM) {
        spring<Float>(dampingRatio = 0.54f, stiffness = 360f)
    } else {
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
    }
    val animScale by animateFloatAsState(targetScale, scaleSpec, label = "lyricScale")

    val targetOffsetY = when {
        !isSynced || reduceMotion -> 0f
        effectiveStyle == LyricsAnimationStyle.SLIDE_UP && isActive -> -4f
        effectiveStyle == LyricsAnimationStyle.SLIDE_UP && isPast -> -10f
        effectiveStyle == LyricsAnimationStyle.SLIDE_UP -> 10f
        else -> 0f
    }
    val animOffsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow),
        label = "lyricSlideY"
    )

    val targetAlpha = when {
        !isSynced -> 0.92f
        isActive -> 1f
        effectiveStyle == LyricsAnimationStyle.BLUR_FADE -> (0.48f - distanceFromActive * 0.08f).coerceIn(0.18f, 0.45f)
        isPast -> 0.28f
        else -> 0.52f
    }
    val animAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "lyricAlpha"
    )

    val targetBlurDp = if (!reduceMotion && effectiveStyle == LyricsAnimationStyle.BLUR_FADE && isSynced && !isActive) {
        (distanceFromActive.coerceAtMost(3) * 1.4f).dp
    } else 0.dp
    val animBlur by animateDpAsState(targetBlurDp, tween(320), label = "lyricBlur")

    val isKhmerSource = remember(line.text) { containsKhmerScript(line.text) }
    val baseFontSize = if (isActive) 25.sp else if (isSynced) 21.sp else 19.sp

    val activeColor = when (skin) {
        PlayerSkinId.POP_STICKER -> Color(0xFF14121F)
        PlayerSkinId.VINYL_ANALOG -> Color(0xFFFFF4D6)
        PlayerSkinId.FULL_BLEED, PlayerSkinId.ARC_HALO -> Color.White
        PlayerSkinId.EDITORIAL_MONO -> primaryTextColor
        PlayerSkinId.CLASSIC_GLASS -> primaryTextColor
    }
    val inactiveColor = when (skin) {
        PlayerSkinId.POP_STICKER -> Color(0xFF2B2740)
        PlayerSkinId.VINYL_ANALOG -> Color(0xFFCBBBA0)
        PlayerSkinId.FULL_BLEED, PlayerSkinId.ARC_HALO -> Color.White.copy(alpha = 0.75f)
        else -> primaryTextColor
    }
    val glowShadow = if (isActive && (skin == PlayerSkinId.FULL_BLEED || skin == PlayerSkinId.ARC_HALO || skin == PlayerSkinId.VINYL_ANALOG)) {
        Shadow(
            color = accentColor.copy(alpha = 0.65f),
            offset = Offset.Zero,
            blurRadius = 24f
        )
    } else null

    val lyricTextStyle: TextStyle = if (isKhmerSource) {
        khmerSafeTextStyle(
            fontOption = khmerFontOption,
            fontSize = baseFontSize,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
        ).copy(shadow = glowShadow)
    } else {
        MaterialTheme.typography.headlineSmall.copy(
            fontSize = baseFontSize,
            lineHeight = (baseFontSize.value * 1.38f).sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
            shadow = glowShadow
        )
    }

    // Skin-specific container treatment around active lyric line
    val rowContainerModifier = when {
        skin == PlayerSkinId.CLASSIC_GLASS && isActive -> Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accentColor.copy(alpha = 0.22f),
                        secondaryColor.copy(alpha = 0.14f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.42f),
                        accentColor.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.16f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)

        skin == PlayerSkinId.POP_STICKER && isActive -> Modifier
            .drawBehind {
                drawRoundRect(
                    color = Color(0xFF14121F),
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFD8FF48)) // Neon-lime active lyric sticker box
            .border(2.2.dp, Color(0xFF14121F), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)

        skin == PlayerSkinId.EDITORIAL_MONO && isActive -> Modifier
            .border(width = 1.dp, color = primaryTextColor.copy(alpha = 0.75f), shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)

        else -> Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
    }

    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && animBlur > 0.2.dp) {
        Modifier.blur(animBlur)
    } else Modifier

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = animScale
                scaleY = animScale
                translationY = animOffsetY
                alpha = animAlpha
                transformOrigin = if (textAlign == TextAlign.Center) {
                    TransformOrigin(0.5f, 0.5f)
                } else {
                    TransformOrigin(0f, 0.5f)
                }
            }
            .then(blurMod)
            .then(rowContainerModifier)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (line.timeMs != null) onSeek() },
                onLongClick = onLongPress
            ),
        horizontalAlignment = if (textAlign == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start
    ) {
        when {
            !reduceMotion && isActive && effectiveStyle == LyricsAnimationStyle.KARAOKE_FILL -> {
                KaraokeFillText(
                    text = line.text,
                    progress = lineProgress,
                    style = lyricTextStyle,
                    filledColor = if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F) else accentColor,
                    brightHighlightColor = activeColor,
                    unfilledColor = activeColor.copy(alpha = 0.34f),
                    textAlign = textAlign
                )
            }

            !reduceMotion && isActive && effectiveStyle == LyricsAnimationStyle.TYPEWRITER -> {
                TypewriterLyricText(
                    text = line.text,
                    progress = lineProgress,
                    style = lyricTextStyle,
                    textColor = activeColor,
                    cursorColor = if (skin == PlayerSkinId.POP_STICKER) Color(0xFF14121F) else accentColor,
                    textAlign = textAlign
                )
            }

            else -> {
                Text(
                    text = line.text,
                    style = lyricTextStyle,
                    color = if (isActive) activeColor else inactiveColor,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Inline Khmer (ខ្មែរ) translation directly beneath every original lyric line
        if (!inlineKhmer.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            val khmerColor = when {
                skin == PlayerSkinId.POP_STICKER && isActive -> Color(0xFF1F1C30)
                skin == PlayerSkinId.POP_STICKER -> Color(0xFF4A4466)
                skin == PlayerSkinId.VINYL_ANALOG && isActive -> Color(0xFFE7C577)
                skin == PlayerSkinId.EDITORIAL_MONO -> mutedTextColor
                isActive -> accentColor.copy(alpha = 0.96f)
                else -> mutedTextColor.copy(alpha = 0.86f)
            }
            Text(
                text = inlineKhmer,
                style = khmerSafeTextStyle(
                    fontOption = khmerFontOption,
                    fontSize = if (isActive) 16.sp else 14.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = khmerColor,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("khmer_inline_translation_line")
            )
        }
    }
}

/**
 * Grapheme-cluster-safe Karaoke Fill text: highlights complete Unicode grapheme clusters
 * (never splitting Khmer coeng subscripts or dependent vowels!) progressively left-to-right.
 */
@Composable
private fun KaraokeFillText(
    text: String,
    progress: Float,
    style: TextStyle,
    filledColor: Color,
    brightHighlightColor: Color,
    unfilledColor: Color,
    textAlign: TextAlign
) {
    val clusters = remember(text) { LyricsParser.splitGraphemeClusters(text) }
    val filledCount = ceil(clusters.size * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, clusters.size)

    val annotated = remember(clusters, filledCount, filledColor, brightHighlightColor, unfilledColor) {
        buildAnnotatedString {
            for (i in clusters.indices) {
                val color = when {
                    i < filledCount - 1 -> brightHighlightColor
                    i == filledCount - 1 && filledCount > 0 -> filledColor
                    else -> unfilledColor
                }
                withStyle(SpanStyle(color = color)) {
                    append(clusters[i])
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Grapheme-cluster-safe Typewriter reveal with a smooth glowing pulsing cursor.
 */
@Composable
private fun TypewriterLyricText(
    text: String,
    progress: Float,
    style: TextStyle,
    textColor: Color,
    cursorColor: Color,
    textAlign: TextAlign
) {
    val clusters = remember(text) { LyricsParser.splitGraphemeClusters(text) }
    val visibleCount = ceil(clusters.size * (progress.coerceIn(0.06f, 1f) * 1.15f).coerceAtMost(1f))
        .toInt()
        .coerceIn(1, clusters.size.coerceAtLeast(1))

    val cursorBlink = rememberInfiniteTransition(label = "typeCursor")
    val cursorAlpha by cursorBlink.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    val annotated = remember(clusters, visibleCount, textColor, cursorColor, cursorAlpha) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = textColor)) {
                for (i in 0 until visibleCount.coerceAtMost(clusters.size)) {
                    append(clusters[i])
                }
            }
            if (visibleCount < clusters.size || cursorAlpha > 0.45f) {
                withStyle(SpanStyle(color = cursorColor.copy(alpha = cursorAlpha))) {
                    append(" ▍")
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Floating 1-tap `ខ្មែរ` Translate pill button displayed on every Lyrics screen across all 6 skins.
 */
@Composable
fun FloatingKhmerTranslatePill(
    enabled: Boolean,
    isTranslating: Boolean,
    skin: PlayerSkinId,
    khmerFontOption: KhmerFontOption,
    accentColor: Color,
    onAccentColor: Color,
    primaryTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            skin == PlayerSkinId.POP_STICKER && enabled -> Color(0xFFD8FF48)
            skin == PlayerSkinId.POP_STICKER -> Color(0xFFFBF6EA)
            enabled -> accentColor
            else -> Color(0xB8141622)
        },
        animationSpec = tween(220),
        label = "khmerPillBg"
    )
    val contentColor = when {
        skin == PlayerSkinId.POP_STICKER -> Color(0xFF14121F)
        enabled -> onAccentColor
        else -> Color.White
    }
    val borderColor = when {
        skin == PlayerSkinId.POP_STICKER -> Color(0xFF14121F)
        enabled -> Color.White.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.22f)
    }

    Row(
        modifier = modifier
            .then(
                if (skin == PlayerSkinId.POP_STICKER) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = Color(0xFF14121F),
                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                } else Modifier
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(if (skin == PlayerSkinId.POP_STICKER) 2.dp else 1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag("floating_khmer_translate_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (isTranslating) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = "Translate lyrics to Khmer",
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = if (isTranslating) "កំពុងបកប្រែ..." else "ខ្មែរ",
            style = khmerSafeTextStyle(
                fontOption = khmerFontOption,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            color = contentColor
        )
    }
}

@Composable
private fun EmptyLyricsCanvas(
    isFetchingLyrics: Boolean,
    lyricsStatusMessage: String?,
    primaryTextColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    secondaryColor: Color,
    onAccentColor: Color,
    onAutoFetchLyrics: () -> Unit,
    onOpenWebSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isFetchingLyrics) "Finding synced lyrics..." else "No lyrics available",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = primaryTextColor.copy(alpha = if (isFetchingLyrics) pulseAlpha else 0.90f),
            textAlign = TextAlign.Center
        )
        Text(
            text = lyricsStatusMessage
                ?: "Synced lyrics auto-load from online sources when available.",
            style = MaterialTheme.typography.bodyMedium,
            color = mutedTextColor,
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
                        .background(primaryTextColor.copy(alpha = 0.12f))
                        .border(1.dp, primaryTextColor.copy(alpha = 0.24f), CircleShape)
                        .clickable(onClick = onOpenWebSearch)
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                        .testTag("lyrics_empty_search_button")
                ) {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryTextColor
                    )
                }
            }
        }
    }
}
