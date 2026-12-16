package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LyricsParser
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.khmerSafeTextStyle
import java.util.Locale
import kotlin.math.roundToInt

private data class EditableSyncLine(
    val timeMs: Long?,
    val text: String
)

private fun formatLrcTag(timeMs: Long): String {
    val safe = timeMs.coerceAtLeast(0L)
    val mins = (safe / 60_000L).toInt()
    val secs = ((safe % 60_000L) / 1000L).toInt()
    val hundredths = ((safe % 1000L) / 10L).toInt()
    return String.format(Locale.US, "[%02d:%02d.%02d]", mins, secs, hundredths)
}

private fun parseEditableSyncLines(rawLyrics: String?): List<EditableSyncLine> {
    if (rawLyrics.isNullOrBlank()) return emptyList()
    val parsed = LyricsParser.parse(rawLyrics)
    if (parsed.isSynced && parsed.lines.isNotEmpty()) {
        return parsed.lines.map { EditableSyncLine(timeMs = it.timeMs, text = it.text) }
    }
    return rawLyrics.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("[") }
        .map { EditableSyncLine(timeMs = null, text = it) }
}

private fun buildLrcFromLines(lines: List<EditableSyncLine>): String {
    return lines.joinToString("\n") { line ->
        val stamp = line.timeMs?.let { formatLrcTag(it) + " " } ?: ""
        "$stamp${line.text}"
    }
}

/**
 * Built-in Interactive LRC Sync Timestamp Editor:
 * - Tap-to-Stamp [mm:ss.xx] at live playback position with auto-advance
 * - Fine ±100ms nudge per line & ±250ms global offset shift
 * - Raw text edit fallback for pasting/cleaning lines
 */
@Composable
fun LrcSyncEditorSheet(
    songTitle: String,
    initialLyrics: String?,
    currentPositionMs: Long,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSaveLyrics: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    var rawMode by remember { mutableStateOf(false) }
    var rawText by remember(initialLyrics) { mutableStateOf(initialLyrics.orEmpty()) }
    val syncLines = remember(initialLyrics) {
        mutableStateListOf<EditableSyncLine>().apply {
            addAll(parseEditableSyncLines(initialLyrics))
        }
    }
    var selectedCursor by remember(initialLyrics) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedCursor, syncLines.size) {
        if (syncLines.isNotEmpty() && selectedCursor in syncLines.indices) {
            listState.animateScrollToItem(selectedCursor.coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
            .testTag("lrc_sync_editor_sheet"),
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
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LRC Sync Studio",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "$songTitle · ${formatLrcTag(currentPositionMs)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = c.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (rawMode) c.softTint else c.segmentedBg)
                                .border(1.dp, if (rawMode) c.accent else c.border, CircleShape)
                                .clickable {
                                    if (!rawMode) {
                                        rawText = buildLrcFromLines(syncLines)
                                        rawMode = true
                                    } else {
                                        syncLines.clear()
                                        syncLines.addAll(parseEditableSyncLines(rawText))
                                        selectedCursor = 0
                                        rawMode = false
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (rawMode) "Sync View" else "Raw Text",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (rawMode) c.accent else c.text
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            CloseIcon(tint = c.muted, size = 18.dp)
                        }
                    }
                }

                // Inline Transport Controls for Live Stamping
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.bg.copy(alpha = 0.7f))
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(c.segmentedBg)
                                .clickable { onSeekTo((currentPositionMs - 5_000L).coerceAtLeast(0L)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Replay5, contentDescription = "Back 5s", tint = c.text, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(c.accent)
                                .clickable(onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isPlaying) {
                                PauseIcon(tint = c.onAccent, size = 18.dp)
                            } else {
                                PlayIcon(tint = c.onAccent, size = 18.dp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(c.segmentedBg)
                                .clickable { onSeekTo(currentPositionMs + 5_000L) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Forward5, contentDescription = "Forward 5s", tint = c.text, modifier = Modifier.size(20.dp))
                        }
                    }

                    if (!rawMode && syncLines.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.accent)
                                .clickable {
                                    val idx = selectedCursor.coerceIn(0, syncLines.lastIndex)
                                    syncLines[idx] = syncLines[idx].copy(timeMs = currentPositionMs)
                                    if (idx < syncLines.lastIndex) {
                                        selectedCursor = idx + 1
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("lrc_stamp_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Stamp Line",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.onAccent
                                )
                            }
                        }
                    }
                }

                if (rawMode) {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        placeholder = { Text("[00:12.40] Paste or type lyrics line by line", color = c.muted) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.text,
                            unfocusedTextColor = c.text
                        )
                    )
                } else if (syncLines.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.bg.copy(alpha = 0.55f))
                            .border(1.dp, c.border, RoundedCornerShape(18.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No lyric lines yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "Switch to Raw Text to paste lyrics, then jump back to Stamp Line to sync timestamps in real time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                } else {
                    // Quick Nudge Controls for Active Line + Global Shift
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val activeLine = syncLines.getOrNull(selectedCursor)
                        NudgeSyncChip(
                            label = "Line -100ms",
                            enabled = activeLine?.timeMs != null,
                            onClick = {
                                val cur = syncLines.getOrNull(selectedCursor) ?: return@NudgeSyncChip
                                val t = cur.timeMs ?: return@NudgeSyncChip
                                syncLines[selectedCursor] = cur.copy(timeMs = (t - 100L).coerceAtLeast(0L))
                            }
                        )
                        NudgeSyncChip(
                            label = "Line +100ms",
                            enabled = activeLine?.timeMs != null,
                            onClick = {
                                val cur = syncLines.getOrNull(selectedCursor) ?: return@NudgeSyncChip
                                val t = cur.timeMs ?: return@NudgeSyncChip
                                syncLines[selectedCursor] = cur.copy(timeMs = t + 100L)
                            }
                        )
                        NudgeSyncChip(
                            label = "All -250ms",
                            enabled = syncLines.any { it.timeMs != null },
                            onClick = {
                                for (i in syncLines.indices) {
                                    val t = syncLines[i].timeMs
                                    if (t != null) syncLines[i] = syncLines[i].copy(timeMs = (t - 250L).coerceAtLeast(0L))
                                }
                            }
                        )
                        NudgeSyncChip(
                            label = "All +250ms",
                            enabled = syncLines.any { it.timeMs != null },
                            onClick = {
                                for (i in syncLines.indices) {
                                    val t = syncLines[i].timeMs
                                    if (t != null) syncLines[i] = syncLines[i].copy(timeMs = t + 250L)
                                }
                            }
                        )
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.bg.copy(alpha = 0.55f))
                            .border(1.dp, c.border, RoundedCornerShape(18.dp))
                    ) {
                        itemsIndexed(syncLines, key = { idx, _ -> "sync_line_$idx" }) { index, line ->
                            val isSelected = index == selectedCursor
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) c.softTint else Color.Transparent)
                                    .clickable {
                                        selectedCursor = index
                                        if (line.timeMs != null) onSeekTo(line.timeMs)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (line.timeMs != null) c.accent.copy(alpha = 0.16f) else c.segmentedBg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = line.timeMs?.let { formatLrcTag(it) } ?: "[--:--.--]",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = if (line.timeMs != null) c.accent else c.muted
                                    )
                                }
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) c.accent else c.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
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
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    EditorialPrimaryButton(
                        text = "Save Synced LRC",
                        onClick = {
                            val result = if (rawMode) rawText else buildLrcFromLines(syncLines)
                            onSaveLyrics(result)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("lrc_sync_save_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun NudgeSyncChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val c = LocalTewwColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (enabled) c.segmentedBg else c.segmentedBg.copy(alpha = 0.4f))
            .border(1.dp, c.border, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) c.text else c.muted
        )
    }
}

