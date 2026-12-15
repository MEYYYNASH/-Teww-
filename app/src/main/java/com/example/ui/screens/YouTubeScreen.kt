package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.PlaylistItemEntity
import com.example.network.LinkImportService
import com.example.ui.YouTubeHubUiState
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.CloseIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPillInput
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.LinkIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.SearchIcon
import com.example.ui.theme.LocalTewwColors

private val YOUTUBE_QUICK_TOPICS = listOf(
    "VannDa", "Suly Pheng", "Khmer Chill Mix", "Lo-Fi Beats", "Acoustic Covers", "Late Night Jazz"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeScreen(
    uiState: YouTubeHubUiState,
    savedYouTubeItems: List<PlaylistItemEntity>,
    bottomContentPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSubmitQueryOrLink: (String?) -> Unit,
    onPlaySavedItem: (PlaylistItemEntity) -> Unit,
    onSaveActiveVideo: () -> Unit,
    onCloseActiveVideo: () -> Unit,
    onOpenYouTubeSearch: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenLinkImportTab: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("youtube_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "yt_header") {
            Column {
                Text(
                    text = "YOUTUBE MUSIC HUB",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.coral
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "YouTube",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Search YouTube or paste any YouTube link to watch & listen in-app.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted
                )
            }
        }

        // Official YouTube Embedded Player Card when a YouTube video link is loaded
        uiState.activeVideo?.let { video ->
            item(key = "yt_embed_${video.videoId}") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(c.card)
                        .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                        .padding(14.dp)
                        .testTag("youtube_embed_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = video.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onCloseActiveVideo)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Close YouTube player"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            CloseIcon(tint = c.muted, size = 18.dp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OfficialYouTubeEmbedPlayer(
                        videoId = video.videoId,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorialPrimaryButton(
                            text = "Save to Lists",
                            onClick = onSaveActiveVideo,
                            modifier = Modifier.weight(1f)
                        )
                        EditorialSecondaryButton(
                            text = "Open YouTube",
                            onClick = { onOpenExternalUrl(video.sourceUrl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Search or Paste YouTube Link Card
        item(key = "yt_search_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(28.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "Search or paste a YouTube link",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(12.dp))

                EditorialPillInput(
                    value = uiState.query,
                    onValueChange = onQueryChange,
                    placeholder = "Artist, song, or https://youtu.be/...",
                    leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                    imeAction = ImeAction.Search,
                    onImeAction = { onSubmitQueryOrLink(null) },
                    modifier = Modifier.testTag("youtube_hub_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                val isYouTubeUrl = remember(uiState.query) {
                    LinkImportService.extractYouTubeVideoId(uiState.query) != null
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = "Paste",
                        onClick = {
                            val clip = clipboard.getText()?.text?.trim().orEmpty()
                            if (clip.isNotEmpty()) {
                                onQueryChange(clip)
                                if (LinkImportService.extractYouTubeVideoId(clip) != null) {
                                    onSubmitQueryOrLink(clip)
                                } else {
                                    onShowToast("Pasted from clipboard")
                                }
                            } else {
                                onShowToast("Clipboard is empty")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    EditorialPrimaryButton(
                        text = when {
                            uiState.isResolvingLink -> "Loading..."
                            isYouTubeUrl -> "Play in App"
                            else -> "YouTube"
                        },
                        enabled = !uiState.isResolvingLink && uiState.query.isNotBlank(),
                        onClick = { onSubmitQueryOrLink(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("youtube_hub_go_button")
                    )
                }

                if (uiState.isResolvingLink) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = c.accent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Loading YouTube track details...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    YOUTUBE_QUICK_TOPICS.forEach { topic ->
                        val active = uiState.query.equals(topic, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.softTint else c.bg)
                                .border(
                                    1.dp,
                                    if (active) c.accent else c.border,
                                    CircleShape
                                )
                                .clickable { onOpenYouTubeSearch(topic) }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = topic,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) c.accent else c.text
                            )
                        }
                    }
                }
            }
        }

        // Shortcut to Universal Link Import (Spotify / Apple Music / Direct Audio)
        item(key = "yt_more_links_row") {
            EditorialActionRow(
                title = "Spotify, Apple Music & Direct Audio",
                subtitle = "Inspect links, preview iOS Music, or download direct audio files",
                onClick = onOpenLinkImportTab,
                leadingIcon = { LinkIcon(tint = c.accent, size = 20.dp) },
                modifier = Modifier.testTag("youtube_open_link_import_row")
            )
        }

        // Saved YouTube tracks from local playlists
        if (savedYouTubeItems.isNotEmpty()) {
            item(key = "yt_saved_header") {
                Text(
                    text = "YOUR SAVED YOUTUBE TRACKS (${savedYouTubeItems.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }

            items(savedYouTubeItems, key = { "syt_${it.id}" }) { item ->
                val videoId = remember(item.refSourceUrl) {
                    item.refSourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(20.dp))
                        .clickable { onPlaySavedItem(item) }
                        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverArtThumb(
                        artworkPath = videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
                        hue = item.refHue,
                        size = 48.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.refTitle?.ifBlank { "YouTube Track" } ?: "YouTube Track",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.refArtist?.ifBlank { "YouTube" } ?: "YouTube",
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
                            .background(c.softTint),
                        contentAlignment = Alignment.Center
                    ) {
                        if (videoId != null) {
                            PlayIcon(tint = c.accent, size = 16.dp)
                        } else {
                            ArrowUpRightIcon(tint = c.accent, size = 16.dp)
                        }
                    }
                }
            }
        }

        item(key = "yt_policy_note") {
            Text(
                text = "Plays via YouTube's official embed or opens YouTube directly. Offline downloads in TEWW are limited to your own imported files and authorized direct audio links.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfficialYouTubeEmbedPlayer(
    videoId: String,
    modifier: Modifier = Modifier
) {
    // Strictly allow only validated 11-char YouTube IDs
    val safeId = remember(videoId) {
        if (Regex("^[A-Za-z0-9_-]{11}$").matches(videoId)) videoId else null
    } ?: return

    val embedUrl = "https://www.youtube-nocookie.com/embed/$safeId?playsinline=1&rel=0&modestbranding=1"

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val host = request?.url?.host?.lowercase().orEmpty()
                        return !(host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com"))
                    }
                }
                loadUrl(embedUrl)
            }
        },
        update = { webView ->
            if (webView.url != embedUrl) {
                webView.loadUrl(embedUrl)
            }
        }
    )
}
