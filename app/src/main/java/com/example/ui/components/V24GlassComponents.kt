package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.ArtworkFramingEngine
import com.example.data.local.SongEntity
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.LocalOpticalGlassConfig
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.paletteForTheme
import com.example.ui.theme.tewwGlassSurface
import com.example.ui.theme.tewwOpticalBlur
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

enum class MoodSoundPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val speed: Float,
    val pitch: Float,
    val reverbPreset: Int
) {
    ORIGINAL("original", "Original", "1.0x clean", 1.0f, 1.0f, 0),
    SLOWED_REVERB("slowed_reverb", "Slowed + Reverb", "0.85x · Hall", 0.85f, 0.90f, 5),
    SUPER_SLOWED("super_slowed", "Super Slowed", "0.70x · Plate", 0.70f, 0.80f, 6),
    NIGHTCORE("nightcore", "Nightcore", "1.25x · Bright", 1.25f, 1.15f, 0),
    VOCAL_STUDY("vocal_study", "Vocal Study", "0.85x · Clear", 0.85f, 1.0f, 0)
}

/**
 * Interactive 5-Theme Glassmorphism Picker showing live frosted-glass preview cards
 * with each theme's ambient orbs, translucent card surface, and accent hue.
 */
@Composable
fun GlassThemePickerSection(
    selectedTheme: GlassThemeId,
    onSelectTheme: (GlassThemeId) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App Themes",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Text(
                    text = "${selectedTheme.displayName} · ${selectedTheme.subtitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.softTint)
                    .border(1.dp, c.accent.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${GlassThemeId.entries.size} THEMES",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassThemeId.entries.forEach { theme ->
                val pal = paletteForTheme(theme)
                val isSelected = theme == selectedTheme
                Column(
                    modifier = Modifier
                        .width(136.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.bg)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(pal.orbPrimary.copy(alpha = 0.55f), Color.Transparent),
                                    center = Offset(size.width * 0.22f, size.height * 0.24f),
                                    radius = size.maxDimension * 0.72f
                                ),
                                radius = size.maxDimension * 0.72f,
                                center = Offset(size.width * 0.22f, size.height * 0.24f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(pal.orbSecondary.copy(alpha = 0.45f), Color.Transparent),
                                    center = Offset(size.width * 0.85f, size.height * 0.80f),
                                    radius = size.maxDimension * 0.65f
                                ),
                                radius = size.maxDimension * 0.65f,
                                center = Offset(size.width * 0.85f, size.height * 0.80f)
                            )
                        }
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) pal.accent else pal.border,
                            shape = RoundedCornerShape(22.dp)
                        )
                        .clickable { onSelectTheme(theme) }
                        .padding(12.dp)
                        .testTag("glass_theme_${theme.id}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mini frosted-glass card mockup inside preview swatch
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        pal.cardOpaque.copy(alpha = if (pal.isDark) 0.76f else 0.88f),
                                        pal.cardOpaque.copy(alpha = if (pal.isDark) 0.54f else 0.70f)
                                    )
                                )
                            )
                            .border(1.dp, pal.glassHighlight, RoundedCornerShape(14.dp))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(pal.accent, pal.accentSecondary))
                                        )
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(pal.text.copy(alpha = 0.85f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(28.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(pal.muted.copy(alpha = 0.7f))
                                    )
                                }
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(pal.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected theme",
                                        tint = pal.onAccent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        Text(
                            text = theme.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (theme.isDark) "Dark Frost" else "Light Frost",
                            style = MaterialTheme.typography.labelSmall,
                            color = pal.muted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-player bottom sheet for granular Playback Speed (0.5x–2.0x), Pitch (0.75x–1.25x),
 * Crossfade duration (Off / 2s / 4s / 6s / 8s), and Gapless Playback.
 */
@Composable
fun PlaybackSpeedAndCrossfadeSheet(
    playbackSpeed: Float,
    playbackPitch: Float,
    crossfadeSeconds: Int,
    gaplessPlayback: Boolean,
    reverbPreset: Int = 0,
    onSelectSpeed: (Float) -> Unit,
    onSelectPitch: (Float) -> Unit,
    onSelectCrossfadeSeconds: (Int) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onApplyMoodPreset: (MoodSoundPreset) -> Unit = { preset ->
        onSelectSpeed(preset.speed)
        onSelectPitch(preset.pitch)
    },
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    val speedPresets = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val crossfadePresets = listOf(0, 2, 4, 6, 8)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss)
            .testTag("speed_crossfade_sheet"),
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
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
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
                    Column {
                        Text(
                            text = "Speed, Pitch & Crossfade",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "Live audio controls synced with background playback",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    if (playbackSpeed != 1.0f || playbackPitch != 1.0f || reverbPreset != 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.softTint)
                                .clickable {
                                    onApplyMoodPreset(MoodSoundPreset.ORIGINAL)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("speed_reset_button")
                        ) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.accent
                            )
                        }
                    }
                }

                // 1-Tap Mood Sound Lab Presets (Original, Slowed + Reverb, Super Slowed, Nightcore, Vocal Study)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MOOD SOUND LAB",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoodSoundPreset.entries.forEach { preset ->
                            val isSelected = kotlin.math.abs(playbackSpeed - preset.speed) < 0.03f &&
                                kotlin.math.abs(playbackPitch - preset.pitch) < 0.03f &&
                                (preset.reverbPreset == 0 || reverbPreset == preset.reverbPreset)
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (isSelected) c.softTint else c.segmentedBg.copy(alpha = 0.7f))
                                    .border(
                                        1.dp,
                                        if (isSelected) c.accent else c.border,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .clickable { onApplyMoodPreset(preset) }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                                    .testTag("mood_preset_${preset.id}"),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (isSelected) c.accent else c.text
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }

                // Playback Speed
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Playback Speed",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", playbackSpeed)}×",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.accent
                        )
                    }

                    Slider(
                        value = playbackSpeed,
                        onValueChange = { raw ->
                            val snapped = (raw * 20f).roundToInt() / 20f
                            onSelectSpeed(snapped.coerceIn(0.5f, 2.0f))
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier.testTag("speed_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        speedPresets.forEach { preset ->
                            val active = kotlin.math.abs(playbackSpeed - preset) < 0.03f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (active) c.accent else c.segmentedBg)
                                    .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                    .clickable { onSelectSpeed(preset) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${preset.toString().removeSuffix(".0")}×",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (active) c.onAccent else c.text
                                )
                            }
                        }
                    }
                }

                // Pitch Control
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Vocal / Tone Pitch",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", playbackPitch)}×",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.accentSecondary
                        )
                    }
                    Slider(
                        value = playbackPitch,
                        onValueChange = { raw ->
                            val snapped = (raw * 20f).roundToInt() / 20f
                            onSelectPitch(snapped.coerceIn(0.75f, 1.25f))
                        },
                        valueRange = 0.75f..1.25f,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accentSecondary,
                            activeTrackColor = c.accentSecondary,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier.testTag("pitch_slider")
                    )
                }

                HorizontalDivider(color = c.border, thickness = 1.dp)

                // Crossfade Duration
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Smooth Crossfade",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = if (crossfadeSeconds == 0) "Off" else "${crossfadeSeconds}s fade",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (crossfadeSeconds > 0) c.accent else c.muted
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        crossfadePresets.forEach { sec ->
                            val active = crossfadeSeconds == sec
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (active) c.accent else c.segmentedBg)
                                    .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                    .clickable { onSelectCrossfadeSeconds(sec) }
                                    .padding(vertical = 8.dp)
                                    .testTag("crossfade_chip_$sec"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (sec == 0) "Off" else "${sec}s",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (active) c.onAccent else c.text
                                )
                            }
                        }
                    }
                }

                // Gapless Playback Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.segmentedBg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .clickable { onToggleGapless(!gaplessPlayback) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gapless Playback",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "Zero silence gap between album and live tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    EditorialSwitch(
                        checked = gaplessPlayback,
                        onCheckedChange = onToggleGapless,
                        modifier = Modifier.testTag("player_gapless_switch")
                    )
                }
            }
        }
    }
}

