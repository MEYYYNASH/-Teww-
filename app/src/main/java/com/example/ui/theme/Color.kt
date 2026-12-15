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
    val accentSecondary: Color,
    val coral: Color,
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
    accentSecondary = Color(0xFF7B4DFF),
    coral = Color(0xFFE05D44),
    onAccent = Color(0xFFFFFFFF),
    softTint = Color(0xFFE9EEFC),
    segmentedBg = Color(0xFFEDE6D6)
)

/**
 * AMOLED Dark Theme with deep obsidian canvas, midnight purple-black cards,
 * electric-blue primary accent, and luminous violet secondary highlight.
 */
val DarkEditorialPalette = TewwPalette(
    isDark = true,
    bg = Color(0xFF07070C),
    card = Color(0xFF12111D),
    border = Color(0xFF252338),
    text = Color(0xFFF5F3FA),
    muted = Color(0xFF9F99B5),
    accent = Color(0xFF6C7BFF),
    accentSecondary = Color(0xFFB06CFF),
    coral = Color(0xFFFF7A59),
    onAccent = Color(0xFFFFFFFF),
    softTint = Color(0xFF1F1D3A),
    segmentedBg = Color(0xFF181628)
)

/**
 * Generates cover-art gradient stops from a track's hue.
 */
fun coverGradientForHue(hue: Float, isDark: Boolean): List<Color> {
    val h1 = ((hue % 360f) + 360f) % 360f
    val h2 = (h1 + 38f) % 360f
    return if (isDark) {
        listOf(
            hslColor(h1, 0.48f, 0.34f),
            hslColor(h2, 0.52f, 0.18f)
        )
    } else {
        listOf(
            hslColor(h1, 0.38f, 0.56f),
            hslColor(h2, 0.44f, 0.38f)
        )
    }
}

/**
 * Generates a subtle dynamic ambient player background gradient matched to the active track's hue.
 */
fun dynamicPlayerBackdrop(hue: Float, baseBg: Color, isDark: Boolean): List<Color> {
    val h1 = ((hue % 360f) + 360f) % 360f
    val h2 = (h1 + 42f) % 360f
    return if (isDark) {
        listOf(
            hslColor(h1, 0.46f, 0.22f, alpha = 0.85f),
            hslColor(h2, 0.38f, 0.11f, alpha = 0.92f),
            baseBg
        )
    } else {
        listOf(
            hslColor(h1, 0.36f, 0.88f, alpha = 0.9f),
            baseBg,
            baseBg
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
