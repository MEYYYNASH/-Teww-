package com.example.ui.screens

import android.content.Context
import android.graphics.BlurMaskFilter
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val ExpoOutEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val CubicInOutEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val EaseOutEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

private val SplashDarkBg = Color(0xFF100E18)
private val SplashCreamBg = Color(0xFFF7F3EA)
private val TileTopPurple = Color(0xFF2A2450)
private val TileBottomDark = Color(0xFF100E18)
private val WaveBlue = Color(0xFF5B7BFF)
private val WaveViolet = Color(0xFFB06CFF)
private val WaveCoral = Color(0xFFFF7A59)

private fun isReducedMotionEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }.getOrDefault(false)
}

/**
 * Reusable animated TEWW Music app icon tile with squircle shape (22.5% radius),
 * purple-black radial gradient, flowing 1.1-cycle sine wave, reflecting gradient,
 * blurred glow copy, gliding white playhead dot, and 1.6s pulsing ripple ring.
 *
 * Also supports hero floating (±6dp over 6s) when [floatHero] is true.
 */
@Composable
fun TewwAnimatedLogoTile(
    size: Dp = 112.dp,
    drawProgress: Float = 1f,
    dotReveal: Float = 1f,
    continuousActive: Boolean = true,
    floatHero: Boolean = false,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "tewwLogoContinuous")
    val heroFloatY by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroFloatY"
    )

    // Single frame-synced clock drives continuous wave flow, amplitude swell, gradient slide, dot glide & pulse
    var elapsedSec by remember(continuousActive, reducedMotion) { mutableLongStateOf(0L) }
    LaunchedEffect(continuousActive, reducedMotion) {
        if (!continuousActive || reducedMotion) {
            elapsedSec = 0L
            return@LaunchedEffect
        }
        val startNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            elapsedSec = (now - startNanos) / 1_000_000L // milliseconds
        }
    }

    val tSec = if (continuousActive && !reducedMotion) elapsedSec / 1000f else 0f
    val density = LocalDensity.current
    val floatOffsetPx = if (floatHero && !reducedMotion) with(density) { heroFloatY.dp.toPx() } else 0f

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = floatOffsetPx
            }
    ) {
        drawTewwLogoTile(
            drawProgress = drawProgress.coerceIn(0f, 1f),
            dotReveal = dotReveal.coerceIn(0f, 1f),
            continuousTimeSec = tSec,
            isContinuous = continuousActive && !reducedMotion
        )
    }
}

