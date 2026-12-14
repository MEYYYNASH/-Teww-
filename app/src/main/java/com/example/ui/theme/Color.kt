package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.TewwTheme
import kotlin.math.abs

/**
 * Converts CSS HSL (h in 0..360, s in 0..100, l in 0..100) into a Compose Color.
 */
fun hslColor(h: Float, sPercent: Float, lPercent: Float, alpha: Float = 1f): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val s = (sPercent / 100f).coerceIn(0f, 1f)
    val l = (lPercent / 100f).coerceIn(0f, 1f)

    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = l - c / 2f

    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = alpha.coerceIn(0f, 1f)
    )
}

data class AurixPalette(
    val bg: Color,
    val paper: Color,
    val ink: Color,
    val mute: Color,
    val line: Color,
    val acc: Color,
    val onAcc: Color,
    val glass: Color,
    val glassBorder: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color
)

val VinylPalette = AurixPalette(
    bg = Color(0xFFEFE6D2),
    paper = Color(0xFFF9F4E7),
    ink = Color(0xFF261D14),
    mute = Color(0xFF7B6B56),
    line = Color(0xFFD4C3A3),
    acc = Color(0xFF365BD0),
    onAcc = Color(0xFFFFFFFF),
    glass = Color(0xCCFCF8EE),
    glassBorder = Color(0xD9D4C3A3),
    orb1 = Color(0xFFFFD599),
    orb2 = Color(0xFFB5C9FF),
    orb3 = Color(0xFFFFBEB8)
)

val MidnightPalette = AurixPalette(
    bg = Color(0xFF0D1120),
    paper = Color(0xFF192038),
    ink = Color(0xFFF0F3FC),
    mute = Color(0xFF949EC0),
    line = Color(0xFF2B3454),
    acc = Color(0xFF7F9BF0),
    onAcc = Color(0xFF0A0F1F),
    glass = Color(0xB31D2542),
    glassBorder = Color(0x38FFFFFF),
    orb1 = Color(0xFF2E4FD1),
    orb2 = Color(0xFF6032B8),
    orb3 = Color(0xFF1084B0)
)

val SunsetPalette = AurixPalette(
    bg = Color(0xFF220E1D),
    paper = Color(0xFF391730),
    ink = Color(0xFFFFF2E8),
    mute = Color(0xFFCCA6AF),
    line = Color(0xFF542849),
    acc = Color(0xFFFF8A5C),
    onAcc = Color(0xFF2A0F10),
    glass = Color(0xB34A1D3B),
    glassBorder = Color(0x3BFFFFFF),
    orb1 = Color(0xFFFF6A3D),
    orb2 = Color(0xFFC7348D),
    orb3 = Color(0xFFFFB347)
)

val ForestPalette = AurixPalette(
    bg = Color(0xFF0A1713),
    paper = Color(0xFF14302A),
    ink = Color(0xFFE9FFF6),
    mute = Color(0xFF8ABBA9),
    line = Color(0xFF235245),
    acc = Color(0xFF5FE0A8),
    onAcc = Color(0xFF04170F),
    glass = Color(0xB0133D32),
    glassBorder = Color(0x38FFFFFF),
    orb1 = Color(0xFF0E9A6A),
    orb2 = Color(0xFF1C6FB0),
    orb3 = Color(0xFF6FD13B)
)

val OrchidPalette = AurixPalette(
    bg = Color(0xFF150D26),
    paper = Color(0xFF28194A),
    ink = Color(0xFFF7EEFF),
    mute = Color(0xFFB19CD4),
    line = Color(0xFF423073),
    acc = Color(0xFFD98CFF),
    onAcc = Color(0xFF1A0830),
    glass = Color(0xB33B2268),
    glassBorder = Color(0x3BFFFFFF),
    orb1 = Color(0xFF8B3DFF),
    orb2 = Color(0xFFFF3D9A),
    orb3 = Color(0xFF3D7BFF)
)

fun paletteForTheme(theme: TewwTheme): AurixPalette = when (theme) {
    TewwTheme.VINYL -> VinylPalette
    TewwTheme.MIDNIGHT -> MidnightPalette
    TewwTheme.SUNSET -> SunsetPalette
    TewwTheme.FOREST -> ForestPalette
    TewwTheme.ORCHID -> OrchidPalette
}

/**
 * Harmonizes the active track's cover hue with the user's selected base theme so
 * dark themes (Midnight, Sunset, Forest, Orchid) retain distinct character instead of collapsing.
 */
fun dynamicPaletteForHue(
    hue: Float,
    base: AurixPalette,
    isLight: Boolean
): AurixPalette {
    val h = ((hue % 360f) + 360f) % 360f
    return if (isLight) {
        val songBg = hslColor(h, 45f, 91f)
        val songPaper = hslColor(h, 50f, 96f)
        val songLine = hslColor(h, 30f, 78f)
        AurixPalette(
            bg = lerp(base.bg, songBg, 0.65f),
            paper = lerp(base.paper, songPaper, 0.65f),
            ink = base.ink,
            mute = lerp(base.mute, hslColor(h, 20f, 40f), 0.60f),
            line = lerp(base.line, songLine, 0.65f),
            acc = hslColor(h, 68f, 42f),
            onAcc = Color.White,
            glass = lerp(base.glass, hslColor(h, 55f, 97f, alpha = 0.80f), 0.65f),
            glassBorder = lerp(base.glassBorder, songLine.copy(alpha = 0.85f), 0.65f),
            orb1 = hslColor(h, 88f, 74f),
            orb2 = hslColor(h + 45f, 88f, 78f),
            orb3 = hslColor(h - 45f, 88f, 80f)
        )
    } else {
        val songBg = hslColor(h, 42f, 9f)
        val songPaper = hslColor(h, 38f, 15f)
        val songLine = hslColor(h, 32f, 24f)
        AurixPalette(
            bg = lerp(base.bg, songBg, 0.50f),
            paper = lerp(base.paper, songPaper, 0.50f),
            ink = base.ink,
            mute = lerp(base.mute, hslColor(h, 20f, 70f), 0.45f),
            line = lerp(base.line, songLine, 0.55f),
            acc = hslColor(h, 84f, 72f),
            onAcc = hslColor(h, 60f, 10f),
            glass = lerp(base.glass, hslColor(h, 42f, 22f, alpha = 0.72f), 0.50f),
            glassBorder = base.glassBorder,
            orb1 = hslColor(h, 78f, 46f),
            orb2 = hslColor(h + 50f, 68f, 42f),
            orb3 = hslColor(h - 50f, 76f, 44f)
        )
    }
}
