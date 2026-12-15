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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.AppConfig
import com.example.BuildConfig
import com.example.network.ApkDownloadState
import com.example.network.GitHubReleaseItem
import com.example.ui.ReleasesUiState
import com.example.ui.components.ArrowUpRightIcon
import com.example.ui.components.ChevronLeftIcon
import com.example.ui.components.DownloadIcon
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.components.EditorialSecondaryButton
import com.example.ui.components.RefreshIcon
import com.example.ui.components.TagReleaseIcon
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.LocalTewwColors

@Composable
fun ReleasesScreen(
    releasesState: ReleasesUiState,
    apkDownloadStates: Map<String, ApkDownloadState>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDownloadApkInApp: (GitHubReleaseItem) -> Unit,
    onCancelApkDownload: (String) -> Unit,
    onOpenSystemDownloads: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val c = LocalTewwColors.current
    BackHandler(onBack = onBack)

    val latestRelease = releasesState.releases.firstOrNull { it.isLatest }
        ?: releasesState.releases.firstOrNull()
    val hasUpdate = latestRelease?.isNewerThanInstalled == true

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("releases_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Navigation Bar
        item(key = "releases_top_bar") {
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
                        .testTag("releases_back_button")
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
                        text = "UPDATES & VERSIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.accent
                    )
                    Text(
                        text = "Releases",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.text
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.card)
                        .border(1.dp, c.border, CircleShape)
                        .clickable(enabled = !releasesState.isLoading, onClick = onRefresh)
                        .testTag("releases_refresh_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Check for updates"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (releasesState.isLoading) {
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

        // Installed version & quick update banner
        item(key = "releases_status_banner") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(c.card)
                    .border(
                        width = 1.dp,
                        color = if (hasUpdate) c.accent.copy(alpha = 0.55f) else c.border,
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(c.softTint),
                        contentAlignment = Alignment.Center
                    ) {
                        TagReleaseIcon(tint = c.accent, size = 22.dp)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Installed: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text
                        )
                        Text(
                            text = "GitHub · ${AppConfig.GITHUB_REPO}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = when {
                            releasesState.isLoading -> "Checking..."
                            hasUpdate -> "Update available: v${latestRelease?.versionName}"
                            releasesState.releases.isNotEmpty() -> "Up to date"
                            else -> "Open-source builds"
                        },
                        bgColor = if (hasUpdate) c.accent else c.softTint,
                        textColor = if (hasUpdate) c.onAccent else c.accent
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onOpenUrl(AppConfig.GITHUB_RELEASES_URL) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GitHub",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.muted
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        ArrowUpRightIcon(tint = c.muted, size = 14.dp)
                    }
                }

                if (hasUpdate && latestRelease != null && latestRelease.apkDownloadUrl != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = c.border, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    ApkDownloadActionBlock(
                        release = latestRelease,
                        downloadState = apkDownloadStates[latestRelease.tagName] ?: ApkDownloadState.Idle,
                        primaryIdleLabel = "Download & Update (${latestRelease.tagName})",
                        onDownloadInApp = { onDownloadApkInApp(latestRelease) },
                        onCancel = { onCancelApkDownload(latestRelease.tagName) },
                        onOpenDownloads = onOpenSystemDownloads,
                        onOpenBrowser = { onOpenUrl(latestRelease.apkDownloadUrl) }
                    )
                }
            }
        }

        if (releasesState.isLoading && releasesState.releases.isEmpty()) {
            item(key = "releases_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(24.dp))
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = c.accent,
                            strokeWidth = 2.4.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Checking GitHub Releases...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.muted
                        )
                    }
                }
            }
        }

        releasesState.errorMessage?.let { err ->
            item(key = "releases_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(c.card)
                        .border(1.dp, c.coral.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Couldn't load release history",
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
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialPrimaryButton(
                            text = "Retry",
                            onClick = onRefresh,
                            modifier = Modifier.weight(1f)
                        )
                        EditorialSecondaryButton(
                            text = "Open GitHub",
                            onClick = { onOpenUrl(AppConfig.GITHUB_RELEASES_URL) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (releasesState.releases.isNotEmpty()) {
            item(key = "releases_count_label") {
                Text(
                    text = "ALL RELEASES (${releasesState.releases.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.muted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            items(releasesState.releases, key = { it.tagName }) { release ->
                ReleaseHistoryCard(
                    release = release,
                    downloadState = apkDownloadStates[release.tagName] ?: ApkDownloadState.Idle,
                    onDownloadInApp = { onDownloadApkInApp(release) },
                    onCancelDownload = { onCancelApkDownload(release.tagName) },
                    onOpenSystemDownloads = onOpenSystemDownloads,
                    onOpenBrowserApk = { url -> onOpenUrl(url) },
                    onOpenReleasePage = { onOpenUrl(release.releasePageUrl) }
                )
            }
        } else if (!releasesState.isLoading && releasesState.errorMessage == null && releasesState.hasLoadedOnce) {
            item(key = "releases_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(24.dp))
                        .padding(22.dp)
                ) {
                    Text(
                        text = "No published releases yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.text
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Push to GitHub or trigger the Release Build workflow to publish v${BuildConfig.VERSION_NAME} with an installable APK.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
            }
        }

        // How in-app APK updates install
        item(key = "releases_install_tip") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = "HOW TO INSTALL UPDATES",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "1. Tap Download APK to save the update into your device's Downloads folder.\n" +
                        "2. Tap Open Downloads to Install (or tap the finished download notification) to launch Android's package installer.\n" +
                        "3. If switching from an older differently signed build causes a package conflict, uninstall the old build once — future releases from ${AppConfig.GITHUB_REPO} update directly in place.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted
                )
            }
        }
    }
}

@Composable
private fun ReleaseHistoryCard(
    release: GitHubReleaseItem,
    downloadState: ApkDownloadState,
    onDownloadInApp: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenSystemDownloads: () -> Unit,
    onOpenBrowserApk: (String) -> Unit,
    onOpenReleasePage: () -> Unit
) {
    val c = LocalTewwColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.card)
            .border(
                width = 1.dp,
                color = if (release.isLatest) c.accent.copy(alpha = 0.45f) else c.border,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(20.dp)
            .testTag("release_card_${release.tagName}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                label = release.tagName,
                bgColor = c.segmentedBg,
                textColor = c.text
            )
            if (release.isLatest) {
                StatusPill(label = "Latest", bgColor = c.accent, textColor = c.onAccent)
            }
            if (release.isInstalled) {
                StatusPill(label = "Installed", bgColor = c.softTint, textColor = c.accentSecondary)
            }
            if (release.isPrerelease) {
                StatusPill(label = "Pre-release", bgColor = c.segmentedBg, textColor = c.coral)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = release.publishedDate,
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = release.title,
            style = MaterialTheme.typography.titleLarge,
            color = c.text
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = release.changelog,
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = c.border, thickness = 1.dp)
        Spacer(modifier = Modifier.height(14.dp))

        if (release.apkFileName != null) {
            val sizeText = if (release.apkSizeBytes > 0L) {
                " \u00B7 ${formatBytesReadable(release.apkSizeBytes)}"
            } else ""
            Text(
                text = "${release.apkFileName}$sizeText",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (release.apkDownloadUrl != null) {
            ApkDownloadActionBlock(
                release = release,
                downloadState = downloadState,
                primaryIdleLabel = if (release.isNewerThanInstalled) "Download & Update" else "Download APK",
                onDownloadInApp = onDownloadInApp,
                onCancel = onCancelDownload,
                onOpenDownloads = onOpenSystemDownloads,
                onOpenBrowser = { onOpenBrowserApk(release.apkDownloadUrl) },
                secondaryActionLabel = "Release Notes",
                onSecondaryAction = onOpenReleasePage
            )
        } else {
            EditorialSecondaryButton(
                text = "Open Release on GitHub",
                onClick = onOpenReleasePage,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ApkDownloadActionBlock(
    release: GitHubReleaseItem,
    downloadState: ApkDownloadState,
    primaryIdleLabel: String,
    onDownloadInApp: () -> Unit,
    onCancel: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenBrowser: () -> Unit,
    secondaryActionLabel: String = "Browser",
    onSecondaryAction: () -> Unit = onOpenBrowser
) {
    val c = LocalTewwColors.current
    when (downloadState) {
        is ApkDownloadState.Downloading -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                val hasTotal = downloadState.totalBytes > 0L
                val pct = (downloadState.progressFraction * 100f).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasTotal) "Downloading update ($pct%)..." else "Downloading update...",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent
                    )
                    val progressText = if (hasTotal) {
                        "${formatBytesReadable(downloadState.bytesDownloaded)} / ${formatBytesReadable(downloadState.totalBytes)}"
                    } else {
                        formatBytesReadable(downloadState.bytesDownloaded)
                    }
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (hasTotal) {
                    LinearProgressIndicator(
                        progress = { downloadState.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = c.accent,
                        trackColor = c.segmentedBg
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = c.accent,
                        trackColor = c.segmentedBg
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                EditorialSecondaryButton(
                    text = "Cancel Download",
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_apk_${release.tagName}")
                )
            }
        }

        is ApkDownloadState.Completed -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Saved to Downloads: ${downloadState.fileName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.accent
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialPrimaryButton(
                        text = "Open Downloads to Install",
                        onClick = onOpenDownloads,
                        modifier = Modifier
                            .weight(1.45f)
                            .testTag("install_apk_${release.tagName}")
                    )
                    EditorialSecondaryButton(
                        text = "Browser",
                        onClick = onOpenBrowser,
                        modifier = Modifier.weight(0.75f)
                    )
                }
            }
        }

        is ApkDownloadState.Failed -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = downloadState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.coral
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialPrimaryButton(
                        text = "Retry Download",
                        onClick = onDownloadInApp,
                        modifier = Modifier.weight(1.1f)
                    )
                    EditorialSecondaryButton(
                        text = "Browser",
                        onClick = onOpenBrowser,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }

        ApkDownloadState.Idle -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EditorialPrimaryButton(
                    text = primaryIdleLabel,
                    onClick = onDownloadInApp,
                    leadingIcon = { DownloadIcon(tint = c.onAccent, size = 18.dp) },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("download_apk_${release.tagName}")
                )
                EditorialSecondaryButton(
                    text = secondaryActionLabel,
                    onClick = onSecondaryAction,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    bgColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1
        )
    }
}
