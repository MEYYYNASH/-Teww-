package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.SelfHostedServerType
import com.example.data.UserPreferences
import com.example.network.ServerAlbum
import com.example.network.ServerTrack
import com.example.ui.SelfHostedUiState
import com.example.ui.components.ChevronLeftIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialPillInput
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.EditorialSegmentedControl
import com.example.ui.components.PlayIcon
import com.example.ui.theme.LocalTewwColors

@Composable
fun SelfHostedScreen(
    preferences: UserPreferences,
    serverState: SelfHostedUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onConnect: (SelfHostedServerType, String, String, String) -> Unit,
    onDisconnect: () -> Unit,
    onOpenAlbum: (ServerAlbum?) -> Unit,
    onStreamTrack: (List<ServerTrack>, ServerTrack) -> Unit,
    onDownloadTrack: (ServerTrack) -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler {
        if (serverState.openAlbum != null) onOpenAlbum(null) else onBack()
    }

    var selectedType by remember(preferences.serverType) {
        mutableStateOf(
            if (preferences.serverType == SelfHostedServerType.NONE) SelfHostedServerType.SUBSONIC
            else preferences.serverType
        )
    }
    var urlInput by remember(preferences.serverUrl) { mutableStateOf(preferences.serverUrl) }
    var usernameInput by remember(preferences.serverUsername) { mutableStateOf(preferences.serverUsername) }
    var secretInput by remember(preferences.serverSecret) { mutableStateOf(preferences.serverSecret) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("self_hosted_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "server_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.card)
                        .border(1.dp, c.border, CircleShape)
                        .clickable {
                            if (serverState.openAlbum != null) onOpenAlbum(null) else onBack()
                        }
                        .testTag("server_back_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Back"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ChevronLeftIcon(tint = c.text, size = 20.dp)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OPTIONAL PERSONAL CLOUD",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent
                    )
                    Text(
                        text = serverState.openAlbum?.title ?: "Self-Hosted Server",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Open album detail view
        val openAlbum = serverState.openAlbum
        if (openAlbum != null) {
            if (serverState.isLoadingAlbum) {
                item(key = "server_album_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = c.accent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Loading album tracks...", color = c.muted)
                    }
                }
            } else {
                items(serverState.openAlbumTracks, key = { "alb_${it.id}" }) { track ->
                    ServerTrackRow(
                        track = track,
                        onStream = { onStreamTrack(serverState.openAlbumTracks, track) },
                        onDownload = { onDownloadTrack(track) }
                    )
                }
            }
        } else {
            // Connection Setup Card
            item(key = "server_setup_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(28.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Connect your own music server",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.text
                    )
                    Text(
                        text = "Stream or download tracks directly from your personal Navidrome, Subsonic, or Jellyfin server. No third-party cloud required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )

                    EditorialSegmentedControl(
                        options = listOf("Navidrome / Subsonic", "Jellyfin"),
                        selectedIndex = if (selectedType == SelfHostedServerType.JELLYFIN) 1 else 0,
                        onSelect = { idx ->
                            selectedType = if (idx == 1) SelfHostedServerType.JELLYFIN else SelfHostedServerType.SUBSONIC
                        },
                        testTagPrefix = "server_type_seg"
                    )

                    EditorialPillInput(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = "https://music.yourdomain.com",
                        modifier = Modifier.testTag("server_url_input")
                    )

                    EditorialPillInput(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        placeholder = if (selectedType == SelfHostedServerType.JELLYFIN) {
                            "Username (or leave blank for API key)"
                        } else "Username",
                        modifier = Modifier.testTag("server_user_input")
                    )

                    EditorialPillInput(
                        value = secretInput,
                        onValueChange = { secretInput = it },
                        placeholder = if (selectedType == SelfHostedServerType.JELLYFIN) {
                            "Password or Jellyfin API key"
                        } else "Password",
                        modifier = Modifier.testTag("server_secret_input")
                    )

                    serverState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.coral
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (serverState.snapshot != null) {
                            EditorialSecondaryButton(
                                text = "Disconnect",
                                onClick = onDisconnect,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        EditorialPrimaryButton(
                            text = if (serverState.isConnecting) "Connecting..." else "Connect",
                            enabled = !serverState.isConnecting && urlInput.isNotBlank(),
                            onClick = { onConnect(selectedType, urlInput, usernameInput, secretInput) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("server_connect_button")
                        )
                    }
                }
            }

            // Connected Library Preview
            val snap = serverState.snapshot
            if (snap != null) {
                item(key = "server_connected_badge") {
                    Text(
                        text = "CONNECTED · ${snap.serverLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                if (snap.albums.isNotEmpty()) {
                    item(key = "server_albums_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "ALBUMS",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.muted,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(snap.albums, key = { it.id }) { album ->
                                    Column(
                                        modifier = Modifier
                                            .width(142.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(c.card)
                                            .border(1.dp, c.border, RoundedCornerShape(20.dp))
                                            .clickable { onOpenAlbum(album) }
                                            .padding(10.dp)
                                    ) {
                                        CoverArtThumb(
                                            artworkPath = album.artworkUrl,
                                            hue = album.hue,
                                            size = 122.dp,
                                            cornerRadius = 14.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = album.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = c.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = album.artist,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = c.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (snap.tracks.isNotEmpty()) {
                    item(key = "server_tracks_header") {
                        Text(
                            text = "QUICK STREAM & DOWNLOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(snap.tracks, key = { "srv_${it.id}" }) { track ->
                        ServerTrackRow(
                            track = track,
                            onStream = { onStreamTrack(snap.tracks, track) },
                            onDownload = { onDownloadTrack(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerTrackRow(
    track: ServerTrack,
    onStream: () -> Unit,
    onDownload: () -> Unit
) {
    val c = LocalTewwColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onStream)
            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArtThumb(
            artworkPath = track.artworkUrl,
            hue = track.hue,
            size = 48.dp,
            cornerRadius = 12.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} \u00B7 ${track.formatLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.accent)
                    .clickable(onClick = onStream)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Stream ${track.title}"
                    },
                contentAlignment = Alignment.Center
            ) {
                PlayIcon(tint = c.onAccent, size = 16.dp)
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.softTint)
                    .clickable(onClick = onDownload)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Download ${track.title}"
                    },
                contentAlignment = Alignment.Center
            ) {
                DownloadIcon(tint = c.accent, size = 16.dp)
            }
        }
    }
}
