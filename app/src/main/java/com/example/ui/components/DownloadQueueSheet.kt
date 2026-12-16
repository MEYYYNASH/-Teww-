package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import com.example.ui.theme.LocalTewwColors

@Composable
fun DownloadQueueSheet(
    downloads: List<DownloadRecordEntity>,
    wifiOnlyDownloads: Boolean,
    exportToMusicFolder: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleExportToMusicFolder: (Boolean) -> Unit,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onClearFinished: () -> Unit,
    onPlayCompleted: (DownloadRecordEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onDismiss)

    val activeCount = downloads.count {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
    }
    val hasFinished = downloads.any {
        it.status == DownloadStatus.COMPLETED ||
            it.status == DownloadStatus.FAILED ||
            it.status == DownloadStatus.CANCELED
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("download_queue_sheet"),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Download Queue",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = if (activeCount > 0) {
                                "$activeCount active · 512 KB chunked transfer"
                            } else {
                                "${downloads.size} items in queue & history"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                    if (hasFinished) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.segmentedBg)
                                .clickable(onClick = onClearFinished)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.muted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c.bg)
                            .border(1.dp, c.border, CircleShape)
                            .clickable(onClick = onDismiss)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Close download queue"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CloseIcon(tint = c.text, size = 16.dp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Compact guards row (Wi-Fi only & Music folder export)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.bg)
                        .border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wi-Fi only",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.text
                        )
                        Text(
                            text = "Pause on mobile data",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted
                        )
                    }
                    EditorialSwitch(
                        checked = wifiOnlyDownloads,
                        onCheckedChange = onToggleWifiOnly,
                        modifier = Modifier.testTag("queue_wifi_only_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.bg)
                        .border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save to Music/TEWW Music",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.text
                        )
                        Text(
                            text = "Scoped MediaStore (zero broad permissions)",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.muted
                        )
                    }
                    EditorialSwitch(
                        checked = exportToMusicFolder,
                        onCheckedChange = onToggleExportToMusicFolder,
                        modifier = Modifier.testTag("queue_export_music_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = c.border, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                if (downloads.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No downloads queued yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(downloads, key = { it.id }) { item ->
                            QueueItemCard(
                                record = item,
                                onPause = { onPause(item.id) },
                                onResume = { onResume(item.id) },
                                onCancel = { onCancel(item.id) },
                                onPlay = {
                                    onPlayCompleted(item)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    record: DownloadRecordEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onPlay: () -> Unit
) {
    val c = LocalTewwColors.current
    val progress = if (record.totalBytes > 0L) {
        (record.downloadedBytes.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else if (record.status == DownloadStatus.COMPLETED) 1f else 0f

    val statusColor = when (record.status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> c.accent
        DownloadStatus.PAUSED -> c.accentSecondary
        DownloadStatus.COMPLETED -> Color(0xFF10B981)
        else -> c.coral
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.bg)
            .border(1.dp, c.border, RoundedCornerShape(16.dp))
            .clickable(enabled = record.status == DownloadStatus.COMPLETED, onClick = onPlay)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.artist} · ${record.qualityLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            when (record.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallCircleAction(onClick = onPause, desc = "Pause", bg = c.softTint) {
                            PauseIcon(tint = c.accent, size = 14.dp)
                        }
                        SmallCircleAction(onClick = onCancel, desc = "Cancel", bg = c.segmentedBg) {
                            CloseIcon(tint = c.coral, size = 14.dp)
                        }
                    }
                }
                DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                    SmallCircleAction(onClick = onResume, desc = "Retry or resume", bg = c.accent) {
                        RefreshIcon(tint = c.onAccent, size = 15.dp)
                    }
                }
                DownloadStatus.COMPLETED -> {
                    SmallCircleAction(onClick = onPlay, desc = "Play song", bg = Color(0xFF10B981)) {
                        PlayIcon(tint = Color.White, size = 14.dp)
                    }
                }
            }
        }

        if (record.status == DownloadStatus.DOWNLOADING || record.status == DownloadStatus.QUEUED) {
            Spacer(modifier = Modifier.height(8.dp))
            if (record.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = c.accent,
                    trackColor = c.segmentedBg
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = c.accent,
                    trackColor = c.segmentedBg
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val statusLabel = when (record.status) {
                DownloadStatus.QUEUED -> "Queued"
                DownloadStatus.DOWNLOADING -> {
                    if (record.totalBytes > 0L) {
                        "Downloading ${(progress * 100f).toInt()}%"
                    } else "Resolving stream..."
                }
                DownloadStatus.PAUSED -> record.errorMessage ?: "Paused"
                DownloadStatus.COMPLETED -> record.errorMessage ?: "Saved offline"
                DownloadStatus.FAILED -> record.errorMessage ?: "Failed · Tap retry"
                else -> "Canceled"
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val bytesLabel = when {
                record.totalBytes > 0L && record.status != DownloadStatus.COMPLETED ->
                    "${formatBytesReadable(record.downloadedBytes)} / ${formatBytesReadable(record.totalBytes)}"
                record.downloadedBytes > 0L -> formatBytesReadable(record.downloadedBytes)
                else -> ""
            }
            if (bytesLabel.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = bytesLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.muted
                )
            }
        }
    }
}

@Composable
private fun SmallCircleAction(
    onClick: () -> Unit,
    desc: String,
    bg: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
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