/**
 * Full Audio Tag & Cover Art Editor Dialog supporting Title, Artist, Album, Year, Genre, BPM,
 * zero-permission Android Photo Picker cover art selection, and cover art URL pasting.
 */
@Composable
fun AudioTagAndArtworkEditorDialog(
    song: SongEntity,
    pendingArtworkPath: String?,
    onPickCoverPhoto: () -> Unit,
    onClearPendingArtwork: () -> Unit,
    onSave: (
        title: String,
        artist: String,
        album: String,
        year: String,
        genre: String,
        bpm: Int,
        artworkPath: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    var year by remember(song.id) { mutableStateOf(song.year) }
    var genre by remember(song.id) { mutableStateOf(song.genre) }
    var bpmText by remember(song.id) { mutableStateOf(if (song.bpm > 0) song.bpm.toString() else "") }
    var removedArtwork by remember(song.id) { mutableStateOf(false) }
    var customArtUrl by remember(song.id) { mutableStateOf("") }
    var showUrlField by remember(song.id) { mutableStateOf(false) }

    val effectiveArtworkPath = when {
        removedArtwork -> null
        pendingArtworkPath != null -> pendingArtworkPath
        customArtUrl.trim().startsWith("http://") || customArtUrl.trim().startsWith("https://") ->
            customArtUrl.trim()
        else -> song.artworkPath
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardOpaque,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Audio Tag & Cover Editor",
                style = MaterialTheme.typography.titleLarge,
                color = c.text
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cover art preview + zero-permission Photo Picker actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.bg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(20.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CoverArtThumb(
                        artworkPath = effectiveArtworkPath,
                        hue = song.hue,
                        size = 72.dp,
                        cornerRadius = 16.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(c.accent)
                                .clickable {
                                    removedArtwork = false
                                    onPickCoverPhoto()
                                }
                                .padding(vertical = 8.dp)
                                .testTag("tag_editor_pick_cover"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Choose Cover Photo",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.onAccent
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(c.segmentedBg)
                                    .clickable { showUrlField = !showUrlField }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Art URL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.text
                                )
                            }
                            if (effectiveArtworkPath != null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(c.segmentedBg)
                                        .clickable {
                                            removedArtwork = true
                                            customArtUrl = ""
                                            onClearPendingArtwork()
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.coral
                                    )
                                }
                            }
                        }
                    }
                }

                if (showUrlField) {
                    EditorialPillInput(
                        value = customArtUrl,
                        onValueChange = {
                            removedArtwork = false
                            customArtUrl = it
                        },
                        placeholder = "https://... cover image URL",
                        modifier = Modifier.testTag("tag_editor_art_url")
                    )
                }

                EditorialPillInput(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Track title",
                    modifier = Modifier.testTag("edit_meta_title")
                )
                EditorialPillInput(
                    value = artist,
                    onValueChange = { artist = it },
                    placeholder = "Artist",
                    modifier = Modifier.testTag("edit_meta_artist")
                )
                EditorialPillInput(
                    value = album,
                    onValueChange = { album = it },
                    placeholder = "Album",
                    modifier = Modifier.testTag("edit_meta_album")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorialPillInput(
                        value = year,
                        onValueChange = { year = it.filter { ch -> ch.isDigit() }.take(4) },
                        placeholder = "Year",
                        modifier = Modifier
                            .weight(0.32f)
                            .testTag("edit_meta_year")
                    )
                    EditorialPillInput(
                        value = genre,
                        onValueChange = { genre = it },
                        placeholder = "Genre",
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("edit_meta_genre")
                    )
                    EditorialPillInput(
                        value = bpmText,
                        onValueChange = { bpmText = it.filter { ch -> ch.isDigit() }.take(3) },
                        placeholder = "BPM",
                        modifier = Modifier
                            .weight(0.26f)
                            .testTag("edit_meta_bpm")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedBpm = bpmText.toIntOrNull()?.coerceIn(0, 300) ?: 0
                    onSave(title, artist, album, year, genre, parsedBpm, effectiveArtworkPath)
                },
                modifier = Modifier.testTag("edit_meta_save")
            ) {
                Text("Save Tags", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.muted)
            }
        }
    )
}

