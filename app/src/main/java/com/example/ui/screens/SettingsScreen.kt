package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.UserPreferences
import com.example.network.UpdateCheckResult
import com.example.ui.UpdateUiState
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.EditorialSwitch
import com.example.ui.components.TrashIcon
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.LocalTewwColors

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    trackCount: Int,
    storageBytes: Long,
    updateState: UpdateUiState,
    bottomContentPadding: Dp,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleSaveCopy: (Boolean) -> Unit,
    onRequestClearLibrary: () -> Unit,
    onReplaySplash: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val c = LocalTewwColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Local-first playback. Nothing is uploaded.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted
                )
            }
        }

        // Core toggles card: Dark mode + Save a copy
        item(key = "settings_preferences_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(28.dp))
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dark mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Switch between warm cream and charcoal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    EditorialSwitch(
                        checked = preferences.darkMode,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("settings_dark_mode_switch")
                    )
                }

                HorizontalDivider(color = c.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save a copy",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Keep audio downloaded from links in your library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    EditorialSwitch(
                        checked = preferences.saveCopyToLibrary,
                        onCheckedChange = onToggleSaveCopy,
                        modifier = Modifier.testTag("settings_save_copy_switch")
                    )
                }
            }
        }

        // Clear library row card
        item(key = "settings_clear_library_card") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(28.dp))
                    .clickable(onClick = onRequestClearLibrary)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .testTag("settings_clear_library_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clear library",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$trackCount ${if (trackCount == 1) "song" else "songs"} \u00B7 ${formatBytesReadable(storageBytes)} stored on device",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(c.softTint),
                    contentAlignment = Alignment.Center
                ) {
                    TrashIcon(tint = c.accent, size = 20.dp, contentDescription = "Clear library")
                }
            }
        }

        // Subtle About & Version card
        item(key = "settings_about_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(28.dp))
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TewwAnimatedLogoTile(
                        size = 44.dp,
                        drawProgress = 1f,
                        dotReveal = 1f,
                        continuousActive = true,
                        floatHero = true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TEWW Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.segmentedBg)
                                .border(1.dp, c.border, CircleShape)
                                .clickable(onClick = onReplaySplash)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_replay_splash_button")
                        ) {
                            Text(
                                text = "Splash",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.text
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.softTint)
                                .clickable(enabled = !updateState.isChecking, onClick = onCheckForUpdates)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("settings_check_updates_button")
                        ) {
                            Text(
                                text = if (updateState.isChecking) "Checking..." else "Updates",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent
                            )
                        }
                    }
                }

                when (val result = updateState.result) {
                    is UpdateCheckResult.UpToDate -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "You are on the latest version (${result.currentVersion}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }

                    is UpdateCheckResult.UpdateAvailable -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Version ${result.latestVersion} is available.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = c.text
                        )
                        if (result.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = result.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.accent)
                                .clickable { onOpenUrl(result.downloadUrl) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Download APK",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.onAccent
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            ArrowUpRightIcon(tint = c.onAccent, size = 16.dp)
                        }
                    }

                    is UpdateCheckResult.Error -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }

                    null -> Unit
                }
            }
        }
    }
}
