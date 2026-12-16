package com.example.ui.screens

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.khmerSafeTextStyle
import com.example.ui.theme.paletteForTheme
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

object TewwWelcomeTimeline {
    const val DEFAULT_DURATION_MS = 8_500L
    const val CHAPTER_COUNT = 3

    fun chapterIndexAt(
        elapsedMs: Long,
        totalDurationMs: Long = DEFAULT_DURATION_MS
    ): Int {
        val safeTotal = totalDurationMs.coerceAtLeast(1_000L)
        val clamped = elapsedMs.coerceIn(0L, safeTotal)
        val segment = safeTotal.toFloat() / CHAPTER_COUNT.toFloat()
        return (clamped / segment).toInt().coerceIn(0, CHAPTER_COUNT - 1)
    }

    fun chapterProgressAt(
        elapsedMs: Long,
        chapterIndex: Int,
        totalDurationMs: Long = DEFAULT_DURATION_MS
    ): Float {
        val safeTotal = totalDurationMs.coerceAtLeast(1_000L)
        val clamped = elapsedMs.coerceIn(0L, safeTotal)
        val segment = safeTotal.toFloat() / CHAPTER_COUNT.toFloat()
        val start = segment * chapterIndex
        return ((clamped - start) / segment).coerceIn(0f, 1f)
    }

    fun remainingSecondsAt(
        elapsedMs: Long,
        totalDurationMs: Long = DEFAULT_DURATION_MS
    ): Int {
        val safeTotal = totalDurationMs.coerceAtLeast(1_000L)
        val remainingMs = (safeTotal - elapsedMs).coerceAtLeast(0L)
        return ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
    }
}

private data class WelcomeChapterSpec(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val highlights: List<String>
)

private val WELCOME_CHAPTERS = listOf(
    WelcomeChapterSpec(
        eyebrow = "01 · OPTICAL LIQUID GLASS",
        title = "Welcome to\nTEWW Music",
        subtitle = "Crafted with optical frosted glass, live album-art light refraction, and tactile vinyl player physics.",
        highlights = listOf("0–40dp Optical Blur", "6 Player Skins", "Dynamic Art Glow")
    ),
    WelcomeChapterSpec(
        eyebrow = "02 · PRO AUDIO & MOOD LAB",
        title = "Studio Sound.\nYour Tempo.",
        subtitle = "Sculpt every beat with 10-band EQ, Slowed + Reverb presets, spatial 3D surround, and gapless crossfade.",
        highlights = listOf("5/10-Band EQ", "Slowed + Reverb Lab", "Per-Device BT Profiles")
    ),
    WelcomeChapterSpec(
        eyebrow = "03 · KHMER & LYRIC STUDIO",
        title = "Every Lyric.\nAlways Offline.",
        subtitle = "Synced karaoke lyrics with Khmer translations, LRC track tags, 1080p lyric video export, and 5 home widgets.",
        highlights = listOf("LRC Tags & Tab", "Khmer Fonts & Sync", "5 Glass Widgets")
    )
)

