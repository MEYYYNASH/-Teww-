package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Physics-driven Vinyl Turntable Platter with:
 * - Real inertia spin-up (to 33.3 RPM) & smooth momentum coast-down when paused
 * - Outer precision strobe dots around the aluminum/gold platter rim
 * - Concentric micro-grooves & spinning album-art center label
 * - World-fixed studio specular light reflection that stays stationary while the record rotates beneath
 * - Spring-animated brushed-gold or brushed-chrome tonearm tracking live playback progress (lead-in -> run-out)
 * - Optional peeking album sleeve on the left (for Vinyl Analog studio skin)
 */
@Composable
fun VinylTurntablePlatter(
    artworkPath: String?,
    hue: Float,
    isPlaying: Boolean,
    progressFraction: Float,
    goldStudioLighting: Boolean,
    showPeekingSleeve: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    // Frame-loop inertia physics: accelerates smoothly when playing, coasts down when paused
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var velocityDegPerSec by remember { mutableFloatStateOf(if (isPlaying) 76f else 0f) }

    LaunchedEffect(isPlaying) {
        var lastNanos = 0L
        val targetVel = if (isPlaying) 76f else 0f
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos
                val accelRate = if (isPlaying) 2.6f else 1.85f
                velocityDegPerSec += (targetVel - velocityDegPerSec) * (dt * accelRate).coerceAtMost(1f)
                if (velocityDegPerSec > 0.15f) {
                    rotationDeg = (rotationDeg + velocityDegPerSec * dt) % 360f
                }
            }
            if (!isPlaying && velocityDegPerSec <= 0.15f) break
        }
    }

    // Spring-animated tonearm angle: parked at -8° when paused, tracks 16° -> 36° across the record
    val targetArmAngle = if (isPlaying) {
        16f + (progressFraction.coerceIn(0f, 1f) * 20f)
    } else {
        -6f
    }
    val tonearmAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessLow
        ),
        label = "tonearmAngle"
    )

    val metalPrimary = if (goldStudioLighting) Color(0xFFE5C06E) else Color(0xFFE2E8F0)
    val metalDark = if (goldStudioLighting) Color(0xFF7D5C22) else Color(0xFF64748B)
    val platterRimColor = if (goldStudioLighting) Color(0xFF2B2216) else Color(0xFF1A1E2E)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(if (showPeekingSleeve) 1.18f else 1.0f)
            .testTag("vinyl_turntable_platter"),
        contentAlignment = Alignment.Center
    ) {
        // Optional left album sleeve peeking behind the emerging vinyl record
        if (showPeekingSleeve) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .size(188.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(metalPrimary.copy(alpha = 0.55f), Color.Transparent)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                CoverArtThumb(
                    artworkPath = artworkPath,
                    hue = hue,
                    size = 188.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Main Turntable Disc Assembly
        Box(
            modifier = Modifier
                .align(if (showPeekingSleeve) Alignment.CenterEnd else Alignment.Center)
                .padding(end = if (showPeekingSleeve) 12.dp else 0.dp)
                .size(if (showPeekingSleeve) 232.dp else 264.dp),
            contentAlignment = Alignment.Center
        ) {
            // Rotating platter + strobe dots + grooved black vinyl
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerRadius = size.minDimension / 2f

                // Ambient studio glow beneath platter
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (goldStudioLighting) Color(0x55E5C06E) else accentColor.copy(alpha = 0.35f)),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = outerRadius * 1.15f
                    ),
                    radius = outerRadius * 1.15f,
                    center = Offset(cx, cy)
                )

                // Outer metallic platter chassis
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(platterRimColor, metalDark.copy(alpha = 0.7f), platterRimColor, metalPrimary.copy(alpha = 0.4f), platterRimColor),
                        center = Offset(cx, cy)
                    ),
                    radius = outerRadius,
                    center = Offset(cx, cy)
                )

                // Rotating outer strobe dots (60 precision dots)
                rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
                    val dotRadius = outerRadius * 0.952f
                    val dotCount = 60
                    for (i in 0 until dotCount) {
                        val angleRad = (i * (360.0 / dotCount)) * PI / 180.0
                        val dx = cx + cos(angleRad).toFloat() * dotRadius
                        val dy = cy + sin(angleRad).toFloat() * dotRadius
                        drawCircle(
                            color = metalPrimary.copy(alpha = if (i % 5 == 0) 0.90f else 0.45f),
                            radius = if (i % 5 == 0) 2.0.dp.toPx() else 1.25.dp.toPx(),
                            center = Offset(dx, dy)
                        )
                    }
                }

                // Deep matte black vinyl record body
                val vinylRadius = outerRadius * 0.89f
                drawCircle(
                    color = Color(0xFF0A0A0C),
                    radius = vinylRadius,
                    center = Offset(cx, cy)
                )

                // Concentric micro-grooves rotating subtly
                rotate(degrees = rotationDeg * 0.5f, pivot = Offset(cx, cy)) {
                    for (step in 0..17) {
                        val frac = 0.42f + step * 0.026f
                        val r = vinylRadius * frac
                        val grooveAlpha = if (step % 4 == 0) 0.14f else 0.06f
                        drawCircle(
                            color = Color.White.copy(alpha = grooveAlpha),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                    }
                }

                // World-fixed studio light reflection (does NOT rotate with the vinyl!)
                drawArc(
                    brush = Brush.sweepGradient(
                        0.00f to Color.Transparent,
                        0.08f to Color.White.copy(alpha = if (goldStudioLighting) 0.22f else 0.18f),
                        0.15f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.58f to (if (goldStudioLighting) Color(0x36F3D283) else Color.White.copy(alpha = 0.16f)),
                        0.66f to Color.Transparent,
                        1.00f to Color.Transparent,
                        center = Offset(cx, cy)
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(cx - vinylRadius, cy - vinylRadius),
                    size = Size(vinylRadius * 2f, vinylRadius * 2f)
                )
            }

            // Spinning center album-art label
            Box(
                modifier = Modifier
                    .size(if (showPeekingSleeve) 86.dp else 102.dp)
                    .graphicsLayer { rotationZ = rotationDeg }
                    .clip(CircleShape)
                    .border(2.dp, metalPrimary.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CoverArtThumb(
                    artworkPath = artworkPath,
                    hue = hue,
                    size = 102.dp,
                    cornerRadius = 51.dp,
                    modifier = Modifier.fillMaxSize()
                )
                // Center metallic spindle hole
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0A0D))
                        .border(2.dp, metalPrimary, CircleShape)
                )
            }
        }

        // Spring-animated Tonearm Assembly anchored at top-right corner
        Canvas(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val pivot = Offset(size.width * 0.90f, size.height * 0.13f)
            val baseRadius = 15.dp.toPx()

            // Tonearm gimbal base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(metalPrimary, metalDark),
                    center = pivot,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = pivot
            )
            drawCircle(
                color = Color(0xFF14110D),
                radius = baseRadius * 0.45f,
                center = pivot
            )

            // Rotating S-curve tonearm tube & cartridge headshell
            rotate(degrees = tonearmAngle, pivot = pivot) {
                val armLength = size.minDimension * 0.52f
                val armEnd = Offset(pivot.x - armLength * 0.16f, pivot.y + armLength)

                // Counterweight behind pivot
                drawLine(
                    color = metalDark,
                    start = Offset(pivot.x, pivot.y - 16.dp.toPx()),
                    end = pivot,
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Main brushed metal arm wand
                val armPath = Path().apply {
                    moveTo(pivot.x, pivot.y)
                    quadraticTo(
                        pivot.x + 8.dp.toPx(),
                        pivot.y + armLength * 0.56f,
                        armEnd.x,
                        armEnd.y
                    )
                }
                drawPath(
                    path = armPath,
                    brush = Brush.linearGradient(listOf(metalPrimary, metalDark, metalPrimary)),
                    style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
                )

                // Headshell & glowing stylus tip
                drawLine(
                    color = Color(0xFF1C1917),
                    start = armEnd,
                    end = Offset(armEnd.x - 10.dp.toPx(), armEnd.y + 14.dp.toPx()),
                    strokeWidth = 7.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = if (isPlaying) (if (goldStudioLighting) Color(0xFFFFD873) else accentColor) else metalPrimary,
                    radius = 3.2.dp.toPx(),
                    center = Offset(armEnd.x - 11.dp.toPx(), armEnd.y + 15.dp.toPx())
                )
            }
        }
    }
}