/**
 * Optical Liquid Glass & Pro Playback Behavior settings card:
 * Backdrop Blur (0-40dp), Glass Opacity (35%-98%), Performance Mode,
 * Auto-Play on Headset Connect, and Floating Mini-Lyrics Pill overlay.
 */
@Composable
fun OpticalGlassAndBehaviorSettingsCard(
    backdropBlurDp: Float,
    glassOpacity: Float,
    performanceModeEnabled: Boolean,
    autoPlayOnHeadsetConnect: Boolean,
    floatingMiniLyricsEnabled: Boolean,
    onChangeBackdropBlurDp: (Float) -> Unit,
    onChangeGlassOpacity: (Float) -> Unit,
    onTogglePerformanceMode: (Boolean) -> Unit,
    onToggleAutoPlayOnHeadsetConnect: (Boolean) -> Unit,
    onToggleFloatingMiniLyrics: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val opacityPercent = (glassOpacity.coerceIn(0.35f, 0.98f) * 100f).roundToInt()
    val blurValue = backdropBlurDp.coerceIn(0f, 40f).roundToInt()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .tewwGlassSurface(colors = c, shape = RoundedCornerShape(28.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Optical Liquid Glass",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text
                )
                Text(
                    text = "Refraction depth, opacity & 120Hz performance posture",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.softTint)
                    .border(1.dp, c.accent.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (performanceModeEnabled) "PERF" else "${blurValue}dp",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Backdrop Blur",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Text(
                    text = if (performanceModeEnabled) "Bypassed (Perf Mode)" else "${blurValue} dp",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (performanceModeEnabled) c.muted else c.accent
                )
            }
            Slider(
                value = backdropBlurDp.coerceIn(0f, 40f),
                onValueChange = { onChangeBackdropBlurDp(it.roundToInt().toFloat()) },
                valueRange = 0f..40f,
                enabled = !performanceModeEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.segmentedBg
                ),
                modifier = Modifier.testTag("optical_blur_slider")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Glass Opacity",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Text(
                    text = "$opacityPercent%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.accentSecondary
                )
            }
            Slider(
                value = glassOpacity.coerceIn(0.35f, 0.98f),
                onValueChange = { raw ->
                    val snapped = ((raw * 100f).roundToInt() / 100f).coerceIn(0.35f, 0.98f)
                    onChangeGlassOpacity(snapped)
                },
                valueRange = 0.35f..0.98f,
                colors = SliderDefaults.colors(
                    thumbColor = c.accentSecondary,
                    activeTrackColor = c.accentSecondary,
                    inactiveTrackColor = c.segmentedBg
                ),
                modifier = Modifier.testTag("optical_opacity_slider")
            )
        }

        HorizontalDivider(color = c.border, thickness = 1.dp)

        OpticalSwitchRow(
            title = "Performance Mode",
            subtitle = "Lower blur & beat visualizers for silky 120Hz speed and battery",
            checked = performanceModeEnabled,
            onCheckedChange = onTogglePerformanceMode,
            tag = "settings_performance_mode_switch"
        )
        HorizontalDivider(color = c.border, thickness = 1.dp)
        OpticalSwitchRow(
            title = "Auto-Play on Headset Connect",
            subtitle = "Resume music automatically when Bluetooth or wired headphones attach",
            checked = autoPlayOnHeadsetConnect,
            onCheckedChange = onToggleAutoPlayOnHeadsetConnect,
            tag = "settings_headset_autoplay_switch"
        )
        HorizontalDivider(color = c.border, thickness = 1.dp)
        OpticalSwitchRow(
            title = "Floating Mini-Lyrics Pill",
            subtitle = "Show a draggable synced lyric overlay while browsing Home or Library",
            checked = floatingMiniLyricsEnabled,
            onCheckedChange = onToggleFloatingMiniLyrics,
            tag = "settings_floating_lyrics_switch"
        )
    }
}

