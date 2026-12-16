package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

/**
 * Coordinated App Themes including Light, Dark, AMOLED True Black, Material You Dynamic Album-Art,
 * and curated Glass Editions.
 */
enum class GlassThemeId(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val isDynamicAlbumArt: Boolean = false
) {
    MIDNIGHT(
        id = "midnight_glass",
        displayName = "Midnight Dark",
        subtitle = "Obsidian & Violet Haze",
        isDark = true
    ),
    AMOLED(
        id = "amoled_black",
        displayName = "AMOLED Black",
        subtitle = "Pure #000000 True OLED",
        isDark = true
    ),
    DYNAMIC_ART(
        id = "dynamic_album_art",
        displayName = "Dynamic Art",
        subtitle = "Material You Album Palette",
        isDark = true,
        isDynamicAlbumArt = true
    ),
    ARCTIC(
        id = "arctic_glass",
        displayName = "Arctic Light",
        subtitle = "Frosted Ice & Sapphire",
        isDark = false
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
    );

    companion object {
        fun fromId(raw: String?): GlassThemeId =
            entries.firstOrNull { it.id == raw } ?: MIDNIGHT
    }
}

/**
 * 6 Distinct Coordinated Now Playing Player Skins.
 */
enum class PlayerSkinId(
    val id: String,
    val displayName: String,
    val tagline: String,
    val badge: String
) {
    CLASSIC_GLASS(
        id = "classic_glass",
        displayName = "Classic Glass",
        tagline = "Liquid frost pills, morphing lyric box & vinyl toggle",
        badge = "LIQUID"
    ),
    POP_STICKER(
        id = "pop_sticker",
        displayName = "Pop Sticker",
        tagline = "Cream & lilac paper, ink borders & neon-lime sticker",
        badge = "NEO-POP"
    ),
    FULL_BLEED(
        id = "full_bleed",
        displayName = "Full-Bleed",
        tagline = "Edge-to-edge album artwork & deep glowing gradient",
        badge = "IMMERSIVE"
    ),
    ARC_HALO(
        id = "arc_halo",
        displayName = "Arc Halo",
        tagline = "Curved portrait arch & concave Bezier arc scrubber",
        badge = "HALO"
    ),
    VINYL_ANALOG(
        id = "vinyl_analog",
        displayName = "Vinyl Analog",
        tagline = "Brushed gold, inertia platter, strobe dots & tonearm",
        badge = "STUDIO"
    ),
    EDITORIAL_MONO(
        id = "editorial_mono",
        displayName = "Editorial Mono",
        tagline = "Swiss gallery hairline frame & razor matte contrast",
        badge = "SWISS"
    );

    companion object {
        fun fromId(raw: String?): PlayerSkinId =
            entries.firstOrNull { it.id == raw } ?: CLASSIC_GLASS
    }
}

/**
 * 5 Selectable Synced Lyrics Animation Styles (working across all 6 player skins + Sideways mode).
 */
enum class LyricsAnimationStyle(
    val id: String,
    val displayName: String,
    val description: String
) {
    SLIDE_UP(
        id = "slide_up",
        displayName = "Slide Up",
        description = "Smooth spring lift and vertical glide"
    ),
    BLUR_FADE(
        id = "blur_fade",
        displayName = "Blur Fade",
        description = "Inactive lines softly blur while active sharpens"
    ),
    KARAOKE_FILL(
        id = "karaoke_fill",
        displayName = "Karaoke Fill",
        description = "Grapheme-safe left-to-right real-time highlight fill"
    ),
    TYPEWRITER(
        id = "typewriter",
        displayName = "Typewriter",
        description = "Smooth character reveal with glowing cursor"
    ),
    POP_ZOOM(
        id = "pop_zoom",
        displayName = "Pop Zoom",
        description = "Energetic bouncy spring scale-up on active line"
    );

    companion object {
        fun fromId(raw: String?): LyricsAnimationStyle =
            entries.firstOrNull { it.id == raw } ?: SLIDE_UP
    }
}

/**
 * Navigation Bar Layout Styles ("New Style" Split Liquid Pill vs "Old Style" Classic Full Dock).
 */
enum class NavBarStyle(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    SPLIT_PILL(
        id = "split_pill",
        displayName = "Split Liquid",
        subtitle = "4-tab frosted pill + detached Search circle"
    ),
    CLASSIC_PILL(
        id = "classic_pill",
        displayName = "Classic Dock",
        subtitle = "Full-width 5-tab labeled frosted bar"
    );

    companion object {
        fun fromId(raw: String?): NavBarStyle =
            entries.firstOrNull { it.id == raw } ?: SPLIT_PILL
    }
}

enum class NavLabelMode(
    val id: String,
    val displayName: String
) {
    AUTO("auto", "Auto"),
    ALWAYS("always", "Always"),
    ICONS_ONLY("icons_only", "Icons Only");

    companion object {
        fun fromId(raw: String?): NavLabelMode =
            entries.firstOrNull { it.id == raw } ?: AUTO
    }
}

enum class NavHighlightStyle(
    val id: String,
    val displayName: String
) {
    LIQUID_CIRCLE("liquid_circle", "Liquid Circle"),
    ALBUM_GLOW("album_glow", "Album Glow");

    companion object {
        fun fromId(raw: String?): NavHighlightStyle =
            entries.firstOrNull { it.id == raw } ?: LIQUID_CIRCLE
    }
}

