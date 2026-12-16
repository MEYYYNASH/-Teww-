package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserPreferences
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.khmerSafeTextStyle
import com.example.ui.theme.tewwGlassSurface
import com.example.ui.theme.tewwSpringLayout
import java.util.Locale

/**
 * Interactive Now Playing Skin Picker Sheet with live mini-previews of all 6 Player Skins,
 * quick App Theme switcher (Light / Dark / AMOLED / Dynamic Art), and the
 * "Sync full app theme & Ambient Glow" switch.
 */
@Composable
fun SkinPickerBottomSheet(
    selectedSkin: PlayerSkinId,
    selectedAppTheme: GlassThemeId,
    syncAppThemeWithAlbumArt: Boolean,
    primaryGlow: Color,
    secondaryGlow: Color,
    onSelectSkin: (PlayerSkinId) -> Unit,
    onSelectAppTheme: (GlassThemeId) -> Unit,
    onToggleSyncAppTheme: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    val coreModes = remember {
        listOf(
            GlassThemeId.ARCTIC to "Light",
            GlassThemeId.MIDNIGHT to "Dark",
            GlassThemeId.AMOLED to "AMOLED",
            GlassThemeId.DYNAMIC_ART to "Dynamic Art"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .clickable(onClick = onDismiss)
            .testTag("skin_picker_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Player Skins & Theme",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "6 live studio skins + Material You album glow",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.softTint)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "6 SKINS",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accent
                        )
                    }
                }

                // Quick App Theme Switcher (Light / Dark / AMOLED / Dynamic Art)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    coreModes.forEach { (themeId, label) ->
                        val active = selectedAppTheme == themeId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) c.accent else c.segmentedBg)
                                .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                .clickable { onSelectAppTheme(themeId) }
                                .padding(vertical = 9.dp)
                                .testTag("skin_sheet_theme_${themeId.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Sync Full App Theme & Ambient Glow switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.segmentedBg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(20.dp))
                        .clickable { onToggleSyncAppTheme(!syncAppThemeWithAlbumArt) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sync full app theme & Ambient Glow",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "Extract palette colors from playing album art across the whole app",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    EditorialSwitch(
                        checked = syncAppThemeWithAlbumArt,
                        onCheckedChange = onToggleSyncAppTheme,
                        modifier = Modifier.testTag("skin_sync_app_theme_switch")
                    )
                }

                // 2-column grid of all 6 Live Mini-Preview Skin Cards
                val pairs = remember { PlayerSkinId.entries.chunked(2) }
                pairs.forEach { rowSkins ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowSkins.forEach { skin ->
                            SkinMiniPreviewCard(
                                skin = skin,
                                isSelected = skin == selectedSkin,
                                primaryGlow = primaryGlow,
                                secondaryGlow = secondaryGlow,
                                onClick = { onSelectSkin(skin) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinMiniPreviewCard(
    skin: PlayerSkinId,
    isSelected: Boolean,
    primaryGlow: Color,
    secondaryGlow: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (isSelected) c.softTint else c.segmentedBg.copy(alpha = 0.55f))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) c.accent else c.border,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("player_skin_card_${skin.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Live visual mini-preview tailored to each of the 6 skins
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(15.dp))
        ) {
            SkinMiniArtworkCanvas(
                skin = skin,
                primaryGlow = primaryGlow,
                secondaryGlow = secondaryGlow,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = skin.badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color.White
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(c.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected skin",
                        tint = c.onAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = skin.displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = skin.tagline,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = c.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SkinMiniArtworkCanvas(
    skin: PlayerSkinId,
    primaryGlow: Color,
    secondaryGlow: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (skin) {
            PlayerSkinId.CLASSIC_GLASS -> {
                drawRect(Brush.linearGradient(listOf(primaryGlow.copy(alpha = 0.85f), secondaryGlow.copy(alpha = 0.65f), Color(0xFF0E1120))))
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(w * 0.28f, h * 0.14f),
                    size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.44f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(w * 0.14f, h * 0.68f),
                    size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.19f),
                    cornerRadius = CornerRadius(24f, 24f)
                )
            }
            PlayerSkinId.POP_STICKER -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFFBF6EA), Color(0xFFDDD3FF))))
                // Peeking black vinyl
                drawCircle(color = Color(0xFF14121F), radius = h * 0.24f, center = Offset(w * 0.64f, h * 0.38f))
                drawCircle(color = Color(0xFFD8FF48), radius = h * 0.08f, center = Offset(w * 0.64f, h * 0.38f))
                // Offset shadow + sleeve
                drawRoundRect(Color(0xFF14121F), Offset(w * 0.25f + 4f, h * 0.15f + 4f), androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.44f), CornerRadius(8f, 8f))
                drawRoundRect(primaryGlow, Offset(w * 0.25f, h * 0.15f), androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.44f), CornerRadius(8f, 8f))
                // Neon-lime lyric sticker
                drawRoundRect(Color(0xFFD8FF48), Offset(w * 0.16f, h * 0.68f), androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.20f), CornerRadius(10f, 10f))
                drawRoundRect(Color(0xFF14121F), Offset(w * 0.16f, h * 0.68f), androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.20f), CornerRadius(10f, 10f), style = Stroke(2.5f))
            }
            PlayerSkinId.FULL_BLEED -> {
                drawRect(Brush.verticalGradient(listOf(primaryGlow, secondaryGlow.copy(alpha = 0.85f), Color(0xFF0A0B10))))
                drawCircle(Color.White.copy(alpha = 0.24f), radius = h * 0.34f, center = Offset(w * 0.5f, h * 0.32f))
                drawLine(Color.White, Offset(w * 0.24f, h * 0.72f), Offset(w * 0.76f, h * 0.72f), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.5f), Offset(w * 0.34f, h * 0.84f), Offset(w * 0.66f, h * 0.84f), strokeWidth = 4f, cap = StrokeCap.Round)
            }
            PlayerSkinId.ARC_HALO -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF121024), primaryGlow.copy(alpha = 0.45f), Color(0xFF090910))))
                // Curved arch frame
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(primaryGlow, secondaryGlow)),
                    topLeft = Offset(w * 0.32f, h * 0.12f),
                    size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.48f),
                    cornerRadius = CornerRadius(44f, 44f)
                )
                // Concave Bezier arc scrubber
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.70f)
                    quadraticTo(w * 0.5f, h * 0.96f, w * 0.84f, h * 0.70f)
                }
                drawPath(p, Color.White.copy(alpha = 0.35f), style = Stroke(4f, cap = StrokeCap.Round))
                drawCircle(Color.White, radius = 5f, center = Offset(w * 0.5f, h * 0.83f))
            }
            PlayerSkinId.VINYL_ANALOG -> {
                drawRect(Brush.radialGradient(listOf(Color(0xFF2C2012), Color(0xFF0C0906))))
                drawCircle(Color(0xFF08080A), radius = h * 0.36f, center = Offset(w * 0.52f, h * 0.52f))
                drawCircle(Color(0xFFE5C06E), radius = h * 0.36f, center = Offset(w * 0.52f, h * 0.52f), style = Stroke(2.5f))
                drawCircle(primaryGlow, radius = h * 0.14f, center = Offset(w * 0.52f, h * 0.52f))
                // Gold tonearm
                drawLine(Color(0xFFE5C06E), Offset(w * 0.84f, h * 0.20f), Offset(w * 0.68f, h * 0.62f), strokeWidth = 3.5f, cap = StrokeCap.Round)
            }
            PlayerSkinId.EDITORIAL_MONO -> {
                drawRect(Color(0xFF0D0D0F))
                drawRect(Color.White, Offset(w * 0.30f, h * 0.14f), androidx.compose.ui.geometry.Size(w * 0.40f, h * 0.44f), style = Stroke(2f))
                drawRect(Color.White.copy(alpha = 0.14f), Offset(w * 0.34f, h * 0.18f), androidx.compose.ui.geometry.Size(w * 0.32f, h * 0.36f))
                drawLine(Color.White, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.82f, h * 0.72f), strokeWidth = 2f)
                drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.18f, h * 0.82f), Offset(w * 0.56f, h * 0.82f), strokeWidth = 2f)
            }
        }
    }
}