private fun systemReducedMotion(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

/**
 * First-launch / new-user choreographed 8.5-second Welcome Screen with 3 interactive chapters,
 * live Glass Theme selector, countdown skip control, and Get Started CTA.
 */
@Composable
fun TewwWelcomeScreen(
    selectedTheme: GlassThemeId,
    reducedMotion: Boolean = false,
    isReplayPreview: Boolean = false,
    durationMs: Long = TewwWelcomeTimeline.DEFAULT_DURATION_MS,
    onSelectTheme: (GlassThemeId) -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val effectiveReducedMotion = reducedMotion || systemReducedMotion(context)
    var finished by remember { mutableStateOf(false) }

    val finishOnce = remember(onFinish) {
        {
            if (!finished) {
                finished = true
                onFinish()
            }
        }
    }

    BackHandler(onBack = finishOnce)

    var anchorElapsedMs by remember { mutableLongStateOf(0L) }
    var timerNonce by remember { mutableIntStateOf(0) }
    var elapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(durationMs, timerNonce) {
        val baseElapsed = anchorElapsedMs.coerceIn(0L, durationMs)
        val startNanos = withFrameNanos { it }
        while (!finished) {
            val now = withFrameNanos { it }
            val current = baseElapsed + ((now - startNanos) / 1_000_000L)
            elapsedMs = current.coerceAtMost(durationMs)
            if (current >= durationMs) {
                finishOnce()
                break
            }
        }
    }

    val activeChapter = TewwWelcomeTimeline.chapterIndexAt(elapsedMs, durationMs)
    val remainingSeconds = TewwWelcomeTimeline.remainingSecondsAt(elapsedMs, durationMs)
    val palette = paletteForTheme(selectedTheme)

    val bgAnimated by animateColorAsState(palette.bg, tween(360), label = "welcomeBg")
    val orbPrimaryAnimated by animateColorAsState(palette.orbPrimary, tween(360), label = "welcomeOrb1")
    val orbSecondaryAnimated by animateColorAsState(palette.orbSecondary, tween(360), label = "welcomeOrb2")
    val accentAnimated by animateColorAsState(palette.accent, tween(320), label = "welcomeAccent")
    val accentSecondAnimated by animateColorAsState(palette.accentSecondary, tween(320), label = "welcomeAccent2")
    val textAnimated by animateColorAsState(palette.text, tween(300), label = "welcomeText")
    val mutedAnimated by animateColorAsState(palette.muted, tween(300), label = "welcomeMuted")
    val cardBgAnimated by animateColorAsState(
        palette.cardOpaque.copy(alpha = if (palette.isDark) 0.68f else 0.86f),
        tween(320),
        label = "welcomeCardBg"
    )
    val borderAnimated by animateColorAsState(palette.border, tween(300), label = "welcomeBorder")

    val infinite = rememberInfiniteTransition(label = "welcomeOrbMotion")
    val orbDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbDrift"
    )

    val themeQuickPicks = remember {
        listOf(
            GlassThemeId.MIDNIGHT to "Midnight",
            GlassThemeId.AMOLED to "AMOLED",
            GlassThemeId.ARCTIC to "Light"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgAnimated)
            .testTag("teww_welcome_screen")
    ) {
        // Ambient Optical Glass radial aura background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val driftOffset = if (effectiveReducedMotion) 0f else (orbDrift - 0.5f) * size.width * 0.10f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        orbPrimaryAnimated.copy(alpha = if (palette.isDark) 0.42f else 0.30f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.24f + driftOffset, size.height * 0.22f),
                    radius = size.maxDimension * 0.56f
                ),
                radius = size.maxDimension * 0.56f,
                center = Offset(size.width * 0.24f + driftOffset, size.height * 0.22f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        orbSecondaryAnimated.copy(alpha = if (palette.isDark) 0.36f else 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.80f - driftOffset, size.height * 0.68f),
                    radius = size.maxDimension * 0.52f
                ),
                radius = size.maxDimension * 0.52f,
                center = Offset(size.width * 0.80f - driftOffset, size.height * 0.68f)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 3 Interactive Story Progress Segments (spanning 8.5s total)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val segmentMs = durationMs / TewwWelcomeTimeline.CHAPTER_COUNT
                for (idx in 0 until TewwWelcomeTimeline.CHAPTER_COUNT) {
                    val segProgress = TewwWelcomeTimeline.chapterProgressAt(elapsedMs, idx, durationMs)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                anchorElapsedMs = segmentMs * idx
                                elapsedMs = anchorElapsedMs
                                timerNonce++
                            }
                            .padding(vertical = 12.dp)
                            .testTag("welcome_chapter_progress_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(textAnimated.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(accentAnimated, accentSecondAnimated)
                                        )
                                    )
                            )
                        }
                    }
                }
            }

            // Top Brand Pill + Live Countdown Skip Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cardBgAnimated)
                        .border(1.dp, borderAnimated, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentAnimated)
                    )
                    Text(
                        text = "TEWW · v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = textAnimated
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(cardBgAnimated)
                        .border(1.dp, borderAnimated, CircleShape)
                        .clickable(onClick = finishOnce)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("welcome_skip_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Skip welcome screen, $remainingSeconds seconds remaining"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isReplayPreview) "Close · ${remainingSeconds}s" else "Skip · ${remainingSeconds}s",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = textAnimated
                    )
                }
            }

            // Scroll-safe Center Hero Chapter Stage
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedContent(
                    targetState = activeChapter,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        (slideInHorizontally(tween(340)) { (it * 0.16f * dir).toInt() } +
                            fadeIn(tween(280)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(320)))
                            .togetherWith(
                                slideOutHorizontally(tween(260)) { (-it * 0.12f * dir).toInt() } +
                                    fadeOut(tween(200)) +
                                    scaleOut(targetScale = 0.96f, animationSpec = tween(260))
                            )
                    },
                    label = "welcomeChapterContent"
                ) { chapterIdx ->
                    val spec = WELCOME_CHAPTERS[chapterIdx]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WelcomeChapterStageVisual(
                            chapterIdx = chapterIdx,
                            accent = accentAnimated,
                            accentSecondary = accentSecondAnimated,
                            cardBg = cardBgAnimated,
                            border = borderAnimated,
                            textColor = textAnimated,
                            mutedColor = mutedAnimated,
                            isDark = palette.isDark,
                            reducedMotion = effectiveReducedMotion
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentAnimated.copy(alpha = 0.14f))
                                .border(1.dp, accentAnimated.copy(alpha = 0.40f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = spec.eyebrow,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accentAnimated
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = spec.title,
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            lineHeight = 42.sp,
                            letterSpacing = (-0.9).sp,
                            color = textAnimated,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = spec.subtitle,
                            fontFamily = InterFontFamily,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = mutedAnimated,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            spec.highlights.forEach { badge ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(cardBgAnimated)
                                        .border(1.dp, borderAnimated, CircleShape)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = textAnimated,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Glass Mood Theme Switcher (Midnight / AMOLED / Crisp Light)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBgAnimated)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.72f),
                                borderAnimated
                            )
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                themeQuickPicks.forEach { (themeId, label) ->
                    val active = selectedTheme == themeId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) accentAnimated else Color.Transparent)
                            .clickable { onSelectTheme(themeId) }
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .testTag("welcome_theme_chip_${themeId.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) palette.onAccent else textAnimated,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary CTA Pill Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = accentAnimated.copy(alpha = 0.55f),
                        spotColor = accentSecondAnimated.copy(alpha = 0.45f)
                    )
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(accentAnimated, accentSecondAnimated)))
                    .clickable(onClick = finishOnce)
                    .padding(horizontal = 24.dp)
                    .testTag("welcome_get_started_button")
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isReplayPreview) "Finish welcome tour" else "Get started"
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isReplayPreview) "Finish Tour" else "Get Started",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.onAccent
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Auto-starts in ${remainingSeconds}s · Swipe or tap progress bars to explore",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
                color = mutedAnimated,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WelcomeChapterStageVisual(
    chapterIdx: Int,
    accent: Color,
    accentSecondary: Color,
    cardBg: Color,
    border: Color,
    textColor: Color,
    mutedColor: Color,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val infinite = rememberInfiniteTransition(label = "welcomeStageAnim")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spectrumPhase"
    )

    when (chapterIdx) {
        0 -> {
            // Chapter 0: Optical Liquid Glass Floating Emblem
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .clip(RoundedCornerShape(42.dp))
                    .background(cardBg)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.38f else 0.85f),
                                accent.copy(alpha = 0.35f),
                                border
                            )
                        ),
                        shape = RoundedCornerShape(42.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                TewwAnimatedLogoTile(
                    size = 112.dp,
                    drawProgress = 1f,
                    dotReveal = 1f,
                    continuousActive = !reducedMotion,
                    floatHero = !reducedMotion,
                    reducedMotion = reducedMotion
                )
            }
        }

        1 -> {
            // Chapter 1: Pro Audio & Mood Lab Live Spectrum Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(cardBg)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.34f else 0.80f),
                                accentSecondary.copy(alpha = 0.38f),
                                border
                            )
                        ),
                        shape = RoundedCornerShape(30.dp)
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "MOOD SOUND LAB",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                    Text(
                        text = "0.85x · HALL REVERB",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    val barCount = 16
                    val slotW = size.width / barCount
                    val barW = (slotW * 0.56f).coerceAtLeast(4f)
                    val brush = Brush.verticalGradient(listOf(accent, accentSecondary))
                    for (i in 0 until barCount) {
                        val norm = i / barCount.toFloat()
                        val energy = if (reducedMotion) {
                            0.35f + 0.45f * sin(norm * PI.toFloat())
                        } else {
                            val harmonic = 0.5f + 0.42f * sin(wavePhase + i * 0.55f)
                            (harmonic * (0.65f + 0.35f * sin(norm * PI.toFloat()))).coerceIn(0.18f, 0.98f)
                        }
                        val barH = size.height * energy
                        val left = i * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
            }
        }

        else -> {
            // Chapter 2: Synced Khmer & LRC Lyric Showcase Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(cardBg)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.34f else 0.80f),
                                accent.copy(alpha = 0.40f),
                                border
                            )
                        ),
                        shape = RoundedCornerShape(30.dp)
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "SYNCED LYRICS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "LRC · KHMER",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }

                Text(
                    text = "♪  Under the midnight glow",
                    style = MaterialTheme.typography.titleLarge,
                    color = textColor
                )
                Text(
                    text = "ក្រោមពន្លឺភ្លើងយប់ជ្រៅ · ភ្លេងពិរោះៗ",
                    style = khmerSafeTextStyle(
                        fontOption = KhmerFontOption.KANTUMRUY_PRO,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = accentSecondary
                )
                Text(
                    text = "Auto-saved locally with LRC & Lyrics Library tab",
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedColor
                )
            }
        }
    }
}