enum class NavDensity(
    val id: String,
    val displayName: String
) {
    STANDARD("standard", "Standard"),
    COMPACT("compact", "Compact");

    companion object {
        fun fromId(raw: String?): NavDensity =
            entries.firstOrNull { it.id == raw } ?: STANDARD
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

/** 1. Midnight Dark — Obsidian OLED + Electric Violet & Sky Cyan frost */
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

/** 2. AMOLED True Black — Pure #000000 zero-glow OLED black with crisp silver-cyan accents */
val AmoledBlackPalette = TewwPalette(
    themeId = GlassThemeId.AMOLED,
    isDark = true,
    bg = Color(0xFF000000),
    card = Color(0xCC0A0A0E),
    cardOpaque = Color(0xFF0A0A0E),
    border = Color(0x33FFFFFF),
    glassHighlight = Color(0x28FFFFFF),
    orbPrimary = Color(0xFF27272A),
    orbSecondary = Color(0xFF18181B),
    orbTertiary = Color(0xFF3F3F46),
    text = Color(0xFFFFFFFF),
    muted = Color(0xFFA1A1AA),
    accent = Color(0xFF38BDF8),
    accentSecondary = Color(0xFFA78BFA),
    coral = Color(0xFFFF6B6B),
    onAccent = Color(0xFF020617),
    softTint = Color(0x3038BDF8),
    segmentedBg = Color(0xFF141418)
)

/** 3. Dynamic Album Art base palette (dynamically harmonized with playing cover art) */
val DynamicAlbumBasePalette = TewwPalette(
    themeId = GlassThemeId.DYNAMIC_ART,
    isDark = true,
    bg = Color(0xFF080910),
    card = Color(0xBD151722),
    cardOpaque = Color(0xFF141620),
    border = Color(0x38CBD5E1),
    glassHighlight = Color(0x32FFFFFF),
    orbPrimary = Color(0xFF6366F1),
    orbSecondary = Color(0xFFEC4899),
    orbTertiary = Color(0xFF38BDF8),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFFAAB4C8),
    accent = Color(0xFF818CF8),
    accentSecondary = Color(0xFFF472B6),
    coral = Color(0xFFFF7A59),
    onAccent = Color(0xFFFFFFFF),
    softTint = Color(0x38818CF8),
    segmentedBg = Color(0x881E2233)
)

/** 4. Aurora Glass — Deep Forest Abyss + Emerald & Electric Aqua northern lights */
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

/** 5. Sunset Glass — Warm Espresso-Plum + Coral Rose & Molten Amber glow */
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

/** 6. Sakura Glass — Deep Velvet Berry + Rose Quartz & Soft Lavender mist */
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

/** 7. Arctic Light — Luminous Glacial Ice Light Frost + Glacier Sapphire & Cyan */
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
    GlassThemeId.AMOLED -> AmoledBlackPalette
    GlassThemeId.DYNAMIC_ART -> DynamicAlbumBasePalette
    GlassThemeId.AURORA -> AuroraGlassPalette
    GlassThemeId.SUNSET -> SunsetGlassPalette
    GlassThemeId.SAKURA -> SakuraGlassPalette
    GlassThemeId.ARCTIC -> ArcticGlassPalette
}

/**
 * Harmonizes any base palette with live extracted album-art primary & secondary colors
 * (used when Material You Dynamic Album-Art theme or "Sync full app theme & Ambient Glow" is ON).
 */
fun harmonizePaletteWithAlbumArt(
    base: TewwPalette,
    primary: Color,
    secondary: Color
): TewwPalette {
    val onAccentColor = if (primary.luminance() > 0.56f) Color(0xFF090D16) else Color.White
    val isAmoled = base.themeId == GlassThemeId.AMOLED
    val blendedBg = when {
        isAmoled -> Color(0xFF000000)
        base.isDark -> Color(
            red = (base.bg.red * 0.84f + primary.red * 0.16f).coerceIn(0f, 0.14f),
            green = (base.bg.green * 0.84f + primary.green * 0.16f).coerceIn(0f, 0.14f),
            blue = (base.bg.blue * 0.84f + primary.blue * 0.16f).coerceIn(0f, 0.16f),
            alpha = 1f
        )
        else -> Color(
            red = (base.bg.red * 0.90f + primary.red * 0.10f).coerceIn(0.86f, 0.98f),
            green = (base.bg.green * 0.90f + primary.green * 0.10f).coerceIn(0.86f, 0.98f),
            blue = (base.bg.blue * 0.90f + primary.blue * 0.10f).coerceIn(0.88f, 0.99f),
            alpha = 1f
        )
    }
    return base.copy(
        bg = blendedBg,
        accent = primary,
        accentSecondary = secondary,
        onAccent = onAccentColor,
        orbPrimary = primary,
        orbSecondary = secondary,
        orbTertiary = primary.copy(alpha = 0.82f),
        border = primary.copy(alpha = if (base.isDark) 0.34f else 0.28f),
        softTint = primary.copy(alpha = if (base.isDark) 0.24f else 0.16f)
    )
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
