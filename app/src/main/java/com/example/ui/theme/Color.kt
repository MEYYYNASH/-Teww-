package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

enum class GlassThemeId(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean
) {
    MIDNIGHT(
        id = "midnight_glass",
        displayName = "Midnight Glass",
        subtitle = "Obsidian & Violet Haze",
        isDark = true
    ),
    AURORA(
        id = "aurora_glass",
        displayName = "Aurora Glass",
        subtitle = "Emerald & Electric Aqua",
        isDark = true
    ),
    SUNSET(
        id = "sunset_glass",
        displayName = "Sunset Glass",
        subtitle = "Coral Rose & Molten Gold",
        isDark = true
    ),
    SAKURA(
        id = "sakura_glass",
        displayName = "Sakura Glass",
        subtitle = "Velvet Berry & Rose Quartz",
        isDark = true
    ),
    ARCTIC(
        id = "arctic_glass",
        displayName = "Arctic Glass",
        subtitle = "Frosted Ice & Sapphire",
        isDark = false
    );

    companion object {
        fun fromId(raw: String?): GlassThemeId =
            entries.firstOrNull { it.id == raw } ?: MIDNIGHT
    }
}

data class TewwPalette(
    val themeId: GlassThemeId,
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardOpaque: Color,
    val border: Color,
    val glassHighlight: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentSecondary: Color,
    val coral: Color,
    val onAccent: Color,
    val softTint: Color,
    val segmentedBg: Color
)

/** 1. Midnight Glass — Obsidian OLED + Electric Violet & Sky Cyan frost */
val MidnightGlassPalette = TewwPalette(
    themeId = GlassThemeId.MIDNIGHT,
    isDark = true,
    bg = Color(0xFF060711),
    card = Color(0xBD141528),
    cardOpaque = Color(0xFF131426),
    border = Color(0x38A5B4FC),
    glassHighlight = Color(0x30FFFFFF),
    orbPrimary = Color(0xFF7C3AED),
    orbSecondary = Color(0xFF2563EB),
    orbTertiary = Color(0xFF0EA5E9),
    text = Color(0xFFF6F7FF),
    muted = Color(0xFFA6ACC8),
    accent = Color(0xFF8B5CF6),
    accentSecondary = Color(0xFF38BDF8),
    coral = Color(0xFFFF7A59),
    onAccent = Color(0xFFFFFFFF),
    softTint = Color(0x388B5CF6),
    segmentedBg = Color(0x881C1E38)
)

/** 2. Aurora Glass — Deep Forest Abyss + Emerald & Electric Aqua northern lights */
val AuroraGlassPalette = TewwPalette(
    themeId = GlassThemeId.AURORA,
    isDark = true,
    bg = Color(0xFF041013),
    card = Color(0xBD0D2329),
    cardOpaque = Color(0xFF0D2126),
    border = Color(0x386EE7B7),
    glassHighlight = Color(0x2EE0FFF6),
    orbPrimary = Color(0xFF10B981),
    orbSecondary = Color(0xFF06B6D4),
    orbTertiary = Color(0xFF34D399),
    text = Color(0xFFF0FDF9),
    muted = Color(0xFF9AC5C0),
    accent = Color(0xFF10B981),
    accentSecondary = Color(0xFF22D3EE),
    coral = Color(0xFFFB923C),
    onAccent = Color(0xFF031412),
    softTint = Color(0x3810B981),
    segmentedBg = Color(0x88133138)
)

/** 3. Sunset Glass — Warm Espresso-Plum + Coral Rose & Molten Amber glow */
val SunsetGlassPalette = TewwPalette(
    themeId = GlassThemeId.SUNSET,
    isDark = true,
    bg = Color(0xFF12080D),
    card = Color(0xBD26141C),
    cardOpaque = Color(0xFF24121A),
    border = Color(0x38FDBA74),
    glassHighlight = Color(0x2EFFECE0),
    orbPrimary = Color(0xFFF43F5E),
    orbSecondary = Color(0xFFF59E0B),
    orbTertiary = Color(0xFFFB7185),
    text = Color(0xFFFFF5F2),
    muted = Color(0xFFCBB0B5),
    accent = Color(0xFFFB7185),
    accentSecondary = Color(0xFFF59E0B),
    coral = Color(0xFFFB923C),
    onAccent = Color(0xFF1A070C),
    softTint = Color(0x38FB7185),
    segmentedBg = Color(0x88351C26)
)

/** 4. Sakura Glass — Deep Velvet Berry + Rose Quartz & Soft Lavender mist */
val SakuraGlassPalette = TewwPalette(
    themeId = GlassThemeId.SAKURA,
    isDark = true,
    bg = Color(0xFF110716),
    card = Color(0xBD25142E),
    cardOpaque = Color(0xFF23132C),
    border = Color(0x38F9A8D4),
    glassHighlight = Color(0x2EFFE8F6),
    orbPrimary = Color(0xFFEC4899),
    orbSecondary = Color(0xFFA855F7),
    orbTertiary = Color(0xFFF472B6),
    text = Color(0xFFFFF4FB),
    muted = Color(0xFFC9AFCB),
    accent = Color(0xFFF472B6),
    accentSecondary = Color(0xFFC084FC),
    coral = Color(0xFFFB7185),
    onAccent = Color(0xFF19071C),
    softTint = Color(0x38F472B6),
    segmentedBg = Color(0x88351C42)
)

/** 5. Arctic Glass — Luminous Glacial Ice Light Frost + Glacier Sapphire & Cyan */
val ArcticGlassPalette = TewwPalette(
    themeId = GlassThemeId.ARCTIC,
    isDark = false,
    bg = Color(0xFFEAF2FC),
    card = Color(0xCCFFFFFF),
    cardOpaque = Color(0xFFF7FAFF),
    border = Color(0x99FFFFFF),
    glassHighlight = Color(0xE6FFFFFF),
    orbPrimary = Color(0xFF60A5FA),
    orbSecondary = Color(0xFF22D3EE),
    orbTertiary = Color(0xFF818CF8),
    text = Color(0xFF0F172A),
    muted = Color(0xFF475569),
    accent = Color(0xFF2563EB),
    accentSecondary = Color(0xFF0891B2),
    coral = Color(0xFFE11D48),
    onAccent = Color(0xFFFFFFFF),
    softTint = Color(0x282563EB),
    segmentedBg = Color(0xB3DCE7F7)
)

fun paletteForTheme(themeId: GlassThemeId): TewwPalette = when (themeId) {
    GlassThemeId.MIDNIGHT -> MidnightGlassPalette
    GlassThemeId.AURORA -> AuroraGlassPalette
    GlassThemeId.SUNSET -> SunsetGlassPalette
    GlassThemeId.SAKURA -> SakuraGlassPalette
    GlassThemeId.ARCTIC -> ArcticGlassPalette
}

// Backwards-compatible aliases
val DarkEditorialPalette: TewwPalette = MidnightGlassPalette
val LightEditorialPalette: TewwPalette = ArcticGlassPalette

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
