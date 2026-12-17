package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.ArtworkFramingEngine
import com.example.data.local.SongEntity
import com.example.data.rememberArtworkAspectRatio
import com.example.playback.AudioSpectrumFrame
import com.example.playback.PlaybackUiState
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalOpticalGlassConfig
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.TewwExtendedColors
import com.example.ui.theme.tewwOpticalBlur
import com.example.ui.theme.titleStyleForText
import java.io.File

@Immutable
data class SkinSurfacePalette(
    val bgTop: Color,
    val bgBottom: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val secondary: Color,
    val onAccent: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val isDarkCanvas: Boolean
)

fun resolveSkinPalette(
    skin: PlayerSkinId,
    c: TewwExtendedColors,
    dynPrimary: Color,
    dynSecondary: Color,
    dynOnPrimary: Color,
    glassOpacity: Float = 0.72f
): SkinSurfacePalette {
    val opRatio = ((glassOpacity.coerceIn(0.35f, 0.98f) - 0.35f) / 0.63f).coerceIn(0f, 1f)
    return when (skin) {
        PlayerSkinId.CLASSIC_GLASS -> SkinSurfacePalette(
            bgTop = dynPrimary.copy(alpha = if (c.isDark) 0.22f else 0.08f),
            bgBottom = c.bg,
            textPrimary = c.text,
            textMuted = c.muted,
            accent = if (c.isDark) dynPrimary else c.accent,
            secondary = if (c.isDark) dynSecondary else c.accentSecondary,
            onAccent = if (c.isDark) dynOnPrimary else c.onAccent,
            pillBg = c.cardOpaque.copy(
                alpha = if (c.isDark) (0.55f + 0.35f * opRatio) else (0.82f + 0.15f * opRatio)
            ),
            pillBorder = c.border,
            isDarkCanvas = c.isDark
        )
        PlayerSkinId.POP_STICKER -> SkinSurfacePalette(
            bgTop = Color(0xFFFBF6EA), // Paper cream
            bgBottom = Color(0xFFDDD3FF), // Soft lilac
            textPrimary = Color(0xFF14121F),
            textMuted = Color(0xFF47415C),
            accent = Color(0xFFD8FF48), // Neon lime sticker
            secondary = Color(0xFFFF79B0),
            onAccent = Color(0xFF14121F),
            pillBg = Color(0xFFFBF6EA),
            pillBorder = Color(0xFF14121F),
            isDarkCanvas = false
        )
        PlayerSkinId.FULL_BLEED -> SkinSurfacePalette(
            bgTop = dynPrimary.copy(alpha = 0.65f),
            bgBottom = Color(0xFF07080D),
            textPrimary = Color.White,
            textMuted = Color.White.copy(alpha = 0.72f),
            accent = dynPrimary,
            secondary = dynSecondary,
            onAccent = dynOnPrimary,
            pillBg = Color(0xFF10121C).copy(alpha = 0.22f + 0.48f * opRatio),
            pillBorder = Color.White.copy(alpha = 0.28f),
            isDarkCanvas = true
        )
        PlayerSkinId.ARC_HALO -> SkinSurfacePalette(
            bgTop = Color(0xFF0D0B1A),
            bgBottom = Color(0xFF05050A),
            textPrimary = Color(0xFFF8FAFF),
            textMuted = Color(0xFFB4B9D4),
            accent = dynPrimary,
            secondary = dynSecondary,
            onAccent = dynOnPrimary,
            pillBg = Color(0xFF16182A).copy(alpha = 0.25f + 0.50f * opRatio),
            pillBorder = dynPrimary.copy(alpha = 0.48f),
            isDarkCanvas = true
        )
        PlayerSkinId.VINYL_ANALOG -> SkinSurfacePalette(
            bgTop = Color(0xFF1A140D), // Warm studio obsidian
            bgBottom = Color(0xFF090705),
            textPrimary = Color(0xFFFFF5E1),
            textMuted = Color(0xFFC2AF8E),
            accent = Color(0xFFE5C06E), // Brushed gold
            secondary = Color(0xFFB5893D),
            onAccent = Color(0xFF161006),
            pillBg = Color(0xFF211A11).copy(alpha = 0.34f + 0.50f * opRatio),
            pillBorder = Color(0x66E5C06E),
            isDarkCanvas = true
        )
    PlayerSkinId.EDITORIAL_MONO -> {
        val darkMono = c.isDark
        SkinSurfacePalette(
            bgTop = if (darkMono) Color(0xFF0A0A0B) else Color(0xFFF7F7F5),
            bgBottom = if (darkMono) Color(0xFF0A0A0B) else Color(0xFFF7F7F5),
            textPrimary = if (darkMono) Color(0xFFFAFAFA) else Color(0xFF0B0B0C),
            textMuted = if (darkMono) Color(0xFF9A9AA0) else Color(0xFF56565C),
            accent = if (darkMono) Color(0xFFFFFFFF) else Color(0xFF0B0B0C),
            secondary = if (darkMono) Color(0xFFB4B4BA) else Color(0xFF3E3E44),
            onAccent = if (darkMono) Color(0xFF0A0A0B) else Color(0xFFFFFFFF),
            pillBg = Color.Transparent,
            pillBorder = if (darkMono) Color(0x55FFFFFF) else Color(0x550B0B0C),
            isDarkCanvas = darkMono
        )
    }
    }
}

