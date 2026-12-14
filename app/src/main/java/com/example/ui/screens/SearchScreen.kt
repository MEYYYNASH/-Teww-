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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.local.SongEntity
import com.example.ui.LinkImportUiState
import com.example.ui.SearchSubTab
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronDownIcon
import com.example.ui.components.ChevronUpIcon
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
    searchQuery: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    linkState: LinkImportUiState,
    saveCopyToLibrary: Boolean,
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
    onShowToast: (String) -> Unit
) {
    val c = LocalTewwColors.current
    val clipboard = LocalClipboardManager.current
    var howItWorksExpanded by rememberSaveable { mutableStateOf(false) }

    val matchingLocalSongs = remember(searchQuery, songs) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else songs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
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
        // Editorial header: Title + subtitle + two-option segmented control
        item(key = "search_header") {
            Column {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displaySmall,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Find tracks on YouTube or bring in a link.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.muted
                )
                Spacer(modifier = Modifier.height(18.dp))
                EditorialSegmentedControl(
                    options = listOf("YouTube", "Link"),
                    selectedIndex = if (subTab == SearchSubTab.YOUTUBE) 0 else 1,
                    onSelect = { idx ->
                        onSelectSubTab(if (idx == 0) SearchSubTab.YOUTUBE else SearchSubTab.LINK)
                    },
                    testTagPrefix = "search_segment"
                )
            }
        }

        if (subTab == SearchSubTab.LINK) {
            // Link tab: one white card with Paste a link, pill input, Paste + Import side by side, Save a copy toggle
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
                        text = "Paste a link",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    EditorialPillInput(
                        value = linkState.urlInput,
                        onValueChange = onLinkUrlChange,
                        placeholder = "https://...",
                        leadingIcon = { LinkIcon(tint = c.muted, size = 18.dp) },
                        imeAction = ImeAction.Go,
                        onImeAction = onSubmitLink,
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
                            text = if (linkState.isImporting) "Importing..." else "Import",
                            enabled = !linkState.isImporting && linkState.urlInput.isNotBlank(),
                            onClick = onSubmitLink,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("link_import_button")
                        )
                    }

                    if (linkState.isImporting) {
                        Spacer(modifier = Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { linkState.progress.coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = c.accent,
                            trackColor = c.segmentedBg
                        )
                    }

                    linkState.errorMessage?.let { err ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.text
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

                    linkState.lastStreamingReference?.let { ref ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.softTint)
                                .clickable { onSearchYouTube("${ref.title} ${ref.artist}".trim()) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Search \"${ref.title}\" on YouTube",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            ArrowUpRightIcon(tint = c.accent, size = 16.dp)
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = c.border, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                text = "Keep downloaded audio in your device library.",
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

            // Source chips under the card
            item(key = "link_source_chips") {
                val sources = listOf("Spotify", "YouTube", "Apple Music", "Deezer", "SoundCloud")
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
                                    onShowToast("Paste a $source link above to save its track to Lists")
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = source,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.muted
                            )
                        }
                    }
                }
            }

            // Row for "Import tracklist or CSV"
            item(key = "link_import_tracklist_row") {
                EditorialActionRow(
                    title = "Import tracklist or CSV",
                    subtitle = "Paste songs or open a playlist file",
                    onClick = onOpenTracklistSheet,
                    leadingIcon = { ListIcon(tint = c.accent, size = 20.dp) },
                    modifier = Modifier.testTag("search_import_tracklist_row")
                )
            }

            // Collapsible "How link import works" row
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
                            text = "How link import works",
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
                                text = "Direct audio links (.mp3, .m4a, .wav, .flac, .ogg) download straight to this device so you can play them offline. Streaming links from Spotify, YouTube, Apple Music, Deezer, or SoundCloud save the track title and artist to your Lists without extracting audio.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                }
            }
        } else {
            // YouTube tab: pill search input, quick chips (VannDa, Suly Pheng, Chill Mix), result row
            item(key = "youtube_search_input") {
                EditorialPillInput(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Search songs or artists",
                    leadingIcon = { SearchIcon(tint = c.muted, size = 18.dp) },
                    imeAction = ImeAction.Search,
                    onImeAction = {
                        if (searchQuery.isNotBlank()) onSearchYouTube(searchQuery.trim())
                    },
                    modifier = Modifier.testTag("youtube_search_input")
                )
            }

            item(key = "youtube_quick_chips") {
                val quickChips = listOf("VannDa", "Suly Pheng", "Chill Mix")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickChips.forEach { chip ->
                        val active = searchQuery.equals(chip, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.softTint else c.card)
                                .border(
                                    width = 1.dp,
                                    color = if (active) c.accent else c.border,
                                    shape = CircleShape
                                )
                                .clickable { onSearchQueryChange(chip) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("quick_chip_${chip.lowercase().replace(' ', '_')}")
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) c.accent else c.text
                            )
                        }
                    }
                }
            }

            item(key = "youtube_result_row") {
                val trimmed = searchQuery.trim()
                val rowLabel = if (trimmed.isNotEmpty()) {
                    "Search \"$trimmed\" on YouTube"
                } else {
                    "Search on YouTube"
                }
                EditorialActionRow(
                    title = rowLabel,
                    subtitle = "Opens in YouTube or your browser",
                    onClick = { onSearchYouTube(trimmed) },
                    leadingIcon = { SearchIcon(tint = c.accent, size = 20.dp) },
                    trailing = { ArrowUpRightIcon(tint = c.muted, size = 20.dp) },
                    modifier = Modifier.testTag("youtube_search_result_row")
                )
            }

            if (matchingLocalSongs.isNotEmpty()) {
                item(key = "local_search_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "IN YOUR LIBRARY",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                items(matchingLocalSongs, key = { it.id }) { song ->
                    EditorialSongRow(
                        song = song,
                        isCurrent = currentSongId == song.id,
                        onPlay = { onPlaySong(song) },
                        onToggleLike = { onToggleLike(song) },
                        onRequestAddToList = { onRequestAddToList(song) },
                        onRequestRemove = { onRequestRemoveSong(song) }
                    )
                }
            }
        }
    }
}