/**
 * Settings > Lyrics Studio Card inside ProfileScreen featuring:
 * - Global "Inline Khmer Lyrics Translation" switch (synced with floating ខ្មែរ pill)
 * - Auto-Fetch Synced Lyrics toggle
 * - 5 Selectable Synced Lyrics Animation Styles (Slide Up, Blur Fade, Karaoke Fill, Typewriter, Pop Zoom)
 * - Khmer Lyrics Font Picker (Kantumruy Pro, Noto Sans Khmer, Koulen, Dangrek) with live subscript preview
 * - Manual Lyrics Timing Offset adjuster & Reduced Motion toggle
 */
@Composable
fun LyricsStudioSettingsCard(
    preferences: UserPreferences,
    onToggleAutoFetchLyrics: (Boolean) -> Unit,
    onToggleInlineKhmer: (Boolean) -> Unit,
    onSelectAnimationStyle: (LyricsAnimationStyle) -> Unit,
    onSelectKhmerFont: (KhmerFontOption) -> Unit,
    onAdjustLyricsOffsetMs: (Long) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
            .tewwSpringLayout()
            .testTag("settings_lyrics_card")
    ) {
        // Global Inline Khmer Lyrics Translation Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleInlineKhmer(!preferences.inlineKhmerTranslation) }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Inline Khmer Lyrics Translation",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Auto-translate 130+ languages into Khmer (ខ្មែរ) underneath each lyric line · Zero API key",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            EditorialSwitch(
                checked = preferences.inlineKhmerTranslation,
                onCheckedChange = onToggleInlineKhmer,
                modifier = Modifier.testTag("settings_inline_khmer_switch")
            )
        }

        HorizontalDivider(color = c.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 20.dp))

        // Auto-Fetch Synced Lyrics Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleAutoFetchLyrics(!preferences.autoFetchLyrics) }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-Fetch Synced Lyrics",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Load timestamped LRC lyrics automatically from LRCLIB, NetEase & Lyrics.ovh",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            EditorialSwitch(
                checked = preferences.autoFetchLyrics,
                onCheckedChange = onToggleAutoFetchLyrics,
                modifier = Modifier.testTag("settings_auto_lyrics_switch")
            )
        }

        HorizontalDivider(color = c.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 20.dp))

        // 5 Synced Lyrics Animation Styles
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lyrics Animation Style",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Text(
                    text = preferences.lyricsAnimationStyle.displayName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.accent
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LyricsAnimationStyle.entries.forEach { style ->
                    val active = preferences.lyricsAnimationStyle == style
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (active) c.softTint else c.segmentedBg.copy(alpha = 0.62f))
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) c.accent else c.border,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectAnimationStyle(style) }
                            .padding(12.dp)
                            .testTag("lyrics_anim_${style.id}"),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = style.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (active) c.accent else c.text,
                            maxLines = 1
                        )
                        Text(
                            text = style.description,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            color = c.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = c.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 20.dp))

        // Khmer Lyrics Font Picker with Live Subscript Preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Khmer Lyrics Font (ពុម្ពអក្សរខ្មែរ)",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Text(
                    text = preferences.khmerFontOption.displayName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.accent
                )
            }

            // Live Khmer preview box proving zero vertical clipping of ជើងអក្សរ & diacritics
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.bg.copy(alpha = 0.55f))
                    .border(1.dp, c.border, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "សុំឱបអូនលើកចុងក្រោយ · ចម្រៀងពីរោះណាស់",
                    style = khmerSafeTextStyle(
                        fontOption = preferences.khmerFontOption,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = c.text
                )
                Text(
                    text = "ពេលដែលមានភ្លៀងធ្លាក់ ចិត្តនឹកអតីតកាល ជើងអក្សរខ្មែរច្បាស់ស្អាត",
                    style = khmerSafeTextStyle(
                        fontOption = preferences.khmerFontOption,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = c.accent
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KhmerFontOption.entries.forEach { option ->
                    val active = preferences.khmerFontOption == option
                    Column(
                        modifier = Modifier
                            .width(136.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (active) c.softTint else c.segmentedBg.copy(alpha = 0.62f))
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) c.accent else c.border,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectKhmerFont(option) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("khmer_font_${option.id}"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = option.khmerName,
                            style = khmerSafeTextStyle(
                                fontOption = option,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (active) c.accent else c.text,
                            maxLines = 1
                        )
                        Text(
                            text = option.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = c.text,
                            maxLines = 1
                        )
                        Text(
                            text = option.styleNote,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = c.muted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = c.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 20.dp))

        // Manual Lyrics Timing Offset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lyrics Timing Offset",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                val formatted = String.format(Locale.US, "%+.2fs", preferences.lyricsOffsetMs / 1000f)
                Text(
                    text = if (preferences.lyricsOffsetMs == 0L) "Synced (0.00s)" else "Manual shift: $formatted",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (preferences.lyricsOffsetMs != 0L) c.accent else c.muted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OffsetStepChip("-0.25s") { onAdjustLyricsOffsetMs(preferences.lyricsOffsetMs - 250L) }
                if (preferences.lyricsOffsetMs != 0L) {
                    OffsetStepChip("0s") { onAdjustLyricsOffsetMs(0L) }
                }
                OffsetStepChip("+0.25s") { onAdjustLyricsOffsetMs(preferences.lyricsOffsetMs + 250L) }
            }
        }

        HorizontalDivider(color = c.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 20.dp))

        // Reduced Motion Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleReducedMotion(!preferences.reducedMotion) }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Reduced Motion for Lyrics",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Gentle fade transitions without bouncy zoom or blur",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            EditorialSwitch(
                checked = preferences.reducedMotion,
                onCheckedChange = onToggleReducedMotion,
                modifier = Modifier.testTag("settings_reduced_motion_switch")
            )
        }
    }
}

@Composable
private fun OffsetStepChip(
    label: String,
    onClick: () -> Unit
) {
    val c = LocalTewwColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(c.segmentedBg)
            .border(1.dp, c.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = c.text
        )
    }
}
