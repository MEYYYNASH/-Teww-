package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Converts CSS HSL (h in 0..360, s in 0..100, l in 0..100) into a Compose Color,
 * matching AURIX.html's exact dynamic song color formulas.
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
    paper = Color(0xFFF8F2E3),
    ink = Color(0xFF2A2118),
    mute = Color(0xFF8A7B66),
    line = Color(0xFFD9CBB0),
    acc = Color(0xFF3D63D6),
    onAcc = Color(0xFFFFFFFF),
    glass = Color(0x9EFFFAEE),
    glassBorder = Color(0xB3FFFFFF),
    orb1 = Color(0xFFFFD7A0),
    orb2 = Color(0xFFB9CCFF),
    orb3 = Color(0xFFFFC4C0)
)

val MidnightPalette = AurixPalette(
    bg = Color(0xFF0E1220),
    paper = Color(0xFF1A2036),
    ink = Color(0xFFEEF1FB),
    mute = Color(0xFF8D96B5),
    line = Color(0xFF262D48),
    acc = Color(0xFF7F9BF0),
    onAcc = Color(0xFF0B1020),
    glass = Color(0x8A202846),
    glassBorder = Color(0x26FFFFFF),
    orb1 = Color(0xFF2C4CC4),
    orb2 = Color(0xFF5B2FB0),
    orb3 = Color(0xFF0F7FA8)
)

val SunsetPalette = AurixPalette(
    bg = Color(0xFF230F1E),
    paper = Color(0xFF3A1830),
    ink = Color(0xFFFFF1E6),
    mute = Color(0xFFC4A0A8),
    line = Color(0xFF4A2440),
    acc = Color(0xFFFF8A5C),
    onAcc = Color(0xFF2A0F10),
    glass = Color(0x80501E3C),
    glassBorder = Color(0x2BFFFFFF),
    orb1 = Color(0xFFFF6A3D),
    orb2 = Color(0xFFC2338A),
    orb3 = Color(0xFFFFB347)
)

val ForestPalette = AurixPalette(
    bg = Color(0xFF0B1814),
    paper = Color(0xFF14302A),
    ink = Color(0xFFE8FFF5),
    mute = Color(0xFF86B3A2),
    line = Color(0xFF1F4A3E),
    acc = Color(0xFF5FE0A8),
    onAcc = Color(0xFF04170F),
    glass = Color(0x78144638),
    glassBorder = Color(0x26FFFFFF),
    orb1 = Color(0xFF0E9A6A),
    orb2 = Color(0xFF1C6FB0),
    orb3 = Color(0xFF6FD13B)
)

val OrchidPalette = AurixPalette(
    bg = Color(0xFF150D26),
    paper = Color(0xFF271848),
    ink = Color(0xFFF6ECFF),
    mute = Color(0xFFA894C9),
    line = Color(0xFF3A2A66),
    acc = Color(0xFFD98CFF),
    onAcc = Color(0xFF1A0830),
    glass = Color(0x80462878),
    glassBorder = Color(0x2BFFFFFF),
    orb1 = Color(0xFF8B3DFF),
    orb2 = Color(0xFFFF3D9A),
    orb3 = Color(0xFF3D7BFF)
)

fun dynamicPaletteForHue(hue: Float, isLight: Boolean): AurixPalette {
    val h = ((hue % 360f) + 360f) % 360f
    return if (isLight) {
        AurixPalette(
            bg = hslColor(h, 45f, 91f),
            paper = hslColor(h, 50f, 96f),
            ink = Color(0xFF2A2118),
            mute = hslColor(h, 18f, 42f),
            line = hslColor(h, 30f, 80f),
            acc = hslColor(h, 70f, 42f),
            onAcc = Color.White,
            glass = hslColor(h, 60f, 98f, alpha = 0.62f),
            glassBorder = Color(0xB3FFFFFF),
            orb1 = hslColor(h, 90f, 74f),
            orb2 = hslColor(h + 45f, 90f, 78f),
            orb3 = hslColor(h - 45f, 90f, 80f)
        )
    } else {
        AurixPalette(
            bg = hslColor(h, 45f, 8f),
            paper = hslColor(h, 40f, 14f),
            ink = Color(0xFFEEF1FB),
            mute = hslColor(h, 18f, 68f),
            line = hslColor(h, 32f, 22f),
            acc = hslColor(h, 85f, 72f),
            onAcc = hslColor(h, 60f, 10f),
            glass = hslColor(h, 45f, 22f, alpha = 0.56f),
            glassBorder = Color(0x28FFFFFF),
            orb1 = hslColor(h, 80f, 45f),
            orb2 = hslColor(h + 50f, 70f, 40f),
            orb3 = hslColor(h - 50f, 80f, 42f)
        )
    }
}
