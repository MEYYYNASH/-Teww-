package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.TewwTheme

@Immutable
data class TewwExtendedColors(
    val theme: TewwTheme,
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
    val orb3: Color,
    val blurStrength: Float,
    val danger: Color
)

val LocalTewwColors = staticCompositionLocalOf {
    TewwExtendedColors(
        theme = TewwTheme.VINYL,
        bg = VinylPalette.bg,
        paper = VinylPalette.paper,
        ink = VinylPalette.ink,
        mute = VinylPalette.mute,
        line = VinylPalette.line,
        acc = VinylPalette.acc,
        onAcc = VinylPalette.onAcc,
        glass = VinylPalette.glass,
        glassBorder = VinylPalette.glassBorder,
        orb1 = VinylPalette.orb1,
        orb2 = VinylPalette.orb2,
        orb3 = VinylPalette.orb3,
        blurStrength = 22f / 40f,
        danger = Color(0xFFD9534F)
    )
}

private fun basePaletteFor(theme: TewwTheme): AurixPalette = when (theme) {
    TewwTheme.VINYL -> VinylPalette
    TewwTheme.MIDNIGHT -> MidnightPalette
    TewwTheme.SUNSET -> SunsetPalette
    TewwTheme.FOREST -> ForestPalette
    TewwTheme.ORCHID -> OrchidPalette
}

@Composable
fun TewwAppTheme(
    selectedTheme: TewwTheme = TewwTheme.VINYL,
    dynamicSongHue: Float? = null,
    animationsEnabled: Boolean = true,
    glassBlurAmount: Int = 22,
    content: @Composable () -> Unit
) {
    val target = if (dynamicSongHue != null) {
        dynamicPaletteForHue(dynamicSongHue, isLight = selectedTheme.isLightSurface)
    } else {
        basePaletteFor(selectedTheme)
    }

    val duration = if (animationsEnabled) 650 else 1
    val spec = tween<Color>(durationMillis = duration)

    val bg by animateColorAsState(target.bg, spec, label = "bg")
    val paper by animateColorAsState(target.paper, spec, label = "paper")
    val ink by animateColorAsState(target.ink, spec, label = "ink")
    val mute by animateColorAsState(target.mute, spec, label = "mute")
    val line by animateColorAsState(target.line, spec, label = "line")
    val acc by animateColorAsState(target.acc, spec, label = "acc")
    val onAcc by animateColorAsState(target.onAcc, spec, label = "onAcc")
    val glassBase by animateColorAsState(target.glass, spec, label = "glass")
    val glassBorder by animateColorAsState(target.glassBorder, spec, label = "glassBorder")
    val orb1 by animateColorAsState(target.orb1, spec, label = "orb1")
    val orb2 by animateColorAsState(target.orb2, spec, label = "orb2")
    val orb3 by animateColorAsState(target.orb3, spec, label = "orb3")

    // Adjust glass opacity gently based on user's Glass blur slider (0..40)
    val blurFraction = (glassBlurAmount / 40f).coerceIn(0f, 1f)
    val effectiveGlassAlpha = if (selectedTheme.isLightSurface) {
        0.48f + (blurFraction * 0.36f)
    } else {
        0.42f + (blurFraction * 0.34f)
    }
    val glass = glassBase.copy(alpha = effectiveGlassAlpha)

    val colorScheme = if (selectedTheme.isLightSurface) {
        lightColorScheme(
            primary = acc,
            onPrimary = onAcc,
            primaryContainer = acc.copy(alpha = 0.16f),
            onPrimaryContainer = ink,
            secondary = mute,
            onSecondary = onAcc,
            background = bg,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = glass,
            onSurfaceVariant = mute,
            outline = line,
            error = Color(0xFFD9534F),
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = acc,
            onPrimary = onAcc,
            primaryContainer = acc.copy(alpha = 0.22f),
            onPrimaryContainer = ink,
            secondary = mute,
            onSecondary = onAcc,
            background = bg,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = glass,
            onSurfaceVariant = mute,
            outline = line,
            error = Color(0xFFFF6B6B),
            onError = Color(0xFF280808)
        )
    }

    val extended = TewwExtendedColors(
        theme = selectedTheme,
        bg = bg,
        paper = paper,
        ink = ink,
        mute = mute,
        line = line,
        acc = acc,
        onAcc = onAcc,
        glass = glass,
        glassBorder = glassBorder,
        orb1 = orb1,
        orb2 = orb2,
        orb3 = orb3,
        blurStrength = blurFraction,
        danger = Color(0xFFD9534F)
    )

    CompositionLocalProvider(LocalTewwColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TewwTypography,
            content = content
        )
    }
}
