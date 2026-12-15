package com.example.network

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val downloadId: Long,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : ApkDownloadState {
        val progressFraction: Float
            get() = if (totalBytes > 0L) {
                (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    data class Completed(
        val downloadId: Long,
        val fileName: String
    ) : ApkDownloadState

    data class Failed(val message: String) : ApkDownloadState
}

sealed interface StartApkDownloadOutcome {
    data class Started(val downloadId: Long, val fileName: String) : StartApkDownloadOutcome
    data class FallbackToBrowser(val url: String) : StartApkDownloadOutcome
    data class Rejected(val message: String) : StartApkDownloadOutcome
}

/**
 * Downloads GitHub Release APKs directly via Android's system DownloadManager into the public
 * Downloads folder with a live system notification and real-time progress tracking inside TEWW Music.
 *
 * Uses zero restricted permissions (no REQUEST_INSTALL_PACKAGES, no WRITE_EXTERNAL_STORAGE).
 * Once downloaded, users tap the system download notification or "Open Downloads to Install" to let
 * Android's system Downloads / Package Installer safely update the app.
 */
class ApkUpdateDownloader(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val downloadManager: DownloadManager? =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    private val _states = MutableStateFlow<Map<String, ApkDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, ApkDownloadState>> = _states.asStateFlow()

    private val pollJobs = ConcurrentHashMap<String, Job>()

    fun startDownload(release: GitHubReleaseItem): StartApkDownloadOutcome {
        val apkUrl = release.apkDownloadUrl?.trim().orEmpty()
        if (!isTrustedReleaseApkUrl(apkUrl)) {
            return StartApkDownloadOutcome.Rejected("Release does not have a valid HTTPS GitHub APK asset.")
        }

        // On Android 7–9 (API < 29), writing to public Downloads via DownloadManager requires legacy
        // storage permission. Fall back cleanly to the system browser without asking for broad storage permissions.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return StartApkDownloadOutcome.FallbackToBrowser(apkUrl)
        }

        val dm = downloadManager ?: return StartApkDownloadOutcome.FallbackToBrowser(apkUrl)
        val fileName = sanitizeApkFileName(
            release.apkFileName ?: "TEWW-Music-${release.tagName}.apk"
        )

        return try {
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("TEWW Music ${release.tagName}")
                .setDescription("Tap notification when finished to install update")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            val downloadId = dm.enqueue(request)
            _states.update {
                it + (release.tagName to ApkDownloadState.Downloading(
                    downloadId = downloadId,
                    bytesDownloaded = 0L,
                    totalBytes = release.apkSizeBytes.coerceAtLeast(0L)
                ))
            }
            observeProgress(release.tagName, downloadId, fileName, release.apkSizeBytes)
            StartApkDownloadOutcome.Started(downloadId, fileName)
        } catch (_: SecurityException) {
            StartApkDownloadOutcome.FallbackToBrowser(apkUrl)
        } catch (e: Exception) {
            _states.update {
                it + (release.tagName to ApkDownloadState.Failed(
                    e.localizedMessage ?: "Could not start APK download"
                ))
            }
            StartApkDownloadOutcome.FallbackToBrowser(apkUrl)
        }
    }

    fun cancelDownload(tagName: String) {
        pollJobs.remove(tagName)?.cancel()
        val current = _states.value[tagName]
        if (current is ApkDownloadState.Downloading) {
            runCatching { downloadManager?.remove(current.downloadId) }
        }
        _states.update { it - tagName }
    }

    private fun observeProgress(
        tagName: String,
        downloadId: Long,
        fileName: String,
        expectedBytes: Long
    ) {
        pollJobs.remove(tagName)?.cancel()
        pollJobs[tagName] = scope.launch(Dispatchers.IO) {
            val dm = downloadManager ?: return@launch
            while (isActive) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                var finished = false
                runCatching {
                    dm.query(query)?.use { cursor ->
                        if (!cursor.moveToFirst()) {
                            _states.update { it - tagName }
                            finished = true
                            return@use
                        }
                        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)

                        val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_FAILED
                        val downloaded = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx).coerceAtLeast(0L) else 0L
                        val totalRaw = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                        val total = if (totalRaw > 0L) totalRaw else expectedBytes.coerceAtLeast(0L)

                        when (status) {
                            DownloadManager.STATUS_PENDING,
                            DownloadManager.STATUS_RUNNING,
                            DownloadManager.STATUS_PAUSED -> {
                                _states.update {
                                    it + (tagName to ApkDownloadState.Downloading(
                                        downloadId = downloadId,
                                        bytesDownloaded = downloaded,
                                        totalBytes = total
                                    ))
                                }
                            }

                            DownloadManager.STATUS_SUCCESSFUL -> {
                                _states.update {
                                    it + (tagName to ApkDownloadState.Completed(
                                        downloadId = downloadId,
                                        fileName = fileName
                                    ))
                                }
                                finished = true
                            }

                            else -> {
                                val reasonCode = if (reasonIdx >= 0) cursor.getInt(reasonIdx) else 0
                                _states.update {
                                    it + (tagName to ApkDownloadState.Failed(
                                        mapFailureReason(reasonCode)
                                    ))
                                }
                                finished = true
                            }
                        }
                    }
                }.onFailure {
                    finished = true
                }
                if (finished) break
                delay(400L)
            }
            pollJobs.remove(tagName)
        }
    }

    fun release() {
        pollJobs.values.forEach { it.cancel() }
        pollJobs.clear()
    }

    companion object {
        private val ALLOWED_HOSTS = setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com"
        )

        fun isTrustedReleaseApkUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            val withoutScheme = trimmed.substringAfter("://")
            val host = withoutScheme.substringBefore('/').substringBefore('?').lowercase()
            if (host.isBlank()) return false
            val hostAllowed = host in ALLOWED_HOSTS ||
                host.endsWith(".githubusercontent.com") ||
                host.endsWith(".github.com")
            if (!hostAllowed) return false
            val path = withoutScheme.substringAfter('/', "").substringBefore('?').lowercase()
            return path.endsWith(".apk")
        }

        fun sanitizeApkFileName(rawName: String): String {
            val cleaned = rawName.trim()
                .replace(Regex("[^A-Za-z0-9._-]"), "-")
                .trim('-', '.')
            val base = if (cleaned.isBlank()) "TEWW-Music-update" else cleaned
            return if (base.lowercase().endsWith(".apk")) base else "$base.apk"
        }

        /**
         * Opens Android's system Downloads app so the user can tap the downloaded APK and trigger
         * Android's built-in Package Installer without requesting restricted permissions.
         */
        fun openSystemDownloadsForInstall(context: Context): Boolean {
            val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        private fun mapFailureReason(reasonCode: Int): String = when (reasonCode) {
            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough device storage for this APK."
            DownloadManager.ERROR_HTTP_DATA_ERROR -> "Network connection dropped during download."
            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many redirects from release host."
            else -> "Download failed. Try downloading in your browser."
        }
    }
}
