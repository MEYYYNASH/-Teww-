package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.local.SongEntity
import com.example.ui.components.AurixSongRow
import com.example.ui.components.RecordSleeveCover
import com.example.ui.components.VinylDiscCanvas
import com.example.ui.components.rememberVinylSpinAngle
import com.example.ui.theme.LocalTewwColors
import java.util.Calendar

@Composable
fun HomeScreen(
    songs: List<SongEntity>,
    currentSong: SongEntity?,
    isPlaying: Boolean,
    animationsEnabled: Boolean,
    showUpdateBanner: Boolean,
    isImportingFiles: Boolean,
    bottomContentPadding: Dp,
    onImportAudioClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissBanner: () -> Unit,
    onHeroClick: (SongEntity) -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val spinAngle = rememberVinylSpinAngle(isPlaying && animationsEnabled)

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar (.top)
            item(key = "home_top") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute
                        )
                        Text(
                            text = "TEWW",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                letterSpacing = 2.2.sp
                            ),
                            color = c.ink
                        )
                    }

                    if (songs.isNotEmpty()) {
                        Surface(
                            onClick = onImportAudioClick,
                            enabled = !isImportingFiles,
                            shape = RoundedCornerShape(99.dp),
                            color = c.acc,
                            modifier = Modifier.testTag("home_import_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isImportingFiles) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = c.onAcc
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = "Import",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = c.onAcc
                                )
                            }
                        }
                    }
                }
            }

            if (songs.isEmpty()) {
                // Empty crate hero card matching AURIX.html
                item(key = "empty_hero") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 212.dp)
                            .shadow(16.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(26.dp),
                        color = c.glass,
                        border = BorderStroke(1.dp, c.glassBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            VinylDiscCanvas(
                                hue = 210f,
                                rotationDegrees = spinAngle,
                                modifier = Modifier
                                    .size(230.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = 84.dp, y = (-26).dp)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 212.dp)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = "Your crate is empty",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 30.sp,
                                        lineHeight = 34.sp
                                    ),
                                    color = c.ink,
                                    modifier = Modifier.fillMaxWidth(0.64f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Import MP3s or add a link in Search. Songs stay on your device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.mute,
                                    modifier = Modifier.fillMaxWidth(0.62f)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    onClick = onImportAudioClick,
                                    enabled = !isImportingFiles,
                                    shape = RoundedCornerShape(99.dp),
                                    color = c.acc,
                                    modifier = Modifier.testTag("empty_import_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isImportingFiles) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(15.dp),
                                                strokeWidth = 2.dp,
                                                color = c.onAcc
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = if (isImportingFiles) "Importing…" else "Import MP3s",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = c.onAcc
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Optional dismissible "New in TEWW" card (.gcard.news)
                if (showUpdateBanner) {
                    item(key = "news_banner") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = c.glass,
                            border = BorderStroke(1.dp, c.glassBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(c.acc.copy(alpha = 0.24f), Color.Transparent)
                                        )
                                    )
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "New in TEWW ${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Add songs from a link, download them, and search your music.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.mute
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = onOpenSettings,
                                        shape = RoundedCornerShape(99.dp),
                                        color = c.acc
                                    ) {
                                        Text(
                                            text = "See",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = c.onAcc,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onDismissBanner),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("✕", fontSize = 16.sp, color = c.ink)
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Hero Record Card (.hero)
                val heroSong = currentSong ?: songs.first()
                item(key = "active_hero") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp)
                            .shadow(16.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.25f))
                            .clip(RoundedCornerShape(26.dp))
                            .clickable { onHeroClick(heroSong) }
                            .testTag("home_hero_card"),
                        shape = RoundedCornerShape(26.dp),
                        color = c.glass,
                        border = BorderStroke(1.dp, c.glassBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            VinylDiscCanvas(
                                hue = heroSong.hue,
                                rotationDegrees = spinAngle,
                                modifier = Modifier
                                    .size(230.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = 84.dp, y = (-26).dp)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 200.dp)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = if (currentSong == null) "Start with" else "Now spinning",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.mute
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = heroSong.title,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 30.sp,
                                        lineHeight = 33.sp
                                    ),
                                    color = c.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(0.62f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = heroSong.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.mute,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(0.60f)
                                )
                            }
                        }
                    }
                }

                // Fresh pressings horizontal sleeve shelf (.shelf)
                item(key = "fresh_pressings_title") {
                    Text(
                        text = "Fresh pressings",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = c.ink,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                    )
                }

                item(key = "fresh_pressings_shelf") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(items = songs, key = { "shelf_${it.id}" }) { song ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPlaySong(song) }
                            ) {
                                RecordSleeveCover(
                                    artworkPath = song.artworkPath,
                                    hue = song.hue,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.size(132.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.mute,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Your crate list
                item(key = "your_crate_title") {
                    Text(
                        text = "Your crate",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = c.ink,
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                    )
                }

                items(items = songs, key = { "crate_${it.id}" }) { song ->
                    AurixSongRow(
                        song = song,
                        isCurrent = song.id == currentSong?.id,
                        onPlay = { onPlaySong(song) },
                        onToggleLike = { onToggleLike(song) },
                        onAddToList = { onRequestAddToList(song) },
                        onRemove = { onRequestRemoveSong(song) }
                    )
                }
            }
        }
    }
}
