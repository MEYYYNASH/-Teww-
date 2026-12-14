package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartDisplay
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TracklistParser
import com.example.data.local.SongEntity
import com.example.network.LinkImportService
import com.example.network.StreamingProvider
import com.example.ui.LinkImportUiState
import com.example.ui.SearchSubTab
import com.example.ui.components.AurixGlassCard
import com.example.ui.components.AurixSongRow
import com.example.ui.components.AurixToggleSwitch
import com.example.ui.theme.LocalTewwColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    subTab: SearchSubTab,
    searchQuery: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    linkState: LinkImportUiState,
    bottomContentPadding: Dp,
    onSelectSubTab: (SearchSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchYouTube: (String) -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onLinkUrlChange: (String) -> Unit,
    onSaveCopyChange: (Boolean) -> Unit,
    onSubmitLink: () -> Unit,
    onOpenTracklistSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val context = LocalContext.current
    var quickDiscoveryOpen by remember { mutableStateOf(false) }
    var howItWorksOpen by remember { mutableStateOf(false) }

    val matchingLibrarySongs = remember(searchQuery, songs) {
        val norm = TracklistParser.normalizeForMatch(searchQuery)
        if (norm.isEmpty()) emptyList()
        else songs.filter {
            TracklistParser.normalizeForMatch("${it.title} ${it.artist}").contains(norm)
        }
    }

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
            item(key = "search_header") {
                Column {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp),
                        color = c.ink
                    )
                    Text(
                        text = if (subTab == SearchSubTab.LINK) {
                            "Paste a song link or import a playlist"
                        } else {
                            "Find songs and artists on YouTube"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                }
            }

            // Large animated sliding segmented toggle (.seg.lg)
            item(key = "search_seg") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(99.dp),
                    color = c.glass,
                    border = BorderStroke(1.dp, c.glassBorder)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    ) {
                        val halfWidth = maxWidth / 2
                        val thumbOffset by animateDpAsState(
                            targetValue = if (subTab == SearchSubTab.LINK) halfWidth else 0.dp,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                            label = "segThumb"
                        )

                        Box(
                            modifier = Modifier
                                .offset(x = thumbOffset)
                                .width(halfWidth)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(c.acc)
                        )

                        Row(modifier = Modifier.fillMaxSize()) {
                            listOf(
                                Triple(SearchSubTab.YOUTUBE, "YouTube", Icons.Outlined.PlayCircle),
                                Triple(SearchSubTab.LINK, "Link", Icons.Outlined.Link)
                            ).forEach { (tab, label, icon) ->
                                val active = subTab == tab
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onSelectSubTab(tab) }
                                        )
                                        .testTag("search_subtab_${label.lowercase()}"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (active) c.onAcc else c.mute,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        ),
                                        color = if (active) c.onAcc else c.mute
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sub-tab body
            item(key = "search_body") {
                AnimatedContent(
                    targetState = subTab,
                    transitionSpec = {
                        val toRight = targetState == SearchSubTab.LINK
                        (slideInHorizontally(tween(240)) { if (toRight) it / 4 else -it / 4 } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(tween(200)) { if (toRight) -it / 4 else it / 4 } + fadeOut(tween(160)))
                    },
                    label = "searchSubContent"
                ) { activeSub ->
                    if (activeSub == SearchSubTab.YOUTUBE) {
                        YouTubeSearchTabContent(
                            query = searchQuery,
                            quickDiscoveryOpen = quickDiscoveryOpen,
                            onQueryChange = onSearchQueryChange,
                            onToggleQuickDiscovery = { quickDiscoveryOpen = !quickDiscoveryOpen },
                            onSearchYouTube = onSearchYouTube
                        )
                    } else {
                        LinkImportTabContent(
                            linkState = linkState,
                            howItWorksOpen = howItWorksOpen,
                            onToggleHowItWorks = { howItWorksOpen = !howItWorksOpen },
                            onUrlChange = onLinkUrlChange,
                            onPasteClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                if (!pasted.isNullOrBlank()) {
                                    onLinkUrlChange(pasted)
                                }
                            },
                            onSaveCopyChange = onSaveCopyChange,
                            onSubmitLink = onSubmitLink,
                            onSearchYouTube = onSearchYouTube,
                            onOpenTracklistSheet = onOpenTracklistSheet
                        )
                    }
                }
            }

            // Library matches while typing in YouTube tab
            if (subTab == SearchSubTab.YOUTUBE && searchQuery.isNotBlank() && matchingLibrarySongs.isNotEmpty()) {
                item(key = "in_library_hdr") {
                    Text(
                        text = "In your library",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = c.ink,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(items = matchingLibrarySongs, key = { "match_${it.id}" }) { song ->
                    AurixSongRow(
                        song = song,
                        isCurrent = song.id == currentSongId,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YouTubeSearchTabContent(
    query: String,
    quickDiscoveryOpen: Boolean,
    onQueryChange: (String) -> Unit,
    onToggleQuickDiscovery: () -> Unit,
    onSearchYouTube: (String) -> Unit
) {
    val c = LocalTewwColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Frosted pill search box (.sbox)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(99.dp),
            color = c.glass,
            border = BorderStroke(1.dp, c.glassBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = c.acc,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search songs, artists on YouTube…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.mute
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                        cursorBrush = SolidColor(c.acc),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { if (query.isNotBlank()) onSearchYouTube(query.trim()) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("youtube_search_input")
                    )
                }
            }
        }

        // Quick Discovery header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Quick Discovery",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = c.ink
            )
            Surface(
                onClick = onToggleQuickDiscovery,
                shape = RoundedCornerShape(99.dp),
                color = c.line
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = c.ink,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (quickDiscoveryOpen) "Close" else "Open",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.ink
                    )
                }
            }
        }

        AnimatedVisibility(visible = quickDiscoveryOpen) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("VannDa", "Suly Pheng", "Chill Mix", "Khmer top hits", "Lo-fi beats", "Study music")
                    .forEach { chip ->
                        DiscoveryChip(label = chip, onClick = { onSearchYouTube(chip) })
                    }
            }
        }

        if (query.isBlank()) {
            AurixGlassCard(contentPadding = 26.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0x29FF4D4D))
                            .border(1.dp, Color(0x66FF4D4D), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            tint = Color(0xFFFF5B5B),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Search YouTube",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Type a song or artist, then press search. Results open on YouTube. To add a song here, paste its link in the Link tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("VannDa", "Suly Pheng", "Chill Mix").forEach { chip ->
                            DiscoveryChip(label = chip, onClick = { onSearchYouTube(chip) })
                        }
                    }
                }
            }
        } else {
            Surface(
                onClick = { onSearchYouTube(query.trim()) },
                shape = RoundedCornerShape(24.dp),
                color = c.glass,
                border = BorderStroke(1.dp, c.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("youtube_search_launch_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0x29FF4D4D))
                            .border(1.dp, Color(0x66FF4D4D), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            tint = Color(0xFFFF5B5B),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Search “${query.trim()}” on YouTube",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                        Text(
                            text = "Opens in YouTube or browser",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkImportTabContent(
    linkState: LinkImportUiState,
    howItWorksOpen: Boolean,
    onToggleHowItWorks: () -> Unit,
    onUrlChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onSaveCopyChange: (Boolean) -> Unit,
    onSubmitLink: () -> Unit,
    onSearchYouTube: (String) -> Unit,
    onOpenTracklistSheet: () -> Unit
) {
    val c = LocalTewwColors.current
    val detectedProvider = remember(linkState.urlInput) {
        val raw = linkState.urlInput.trim().lowercase()
        val host = raw.substringAfter("://", raw).substringBefore('/')
        LinkImportService.detectStreamingProvider(host)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AurixGlassCard(contentPadding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.acc.copy(alpha = 0.18f))
                        .border(1.dp, c.acc.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SmartDisplay,
                        contentDescription = null,
                        tint = c.acc,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Link import",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = c.ink
                    )
                    Text(
                        text = "Paste a song link from Spotify, YouTube, Apple Music, Deezer or SoundCloud, or a direct audio link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // URL input box (.lbox)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                color = c.glass,
                border = BorderStroke(1.dp, c.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = c.acc,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (linkState.urlInput.isEmpty()) {
                            Text(
                                text = "Paste a link…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.mute
                            )
                        }
                        BasicTextField(
                            value = linkState.urlInput,
                            onValueChange = onUrlChange,
                            singleLine = true,
                            enabled = !linkState.isImporting,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                            cursorBrush = SolidColor(c.acc),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(onGo = { onSubmitLink() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_link_input")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Paste & Import side-by-side pills (.two)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onPasteClick,
                    shape = RoundedCornerShape(99.dp),
                    color = c.line,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("paste_link_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            tint = c.ink,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Paste",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                    }
                }

                Surface(
                    onClick = onSubmitLink,
                    enabled = !linkState.isImporting,
                    shape = RoundedCornerShape(99.dp),
                    color = c.acc,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_link_submit_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = c.onAcc,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (linkState.isImporting) "Working…" else "Import",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.onAcc
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Save a copy switch row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Save a copy",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.ink
                    )
                    Text(
                        text = "For direct audio links, also download the file to this device",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                AurixToggleSwitch(
                    checked = linkState.saveCopyToLibrary,
                    onCheckedChange = onSaveCopyChange,
                    modifier = Modifier.testTag("save_copy_switch")
                )
            }

            // Progress bar & feedback (#lks)
            if (linkState.isImporting) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Downloading… ${(linkState.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.mute
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.line)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(linkState.progress.coerceIn(0.05f, 1f))
                            .clip(RoundedCornerShape(5.dp))
                            .background(c.acc)
                    )
                }
            }

            linkState.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.danger
                )
            }

            linkState.statusMessage?.let { status ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink
                )
                linkState.lastStreamingReference?.let { ref ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        onClick = { onSearchYouTube("${ref.title} ${ref.artist}".trim()) },
                        shape = RoundedCornerShape(99.dp),
                        color = c.line
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = c.ink,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Search on YouTube",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Platform pills (.chips.sc)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(StreamingProvider.SPOTIFY, "Spotify", Color(0xFF1DB954)),
                    Triple(StreamingProvider.YOUTUBE, "YouTube / YT Music", Color(0xFFFF4D4D)),
                    Triple(StreamingProvider.APPLE_MUSIC, "Apple Music", Color(0xFFFF5A6A)),
                    Triple(StreamingProvider.DEEZER, "Deezer", Color(0xFFA238FF)),
                    Triple(StreamingProvider.SOUNDCLOUD, "SoundCloud", Color(0xFFFF7A1A))
                ).forEach { (provider, label, dotColor) ->
                    val highlighted = detectedProvider == provider
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = c.glass,
                        border = BorderStroke(
                            width = if (highlighted) 1.5.dp else 1.dp,
                            color = if (highlighted) dotColor else c.glassBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tracklist import dashed CTA (.tl)
            Surface(
                onClick = onOpenTracklistSheet,
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, c.acc.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_tracklist_import_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.acc.copy(alpha = 0.18f))
                            .border(1.dp, c.acc.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = c.acc,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import tracklist, Spotify CSV or .m3u",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                        Text(
                            text = "Paste song names or pick a CSV or playlist file",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mute
                        )
                    }
                }
            }
        }

        // Collapsible "How link import works" card
        AurixGlassCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "How link import works",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.ink
                )
                Surface(
                    onClick = onToggleHowItWorks,
                    shape = RoundedCornerShape(99.dp),
                    color = c.line
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = c.ink,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (howItWorksOpen) "Close" else "Open",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                    }
                }
            }

            AnimatedVisibility(visible = howItWorksOpen) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "• A direct audio link (like .mp3) is downloaded natively and plays offline. Keep Save a copy on to store it in your library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                    Text(
                        text = "• A Spotify, YouTube, Apple Music, Deezer or SoundCloud link saves the song name to Lists in Library. It matches automatically when you import the MP3.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                    Text(
                        text = "• Streaming services don't allow audio extraction. Export playlists as CSV or paste track names via tracklist import.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.mute
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveryChip(label: String, onClick: () -> Unit) {
    val c = LocalTewwColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = c.glass,
        border = BorderStroke(1.dp, c.glassBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = c.ink,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}
