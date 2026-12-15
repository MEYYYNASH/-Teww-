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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.network.OpenMusicTrack
import com.example.ui.DiscoverFeedUiState
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.RefreshIcon
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.coverGradientForHue

private val DISCOVER_GENRES = listOf(
    "Lo-Fi", "Jazz", "Electronic", "Ambient", "Classical", "Acoustic", "Hip-Hop", "Indie"
)

@Composable
fun DiscoverScreen(
    feedState: DiscoverFeedUiState,
    bottomContentPadding: Dp,
    onRefresh: () -> Unit,
    onSelectGenre: (String) -> Unit,
    onDownloadTrack: (OpenMusicTrack, Boolean) -> Unit
) {
    val c = LocalTewwColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("discover_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "discover_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OPEN AUDIO CATALOG",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Discover",
                        style = MaterialTheme.typography.displaySmall,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Public-domain & Creative Commons music · No API keys",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.card)
                        .border(1.dp, c.border, CircleShape)
                        .clickable(enabled = !feedState.isLoadingHome, onClick = onRefresh)
                        .testTag("discover_refresh_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Refresh discovery feed"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (feedState.isLoadingHome) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = c.accent,
                            strokeWidth = 2.dp
                        )
                    } else {
                        RefreshIcon(tint = c.text, size = 20.dp)
                    }
                }
            }
        }

        if (feedState.isLoadingHome && feedState.trending.isEmpty() && feedState.newReleases.isEmpty()) {
            item(key = "discover_loading_state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(28.dp))
                        .padding(vertical = 44.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = c.accent,
                            strokeWidth = 2.4.dp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Loading open catalog from Internet Archive...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }
            }
        }

        feedState.errorMessage?.let { err ->
            item(key = "discover_error_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(c.card)
                        .border(1.dp, c.coral.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Discovery source unavailable",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    EditorialPrimaryButton(
                        text = "Retry",
                        onClick = onRefresh,
                        modifier = Modifier.testTag("discover_retry_button")
                    )
                }
            }
        }

        if (feedState.trending.isNotEmpty()) {
            item(key = "discover_trending_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "TRENDING THIS WEEK",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(feedState.trending, key = { "tr_${it.identifier}" }) { track ->
                            DiscoverSquareCard(
                                track = track,
                                isResolving = feedState.resolvingTrackId == track.identifier,
                                onDownload = { onDownloadTrack(track, true) }
                            )
                        }
                    }
                }
            }
        }

        if (feedState.newReleases.isNotEmpty()) {
            item(key = "discover_new_releases_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "NEW RELEASES",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(feedState.newReleases, key = { "nr_${it.identifier}" }) { track ->
                            DiscoverSquareCard(
                                track = track,
                                isResolving = feedState.resolvingTrackId == track.identifier,
                                onDownload = { onDownloadTrack(track, false) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "discover_genre_picker") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "EXPLORE BY GENRE",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DISCOVER_GENRES, key = { it }) { genre ->
                        val active = feedState.selectedGenre == genre
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.accent else c.card)
                                .border(
                                    1.dp,
                                    if (active) c.accent else c.border,
                                    CircleShape
                                )
                                .clickable { onSelectGenre(genre) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("genre_chip_${genre.lowercase()}")
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }
            }
        }

        if (feedState.isLoadingGenre) {
            item(key = "discover_genre_loading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = c.accent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Loading ${feedState.selectedGenre}...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
            }
        } else if (feedState.genreTracks.isNotEmpty()) {
            items(feedState.genreTracks.take(8), key = { "gn_${it.identifier}" }) { track ->
                DiscoverTrackListRow(
                    track = track,
                    isResolving = feedState.resolvingTrackId == track.identifier,
                    onDownload = { onDownloadTrack(track, false) }
                )
            }
        }

        if (feedState.recommended.isNotEmpty()) {
            item(key = "discover_recommended_header") {
                Text(
                    text = "RECOMMENDED FOR YOU",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
            items(feedState.recommended.take(6), key = { "rec_${it.identifier}" }) { track ->
                DiscoverTrackListRow(
                    track = track,
                    isResolving = feedState.resolvingTrackId == track.identifier,
                    onDownload = { onDownloadTrack(track, false) }
                )
            }
        }
    }
}

@Composable
private fun DiscoverSquareCard(
    track: OpenMusicTrack,
    isResolving: Boolean,
    onDownload: () -> Unit
) {
    val c = LocalTewwColors.current
    val gradient = remember(track.hue, c.isDark) { coverGradientForHue(track.hue, c.isDark) }

    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(22.dp))
            .clickable(enabled = !isResolving, onClick = onDownload)
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(gradient))
        ) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = "${track.title} artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(c.accent),
                contentAlignment = Alignment.Center
            ) {
                if (isResolving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = c.onAccent,
                        strokeWidth = 2.dp
                    )
                } else {
                    DownloadIcon(tint = c.onAccent, size = 16.dp)
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
            color = c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DiscoverTrackListRow(
    track: OpenMusicTrack,
    isResolving: Boolean,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val gradient = remember(track.hue, c.isDark) { coverGradientForHue(track.hue, c.isDark) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(enabled = !isResolving, onClick = onDownload)
            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(gradient))
        ) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = "${track.title} artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val metaLine = buildString {
                append(track.artist)
                if (track.year.isNotBlank()) append(" \u00B7 ${track.year}")
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (isResolving) c.softTint else c.accent)
                .clickable(enabled = !isResolving, onClick = onDownload)
                .semantics {
                    role = Role.Button
                    contentDescription = "Download ${track.title}"
                },
            contentAlignment = Alignment.Center
        ) {
            if (isResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = c.accent,
                    strokeWidth = 2.dp
                )
            } else {
                DownloadIcon(tint = c.onAccent, size = 18.dp)
            }
        }
    }
}
