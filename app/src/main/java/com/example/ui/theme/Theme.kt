package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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

@Immutable
data class TewwExtendedColors(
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

val LocalTewwColors = staticCompositionLocalOf {
    TewwExtendedColors(
        isDark = true,
        bg = DarkEditorialPalette.bg,
        card = DarkEditorialPalette.card,
        border = DarkEditorialPalette.border,
        text = DarkEditorialPalette.text,
        muted = DarkEditorialPalette.muted,
        accent = DarkEditorialPalette.accent,
        accentSecondary = DarkEditorialPalette.accentSecondary,
        coral = DarkEditorialPalette.coral,
        onAccent = DarkEditorialPalette.onAccent,
        softTint = DarkEditorialPalette.softTint,
        segmentedBg = DarkEditorialPalette.segmentedBg
    )
}

@Composable
fun TewwAppTheme(
    darkMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val target = if (darkMode) DarkEditorialPalette else LightEditorialPalette
    val spec = tween<Color>(durationMillis = 260, easing = FastOutSlowInEasing)

    val bg by animateColorAsState(target.bg, spec, label = "bg")
    val card by animateColorAsState(target.card, spec, label = "card")
    val border by animateColorAsState(target.border, spec, label = "border")
    val text by animateColorAsState(target.text, spec, label = "text")
    val muted by animateColorAsState(target.muted, spec, label = "muted")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val accentSecondary by animateColorAsState(target.accentSecondary, spec, label = "accentSecondary")
    val coral by animateColorAsState(target.coral, spec, label = "coral")
    val onAccent by animateColorAsState(target.onAccent, spec, label = "onAccent")
    val softTint by animateColorAsState(target.softTint, spec, label = "softTint")
    val segmentedBg by animateColorAsState(target.segmentedBg, spec, label = "segmentedBg")

    val colorScheme = if (darkMode) {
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
            surface = card,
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
            surface = card,
            onSurface = text,
            surfaceVariant = segmentedBg,
            onSurfaceVariant = muted,
            outline = border
        )
    }

    val extended = TewwExtendedColors(
        isDark = darkMode,
        bg = bg,
        card = card,
        border = border,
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
