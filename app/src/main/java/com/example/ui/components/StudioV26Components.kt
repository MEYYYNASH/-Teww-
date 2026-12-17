package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyMix
import com.example.data.DuplicateGroup
import com.example.data.ListeningWrappedSummary
import com.example.data.local.SongEntity
import com.example.playback.AudioSpectrumFrame
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.khmerSafeTextStyle
import com.example.ui.theme.tewwGlassSurface

/**
 * Live 20-band Radix-2 FFT Spectrum Visualizer styled to harmonize with all 6 Now Playing Player Skins.
 */
@Composable
fun LiveSpectrumVisualizer(
    spectrumFrame: AudioSpectrumFrame,
    skin: PlayerSkinId,
    primaryColor: Color,
    secondaryColor: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val bands = spectrumFrame.bands
    val barCount = if (compact) 24 else bands.size.coerceAtLeast(24)
    val active = spectrumFrame.isActive && !reduceMotion

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 16.dp else 24.dp)
            .testTag("live_spectrum_visualizer")
    ) {
        val gap = if (compact) 3.dp.toPx() else 3.5.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceIn(1.5.dp.toPx(), 3.5.dp.toPx())
        val totalUsedWidth = barWidth * barCount + gap * (barCount - 1)
        val startX = (size.width - totalUsedWidth) / 2f

        for (i in 0 until barCount) {
            val rawLevel = if (active) {
                val mappedIdx = ((i.toFloat() / barCount) * bands.size).toInt().coerceIn(0, bands.lastIndex)
                bands[mappedIdx].coerceIn(0.08f, 1f)
            } else {
                0.10f
            }
            val barH = (size.height * rawLevel).coerceAtLeast(2.dp.toPx())
            val x = startX + i * (barWidth + gap)
            val top = size.height - barH

            when (skin) {
                PlayerSkinId.POP_STICKER -> {
                    val fill = if (i % 2 == 0) Color(0xFFD8FF48) else Color(0xFFFF79B0)
                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF14121F),
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                    )
                }

                PlayerSkinId.VINYL_ANALOG -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE5C06E), Color(0xFF916A28))),
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }

                PlayerSkinId.EDITORIAL_MONO -> {
                    drawRect(
                        color = primaryColor.copy(alpha = if (active) 0.85f else 0.25f),
                        topLeft = Offset(x, top),
                        size = Size(barWidth * 0.72f, barH)
                    )
                }

                else -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(secondaryColor, primaryColor)),
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }
    }
}

/**
 * Compact frosted-glass Listening Wrapped snapshot card for the Home Screen.
 */
