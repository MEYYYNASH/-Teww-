package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class TewwExtendedColors(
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

val LocalTewwColors = staticCompositionLocalOf {
    TewwExtendedColors(
        themeId = MidnightGlassPalette.themeId,
        isDark = MidnightGlassPalette.isDark,
        bg = MidnightGlassPalette.bg,
        card = MidnightGlassPalette.card,
        cardOpaque = MidnightGlassPalette.cardOpaque,
        border = MidnightGlassPalette.border,
        glassHighlight = MidnightGlassPalette.glassHighlight,
        orbPrimary = MidnightGlassPalette.orbPrimary,
        orbSecondary = MidnightGlassPalette.orbSecondary,
        orbTertiary = MidnightGlassPalette.orbTertiary,
        text = MidnightGlassPalette.text,
        muted = MidnightGlassPalette.muted,
        accent = MidnightGlassPalette.accent,
        accentSecondary = MidnightGlassPalette.accentSecondary,
        coral = MidnightGlassPalette.coral,
        onAccent = MidnightGlassPalette.onAccent,
        softTint = MidnightGlassPalette.softTint,
        segmentedBg = MidnightGlassPalette.segmentedBg
    )
}

@Composable
fun TewwAppTheme(
    glassTheme: GlassThemeId = GlassThemeId.MIDNIGHT,
    content: @Composable () -> Unit
) {
    val target = paletteForTheme(glassTheme)
    val spec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)

    val bg by animateColorAsState(target.bg, spec, label = "bg")
    val card by animateColorAsState(target.card, spec, label = "card")
    val cardOpaque by animateColorAsState(target.cardOpaque, spec, label = "cardOpaque")
    val border by animateColorAsState(target.border, spec, label = "border")
    val glassHighlight by animateColorAsState(target.glassHighlight, spec, label = "glassHighlight")
    val orbPrimary by animateColorAsState(target.orbPrimary, spec, label = "orbPrimary")
    val orbSecondary by animateColorAsState(target.orbSecondary, spec, label = "orbSecondary")
    val orbTertiary by animateColorAsState(target.orbTertiary, spec, label = "orbTertiary")
    val text by animateColorAsState(target.text, spec, label = "text")
    val muted by animateColorAsState(target.muted, spec, label = "muted")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val accentSecondary by animateColorAsState(target.accentSecondary, spec, label = "accentSecondary")
    val coral by animateColorAsState(target.coral, spec, label = "coral")
    val onAccent by animateColorAsState(target.onAccent, spec, label = "onAccent")
    val softTint by animateColorAsState(target.softTint, spec, label = "softTint")
    val segmentedBg by animateColorAsState(target.segmentedBg, spec, label = "segmentedBg")

    val colorScheme = if (target.isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = softTint,
            onPrimaryContainer = text,
            secondary = accentSecondary,
            onSecondary = onAccent,
            tertiary = coral,
            background = bg,
            onBackground = text,
            surface = cardOpaque,
            onSurface = text,
            surfaceVariant = segmentedBg,
            onSurfaceVariant = muted,
            outline = border
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = softTint,
            onPrimaryContainer = text,
            secondary = accentSecondary,
            onSecondary = onAccent,
            tertiary = coral,
            background = bg,
            onBackground = text,
            surface = cardOpaque,
            onSurface = text,
            surfaceVariant = segmentedBg,
            onSurfaceVariant = muted,
            outline = border
        )
    }

    val extended = TewwExtendedColors(
        themeId = glassTheme,
        isDark = target.isDark,
        bg = bg,
        card = card,
        cardOpaque = cardOpaque,
        border = border,
        glassHighlight = glassHighlight,
        orbPrimary = orbPrimary,
        orbSecondary = orbSecondary,
        orbTertiary = orbTertiary,
        text = text,
        muted = muted,
        accent = accent,
        accentSecondary = accentSecondary,
        coral = coral,
        onAccent = onAccent,
        softTint = softTint,
        segmentedBg = segmentedBg
    )

    CompositionLocalProvider(LocalTewwColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TewwTypography,
            content = content
        )
    }
}

/**
 * Full-screen ambient glass mesh canvas that renders soft, multi-layered radial glow orbs
 * behind every screen so translucent glass cards refract rich color depth.
 * When a track is active, the ambient orbs subtly shift to harmonize with the music's palette.
 */
@Composable
fun TewwGlassBackdrop(
    musicOrbPrimary: Color? = null,
    musicOrbSecondary: Color? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val c = LocalTewwColors.current
    val orbSpec = tween<Color>(durationMillis = 700, easing = FastOutSlowInEasing)
    val resolvedPrimary by animateColorAsState(
        targetValue = musicOrbPrimary ?: c.orbPrimary,
        animationSpec = orbSpec,
        label = "backdropPrimaryOrb"
    )
    val resolvedSecondary by animateColorAsState(
        targetValue = musicOrbSecondary ?: c.orbSecondary,
        animationSpec = orbSpec,
        label = "backdropSecondaryOrb"
    )
    val resolvedTertiary by animateColorAsState(
        targetValue = musicOrbPrimary?.copy(alpha = 0.85f) ?: c.orbTertiary,
        animationSpec = orbSpec,
        label = "backdropTertiaryOrb"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .drawBehind {
                val primaryAlpha = if (c.isDark) 0.28f else 0.24f
                val secondaryAlpha = if (c.isDark) 0.22f else 0.20f
                val tertiaryAlpha = if (c.isDark) 0.16f else 0.17f

                // Top-left luminous orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedPrimary.copy(alpha = primaryAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.08f),
                        radius = size.maxDimension * 0.58f
                    ),
                    radius = size.maxDimension * 0.58f,
                    center = Offset(size.width * 0.14f, size.height * 0.08f)
                )

                // Mid-right accent orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedSecondary.copy(alpha = secondaryAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.42f),
                        radius = size.maxDimension * 0.54f
                    ),
                    radius = size.maxDimension * 0.54f,
                    center = Offset(size.width * 0.92f, size.height * 0.42f)
                )

                // Bottom-left soft halo behind mini player / nav pill
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedTertiary.copy(alpha = tertiaryAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.25f, size.height * 0.88f),
                        radius = size.maxDimension * 0.50f
                    ),
                    radius = size.maxDimension * 0.50f,
                    center = Offset(size.width * 0.25f, size.height * 0.88f)
                )
            },
        content = content
    )
}

/**
 * Reusable frosted-glass card modifier with translucent vertical sheen and top-lit specular border.
 */
fun Modifier.tewwGlassSurface(
    colors: TewwExtendedColors,
    shape: Shape,
    borderWidth: Dp = 1.dp,
    strong: Boolean = false
): Modifier {
    val topAlpha = if (strong) {
        if (colors.isDark) 0.86f else 0.92f
    } else {
        if (colors.isDark) 0.72f else 0.82f
    }
    val bottomAlpha = if (strong) {
        if (colors.isDark) 0.74f else 0.80f
    } else {
        if (colors.isDark) 0.56f else 0.68f
    }
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    colors.cardOpaque.copy(alpha = topAlpha),
                    colors.cardOpaque.copy(alpha = bottomAlpha)
                )
            )
        )
        .border(
            width = borderWidth,
            brush = Brush.verticalGradient(
                colors = listOf(
                    colors.glassHighlight,
                    colors.border
                )
            ),
            shape = shape
        )
}