@Composable
private fun OpticalSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        EditorialSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

/**
 * Interactive In-Player Optical Liquid Glass Sheet with live Blur Radius (0-40dp),
 * Glass Opacity (35%-98%), quick refraction presets, Performance Mode, and live miniature control preview.
 */
@Composable
fun OpticalGlassPlaybackControlsSheet(
    songTitle: String,
    songArtist: String,
    artworkPath: String?,
    accentColor: Color,
    secondaryColor: Color,
    backdropBlurDp: Float,
    glassOpacity: Float,
    performanceModeEnabled: Boolean,
    onChangeBackdropBlurDp: (Float) -> Unit,
    onChangeGlassOpacity: (Float) -> Unit,
    onTogglePerformanceMode: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val optical = LocalOpticalGlassConfig.current
    BackHandler(onBack = onDismiss)

    val blurInt = backdropBlurDp.coerceIn(0f, 40f).roundToInt()
    val opacityPercent = (glassOpacity.coerceIn(0.35f, 0.98f) * 100f).roundToInt()
    val previewAlpha = optical.controlSurfaceAlpha(c.isDark, strong = false)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(onClick = onDismiss)
            .testTag("optical_glass_playback_sheet"),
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
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.glassHighlight)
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
                            text = "Optical Liquid Glass",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "Customize playback deck blur, frost opacity & specular edge",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.softTint)
                            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (performanceModeEnabled) "120Hz PERF" else "${blurInt}dp · ${opacityPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }

                // Live Miniature Liquid Glass Playback Control Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accentColor.copy(alpha = 0.55f),
                                    secondaryColor.copy(alpha = 0.45f),
                                    c.bg
                                )
                            )
                        )
                ) {
                    if (!artworkPath.isNullOrBlank()) {
                        val context = LocalContext.current
                        val artModel: Any = if (artworkPath.startsWith("http", ignoreCase = true)) {
                            artworkPath
                        } else {
                            File(artworkPath)
                        }
                        val req = remember(artModel, context) {
                            ImageRequest.Builder(context)
                                .data(artModel)
                                .transformations(ArtworkFramingEngine.BorderlessTransformation)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.68f)
                                .tewwOpticalBlur(radiusDp = optical.effectiveBlurDp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(c.cardOpaque.copy(alpha = previewAlpha))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (c.isDark) 0.10f else 0.22f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = optical.specularRimAlpha),
                                        accentColor.copy(alpha = 0.40f),
                                        c.border
                                    )
                                ),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(accentColor, secondaryColor))),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayIcon(tint = c.onAccent, size = 16.dp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = songTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$songArtist · Live Glass Preview",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Quick Refraction Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        Triple("Crystal", 32f, 0.44f),
                        Triple("Liquid", 18f, 0.72f),
                        Triple("Deep Frost", 40f, 0.88f),
                        Triple("Minimal Solid", 0f, 0.94f)
                    )
                    presets.forEach { (label, blurPreset, opPreset) ->
                        val active = !performanceModeEnabled &&
                            kotlin.math.abs(backdropBlurDp - blurPreset) < 2f &&
                            kotlin.math.abs(glassOpacity - opPreset) < 0.04f
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) accentColor else c.segmentedBg)
                                .border(1.dp, if (active) accentColor else c.border, CircleShape)
                                .clickable {
                                    if (performanceModeEnabled) onTogglePerformanceMode(false)
                                    onChangeBackdropBlurDp(blurPreset)
                                    onChangeGlassOpacity(opPreset)
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                                .testTag("glass_preset_${label.lowercase().replace(' ', '_')}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }

                // Blur Radius Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Blur Radius",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = if (performanceModeEnabled) "0 dp (Perf Mode)" else "$blurInt dp",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (performanceModeEnabled) c.muted else accentColor
                        )
                    }
                    Slider(
                        value = backdropBlurDp.coerceIn(0f, 40f),
                        onValueChange = { onChangeBackdropBlurDp(it.roundToInt().toFloat()) },
                        valueRange = 0f..40f,
                        enabled = !performanceModeEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier.testTag("player_optical_blur_slider")
                    )
                }

                // Glass Opacity Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Glass Opacity",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "$opacityPercent%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = secondaryColor
                        )
                    }
                    Slider(
                        value = glassOpacity.coerceIn(0.35f, 0.98f),
                        onValueChange = { raw ->
                            val snapped = ((raw * 100f).roundToInt() / 100f).coerceIn(0.35f, 0.98f)
                            onChangeGlassOpacity(snapped)
                        },
                        valueRange = 0.35f..0.98f,
                        colors = SliderDefaults.colors(
                            thumbColor = secondaryColor,
                            activeTrackColor = secondaryColor,
                            inactiveTrackColor = c.segmentedBg
                        ),
                        modifier = Modifier.testTag("player_optical_opacity_slider")
                    )
                }

                OpticalSwitchRow(
                    title = "120Hz Performance Mode",
                    subtitle = "Disables heavy blur shaders for maximum frame rate & battery",
                    checked = performanceModeEnabled,
                    onCheckedChange = onTogglePerformanceMode,
                    tag = "player_optical_perf_switch"
                )

                EditorialPrimaryButton(
                    text = "Done",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