private fun DrawScope.drawTewwLogoTile(
    drawProgress: Float,
    dotReveal: Float,
    continuousTimeSec: Float,
    isContinuous: Boolean
) {
    val w = size.width
    val h = size.height
    val unit = w / 100f
    val corner = w * 0.225f

    // Squircle tile background: deep purple-black radial gradient (#2A2450 top-center to #100E18)
    val tileBrush = Brush.radialGradient(
        colors = listOf(TileTopPurple, TileBottomDark),
        center = Offset(w * 0.50f, h * 0.16f),
        radius = w * 0.92f
    )
    drawRoundRect(
        brush = tileBrush,
        topLeft = Offset.Zero,
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner)
    )

    // Subtle specular top rim for crisp depth on dark background
    drawRoundRect(
        color = Color.White.copy(alpha = 0.08f),
        topLeft = Offset(0.5f * unit, 0.5f * unit),
        size = Size(w - unit, h - unit),
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = 1.dp.toPx())
    )

    // Wave math on 100-unit grid: x = 14..86, ~1.1 sine cycles
    val startX = 14f
    val endX = 86f
    val span = endX - startX // 72 units
    val cycles = 1.1f
    val phase = if (isContinuous) continuousTimeSec * 0.9f else 0f
    val amplitude = if (isContinuous) 21f + 2.5f * sin(continuousTimeSec * 1.1f) else 21f

    fun waveYAt(u: Float): Float {
        val angle = (u * cycles * 2f * PI.toFloat()) - phase
        return 50f - amplitude * sin(angle)
    }

    val fullPath = Path()
    val steps = 72
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val x = (startX + span * u) * unit
        val y = waveYAt(u) * unit
        if (i == 0) fullPath.moveTo(x, y) else fullPath.lineTo(x, y)
    }

    val visiblePath = if (drawProgress >= 0.999f) {
        fullPath
    } else {
        val measure = PathMeasure()
        measure.setPath(fullPath, false)
        val seg = Path()
        measure.getSegment(0f, measure.length * drawProgress, seg, true)
        seg
    }

    // Reflecting seamless gradient sliding at 14 units/s
    val gradShift = (if (isContinuous) continuousTimeSec * 14f else 0f) * unit
    val waveGradientColors = listOf(WaveBlue, WaveViolet, WaveCoral)
    val startGradX = startX * unit + gradShift
    val endGradX = endX * unit + gradShift

    if (drawProgress > 0.005f) {
        // 50% opacity soft blurred glow copy behind the main wave
        drawIntoCanvas { canvas ->
            val blurPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 11.5f * unit
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
                alpha = 128 // 50% opacity
                shader = android.graphics.LinearGradient(
                    startGradX,
                    0f,
                    endGradX,
                    0f,
                    intArrayOf(WaveBlue.toArgb(), WaveViolet.toArgb(), WaveCoral.toArgb()),
                    floatArrayOf(0f, 0.5f, 1f),
                    android.graphics.Shader.TileMode.MIRROR
                )
                maskFilter = BlurMaskFilter(
                    (5.5f * unit).coerceAtLeast(1f),
                    BlurMaskFilter.Blur.NORMAL
                )
            }
            canvas.nativeCanvas.drawPath(visiblePath.asAndroidPath(), blurPaint)
        }

        // Main sharp wave stroke (10 units thick, round caps and joins)
        val waveBrush = Brush.linearGradient(
            colors = waveGradientColors,
            start = Offset(startGradX, 0f),
            end = Offset(endGradX, 0f),
            tileMode = TileMode.Mirror
        )
        drawPath(
            path = visiblePath,
            brush = waveBrush,
            style = Stroke(
                width = 10f * unit,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }

    // Playhead dot riding along the wave (starts at center u=0.5, glides back and forth every 7s)
    if (dotReveal > 0.01f) {
        val dotU = if (isContinuous) {
            0.5f + 0.5f * sin(continuousTimeSec * (2f * PI.toFloat() / 7f))
        } else {
            0.5f
        }
        val dotCenter = Offset(
            x = (startX + span * dotU) * unit,
            y = waveYAt(dotU) * unit
        )

        // Pulsing ripple ring from the dot every 1.6s (radius 6 -> 17, opacity 70% -> 0%)
        if (isContinuous && dotReveal >= 0.95f) {
            val pulseT = (continuousTimeSec % 1.6f) / 1.6f
            val easedPulse = EaseOutEasing.transform(pulseT)
            val ringRadius = (6f + 11f * easedPulse) * unit
            val ringAlpha = 0.70f * (1f - easedPulse)
            if (ringAlpha > 0.01f) {
                drawCircle(
                    color = Color.White.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = dotCenter,
                    style = Stroke(width = 1.4f * unit)
                )
            }
        }

        // 22% opacity white halo
        val dotScale = 0.25f + 0.75f * dotReveal
        drawCircle(
            color = Color.White.copy(alpha = 0.22f * dotReveal),
            radius = 10.5f * unit * dotScale,
            center = dotCenter
        )
        // Core white dot (radius 5.5)
        drawCircle(
            color = Color.White.copy(alpha = dotReveal),
            radius = 5.5f * unit * dotScale,
            center = dotCenter
        )
    }
}

/**
 * Full-screen animated splash screen for TEWW Music following the exact 3.3s timeline,
 * compositor-friendly transform/opacity motion, continuous ambient wave motion,
 * and automatic reduced-motion handling.
 */
