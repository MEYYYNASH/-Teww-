package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.AppConfig
import com.example.BuildConfig
import com.example.data.TewwTheme
import com.example.data.UserPreferences
import com.example.network.UpdateCheckResult
import com.example.ui.UpdateUiState
import com.example.ui.components.AurixGlassCard
import com.example.ui.components.AurixToggleSwitch
import com.example.ui.components.VinylDiscCanvas
import com.example.ui.components.formatFileSize
import com.example.ui.components.rememberVinylSpinAngle
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.paletteForTheme

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    isPlaying: Boolean,
    hasActiveSong: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    trackCount: Int,
    likedCount: Int,
    storageBytes: Long,
    updateState: UpdateUiState,
    needsNotificationPermission: Boolean,
    bottomContentPadding: Dp,
    onSelectTheme: (TewwTheme) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleSongColors: (Boolean) -> Unit,
    onToggleAmbientGlow: (Boolean) -> Unit,
    onGlassBlurChange: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleKeepAwake: (Boolean) -> Unit,
    onClearLikes: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val spin = rememberVinylSpinAngle(isPlaying && preferences.animationsEnabled)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "settings_top") {
                Column {
                    Text(
                        text = "Make it yours",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                        color = c.ink
                    )
                }
            }

            // Live Mini-UI Theme Showcase Card
            item(key = "theme_card") {
                AurixGlassCard(contentPadding = 0.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                color = c.ink
                            )
                            Text(
                                text = "${preferences.theme.displayName} · ${if (preferences.theme.isLightSurface) "Light paper" else "Dark studio"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.mute
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = c.acc.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, c.acc.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = if (preferences.theme.isLightSurface) "Light" else "Dark",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.acc,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Show an honest banner when Song colors is actively tinting the base theme
                    AnimatedVisibility(visible = preferences.songColorsEnabled && hasActiveSong) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.acc.copy(alpha = 0.12f))
                                .border(1.dp, c.acc.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Song colors is tinting this theme from the current track.",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Use pure",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.acc,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleSongColors(false) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = TewwTheme.entries, key = { it.id }) { theme ->
                            ThemePreviewCard(
                                theme = theme,
                                isSelected = preferences.theme == theme,
                                onClick = { onSelectTheme(theme) }
                            )
                        }
                    }
                }
            }

            // Look and motion card
            item(key = "look_motion_card") {
                AurixGlassCard {
                    Text(
                        text = "Look and motion",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Animations",
                        subtitle = "Disc spin, transitions and entrances",
                        checked = preferences.animationsEnabled,
                        onCheckedChange = onToggleAnimations,
                        testTag = "toggle_animations"
                    )
                    SettingsToggleRow(
                        title = "Song colors",
                        subtitle = "Blend the playing song’s cover hue into your theme",
                        checked = preferences.songColorsEnabled,
                        onCheckedChange = onToggleSongColors,
                        testTag = "toggle_song_colors"
                    )
                    SettingsToggleRow(
                        title = "Ambient glow",
                        subtitle = "Soft moving color behind the glass",
                        checked = preferences.ambientGlowEnabled,
                        onCheckedChange = onToggleAmbientGlow,
                        testTag = "toggle_ambient_glow"
                    )
                    HorizontalDivider(color = c.line)
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            text = "Glass blur",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                        Text(
                            text = "How frosted the panels look",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute
                        )
                        Slider(
                            value = preferences.glassBlurAmount.toFloat(),
                            onValueChange = { onGlassBlurChange(it.toInt()) },
                            valueRange = 0f..40f,
                            colors = SliderDefaults.colors(
                                thumbColor = c.acc,
                                activeTrackColor = c.acc,
                                inactiveTrackColor = c.line
                            ),
                            modifier = Modifier.testTag("glass_blur_slider")
                        )
                    }
                }
            }

            // Playback card
            item(key = "playback_card") {
                AurixGlassCard {
                    Text(
                        text = "Playback",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Shuffle",
                        subtitle = "Play songs in random order",
                        checked = shuffleEnabled,
                        onCheckedChange = { onToggleShuffle() },
                        testTag = "settings_shuffle_toggle"
                    )
                    SettingsToggleRow(
                        title = "Repeat one",
                        subtitle = "Loop the current song",
                        checked = repeatMode == Player.REPEAT_MODE_ONE,
                        onCheckedChange = { onCycleRepeat() },
                        testTag = "settings_repeat_toggle"
                    )
                    SettingsToggleRow(
                        title = "Keep screen awake",
                        subtitle = "Only while Now Playing is open",
                        checked = preferences.keepScreenAwakeInPlayer,
                        onCheckedChange = onToggleKeepAwake,
                        testTag = "keep_awake_switch"
                    )
                    if (needsNotificationPermission) {
                        HorizontalDivider(color = c.line)
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(99.dp),
                            color = c.acc,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enable_notifications_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Enable playback notifications",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = c.onAcc
                                )
                            }
                        }
                    }
                }
            }

            // Your data card
            item(key = "data_card") {
                AurixGlassCard {
                    Text(
                        text = "Your data",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = c.line)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Liked songs",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                            Text(
                                text = "$likedCount saved on this device",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.mute
                            )
                        }
                        Surface(
                            onClick = onClearLikes,
                            shape = RoundedCornerShape(99.dp),
                            color = c.acc,
                            modifier = Modifier.testTag("clear_likes_button")
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = c.onAcc,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = c.line)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Offline library",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                            Text(
                                text = "$trackCount audio files stored privately",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.mute
                            )
                        }
                        Text(
                            text = formatFileSize(storageBytes),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.acc
                        )
                    }
                }
            }

            // Real GitHub Releases Update Card (.gcard.upd)
            item(key = "update_card") {
                AurixGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VinylDiscCanvas(
                            hue = 215f,
                            rotationDegrees = spin,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TEWW ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                color = c.ink,
                                modifier = Modifier.testTag("settings_version_value")
                            )
                            val statusText = when (val res = updateState.result) {
                                null -> if (updateState.isChecking) "Looking for a new version" else "Repo: ${AppConfig.GITHUB_REPO}"
                                is UpdateCheckResult.UpToDate -> "You’re on the latest version"
                                is UpdateCheckResult.UpdateAvailable -> "New release v${res.latestVersion} available"
                                is UpdateCheckResult.Error -> res.message
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.mute
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val isUpToDate = updateState.result is UpdateCheckResult.UpToDate
                    Surface(
                        onClick = onCheckForUpdates,
                        enabled = !updateState.isChecking,
                        shape = RoundedCornerShape(99.dp),
                        color = if (isUpToDate) c.line else c.acc,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_updates_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    updateState.isChecking -> "Checking…"
                                    isUpToDate -> "Up to date"
                                    else -> "Check for updates"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isUpToDate) c.ink else c.onAcc
                            )
                        }
                    }

                    val available = updateState.result as? UpdateCheckResult.UpdateAvailable
                    if (available != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = available.releaseNotes.take(400),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            onClick = { onOpenUrl(available.downloadUrl) },
                            shape = RoundedCornerShape(99.dp),
                            color = c.acc,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_release_apk_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = c.onAcc,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Open APK Release",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = c.onAcc
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = c.line)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "What’s new in ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    listOf(
                        "Live theme preview studio for Vinyl, Midnight, Sunset, Forest & Orchid",
                        "Song colors blend harmoniously with your selected theme",
                        "Media3 foreground service for lock-screen, Bluetooth & screen-off playback",
                        "Search tab with YouTube discovery, native link import, CSV & .m3u lists",
                        "Draggable frosted glass nav bar and spinning vinyl turntable player"
                    ).forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Miniature live UI preview card showing each theme's real background, glowing orbs,
 * glass hero card, peeking vinyl disc, ink bars, and accent pill.
 */
