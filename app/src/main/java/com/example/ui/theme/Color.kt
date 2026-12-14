package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

data class TewwPalette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val softTint: Color,
    val segmentedBg: Color
)

val LightEditorialPalette = TewwPalette(
    isDark = false,
    bg = Color(0xFFF7F3EA),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFE6DFD0),
    text = Color(0xFF1F1A14),
    muted = Color(0xFF6B6258),
    accent = Color(0xFF2F55D4),
    onAccent = Color(0xFFFFFFFF),
    softTint = Color(0xFFE9EEFC),
    segmentedBg = Color(0xFFEDE6D6)
)

val DarkEditorialPalette = TewwPalette(
    isDark = true,
    bg = Color(0xFF17140F),
    card = Color(0xFF221E17),
    border = Color(0xFF38322A),
    text = Color(0xFFF3EEE3),
    muted = Color(0xFFA89F90),
    accent = Color(0xFF7C97FF),
    onAccent = Color(0xFF111626),
    softTint = Color(0xFF243056),
    segmentedBg = Color(0xFF2B261E)
)

/**
 * Generates calm, editorial cover-art gradient stops from a track's hue.
 * Gradients are strictly reserved for cover art across the entire UI.
 */
fun coverGradientForHue(hue: Float, isDark: Boolean): List<Color> {
    val h1 = ((hue % 360f) + 360f) % 360f
    val h2 = (h1 + 32f) % 360f
    return if (isDark) {
        listOf(
            hslColor(h1, 0.34f, 0.30f),
            hslColor(h2, 0.42f, 0.20f)
        )
    } else {
        listOf(
            hslColor(h1, 0.36f, 0.56f),
            hslColor(h2, 0.42f, 0.38f)
        )
    }
}

fun hslColor(hue: Float, saturation: Float, lightness: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = alpha
    )
}
