package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.composed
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

/**
 * Optional music-driven dynamic accent colors provided from the active playing track
 * so frosted-glass cards and dynamic gradient borders across the app subtly harmonize
 * with the current album artwork.
 */
@Immutable
data class DynamicGlassAccent(
    val primary: Color? = null,
    val secondary: Color? = null,
    val onPrimary: Color? = null
)

val LocalDynamicGlassAccent = staticCompositionLocalOf { DynamicGlassAccent() }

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
    dynamicPrimary: Color? = null,
    dynamicSecondary: Color? = null,
    syncWithAlbumArt: Boolean = false,
    content: @Composable () -> Unit
) {
    val rawBase = paletteForTheme(glassTheme)
    val target = if ((glassTheme.isDynamicAlbumArt || syncWithAlbumArt) &&
        dynamicPrimary != null && dynamicSecondary != null
    ) {
        harmonizePaletteWithAlbumArt(rawBase, dynamicPrimary, dynamicSecondary)
    } else {
        rawBase
    }
    val spec = tween<Color>(durationMillis = 360, easing = FastOutSlowInEasing)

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
 * Respects AMOLED True Black (minimal/optional glow) and syncs with the active album palette when enabled.
 */
@Composable
fun TewwGlassBackdrop(
    musicOrbPrimary: Color? = null,
    musicOrbSecondary: Color? = null,
    showAmbientGlow: Boolean = true,
    beatEnergy: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val c = LocalTewwColors.current
    val orbSpec = tween<Color>(durationMillis = 700, easing = FastOutSlowInEasing)
    val resolvedPrimary by animateColorAsState(
        targetValue = if (showAmbientGlow && musicOrbPrimary != null) musicOrbPrimary else c.orbPrimary,
        animationSpec = orbSpec,
        label = "backdropPrimaryOrb"
    )
    val resolvedSecondary by animateColorAsState(
        targetValue = if (showAmbientGlow && musicOrbSecondary != null) musicOrbSecondary else c.orbSecondary,
        animationSpec = orbSpec,
        label = "backdropSecondaryOrb"
    )
    val resolvedTertiary by animateColorAsState(
        targetValue = if (showAmbientGlow && musicOrbPrimary != null) musicOrbPrimary.copy(alpha = 0.85f) else c.orbTertiary,
        animationSpec = orbSpec,
        label = "backdropTertiaryOrb"
    )

    val isPureAmoled = c.themeId == GlassThemeId.AMOLED && !showAmbientGlow
    val beatPulse = beatEnergy.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .drawBehind {
                if (isPureAmoled) return@drawBehind
                val amoledFactor = if (c.themeId == GlassThemeId.AMOLED) 0.42f else 1f
                val beatAlphaLift = beatPulse * 0.14f
                val primaryAlpha = ((if (c.isDark) 0.28f else 0.24f) + beatAlphaLift) * amoledFactor
                val secondaryAlpha = ((if (c.isDark) 0.22f else 0.20f) + beatAlphaLift * 0.7f) * amoledFactor
                val tertiaryAlpha = ((if (c.isDark) 0.16f else 0.17f) + beatAlphaLift * 0.5f) * amoledFactor
                val radiusScale = 1f + beatPulse * 0.10f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedPrimary.copy(alpha = primaryAlpha.coerceAtMost(0.55f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.08f),
                        radius = size.maxDimension * 0.58f * radiusScale
                    ),
                    radius = size.maxDimension * 0.58f * radiusScale,
                    center = Offset(size.width * 0.14f, size.height * 0.08f)
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedSecondary.copy(alpha = secondaryAlpha.coerceAtMost(0.50f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.42f),
                        radius = size.maxDimension * 0.54f * radiusScale
                    ),
                    radius = size.maxDimension * 0.54f * radiusScale,
                    center = Offset(size.width * 0.92f, size.height * 0.42f)
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            resolvedTertiary.copy(alpha = tertiaryAlpha.coerceAtMost(0.42f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.25f, size.height * 0.88f),
                        radius = size.maxDimension * 0.50f * radiusScale
                    ),
                    radius = size.maxDimension * 0.50f * radiusScale,
                    center = Offset(size.width * 0.25f, size.height * 0.88f)
                )
            },
        content = content
    )
}

/**
 * Reusable translucent frosted-glass surface with diagonal dynamic gradient borders
 * that subtly inherit the playing song's dynamic colors (or the active glass theme palette).
 */
fun Modifier.tewwGlassSurface(
    colors: TewwExtendedColors,
    shape: Shape,
    borderWidth: Dp = 1.dp,
    strong: Boolean = false,
    accented: Boolean = false
): Modifier = composed {
    val dyn = LocalDynamicGlassAccent.current
    val glowPrimary = dyn.primary ?: colors.accent
    val glowSecondary = dyn.secondary ?: colors.accentSecondary

    val topAlpha = if (strong) {
        if (colors.isDark) 0.84f else 0.90f
    } else {
        if (colors.isDark) 0.64f else 0.76f
    }
    val bottomAlpha = if (strong) {
        if (colors.isDark) 0.72f else 0.78f
    } else {
        if (colors.isDark) 0.48f else 0.62f
    }

    val tintAlpha = when {
        accented && colors.isDark -> 0.18f
        accented -> 0.12f
        colors.isDark -> 0.05f
        else -> 0.04f
    }

    val borderBrush = Brush.linearGradient(
        colors = if (accented) {
            listOf(
                glowPrimary.copy(alpha = if (colors.isDark) 0.68f else 0.58f),
                colors.glassHighlight,
                glowSecondary.copy(alpha = if (colors.isDark) 0.45f else 0.36f)
            )
        } else {
            listOf(
                colors.glassHighlight,
                glowPrimary.copy(alpha = if (colors.isDark) 0.24f else 0.18f),
                colors.border
            )
        }
    )

    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    colors.cardOpaque.copy(alpha = topAlpha),
                    colors.cardOpaque.copy(alpha = bottomAlpha)
                )
            )
        )
        .background(
            Brush.linearGradient(
                colors = listOf(
                    glowPrimary.copy(alpha = tintAlpha),
                    glowSecondary.copy(alpha = tintAlpha * 0.55f),
                    Color.Transparent
                )
            )
        )
        .border(
            width = if (accented) borderWidth + 0.25.dp else borderWidth,
            brush = borderBrush,
            shape = shape
        )
}

/**
 * Smooth spring-physics layout size transition modifier for expandable glass cards and sheets.
 */
fun Modifier.tewwSpringLayout(): Modifier = this.animateContentSize(
    animationSpec = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
)
