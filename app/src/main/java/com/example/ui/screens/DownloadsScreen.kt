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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import com.example.ui.components.ChevronLeftIcon
import com.example.ui.components.CloseIcon
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialSwitch
import com.example.ui.components.PauseIcon
import com.example.ui.components.PlayIcon
import com.example.ui.components.TrashIcon
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.LocalTewwColors

@Composable
fun DownloadsScreen(
    downloads: List<DownloadRecordEntity>,
    storageBytes: Long,
    wifiOnlyDownloads: Boolean,
    exportToMusicFolder: Boolean,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleExportToMusicFolder: (Boolean) -> Unit,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onDeleteRecord: (Long) -> Unit,
    onClearFinished: () -> Unit,
    onPlayCompleted: (DownloadRecordEntity) -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onBack)

    val activeCount = downloads.count {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
    }
    val hasFinished = downloads.any {
        it.status == DownloadStatus.COMPLETED ||
            it.status == DownloadStatus.FAILED ||
            it.status == DownloadStatus.CANCELED
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("downloads_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "downloads_header") {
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
                        .clickable(onClick = onBack)
                        .testTag("downloads_back_button")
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
                        text = "OFFLINE AUDIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent
                    )
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.text
                    )
                }

                if (hasFinished) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.card)
                            .border(1.dp, c.border, CircleShape)
                            .clickable(onClick = onClearFinished)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("downloads_clear_history")
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.muted
                        )
                    }
                }
            }
        }

        // Storage & Queue summary card
        item(key = "downloads_summary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Device audio storage",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatBytesReadable(storageBytes),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.text
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.softTint)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (activeCount > 0) "$activeCount active" else "${downloads.size} total",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent
                    )
                }
            }
        }

        // Wi-Fi only & MediaStore Music/TEWW Music export switches
        item(key = "downloads_guards_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save to Music/TEWW Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "Export downloaded audio via Android MediaStore (zero broad permissions)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    EditorialSwitch(
                        checked = exportToMusicFolder,
                        onCheckedChange = onToggleExportToMusicFolder,
                        modifier = Modifier.testTag("downloads_export_music_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wi-Fi only downloads",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text
                        )
                        Text(
                            text = "Pause new transfers automatically on cellular data",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    EditorialSwitch(
                        checked = wifiOnlyDownloads,
                        onCheckedChange = onToggleWifiOnly,
                        modifier = Modifier.testTag("downloads_wifi_only_switch")
                    )
                }
            }
        }

        if (downloads.isEmpty()) {
            item(key = "downloads_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(28.dp))
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(c.softTint),
                        contentAlignment = Alignment.Center
                    ) {
                        DownloadIcon(tint = c.accent, size = 26.dp)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No downloads yet",
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Download authorized direct audio links or tracks from your self-hosted server. Pause and resume anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
            }
        } else {
            items(downloads, key = { it.id }) { item ->
                DownloadRecordCard(
                    record = item,
                    onPause = { onPause(item.id) },
                    onResume = { onResume(item.id) },
                    onCancel = { onCancel(item.id) },
                    onDelete = { onDeleteRecord(item.id) },
                    onPlay = { onPlayCompleted(item) }
                )
            }
        }
    }
}

@Composable
private fun DownloadRecordCard(
    record: DownloadRecordEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit
) {
    val c = LocalTewwColors.current
    val progress = if (record.totalBytes > 0L) {
        (record.downloadedBytes.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else if (record.status == DownloadStatus.COMPLETED) 1f else 0.08f

    val statusColor = when (record.status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> c.accent
        DownloadStatus.PAUSED -> c.accentSecondary
        DownloadStatus.COMPLETED -> c.accent
        DownloadStatus.FAILED, DownloadStatus.CANCELED -> c.coral
        else -> c.muted
    }

    val statusText = when (record.status) {
        DownloadStatus.QUEUED -> "Queued"
        DownloadStatus.DOWNLOADING -> "Downloading"
        DownloadStatus.PAUSED -> "Paused"
        DownloadStatus.COMPLETED -> "Saved to library"
        DownloadStatus.FAILED -> record.errorMessage ?: "Failed"
        DownloadStatus.CANCELED -> "Canceled"
        else -> record.status
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(22.dp))
            .clickable(enabled = record.status == DownloadStatus.COMPLETED, onClick = onPlay)
            .padding(16.dp)
            .testTag("download_item_${record.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = record.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.segmentedBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = record.qualityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            when (record.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconCircleButton(
                            onClick = onPause,
                            desc = "Pause download",
                            bg = c.softTint
                        ) { PauseIcon(tint = c.accent, size = 16.dp) }
                        IconCircleButton(
                            onClick = onCancel,
                            desc = "Cancel download",
                            bg = c.segmentedBg
                        ) { CloseIcon(tint = c.coral, size = 16.dp) }
                    }
                }

                DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconCircleButton(
                            onClick = onResume,
                            desc = "Resume download",
                            bg = c.accent
                        ) { PlayIcon(tint = c.onAccent, size = 16.dp) }
                        IconCircleButton(
                            onClick = onDelete,
                            desc = "Remove download",
                            bg = c.segmentedBg
                        ) { TrashIcon(tint = c.muted, size = 16.dp) }
                    }
                }

                DownloadStatus.COMPLETED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconCircleButton(
                            onClick = onPlay,
                            desc = "Play downloaded song",
                            bg = c.accent
                        ) { PlayIcon(tint = c.onAccent, size = 16.dp) }
                        IconCircleButton(
                            onClick = onDelete,
                            desc = "Remove from history",
                            bg = c.segmentedBg
                        ) { TrashIcon(tint = c.muted, size = 16.dp) }
                    }
                }

                DownloadStatus.CANCELED -> {
                    IconCircleButton(
                        onClick = onDelete,
                        desc = "Delete record",
                        bg = c.segmentedBg
                    ) { TrashIcon(tint = c.muted, size = 16.dp) }
                }
            }
        }

        if (record.status == DownloadStatus.DOWNLOADING || record.status == DownloadStatus.PAUSED) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = statusColor,
                trackColor = c.segmentedBg
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val sizeLabel = when {
                record.totalBytes > 0L && record.status != DownloadStatus.COMPLETED ->
                    "${formatBytesReadable(record.downloadedBytes)} / ${formatBytesReadable(record.totalBytes)}"
                record.downloadedBytes > 0L -> formatBytesReadable(record.downloadedBytes)
                else -> ""
            }
            if (sizeLabel.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = sizeLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
        }
    }
}

@Composable
private fun IconCircleButton(
    onClick: () -> Unit,
    desc: String,
    bg: androidx.compose.ui.graphics.Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = desc
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