@Composable
private fun ThemePreviewCard(
    theme: TewwTheme,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val palette = remember(theme) { paletteForTheme(theme) }
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "themeCardScale"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = palette.bg,
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.dp,
            color = if (isSelected) palette.acc else palette.line
        ),
        modifier = Modifier
            .width(126.dp)
            .height(152.dp)
            .scale(scale)
            .testTag("theme_option_${theme.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Miniature ambient glow orbs matching this theme
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.orb1.copy(alpha = 0.60f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.width * 0.70f
                    ),
                    radius = size.width * 0.70f,
                    center = Offset(size.width * 0.15f, size.height * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.orb2.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.52f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.90f, size.height * 0.52f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Mini header row + active check badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TEWW",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.ink
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(palette.acc),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = palette.onAcc,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette.acc)
                        )
                    }
                }

                // Miniature frosted hero card with peeking vinyl disc
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.glass,
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Tiny peeking black vinyl disc
                        Canvas(
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.CenterEnd)
                                .offset(x = 16.dp)
                        ) {
                            val r = size.minDimension / 2f
                            drawCircle(color = Color(0xFF15110D), radius = r)
                            drawCircle(color = palette.acc, radius = r * 0.34f)
                            drawCircle(color = palette.paper, radius = r * 0.09f)
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.ink)
                            )
                            Box(
                                modifier = Modifier
                                    .width(32.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(palette.mute)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .width(30.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(palette.acc)
                            )
                        }
                    }
                }

                // Theme label + light/dark indicator
                Column {
                    Text(
                        text = theme.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = palette.ink,
                        maxLines = 1
                    )
                    Text(
                        text = if (theme.isLightSurface) "Light" else "Dark",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mute
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val c = LocalTewwColors.current
    HorizontalDivider(color = c.line)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = c.ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.mute
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AurixToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