/**
 * Full-screen Backdrop Canvas tailored to each of the 6 Now Playing Player Skins.
 */
@Composable
fun SkinBackdropLayer(
    skin: PlayerSkinId,
    artworkPath: String?,
    skinPal: SkinSurfacePalette,
    auraPhase: Float,
    modifier: Modifier = Modifier
) {
    val optical = LocalOpticalGlassConfig.current
    Box(modifier = modifier.fillMaxSize()) {
        when (skin) {
            PlayerSkinId.CLASSIC_GLASS -> {
                // Blurred dynamic album art backdrop + frosted liquid gradient veil
                val context = LocalContext.current
                Box(modifier = Modifier.fillMaxSize().background(skinPal.bgBottom))
                if (!artworkPath.isNullOrBlank()) {
                    val model: Any = if (artworkPath.startsWith("http", ignoreCase = true)) {
                        artworkPath
                    } else {
                        File(artworkPath)
                    }
                    val req = remember(model, context) {
                        ImageRequest.Builder(context)
                            .data(model)
                            .transformations(ArtworkFramingEngine.BorderlessTransformation)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (skinPal.isDarkCanvas) 0.44f else 0.26f)
                            .tewwOpticalBlur(radiusDp = (optical.effectiveBlurDp * 1.35f).coerceIn(0f, 40f))
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    skinPal.bgTop,
                                    skinPal.bgBottom.copy(alpha = 0.84f),
                                    skinPal.bgBottom
                                )
                            )
                        )
                )
            }

            PlayerSkinId.POP_STICKER -> {
                // Neo-brutalist paper cream & lilac split canvas with subtle halftone dots
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFFFBF6EA), Color(0xFFEDE5FF), Color(0xFFDDD3FF))))
                        .drawBehind {
                            val step = 28.dp.toPx()
                            var y = step
                            while (y < size.height) {
                                var x = step
                                while (x < size.width) {
                                    drawCircle(
                                        color = Color(0x1214121F),
                                        radius = 1.3.dp.toPx(),
                                        center = Offset(x, y)
                                    )
                                    x += step
                                }
                                y += step
                            }
                        }
                )
            }

            PlayerSkinId.FULL_BLEED -> {
                // Edge-to-edge full-bleed album art fading into deep album-tinted gradient
                val context = LocalContext.current
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF07080D)))
                if (!artworkPath.isNullOrBlank()) {
                    val model: Any = if (artworkPath.startsWith("http", ignoreCase = true)) {
                        artworkPath
                    } else {
                        File(artworkPath)
                    }
                    val req = remember(model, context) {
                        ImageRequest.Builder(context)
                            .data(model)
                            .transformations(ArtworkFramingEngine.BorderlessTransformation)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(skinPal.accent, skinPal.secondary, Color(0xFF0A0B12))))
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.38f to skinPal.accent.copy(alpha = 0.22f),
                                0.62f to Color(0xCC090B12),
                                1.0f to Color(0xF807080D)
                            )
                        )
                )
            }

            PlayerSkinId.ARC_HALO -> {
                // Deep cosmos + dual luminous halo spotlights behind curved portrait frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(skinPal.bgTop, skinPal.bgBottom)))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(skinPal.accent.copy(alpha = 0.44f), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.26f),
                                    radius = size.maxDimension * 0.54f
                                ),
                                radius = size.maxDimension * 0.54f,
                                center = Offset(size.width * 0.5f, size.height * 0.26f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(skinPal.secondary.copy(alpha = 0.26f), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.78f),
                                    radius = size.maxDimension * 0.48f
                                ),
                                radius = size.maxDimension * 0.48f,
                                center = Offset(size.width * 0.5f, size.height * 0.78f)
                            )
                        }
                )
            }

            PlayerSkinId.VINYL_ANALOG -> {
                // Warm obsidian & brushed-gold studio spotlight
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF1B150D), Color(0xFF0E0A07), Color(0xFF070504))))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0x3AE5C06E), Color.Transparent),
                                    center = Offset(size.width * 0.52f, size.height * 0.24f),
                                    radius = size.maxDimension * 0.58f
                                ),
                                radius = size.maxDimension * 0.58f,
                                center = Offset(size.width * 0.52f, size.height * 0.24f)
                            )
                        }
                )
            }

            PlayerSkinId.EDITORIAL_MONO -> {
                // Razor-sharp matte gallery canvas
                Box(modifier = Modifier.fillMaxSize().background(skinPal.bgTop))
            }
        }
    }
}

