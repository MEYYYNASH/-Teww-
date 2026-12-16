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
import androidx.compose.ui.draw.blur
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

@Immutable
data class OpticalGlassConfig(
    val backdropBlurDp: Float = 18f,
    val glassOpacity: Float = 0.72f,
    val performanceMode: Boolean = false
) {
    val effectiveBlurDp: Float get() = if (performanceMode) 0f else backdropBlurDp.coerceIn(0f, 40f)

    val specularRimAlpha: Float
        get() = (0.24f + (1f - glassOpacity.coerceIn(0.35f, 0.98f)) * 0.42f).coerceIn(0.20f, 0.62f)

    fun controlSurfaceAlpha(isDark: Boolean, strong: Boolean = false): Float {
        val op = glassOpacity.coerceIn(0.35f, 0.98f)
        val floor = when {
            strong && isDark -> 0.68f
            strong -> 0.82f
            isDark -> 0.44f
            else -> 0.60f
        }
        val ceil = when {
            strong && isDark -> 0.97f
            strong -> 0.98f
            isDark -> 0.92f
            else -> 0.95f
        }
        val t = ((op - 0.35f) / 0.63f).coerceIn(0f, 1f)
        return (floor + (ceil - floor) * t).coerceIn(0.40f, 0.98f)
    }
}

val LocalDynamicGlassAccent = staticCompositionLocalOf { DynamicGlassAccent() }
val LocalOpticalGlassConfig = staticCompositionLocalOf { OpticalGlassConfig() }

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
    opticalGlassConfig: OpticalGlassConfig = OpticalGlassConfig(),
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

    CompositionLocalProvider(
        LocalTewwColors provides extended,
        LocalOpticalGlassConfig provides opticalGlassConfig
    ) {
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
 * Respects AMOLED True Black, Performance Mode, and dynamic album palette syncing.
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
    val optical = LocalOpticalGlassConfig.current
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
    val beatPulse = if (optical.performanceMode) 0f else beatEnergy.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .drawBehind {
                if (isPureAmoled) return@drawBehind
                val amoledFactor = if (c.themeId == GlassThemeId.AMOLED) 0.42f else 1f
                if (optical.performanceMode) {
                    // Single lightweight static wash in Performance Mode
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                resolvedPrimary.copy(alpha = 0.12f * amoledFactor),
                                Color.Transparent,
                                resolvedSecondary.copy(alpha = 0.08f * amoledFactor)
                            )
                        )
                    )
                    return@drawBehind
                }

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
 * Reusable translucent Optical Liquid Glass surface with a top specular catch-light rim,
 * user-tunable glassOpacity + backdropBlurDp posture, and dynamic album-art tint.
 */
fun Modifier.tewwGlassSurface(
    colors: TewwExtendedColors,
    shape: Shape,
    borderWidth: Dp = 1.dp,
    strong: Boolean = false,
    accented: Boolean = false
): Modifier = composed {
    val dyn = LocalDynamicGlassAccent.current
    val optical = LocalOpticalGlassConfig.current
    val glowPrimary = dyn.primary ?: colors.accent
    val glowSecondary = dyn.secondary ?: colors.accentSecondary

    val opacityScale = optical.glassOpacity.coerceIn(0.35f, 0.98f)
    val baseTopAlpha = if (strong) {
        if (colors.isDark) 0.90f else 0.95f
    } else {
        if (colors.isDark) 0.74f else 0.84f
    }
    val baseBottomAlpha = if (strong) {
        if (colors.isDark) 0.78f else 0.86f
    } else {
        if (colors.isDark) 0.58f else 0.72f
    }
    val factor = 0.58f + 0.42f * opacityScale
    val topAlpha = (baseTopAlpha * factor).coerceIn(if (colors.isDark) 0.48f else 0.66f, 0.98f)
    val bottomAlpha = (baseBottomAlpha * factor).coerceIn(if (colors.isDark) 0.40f else 0.56f, 0.95f)

    val tintAlpha = when {
        accented && colors.isDark -> 0.18f
        accented -> 0.12f
        colors.isDark -> 0.05f
        else -> 0.04f
    }
    val specularAlpha = if (colors.isDark) 0.34f else 0.62f

    val borderBrush = Brush.verticalGradient(
        colors = if (accented) {
            listOf(
                Color.White.copy(alpha = specularAlpha),
                glowPrimary.copy(alpha = if (colors.isDark) 0.58f else 0.48f),
                glowSecondary.copy(alpha = if (colors.isDark) 0.38f else 0.30f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = specularAlpha * 0.82f),
                glowPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.16f),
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
        // Top specular catch-light refraction sheen
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.18f),
                    Color.Transparent,
                    Color.Transparent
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
 * Applies hardware-accelerated blur (Android 12+ / API 31+) to background ambient/art layers,
 * gracefully bypassing when Performance Mode is active or on API < 31.
 */
fun Modifier.tewwOpticalBlur(
    radiusDp: Float? = null
): Modifier = composed {
    val optical = LocalOpticalGlassConfig.current
    val resolved = (radiusDp ?: optical.effectiveBlurDp).let {
        if (optical.performanceMode) 0f else it.coerceIn(0f, 40f)
    }
    if (resolved > 0.5f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        blur(radius = resolved.dp)
    } else {
        this
    }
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
