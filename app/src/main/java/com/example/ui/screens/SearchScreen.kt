package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AudioFileImporter
import com.example.data.local.PlaylistEntity
import com.example.data.local.SongEntity
import com.example.network.OpenMusicTrack
import com.example.network.OpenSearchMode
import com.example.network.ResolvedLinkPreview
import com.example.ui.DiscoverSearchUiState
import com.example.ui.LinkImportUiState
import com.example.ui.SearchSubTab
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.ChevronUpIcon
import com.example.ui.components.CoverArtThumb
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialActionRow
import com.example.ui.components.EditorialPillInput
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.EditorialSegmentedControl
import com.example.ui.components.EditorialSongRow
import com.example.ui.components.EditorialSwitch
import com.example.ui.components.LinkIcon
import com.example.ui.components.ListIcon
import com.example.ui.components.SearchIcon
import com.example.ui.theme.LocalTewwColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    subTab: SearchSubTab,
    searchState: DiscoverSearchUiState,
    songs: List<SongEntity>,
    playlists: List<PlaylistEntity>,
    currentSongId: Long?,
    linkState: LinkImportUiState,
    saveCopyToLibrary: Boolean,
    bottomContentPadding: Dp,
    onSelectSubTab: (SearchSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchMode: (OpenSearchMode) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onDownloadOpenTrack: (OpenMusicTrack) -> Unit,
    onPlaySong: (SongEntity) -> Unit,
    onToggleLike: (SongEntity) -> Unit,
    onRequestAddToList: (SongEntity) -> Unit,
    onRequestEditMetadata: (SongEntity) -> Unit,
    onRequestRemoveSong: (SongEntity) -> Unit,
    onLinkUrlChange: (String) -> Unit,
    onSaveCopyChange: (Boolean) -> Unit,
    onInspectLink: () -> Unit,
    onSaveLinkPreview: (ResolvedLinkPreview, PlaylistEntity?) -> Unit,
    onDownloadDirectLink: (ResolvedLinkPreview) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenTracklistSheet: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val clipboard = LocalClipboardManager.current
    var howItWorksExpanded by rememberSaveable { mutableStateOf(false) }
    var showPlaylistPickerForLink by remember { mutableStateOf(false) }

    val matchingLocalSongs = remember(searchState.query, songs) {
        val q = searchState.query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else songs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "search_header") {
            Column {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Search local & open-source music, or inspect any streaming or audio link.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(16.dp))
                EditorialSegmentedControl(
                    options = listOf("Search Music", "Link Import"),
                    selectedIndex = if (subTab == SearchSubTab.DISCOVER) 0 else 1,
                    onSelect = { idx ->
                        onSelectSubTab(if (idx == 0) SearchSubTab.DISCOVER else SearchSubTab.LINK)
                    },
                    testTagPrefix = "search_segment"
                )
            }
        }

        when (subTab) {
            SearchSubTab.DISCOVER -> {
                item(key = "search_music_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(28.dp))
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorialPillInput(
                                value = searchState.query,
                                onValueChange = onSearchQueryChange,
                                placeholder = "Songs, artists, albums...",
                                leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                                imeAction = ImeAction.Search,
                                onImeAction = { onSubmitSearch(null) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("discover_search_input")
                            )
                            EditorialPrimaryButton(
                                text = if (searchState.isSearching) "..." else "Go",
                                enabled = !searchState.isSearching && searchState.query.isNotBlank(),
                                onClick = { onSubmitSearch(null) },
                                modifier = Modifier.testTag("discover_search_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Search Mode selector: Songs | Artists | Albums
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpenSearchMode.entries.forEach { mode ->
                                val active = searchState.mode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) c.accent else c.bg)
                                        .border(
                                            1.dp,
                                            if (active) c.accent else c.border,
                                            CircleShape
                                        )
                                        .clickable { onSelectSearchMode(mode) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("search_mode_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (active) c.onAccent else c.muted
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val quickTerms = listOf("Lo-Fi Beats", "Chill Jazz", "Acoustic", "Ambient", "Piano")
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickTerms.forEach { term ->
                                val active = searchState.query.equals(term, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) c.softTint else c.bg)
                                        .border(
                                            1.dp,
                                            if (active) c.accent else c.border,
                                            CircleShape
                                        )
                                        .clickable { onSubmitSearch(term) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (active) c.accent else c.text
                                    )
                                }
                            }
                        }

                        searchState.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.coral
                            )
                        }
                    }
                }

                if (matchingLocalSongs.isNotEmpty()) {
                    item(key = "search_local_header") {
                        Text(
                            text = "IN YOUR OFFLINE LIBRARY (${matchingLocalSongs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.accent,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(matchingLocalSongs, key = { "loc_${it.id}" }) { song ->
                        EditorialSongRow(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            onPlay = { onPlaySong(song) },
                            onToggleLike = { onToggleLike(song) },
                            onRequestAddToList = { onRequestAddToList(song) },
                            onRequestEditMetadata = { onRequestEditMetadata(song) },
                            onRequestRemove = { onRequestRemoveSong(song) }
                        )
                    }
                }

                if (searchState.isSearching) {
                    item(key = "search_loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = c.accent,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Searching open catalog (${searchState.mode.label})...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                } else if (searchState.results.isNotEmpty()) {
                    item(key = "search_open_results_header") {
                        Text(
                            text = "OPEN CATALOG · ${searchState.mode.label.uppercase()} (${searchState.results.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(searchState.results, key = { "sr_${it.identifier}" }) { track ->
                        DiscoverTrackListRow(
                            track = track,
                            isResolving = searchState.resolvingTrackId == track.identifier,
                            onDownload = { onDownloadOpenTrack(track) },
                            modifier = Modifier.testTag("open_track_${track.identifier}")
                        )
                    }
                } else if (searchState.hasSearched && searchState.errorMessage == null) {
                    item(key = "search_empty_results") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.card)
                                .border(1.dp, c.border, RoundedCornerShape(20.dp))
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "No open-catalog matches for \"${searchState.query}\". Try another search term or switch to Link Import.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                }
            }

            SearchSubTab.LINK -> {
                item(key = "link_import_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(28.dp))
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Universal Link Import",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Detect platform, extract permitted title & artwork, save to playlists, or download authorized audio files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        EditorialPillInput(
                            value = linkState.urlInput,
                            onValueChange = onLinkUrlChange,
                            placeholder = "Paste YouTube, Spotify, or audio URL...",
                            leadingIcon = { LinkIcon(tint = c.muted, size = 18.dp) },
                            imeAction = ImeAction.Go,
                            onImeAction = onInspectLink,
                            modifier = Modifier.testTag("link_url_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EditorialSecondaryButton(
                                text = "Paste",
                                onClick = {
                                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotEmpty()) {
                                        onLinkUrlChange(pasted)
                                        onShowToast("Link pasted")
                                    } else {
                                        onShowToast("Clipboard is empty")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("link_paste_button")
                            )
                            EditorialPrimaryButton(
                                text = if (linkState.isInspecting) "Inspecting..." else "Inspect",
                                enabled = !linkState.isInspecting && linkState.urlInput.isNotBlank(),
                                onClick = onInspectLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("link_import_button")
                            )
                        }

                        linkState.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.coral
                            )
                        }

                        linkState.statusMessage?.let { status ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.accent
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = c.border, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Save downloaded copy",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text
                                )
                                Text(
                                    text = "Keep direct audio downloads in offline library.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            EditorialSwitch(
                                checked = saveCopyToLibrary,
                                onCheckedChange = onSaveCopyChange,
                                modifier = Modifier.testTag("link_save_copy_switch")
                            )
                        }
                    }
                }

                // Inspected Link Preview Card
                linkState.preview?.let { preview ->
                    item(key = "link_preview_card") {
                        val hue = remember(preview.title, preview.artist) {
                            AudioFileImporter.deterministicHue("${preview.title}::${preview.artist}")
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(c.card)
                                .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                                .padding(18.dp)
                                .testTag("link_preview_card")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.softTint)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = preview.provider.displayName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.accent
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.segmentedBg)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = preview.contentType.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.muted
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CoverArtThumb(
                                    artworkPath = preview.artworkUrl,
                                    hue = hue,
                                    size = 64.dp,
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preview.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = preview.artist,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            if (preview.isDirectDownloadable) {
                                EditorialPrimaryButton(
                                    text = "Download ${preview.formatLabel} to Library",
                                    onClick = { onDownloadDirectLink(preview) },
                                    leadingIcon = { DownloadIcon(tint = c.onAccent, size = 18.dp) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("link_download_direct_button")
                                )
                            } else {
                                Text(
                                    text = "Platform audio stays protected — save this track reference to your playlists or open it on ${preview.provider.displayName}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EditorialPrimaryButton(
                                        text = "Save Track",
                                        onClick = { onSaveLinkPreview(preview, null) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("link_save_reference_button")
                                    )
                                    EditorialSecondaryButton(
                                        text = "Open App",
                                        onClick = { onOpenExternalUrl(preview.sourceUrl) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (playlists.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(CircleShape)
                                            .background(c.bg)
                                            .border(1.dp, c.border, CircleShape)
                                            .clickable { showPlaylistPickerForLink = !showPlaylistPickerForLink }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Add to a specific playlist",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = c.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (showPlaylistPickerForLink) {
                                            ChevronUpIcon(tint = c.muted, size = 16.dp)
                                        } else {
                                            ChevronDownIcon(tint = c.muted, size = 16.dp)
                                        }
                                    }
                                    AnimatedVisibility(visible = showPlaylistPickerForLink) {
                                        Column(
                                            modifier = Modifier.padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            playlists.forEach { pl ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(c.segmentedBg)
                                                        .clickable {
                                                            onSaveLinkPreview(preview, pl)
                                                            showPlaylistPickerForLink = false
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = pl.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                        color = c.text,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    ArrowUpRightIcon(tint = c.accent, size = 15.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "link_source_chips") {
                    val sources = listOf(
                        "YouTube", "YouTube Music", "Spotify", "Apple Music", "Deezer", "SoundCloud", "Direct Audio"
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sources.forEach { source ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.card)
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable {
                                        onShowToast("Paste any $source link above and tap Inspect")
                                    }
                                    .padding(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = source,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.muted
                                )
                            }
                        }
                    }
                }

                item(key = "link_import_tracklist_row") {
                    EditorialActionRow(
                        title = "Import tracklist or CSV",
                        subtitle = "Paste songs or open a playlist file",
                        onClick = onOpenTracklistSheet,
                        leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) },
                        modifier = Modifier.testTag("search_import_tracklist_row")
                    )
                }

                item(key = "link_how_it_works_row") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(20.dp))
                            .clickable { howItWorksExpanded = !howItWorksExpanded }
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                            .testTag("how_link_import_works_row")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "How universal link import works",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.text,
                                modifier = Modifier.weight(1f)
                            )
                            if (howItWorksExpanded) {
                                ChevronUpIcon(tint = c.muted, size = 18.dp)
                            } else {
                                ChevronDownIcon(tint = c.muted, size = 18.dp)
                            }
                        }
                        AnimatedVisibility(visible = howItWorksExpanded) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Authorized direct audio URLs (.mp3, .flac, .wav, .aac, .ogg, .m4a) download into your offline library via the Download Manager. Links from YouTube, YouTube Music, Spotify, Apple Music, Deezer, or SoundCloud inspect public metadata, let you save tracks to playlists, and open the original app without bypassing DRM.",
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
}