@Composable
fun WrappedStatsSnapshotCard(
    summary: ListeningWrappedSummary,
    dynamicPalette: ArtworkGlowPalette?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val accent = dynamicPalette?.primaryGlow ?: c.accent
    val secondary = dynamicPalette?.secondaryGlow ?: c.accentSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tewwGlassSurface(colors = c, shape = RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("home_wrapped_snapshot_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), secondary.copy(alpha = 0.22f))))
                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.BarChart,
                contentDescription = "Listening stats",
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LISTENING WRAPPED",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
                if (summary.currentStreakDays > 0) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.softTint)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${summary.currentStreakDays}d streak",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accent
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            val topArtistText = summary.topArtists.firstOrNull()?.artist?.let { " · Top: $it" }.orEmpty()
            Text(
                text = "${summary.todayMinutes}m today · ${summary.totalMinutes}m total$topArtistText",
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        ChevronRightIcon(tint = c.muted, size = 18.dp)
    }
}

/**
 * Personalized Daily Mixes & Mood Playlists carousel on Home Screen.
 */
@Composable
fun DailyMixesShelf(
    mixes: List<DailyMix>,
    dynamicPalette: ArtworkGlowPalette?,
    onPlayMix: (DailyMix) -> Unit,
    onPreviewMix: (DailyMix) -> Unit
) {
    val c = LocalTewwColors.current
    if (mixes.isEmpty()) return

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("home_daily_mixes_shelf")
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DAILY MIXES FOR YOU",
                style = MaterialTheme.typography.labelSmall,
                color = dynamicPalette?.primaryGlow ?: c.accent
            )
            Text(
                text = "Smart Auto-Mix",
                style = MaterialTheme.typography.labelSmall,
                color = c.muted
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(mixes, key = { it.id }) { mix ->
                val leadSong = mix.songs.firstOrNull()
                val mixAccent = Color.hsl(mix.accentHue % 360f, if (c.isDark) 0.72f else 0.58f, if (c.isDark) 0.62f else 0.44f)
                Column(
                    modifier = Modifier
                        .width(172.dp)
                        .tewwGlassSurface(colors = c, shape = RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    mixAccent.copy(alpha = if (c.isDark) 0.20f else 0.12f),
                                    Color.Transparent
                                )
                            )
                        )
                        .clickable { onPreviewMix(mix) }
                        .padding(12.dp)
                        .testTag("daily_mix_${mix.id}")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        CoverArtThumb(
                            artworkPath = leadSong?.artworkPath,
                            hue = mix.accentHue,
                            size = 148.dp,
                            cornerRadius = 16.dp
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(38.dp)
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(mixAccent)
                                .clickable { onPlayMix(mix) },
                            contentAlignment = Alignment.Center
                        ) {
                            PlayIcon(tint = Color.White, size = 16.dp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = mix.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mix.khmerSubtitle,
                        style = khmerSafeTextStyle(KhmerFontOption.KANTUMRUY_PRO, 12.sp, FontWeight.Medium),
                        color = mixAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = mix.moodTag,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Interactive Modal Sheet to inspect, play, or save a personalized Daily Mix as a permanent playlist.
 */
@Composable
fun DailyMixPreviewSheet(
    mix: DailyMix,
    onPlayAll: () -> Unit,
    onSaveAsPlaylist: () -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss)
            .testTag("daily_mix_preview_sheet"),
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
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CoverArtThumb(
                        artworkPath = mix.songs.firstOrNull()?.artworkPath,
                        hue = mix.accentHue,
                        size = 56.dp,
                        cornerRadius = 16.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mix.moodTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accent
                        )
                        Text(
                            text = mix.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = mix.khmerSubtitle,
                            style = khmerSafeTextStyle(KhmerFontOption.KANTUMRUY_PRO, 13.sp, FontWeight.Medium),
                            color = c.muted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialPrimaryButton(
                        text = "Play Mix",
                        leadingIcon = { PlayIcon(tint = c.onAccent, size = 16.dp) },
                        onClick = onPlayAll,
                        modifier = Modifier.weight(1f)
                    )
                    EditorialSecondaryButton(
                        text = "Save Playlist",
                        onClick = onSaveAsPlaylist,
                        modifier = Modifier.weight(1f)
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(mix.songs, key = { "mix_song_${it.id}" }) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.bg.copy(alpha = 0.65f))
                                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                                .clickable { onPlaySong(song) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArtThumb(
                                artworkPath = song.artworkPath,
                                hue = song.hue,
                                size = 40.dp,
                                cornerRadius = 10.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatDurationMs(song.durationMs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Listening Wrapped & Personal Music Stats Dashboard Modal Sheet.
 */
@Composable
fun ListeningWrappedDashboardSheet(
    summary: ListeningWrappedSummary,
    songCount: Int,
    likedCount: Int,
    onClearStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .clickable(onClick = onDismiss)
            .testTag("listening_wrapped_sheet"),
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
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "OFFLINE ANALYTICS",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accent
                        )
                        Text(
                            text = "Listening Wrapped",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.text
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        CloseIcon(tint = c.muted, size = 18.dp)
                    }
                }

                // Hero stats grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WrappedMetricTile(
                        value = "${summary.totalMinutes}m",
                        label = "Total Listening",
                        accent = c.accent,
                        modifier = Modifier.weight(1f)
                    )
                    WrappedMetricTile(
                        value = "${summary.todayMinutes}m",
                        label = "Today",
                        accent = c.accentSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    WrappedMetricTile(
                        value = "${summary.currentStreakDays}d",
                        label = "Streak (Best ${summary.longestStreakDays}d)",
                        accent = c.accent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WrappedMetricTile(
                        value = summary.totalPlays.toString(),
                        label = "Total Plays",
                        accent = c.text,
                        modifier = Modifier.weight(1f)
                    )
                    WrappedMetricTile(
                        value = summary.uniqueArtistsCount.toString(),
                        label = "Artists",
                        accent = c.text,
                        modifier = Modifier.weight(1f)
                    )
                    WrappedMetricTile(
                        value = "$songCount / $likedCount",
                        label = "Songs / Liked",
                        accent = c.text,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Peak listening hour + Khmer share bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.bg.copy(alpha = 0.65f))
                        .border(1.dp, c.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Peak Vibe", style = MaterialTheme.typography.titleSmall, color = c.text)
                        Text(summary.peakHourLabel, style = MaterialTheme.typography.labelMedium, color = c.accent)
                    }
                    val khPct = (summary.khmerShare * 100f).toInt().coerceIn(0, 100)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Khmer Music (ខ្មែរ) $khPct%",
                                style = khmerSafeTextStyle(KhmerFontOption.KANTUMRUY_PRO, 12.sp, FontWeight.SemiBold),
                                color = c.accent
                            )
                            Text(
                                text = "Global ${100 - khPct}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.muted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(c.segmentedBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((khPct / 100f).coerceIn(0.04f, 1f))
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(listOf(c.accent, c.accentSecondary)))
                            )
                        }
                    }
                }

                // Top Track
                summary.topTrack?.let { top ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.softTint)
                            .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("MOST REPLAYED TRACK", style = MaterialTheme.typography.labelSmall, color = c.accent)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CoverArtThumb(artworkPath = top.artworkPath, hue = top.hue, size = 48.dp, cornerRadius = 12.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(top.title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${top.artist} · ${top.playCount} plays", style = MaterialTheme.typography.bodyMedium, color = c.muted, maxLines = 1)
                            }
                        }
                    }
                }

                // Top Artists
                if (summary.topArtists.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.bg.copy(alpha = 0.65f))
                            .border(1.dp, c.border, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("TOP ARTISTS", style = MaterialTheme.typography.labelSmall, color = c.muted)
                        summary.topArtists.forEachIndexed { idx, stat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${stat.artist}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${stat.seconds / 60L}m · ${stat.playCount} plays",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.accent
                                )
                            }
                            if (idx < summary.topArtists.lastIndex) {
                                HorizontalDivider(color = c.border.copy(alpha = 0.55f))
                            }
                        }
                    }
                }

                // Monthly Listening Recaps
                if (summary.monthlyRecaps.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("MONTHLY RECAPS", style = MaterialTheme.typography.labelSmall, color = c.accent)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(summary.monthlyRecaps, key = { it.monthKey }) { recap ->
                                Column(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(c.bg.copy(alpha = 0.65f))
                                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = recap.monthLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = c.accent
                                    )
                                    Text(
                                        text = "${recap.totalSeconds / 60L} min",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = c.text
                                    )
                                    Text(
                                        text = "${recap.activeDays} active days",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.muted
                                    )
                                }
                            }
                        }
                    }
                }

                // Audio Format breakdown
                if (summary.formatBreakdown.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        summary.formatBreakdown.forEach { fmt ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.segmentedBg)
                                    .border(1.dp, c.border, RoundedCornerShape(14.dp))
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${fmt.label} (${fmt.count})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.text,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = "Reset Stats",
                        onClick = onClearStats,
                        modifier = Modifier.weight(1f)
                    )
                    EditorialPrimaryButton(
                        text = "Done",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedMetricTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.bg.copy(alpha = 0.65f))
            .border(1.dp, c.border, RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            color = c.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Interactive Duplicate Track Cleaner Sheet ranking best-quality copies to keep and allowing batch cleanup.
 */
@Composable
fun DuplicateCleanerSheet(
    groups: List<DuplicateGroup>,
    onDeleteDuplicates: (List<SongEntity>) -> Unit,
    onDismiss: () -> Unit,
    missingFiles: List<SongEntity> = emptyList(),
    onRemoveMissingFiles: (List<SongEntity>) -> Unit = {}
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    val defaultDeleteIds = remember(groups) {
        groups.flatMap { grp ->
            grp.candidates.filter { !it.keepRecommended }.map { it.song.id }
        }.toSet()
    }
    var selectedDeleteIds by remember(groups) { mutableStateOf(defaultDeleteIds) }

    val selectedSongs = remember(groups, selectedDeleteIds) {
        groups.flatMap { it.candidates }
            .map { it.song }
            .filter { it.id in selectedDeleteIds }
    }
    val reclaimBytes = remember(selectedSongs) {
        selectedSongs.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss)
            .testTag("duplicate_cleaner_sheet"),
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
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Library Hygiene Cleaner",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.text
                            )
                            Text(
                                text = when {
                                    groups.isEmpty() && missingFiles.isEmpty() ->
                                        "Zero duplicates or broken files found!"
                                    else ->
                                        "${groups.size} dup groups · ${missingFiles.size} missing · Save ${formatBytesReadable(reclaimBytes)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        CloseIcon(tint = c.muted, size = 18.dp)
                    }
                }

                if (missingFiles.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.coral.copy(alpha = 0.14f))
                            .border(1.dp, c.coral.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${missingFiles.size} missing audio ${if (missingFiles.size == 1) "file" else "files"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.text
                            )
                            Text(
                                text = "Entries whose source file was moved or deleted from storage",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.coral)
                                .clickable {
                                    onRemoveMissingFiles(missingFiles)
                                    if (groups.isEmpty()) onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("clean_missing_files_button")
                        ) {
                            Text(
                                text = "Prune",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }

                if (groups.isEmpty()) {
                    EditorialPrimaryButton(
                        text = if (missingFiles.isEmpty()) "All Clean!" else "Done",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(groups, key = { it.groupId }) { grp ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(c.bg.copy(alpha = 0.65f))
                                    .border(1.dp, c.border, RoundedCornerShape(20.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${grp.displayTitle} · ${grp.displayArtist}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                grp.candidates.forEach { cand ->
                                    val checked = cand.song.id in selectedDeleteIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                when {
                                                    cand.keepRecommended -> c.softTint
                                                    checked -> c.coral.copy(alpha = 0.14f)
                                                    else -> c.card
                                                }
                                            )
                                            .border(
                                                1.dp,
                                                if (cand.keepRecommended) c.accent.copy(alpha = 0.45f) else c.border,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable(enabled = !cand.keepRecommended) {
                                                selectedDeleteIds = if (checked) {
                                                    selectedDeleteIds - cand.song.id
                                                } else {
                                                    selectedDeleteIds + cand.song.id
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (cand.keepRecommended) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(c.accent)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = "KEEP",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = c.onAccent
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(if (checked) c.coral else c.segmentedBg)
                                                    .border(1.dp, if (checked) c.coral else c.border, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (checked) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cand.reasonTag,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (cand.keepRecommended) c.accent else c.text
                                            )
                                            Text(
                                                text = "${formatDurationMs(cand.song.durationMs)} · ${formatBytesReadable(cand.song.fileSizeBytes)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = c.muted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialSecondaryButton(
                            text = "Cancel",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        EditorialPrimaryButton(
                            text = "Remove ${selectedSongs.size}",
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = {
                                onDeleteDuplicates(selectedSongs)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("duplicate_cleaner_confirm_button")
                        )
                    }
                }
            }
        }
    }
}
