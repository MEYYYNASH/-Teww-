package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    isPlaying: Boolean,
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

            // 5-Theme circular swatch card (.gcard + .swatches)
            item(key = "theme_card") {
                AurixGlassCard {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TewwTheme.entries.forEach { theme ->
                            val selected = preferences.theme == theme
                            val scale by animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1f,
                                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                                label = "swatchScale"
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTheme(theme) }
                                    .padding(vertical = 2.dp)
                                    .testTag("theme_option_${theme.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 56.dp)
                                        .aspectRatio(1f)
                                        .scale(scale)
                                        .then(
                                            if (selected) {
                                                Modifier
                                                    .border(2.dp, c.acc, CircleShape)
                                                    .padding(4.dp)
                                            } else {
                                                Modifier
                                                    .border(1.dp, c.glassBorder, CircleShape)
                                                    .padding(1.dp)
                                            }
                                        )
                                        .clip(CircleShape)
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawRect(
                                            brush = Brush.linearGradient(
                                                0.0f to Color(theme.swatchPrimaryHex),
                                                0.495f to Color(theme.swatchPrimaryHex),
                                                0.505f to Color(theme.swatchAccentHex),
                                                1.0f to Color(theme.swatchAccentHex),
                                                start = Offset.Zero,
                                                end = Offset(size.width, size.height)
                                            )
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = theme.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = if (selected) c.ink else c.mute,
                                    maxLines = 1
                                )
                            }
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
                        subtitle = "App colors follow the song that’s playing",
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
                        "Song colors: the whole app takes on the color of the playing song from its cover art",
                        "Media3 foreground service for lock-screen, Bluetooth & screen-off playback",
                        "Search tab with YouTube discovery, native link import, CSV & .m3u lists",
                        "5 signature themes: Vinyl, Midnight, Sunset, Forest, Orchid",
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