/**
 * Pop Sticker Skin Artwork: Neo-brutalist bold ink border, hard offset shadow,
 * and peeking spinning vinyl disc emerging from the right side of the sleeve.
 */
@Composable
fun PopStickerVinylArtwork(
    artworkPath: String?,
    hue: Float,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    var spinDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    spinDeg = (spinDeg + 68f * dt) % 360f
                }
                lastNanos = now
            }
        }
    }

    val peekOffset by animateFloatAsState(
        targetValue = if (isPlaying) 46f else 24f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "popVinylPeek"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp),
        contentAlignment = Alignment.Center
    ) {
        // Peeking Vinyl Record on the right
        Box(
            modifier = Modifier
                .offset(x = peekOffset.dp)
                .size(214.dp)
                .graphicsLayer { rotationZ = spinDeg }
                .clip(CircleShape)
                .background(Color(0xFF14121F))
                .border(2.5.dp, Color(0xFF14121F), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                for (i in 1..6) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = r * (0.45f + i * 0.08f),
                        style = Stroke(1.dp.toPx())
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD8FF48))
                    .border(2.dp, Color(0xFF14121F), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF14121F))
                )
            }
        }

        // Neo-brutalist Album Sleeve with hard solid offset shadow
        Box(
            modifier = Modifier
                .offset(x = (-24).dp)
                .size(226.dp)
                .drawBehind {
                    drawRoundRect(
                        color = Color(0xFF14121F),
                        topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                    )
                }
                .clip(RoundedCornerShape(22.dp))
                .border(2.5.dp, Color(0xFF14121F), RoundedCornerShape(22.dp))
        ) {
            CoverArtThumb(
                artworkPath = artworkPath,
                hue = hue,
                size = 226.dp,
                cornerRadius = 22.dp,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Interactive Concave Quadratic Bezier Arc Progress Scrubber for the Arc Halo skin.
 * Supports tap-to-seek and smooth drag-to-scrub directly along the curved halo arc.
 */
@Composable
fun ConcaveBezierArcScrubber(
    progressFraction: Float,
    activeColor: Color,
    secondaryColor: Color,
    trackColor: Color,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    var dragFrac by remember { mutableFloatStateOf(progressFraction) }
    val clampedProgress = progressFraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = ((offset.x - 16.dp.toPx()) / (size.width - 32.dp.toPx()).coerceAtLeast(1f))
                        .coerceIn(0f, 1f)
                    dragFrac = frac
                    onScrubFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = ((offset.x - 16.dp.toPx()) / (size.width - 32.dp.toPx()).coerceAtLeast(1f))
                            .coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubFraction(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = ((change.position.x - 16.dp.toPx()) / (size.width - 32.dp.toPx()).coerceAtLeast(1f))
                            .coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubFraction(frac)
                    },
                    onDragEnd = { onScrubFinished(dragFrac) },
                    onDragCancel = { onScrubFinished(dragFrac) }
                )
            }
            .testTag("arc_halo_bezier_scrubber")
    ) {
        val padX = 16.dp.toPx()
        val p0 = Offset(padX, size.height * 0.22f)
        val p2 = Offset(size.width - padX, size.height * 0.22f)
        // Control point pulled downward creates a graceful concave arc cradling the portrait arch above
        val p1 = Offset(size.width / 2f, size.height * 1.18f)

        fun evalBezier(t: Float): Offset {
            val u = 1f - t
            val x = u * u * p0.x + 2f * u * t * p1.x + t * t * p2.x
            val y = u * u * p0.y + 2f * u * t * p1.y + t * t * p2.y
            return Offset(x, y)
        }

        // Background track arc
        val fullArc = Path().apply {
            moveTo(p0.x, p0.y)
            quadraticTo(p1.x, p1.y, p2.x, p2.y)
        }
        drawPath(
            path = fullArc,
            color = trackColor,
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Active glowing progress arc segmented smoothly up to clampedProgress
        if (clampedProgress > 0.005f) {
            val steps = 40
            val activePath = Path()
            val startPt = evalBezier(0f)
            activePath.moveTo(startPt.x, startPt.y)
            for (s in 1..steps) {
                val t = (s.toFloat() / steps.toFloat()) * clampedProgress
                val pt = evalBezier(t)
                activePath.lineTo(pt.x, pt.y)
            }
            // Outer glow pass
            drawPath(
                path = activePath,
                brush = Brush.horizontalGradient(listOf(activeColor.copy(alpha = 0.45f), secondaryColor.copy(alpha = 0.45f))),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
            // Crisp active arc pass
            drawPath(
                path = activePath,
                brush = Brush.horizontalGradient(listOf(activeColor, secondaryColor)),
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Luminous halo thumb on the curve
        val thumbPt = evalBezier(clampedProgress)
        drawCircle(
            color = activeColor.copy(alpha = 0.35f),
            radius = 12.dp.toPx(),
            center = thumbPt
        )
        drawCircle(
            color = Color.White,
            radius = 6.dp.toPx(),
            center = thumbPt
        )
        drawCircle(
            color = activeColor,
            radius = 3.2.dp.toPx(),
            center = thumbPt
        )
    }
}

/**
 * Neo-brutalist sticker pill scrubber for the Pop Sticker skin:
 * crisp ink-bordered cream track, bold dark ink fill, and a circular neon-lime thumb with hard shadow.
 */
@Composable
fun PopStickerScrubber(
    progressFraction: Float,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragFrac by remember { mutableFloatStateOf(progressFraction) }
    val clamped = progressFraction.coerceIn(0f, 1f)
    val ink = Color(0xFF14121F)
    val lime = Color(0xFFD8FF48)
    val cream = Color(0xFFFBF6EA)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pad = 12.dp.toPx()
                    val frac = ((offset.x - pad) / (size.width - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    dragFrac = frac
                    onScrubFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val pad = 12.dp.toPx()
                        val frac = ((offset.x - pad) / (size.width - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubFraction(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 12.dp.toPx()
                        val frac = ((change.position.x - pad) / (size.width - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubFraction(frac)
                    },
                    onDragEnd = { onScrubFinished(dragFrac) },
                    onDragCancel = { onScrubFinished(dragFrac) }
                )
            }
            .testTag("pop_sticker_scrubber")
    ) {
        val pad = 11.dp.toPx()
        val trackHeight = 10.dp.toPx()
        val trackTop = (size.height - trackHeight) / 2f
        val trackWidth = (size.width - pad * 2f).coerceAtLeast(1f)
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        // Hard offset shadow under track
        drawRoundRect(
            color = ink,
            topLeft = Offset(pad + 2.dp.toPx(), trackTop + 2.5.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(trackWidth, trackHeight),
            cornerRadius = radius
        )
        // Cream base pill track
        drawRoundRect(
            color = cream,
            topLeft = Offset(pad, trackTop),
            size = androidx.compose.ui.geometry.Size(trackWidth, trackHeight),
            cornerRadius = radius
        )
        // Active ink fill
        val fillWidth = (trackWidth * clamped).coerceAtLeast(trackHeight)
        if (clamped > 0.004f) {
            drawRoundRect(
                color = ink,
                topLeft = Offset(pad, trackTop),
                size = androidx.compose.ui.geometry.Size(fillWidth.coerceAtMost(trackWidth), trackHeight),
                cornerRadius = radius
            )
        }
        // Crisp 2dp ink border around track
        drawRoundRect(
            color = ink,
            topLeft = Offset(pad, trackTop),
            size = androidx.compose.ui.geometry.Size(trackWidth, trackHeight),
            cornerRadius = radius,
            style = Stroke(width = 2.dp.toPx())
        )

        // Circular neon-lime thumb with hard ink shadow + border
        val thumbCenter = Offset(pad + trackWidth * clamped, size.height / 2f)
        val thumbR = 9.5.dp.toPx()
        drawCircle(
            color = ink,
            radius = thumbR,
            center = Offset(thumbCenter.x + 2.dp.toPx(), thumbCenter.y + 2.dp.toPx())
        )
        drawCircle(
            color = lime,
            radius = thumbR,
            center = thumbCenter
        )
        drawCircle(
            color = ink,
            radius = thumbR,
            center = thumbCenter,
            style = Stroke(width = 2.2.dp.toPx())
        )
    }
}

/**
 * Swiss gallery razor-sharp hairline progress scrubber for the Editorial Mono skin.
 */
@Composable
fun EditorialHairlineScrubber(
    progressFraction: Float,
    accentColor: Color,
    trackColor: Color,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragFrac by remember { mutableFloatStateOf(progressFraction) }
    val clamped = progressFraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pad = 6.dp.toPx()
                    val frac = ((offset.x - pad) / (size.width - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    dragFrac = frac
                    onScrubFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val pad = 6.dp.toPx()
                        val frac = ((offset.x - pad) / (size.width - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubFraction(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 6.dp.toPx()
                        val frac = ((change.position.x - pad) / (size.width - pad * 2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubFraction(frac)
                    },
                    onDragEnd = { onScrubFinished(dragFrac) },
                    onDragCancel = { onScrubFinished(dragFrac) }
                )
            }
            .testTag("editorial_mono_scrubber")
    ) {
        val pad = 6.dp.toPx()
        val cy = size.height / 2f
        val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
        drawLine(
            color = trackColor,
            start = Offset(pad, cy),
            end = Offset(pad + trackW, cy),
            strokeWidth = 1.5.dp.toPx()
        )
        drawLine(
            color = accentColor,
            start = Offset(pad, cy),
            end = Offset(pad + trackW * clamped, cy),
            strokeWidth = 2.5.dp.toPx()
        )
        val markerW = 8.dp.toPx()
        val markerH = 12.dp.toPx()
        drawRect(
            color = accentColor,
            topLeft = Offset(pad + trackW * clamped - markerW / 2f, cy - markerH / 2f),
            size = androidx.compose.ui.geometry.Size(markerW, markerH)
        )
    }
}