@Composable
fun TewwSplashScreen(
    useCreamTheme: Boolean = false,
    autoFinish: Boolean = true,
    showReplayButton: Boolean = false,
    onFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val reducedMotion = remember { isReducedMotionEnabled(context) }
    var replayNonce by remember { mutableStateOf(0) }

    val bgColor = if (useCreamTheme) SplashCreamBg else SplashDarkBg
    val primaryText = if (useCreamTheme) Color(0xFF1F1A14) else Color(0xFFF3EEE3)
    val secondaryText = if (useCreamTheme) Color(0xFF6B6258) else Color(0xFFA9A3B5)

    // Timeline animatables (reset cleanly on Replay)
    val glowAlpha = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val tileProgress = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val waveDraw = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val ringProgress = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val dotReveal = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val letter0 = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val letter1 = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val letter2 = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val letter3 = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val musicFade = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val linesGrow = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    val taglineProgress = remember(replayNonce) { Animatable(if (reducedMotion) 1f else 0f) }
    var loaderStarted by remember(replayNonce) { mutableStateOf(reducedMotion) }
    var glowBreathingActive by remember(replayNonce) { mutableStateOf(false) }
    var continuousWaveActive by remember(replayNonce) { mutableStateOf(false) }

    // Loading bar scaleX (0.3s to 3.3s, 3000ms ease-in-out) using animateFloatAsState
    val loaderScaleX by animateFloatAsState(
        targetValue = if (loaderStarted) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(1)
        } else {
            tween(durationMillis = 3000, easing = CubicInOutEasing)
        },
        label = "splashLoaderBar"
    )

    // Infinite breathing glow (scale 1.0 -> 1.12 over 4s, looping after 1.2s fade-in)
    val infinite = rememberInfiniteTransition(label = "splashInfinite")
    val glowBreathScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowBreathScale"
    )

    LaunchedEffect(replayNonce, reducedMotion) {
        if (reducedMotion) {
            loaderStarted = true
            if (autoFinish) {
                delay(1100L)
                onFinished()
            }
            return@LaunchedEffect
        }

        // 0.0s: Soft radial blue glow fades in over 1.2s, then breathes
        launch {
            glowAlpha.animateTo(1f, tween(1200, easing = EaseOutEasing))
            glowBreathingActive = true
        }

        // 0.1s: Icon tile rises from 14dp below at 0.85 scale -> 1.0 over 1.1s, expo-out
        launch {
            delay(100L)
            tileProgress.animateTo(1f, tween(1100, easing = ExpoOutEasing))
        }

        // 0.3s -> 3.3s: Bottom loading bar fills
        launch {
            delay(300L)
            loaderStarted = true
        }

        // 0.35s -> 1.65s: Wave draws left to right (1.3s ease-in-out cubic), then starts continuous loop
        launch {
            delay(350L)
            waveDraw.animateTo(1f, tween(1300, easing = CubicInOutEasing))
            continuousWaveActive = true
        }

        // 1.35s onward: T, E, W, W slide up with 80ms stagger, 1.0s expo-out, NO fade
        val letterAnims = listOf(letter0, letter1, letter2, letter3)
        letterAnims.forEachIndexed { idx, anim ->
            launch {
                delay(1350L + idx * 80L)
                anim.animateTo(1f, tween(1000, easing = ExpoOutEasing))
            }
        }

        // 1.45s: Single thin ring ripples out behind logo (scale 0.8 -> 2.6, alpha 0.7 -> 0, 1.6s)
        launch {
            delay(1450L)
            ringProgress.animateTo(1f, tween(1600, easing = ExpoOutEasing))
        }

        // 1.50s: Playhead dot fades & scales in at center of wave (0.5s ease-out)
        launch {
            delay(1500L)
            dotReveal.animateTo(1f, tween(500, easing = EaseOutEasing))
        }

        // 1.90s: "MUSIC" fades in (0.8s) + flanking 22dp lines grow outward (0.9s expo-out)
        launch {
            delay(1900L)
            launch { musicFade.animateTo(1f, tween(800, easing = EaseOutEasing)) }
            launch { linesGrow.animateTo(1f, tween(900, easing = ExpoOutEasing)) }
        }

        // 2.50s: Tagline fades in & slides up 8dp (0.9s expo-out)
        launch {
            delay(2500L)
            taglineProgress.animateTo(1f, tween(900, easing = ExpoOutEasing))
        }

        if (autoFinish) {
            delay(3650L)
            onFinished()
        }
    }

    val density = LocalDensity.current
    val risePx = with(density) { 14.dp.toPx() }
    val letterSlidePx = with(density) { 54.dp.toPx() }
    val taglineSlidePx = with(density) { 8.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (autoFinish && waveDraw.value > 0.6f) {
                    onFinished()
                }
            }
            .testTag("teww_splash_screen")
    ) {
        // Center hero stack
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(216.dp),
                contentAlignment = Alignment.Center
            ) {
                // Soft radial blue glow (~40% opacity) behind logo, breathing 1.0 -> 1.12 over 4s
                val effectiveGlowScale = if (glowBreathingActive && !reducedMotion) glowBreathScale else 1f
                Canvas(
                    modifier = Modifier
                        .size(216.dp)
                        .graphicsLayer {
                            alpha = glowAlpha.value
                            scaleX = effectiveGlowScale
                            scaleY = effectiveGlowScale
                        }
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                WaveBlue.copy(alpha = if (useCreamTheme) 0.28f else 0.40f),
                                WaveViolet.copy(alpha = if (useCreamTheme) 0.08f else 0.14f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.5f
                        ),
                        radius = size.minDimension * 0.5f
                    )
                }

                // Single thin ripple ring at 1.45s (scale 0.8 -> 2.6, opacity 70% -> 0%)
                if (!reducedMotion && ringProgress.value in 0.001f..0.999f) {
                    val rScale = 0.8f + (2.6f - 0.8f) * ringProgress.value
                    val rAlpha = 0.70f * (1f - ringProgress.value)
                    Canvas(
                        modifier = Modifier
                            .size(112.dp)
                            .graphicsLayer {
                                scaleX = rScale
                                scaleY = rScale
                                alpha = rAlpha
                            }
                    ) {
                        drawCircle(
                            color = WaveBlue,
                            radius = size.minDimension * 0.5f,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }

                // Icon tile (rises from 14dp below at 0.85 scale -> 1.0)
                val tileScale = 0.85f + 0.15f * tileProgress.value
                val tileOffsetY = (1f - tileProgress.value) * risePx
                TewwAnimatedLogoTile(
                    size = 112.dp,
                    drawProgress = waveDraw.value,
                    dotReveal = dotReveal.value,
                    continuousActive = continuousWaveActive,
                    floatHero = false,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.graphicsLayer {
                        alpha = (tileProgress.value * 1.4f).coerceIn(0f, 1f)
                        scaleX = tileScale
                        scaleY = tileScale
                        translationY = tileOffsetY
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Wordmark "TEWW" in Fraunces Bold 42sp: letters slide up from overflow mask with NO fade
            val letters = listOf("T", "E", "W", "W")
            val anims = listOf(letter0, letter1, letter2, letter3)
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                letters.forEachIndexed { index, ch ->
                    val p = anims[index].value
                    Box(
                        modifier = Modifier
                            .clipToBounds()
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = ch,
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            letterSpacing = (-1.0).sp,
                            color = primaryText,
                            modifier = Modifier.graphicsLayer {
                                translationY = (1f - p) * letterSlidePx
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // "MUSIC" in Inter SemiBold 12sp with 8sp letter spacing + flanking 22dp growing lines
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(1.dp)
                        .graphicsLayer {
                            scaleX = linesGrow.value
                            transformOrigin = TransformOrigin(1f, 0.5f)
                        }
                        .background(secondaryText.copy(alpha = 0.55f))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "MUSIC",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    letterSpacing = 8.sp,
                    color = secondaryText,
                    modifier = Modifier.graphicsLayer {
                        alpha = musicFade.value
                    }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(1.dp)
                        .graphicsLayer {
                            scaleX = linesGrow.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(secondaryText.copy(alpha = 0.55f))
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Tagline: "Your music. On your device." in Inter 13sp
            Text(
                text = "Your music. On your device.",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = secondaryText,
                modifier = Modifier.graphicsLayer {
                    alpha = taglineProgress.value
                    translationY = (1f - taglineProgress.value) * taglineSlidePx
                }
            )
        }

        // Bottom 120x3dp loading bar + optional Replay button
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(secondaryText.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = loaderScaleX
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(WaveBlue, WaveViolet, WaveCoral)
                            )
                        )
                )
            }

            if (showReplayButton) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(secondaryText.copy(alpha = 0.16f))
                            .clickable { replayNonce += 1 }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("splash_replay_button")
                    ) {
                        Text(
                            text = "Replay",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = primaryText
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(WaveBlue)
                            .clickable(onClick = onFinished)
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("splash_done_button")
                    ) {
                        Text(
                            text = "Close",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