/**
 * In-App Draggable Floating Mini-Lyrics PiP Pill Overlay.
 * Displays live synced lyrics + optional Khmer translation while browsing Home, Search, or Library.
 * Conforms strictly to Google Play policy (in-app overlay, zero SYSTEM_ALERT_WINDOW permission).
 */
@Composable
fun FloatingMiniLyricsPill(
    songTitle: String,
    lyricLine: String,
    khmerLine: String?,
    khmerFontOption: KhmerFontOption,
    accentColor: Color,
    onOpenPlayer: () -> Unit,
    onCloseOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTewwColors.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        val pillMaxWidthPx = with(density) { 320.dp.toPx() }
        val pillHeightEstPx = with(density) { 78.dp.toPx() }
        val maxX = (with(density) { maxWidth.toPx() } - pillMaxWidthPx).coerceAtLeast(0f)
        val maxY = (with(density) { maxHeight.toPx() } - pillHeightEstPx).coerceAtLeast(0f)

        var offsetX by remember { mutableFloatStateOf(with(density) { 8.dp.toPx() }) }
        var offsetY by remember { mutableFloatStateOf(with(density) { 54.dp.toPx() }) }

        Row(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .widthIn(min = 210.dp, max = 320.dp)
                .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = accentColor.copy(alpha = 0.35f))
                .clip(RoundedCornerShape(24.dp))
                .background(c.cardOpaque.copy(alpha = 0.92f))
                .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .pointerInput(maxX, maxY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxY)
                    }
                }
                .clickable(onClick = onOpenPlayer)
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                .testTag("floating_mini_lyrics_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Drag mini lyrics",
                tint = c.muted,
                modifier = Modifier.size(16.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = songTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedContent(
                    targetState = lyricLine,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()).togetherWith(slideOutVertically { -it / 2 } + fadeOut())
                    },
                    label = "miniLyricsText"
                ) { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!khmerLine.isNullOrBlank()) {
                    Text(
                        text = khmerLine,
                        style = khmerSafeTextStyle(khmerFontOption, 12.sp, FontWeight.Medium),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCloseOverlay)
                    .testTag("floating_mini_lyrics_close")
                    .semantics { role = Role.Button; contentDescription = "Close mini lyrics overlay" },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close mini lyrics", tint = c.muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}