/**
 * Artwork Stage renderer customized for each of the 6 Now Playing Player Skins.
 */
@Composable
fun SkinArtworkStage(
    skin: PlayerSkinId,
    song: SongEntity,
    isPlaying: Boolean,
    progressFraction: Float,
    classicGlassVinylMode: Boolean,
    skinPal: SkinSurfacePalette,
    onToggleClassicVinylMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow),
        label = "skinArtScale"
    )

    when (skin) {
        PlayerSkinId.CLASSIC_GLASS -> {
            Box(
                modifier = modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = classicGlassVinylMode,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.78f)))
                            .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.94f))
                    },
                    label = "classicVinylSleeveToggle"
                ) { showVinyl ->
                    if (showVinyl) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            VinylTurntablePlatter(
                                artworkPath = song.artworkPath,
                                hue = song.hue,
                                isPlaying = isPlaying,
                                progressFraction = progressFraction,
                                goldStudioLighting = false,
                                showPeekingSleeve = false,
                                accentColor = skinPal.accent,
                                modifier = Modifier.widthIn(max = 290.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(skinPal.pillBg)
                                    .border(1.dp, skinPal.pillBorder, CircleShape)
                                    .clickable(onClick = onToggleClassicVinylMode)
                                    .testTag("classic_glass_vinyl_toggle")
                                    .semantics { contentDescription = "Switch to Sleeve View" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = "Sleeve View",
                                    tint = skinPal.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        val cachedRatio = rememberArtworkAspectRatio(song.artworkPath)
                        var measuredRatio by remember(song.id, song.artworkPath) {
                            mutableStateOf<Float?>(null)
                        }
                        val rawRatio = (measuredRatio ?: cachedRatio).coerceIn(0.45f, 2.25f)
                        val animatedFrameRatio by animateFloatAsState(
                            targetValue = rawRatio.coerceIn(0.60f, 1.85f),
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "classicSleeveAspectRatio"
                        )
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val maxStageW = minOf(maxWidth, 316.dp)
                            val maxStageH = if (maxStageW < 240.dp) 210.dp else 308.dp
                            val targetW = minOf(maxStageW, maxStageH * animatedFrameRatio)
                            val targetH = targetW / animatedFrameRatio
                            val shadowColor = if (skinPal.isDarkCanvas) {
                                Color.Black.copy(alpha = 0.55f)
                            } else {
                                Color.Black.copy(alpha = 0.22f)
                            }

                            Box(
                                modifier = Modifier
                                    .size(width = targetW, height = targetH)
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    }
                                    .shadow(
                                        elevation = if (skinPal.isDarkCanvas) {
                                            if (isPlaying) 24.dp else 14.dp
                                        } else {
                                            if (isPlaying) 18.dp else 10.dp
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        ambientColor = shadowColor,
                                        spotColor = shadowColor
                                    )
                                    .clip(RoundedCornerShape(24.dp))
                                    .border(
                                        width = 1.dp,
                                        color = if (skinPal.isDarkCanvas) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(24.dp)
                                    )
                            ) {
                                if ((rawRatio < 0.60f || rawRatio > 1.85f) && !song.artworkPath.isNullOrBlank()) {
                                    CoverArtThumb(
                                        artworkPath = song.artworkPath,
                                        hue = song.hue,
                                        size = targetW,
                                        cornerRadius = 24.dp,
                                        contentScale = ContentScale.Crop,
                                        trimLetterbox = true,
                                        fillContainer = true,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(0.45f)
                                            .tewwOpticalBlur(radiusDp = 18f)
                                    )
                                }
                                CoverArtThumb(
                                    artworkPath = song.artworkPath,
                                    hue = song.hue,
                                    size = targetW,
                                    cornerRadius = 24.dp,
                                    contentScale = if (rawRatio in 0.60f..1.85f) ContentScale.Crop else ContentScale.Fit,
                                    trimLetterbox = true,
                                    fillContainer = true,
                                    onImageAspectRatio = { measuredRatio = it },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Subtle corner icon to toggle Vinyl Platter without adding extra clutter below art
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                        .clickable(onClick = onToggleClassicVinylMode)
                                        .testTag("classic_glass_vinyl_toggle")
                                        .semantics { contentDescription = "Switch to Vinyl Platter" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = "Vinyl Platter",
                                        tint = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        PlayerSkinId.POP_STICKER -> {
            PopStickerVinylArtwork(
                artworkPath = song.artworkPath,
                hue = song.hue,
                isPlaying = isPlaying,
                modifier = modifier
            )
        }

        PlayerSkinId.FULL_BLEED -> {
            // Full-bleed leaves breathing space at top so edge-to-edge album artwork shines unobstructed!
            Spacer(modifier = modifier.height(175.dp))
        }

        PlayerSkinId.ARC_HALO -> {
            // Curved portrait arch frame with luminous dual-ring halo
            val archShape = RoundedCornerShape(
                topStart = 160.dp,
                topEnd = 160.dp,
                bottomStart = 42.dp,
                bottomEnd = 42.dp
            )
            Box(
                modifier = modifier
                    .width(248.dp)
                    .height(276.dp)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .shadow(
                        elevation = 28.dp,
                        shape = archShape,
                        ambientColor = skinPal.accent.copy(alpha = 0.65f),
                        spotColor = skinPal.secondary.copy(alpha = 0.55f)
                    )
                    .clip(archShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.65f),
                                skinPal.accent,
                                skinPal.secondary.copy(alpha = 0.5f)
                            )
                        ),
                        shape = archShape
                    )
            ) {
                CoverArtThumb(
                    artworkPath = song.artworkPath,
                    hue = song.hue,
                    size = 276.dp,
                    cornerRadius = 42.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        PlayerSkinId.VINYL_ANALOG -> {
            VinylTurntablePlatter(
                artworkPath = song.artworkPath,
                hue = song.hue,
                isPlaying = isPlaying,
                progressFraction = progressFraction,
                goldStudioLighting = true,
                showPeekingSleeve = true,
                accentColor = skinPal.accent,
                modifier = modifier.widthIn(max = 330.dp)
            )
        }

        PlayerSkinId.EDITORIAL_MONO -> {
            // Swiss Gallery hairline-framed adaptive artwork with technical catalog index
            val cachedMonoRatio = rememberArtworkAspectRatio(song.artworkPath)
            var measuredMonoRatio by remember(song.id, song.artworkPath) {
                mutableStateOf<Float?>(null)
            }
            val unclampedMonoRatio = (measuredMonoRatio ?: cachedMonoRatio).coerceIn(0.45f, 2.25f)
            val monoRawRatio = unclampedMonoRatio.coerceIn(0.60f, 1.85f)
            val monoFrameRatio by animateFloatAsState(
                targetValue = monoRawRatio,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "editorialMonoRatio"
            )
            Column(
                modifier = modifier.widthIn(max = 304.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FIG. 01 / AUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = skinPal.textMuted
                    )
                    Text(
                        text = song.formatLabel.ifBlank { "HI-FI" },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = skinPal.textPrimary
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val maxStageW = minOf(maxWidth, 304.dp)
                    val maxStageH = if (maxStageW < 230.dp) 196.dp else 284.dp
                    val targetW = minOf(maxStageW, maxStageH * monoFrameRatio)
                    val targetH = targetW / monoFrameRatio
                    Box(
                        modifier = Modifier
                            .size(width = targetW, height = targetH)
                            .border(1.dp, skinPal.textPrimary.copy(alpha = 0.72f))
                            .padding(8.dp)
                    ) {
                        CoverArtThumb(
                            artworkPath = song.artworkPath,
                            hue = song.hue,
                            size = targetW,
                            cornerRadius = 0.dp,
                            contentScale = if (unclampedMonoRatio in 0.60f..1.85f) ContentScale.Crop else ContentScale.Fit,
                            trimLetterbox = true,
                            fillContainer = true,
                            onImageAspectRatio = { measuredMonoRatio = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3-Column Sideways / Landscape Studio Mode Layout:
 * - Column 1: Skin-coordinated Artwork / Turntable + Track Title (Dangrek for Khmer!) & Artist
 * - Column 2: Full Synced Lyrics Stage (all 5 animations + inline Khmer translation + floating ខ្មែរ pill)
 * - Column 3: Scrubber, Transport Controls, Quick Studio Tools & Queue Peek
 */
@Composable
fun SidewaysStudioPlayerLayout(
    song: SongEntity,
    playbackState: PlaybackUiState,
    skin: PlayerSkinId,
    skinPal: SkinSurfacePalette,
    classicGlassVinylMode: Boolean,
    sliderFraction: Float,
    shownPositionMs: Long,
    totalMs: Long,
    effectiveLyrics: String?,
    lyricsOffsetMs: Long,
    animationStyle: LyricsAnimationStyle,
    khmerFontOption: KhmerFontOption,
    reducedMotionPref: Boolean,
    inlineKhmerEnabled: Boolean,
    khmerTranslationState: KhmerTranslationUiState,
    isFetchingLyrics: Boolean,
    lyricsStatusMessage: String?,
    lyricsSourceLabel: String?,
    onToggleClassicVinylMode: () -> Unit,
    onToggleKhmerTranslate: () -> Unit,
    onRetryKhmerTranslate: () -> Unit,
    onAutoFetchLyrics: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onOpenSkinPicker: () -> Unit,
    onOpenEq: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSleep: () -> Unit,
    spectrumFrame: AudioSpectrumFrame = AudioSpectrumFrame(),
    visualizerEnabled: Boolean = true,
    onShareLyricPoster: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("sideways_studio_layout"),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // COLUMN 1: Artwork / Vinyl + Track Meta
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SkinArtworkStage(
                skin = skin,
                song = song,
                isPlaying = playbackState.isPlaying,
                progressFraction = sliderFraction,
                classicGlassVinylMode = classicGlassVinylMode,
                skinPal = skinPal,
                onToggleClassicVinylMode = onToggleClassicVinylMode,
                modifier = Modifier.widthIn(max = 210.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = song.title,
                style = titleStyleForText(song.title, MaterialTheme.typography.titleLarge),
                color = skinPal.textPrimary,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = skinPal.textMuted,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }

        // COLUMN 2: Full Synced Lyrics + Inline Khmer Translation
        Box(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
        ) {
            AnimatedSyncedLyricsStage(
                rawLyrics = effectiveLyrics,
                positionMs = playbackState.positionMs,
                lyricsOffsetMs = lyricsOffsetMs,
                skin = skin,
                animationStyle = animationStyle,
                khmerFontOption = khmerFontOption,
                reducedMotionPref = reducedMotionPref,
                inlineKhmerEnabled = inlineKhmerEnabled,
                khmerTranslationState = khmerTranslationState,
                accentColor = skinPal.accent,
                secondaryColor = skinPal.secondary,
                onAccentColor = skinPal.onAccent,
                primaryTextColor = skinPal.textPrimary,
                mutedTextColor = skinPal.textMuted,
                isFetchingLyrics = isFetchingLyrics,
                lyricsStatusMessage = lyricsStatusMessage,
                lyricsSourceLabel = lyricsSourceLabel,
                onToggleKhmerTranslate = onToggleKhmerTranslate,
                onRetryKhmerTranslate = onRetryKhmerTranslate,
                onAutoFetchLyrics = onAutoFetchLyrics,
                onOpenWebSearch = onOpenWebSearch,
                onSeekTo = onSeekTo,
                onShareLyricPoster = onShareLyricPoster
            )
        }

        // COLUMN 3: Controls, Scrubber, Tools & Live Queue Peek
        Column(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(skinPal.pillBg)
                .border(1.dp, skinPal.pillBorder, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = visualizerEnabled && playbackState.isPlaying,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                LiveSpectrumVisualizer(
                    spectrumFrame = spectrumFrame,
                    skin = skin,
                    primaryColor = skinPal.accent,
                    secondaryColor = skinPal.secondary,
                    reduceMotion = reducedMotionPref,
                    compact = true
                )
            }
            // Scrubber
            Slider(
                value = sliderFraction,
                onValueChange = onScrubFraction,
                onValueChangeFinished = { onScrubFinished(sliderFraction) },
                colors = SliderDefaults.colors(
                    thumbColor = skinPal.accent,
                    activeTrackColor = skinPal.accent,
                    inactiveTrackColor = skinPal.textPrimary.copy(alpha = 0.16f)
                ),
                modifier = Modifier.fillMaxWidth().height(26.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDurationMs(shownPositionMs), style = MaterialTheme.typography.labelSmall, color = skinPal.textMuted)
                Text(formatDurationMs(totalMs), style = MaterialTheme.typography.labelSmall, color = skinPal.textMuted)
            }

            // Transport
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onPrevious),
                    contentAlignment = Alignment.Center
                ) {
                    SkipPrevIcon(tint = skinPal.textPrimary, size = 22.dp)
                }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(skinPal.accent)
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    if (playbackState.isPlaying) {
                        PauseIcon(tint = skinPal.onAccent, size = 22.dp)
                    } else {
                        PlayIcon(tint = skinPal.onAccent, size = 22.dp)
                    }
                }
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    SkipNextIcon(tint = skinPal.textPrimary, size = 22.dp)
                }
            }

            // Studio tool pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioChip("Skins", skinPal, onOpenSkinPicker, Modifier.weight(1f))
                StudioChip("EQ", skinPal, onOpenEq, Modifier.weight(1f))
                StudioChip("Speed", skinPal, onOpenSpeed, Modifier.weight(1f))
                StudioChip("Sleep", skinPal, onOpenSleep, Modifier.weight(1f))
            }

            Text(
                text = "UP NEXT (${playbackState.queue.size})",
                style = MaterialTheme.typography.labelSmall,
                color = skinPal.textMuted
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(playbackState.queue) { idx, qSong ->
                    val current = idx == playbackState.currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (current) skinPal.accent.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { onSelectQueueIndex(idx) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoverArtThumb(
                            artworkPath = qSong.artworkPath,
                            hue = qSong.hue,
                            size = 30.dp,
                            cornerRadius = 8.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = qSong.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (current) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (current) skinPal.accent else skinPal.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = qSong.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = skinPal.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioChip(
    label: String,
    skinPal: SkinSurfacePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(skinPal.textPrimary.copy(alpha = 0.08f))
            .border(1.dp, skinPal.pillBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = skinPal.textPrimary,
            maxLines = 1
        )
    }
}
