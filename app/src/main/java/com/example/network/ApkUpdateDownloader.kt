package com.example.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState

    data class Downloading(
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

    data object Verifying : ApkDownloadState

    data class ReadyToInstall(
        val filePath: String,
        val fileName: String,
        val sha256Hex: String,
        val sha256Verified: Boolean
    ) : ApkDownloadState

    data class Failed(val message: String) : ApkDownloadState
}

/**
 * Direct in-app GitHub Release APK downloader, SHA-256 integrity verifier, live notification
 * progress reporter, and Main-thread Android Unknown App Sources installer launcher.
 */
class ApkUpdateDownloader(
    private val context: Context,
    private val scope: CoroutineScope,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val _states = MutableStateFlow<Map<String, ApkDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, ApkDownloadState>> = _states.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { mkdirs() }

    fun startDownload(
        release: GitHubReleaseItem,
        onReadyToInstall: (ApkDownloadState.ReadyToInstall) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val apkUrl = release.apkDownloadUrl?.trim().orEmpty()
        if (!isTrustedReleaseApkUrl(apkUrl)) {
            val msg = "Release does not have a valid HTTPS GitHub APK asset."
            _states.update { it + (release.tagName to ApkDownloadState.Failed(msg)) }
            scope.launch(Dispatchers.Main) { onError(msg) }
            return
        }

        val fileName = sanitizeApkFileName(
            release.apkFileName ?: "TEWW-Music-${release.tagName}.apk"
        )

        activeJobs.remove(release.tagName)?.cancel()
        activeJobs[release.tagName] = scope.launch(Dispatchers.IO) {
            val dir = updatesDir
            dir.listFiles()?.forEach { old ->
                if (old.name != fileName) runCatching { old.delete() }
            }

            val partFile = File(dir, "$fileName.part")
            val finalFile = File(dir, fileName)
            runCatching { partFile.delete() }
            runCatching { finalFile.delete() }

            val expectedTotal = release.apkSizeBytes.coerceAtLeast(0L)
            _states.update {
                it + (release.tagName to ApkDownloadState.Downloading(
                    bytesDownloaded = 0L,
                    totalBytes = expectedTotal
                ))
            }
            DownloadNotificationHelper.notifyApkProgress(
                context = context,
                versionTag = release.tagName,
                downloadedBytes = 0L,
                totalBytes = expectedTotal
            )

            try {
                val request = Request.Builder()
                    .url(apkUrl)
                    .header("User-Agent", "TEWW-Music-Android-Updater/2.3")
                    .header("Accept", "application/octet-stream, */*")
                    .build()

                val digest = MessageDigest.getInstance("SHA-256")
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("GitHub returned HTTP ${response.code}")
                    }
                    val contentType = response.header("Content-Type")?.lowercase().orEmpty()
                    if (contentType.contains("text/html")) {
                        throw IllegalStateException("GitHub returned a webpage instead of the APK file.")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty APK response")
                    val total = body.contentLength().takeIf { it > 0L } ?: expectedTotal

                    var downloaded = 0L
                    var lastEmitMs = 0L
                    var lastNotifMs = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 160L) {
                                    lastEmitMs = now
                                    _states.update {
                                        it + (release.tagName to ApkDownloadState.Downloading(downloaded, total))
                                    }
                                }
                                if (now - lastNotifMs >= 450L) {
                                    lastNotifMs = now
                                    DownloadNotificationHelper.notifyApkProgress(
                                        context = context,
                                        versionTag = release.tagName,
                                        downloadedBytes = downloaded,
                                        totalBytes = total
                                    )
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                _states.update { it + (release.tagName to ApkDownloadState.Verifying) }

                val computedSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                var verifiedAgainstRelease = false

                val checksumUrl = release.sha256AssetUrl?.trim()
                if (!checksumUrl.isNullOrBlank() && isTrustedGitHubUrl(checksumUrl)) {
                    val checksumBody = fetchChecksumText(checksumUrl)
                    if (checksumBody != null) {
                        val expected = parseExpectedSha256(checksumBody, fileName)
                        if (expected != null) {
                            if (!expected.equals(computedSha256, ignoreCase = true)) {
                                finalFile.delete()
                                throw SecurityException(
                                    "SHA-256 checksum mismatch! Expected ${expected.take(12)}…, got ${computedSha256.take(12)}…."
                                )
                            }
                            verifiedAgainstRelease = true
                        }
                    }
                }

                val ready = ApkDownloadState.ReadyToInstall(
                    filePath = finalFile.absolutePath,
                    fileName = fileName,
                    sha256Hex = computedSha256,
                    sha256Verified = verifiedAgainstRelease
                )
                _states.update { it + (release.tagName to ready) }
                DownloadNotificationHelper.notifyApkProgress(
                    context = context,
                    versionTag = release.tagName,
                    downloadedBytes = finalFile.length(),
                    totalBytes = finalFile.length(),
                    done = true
                )
                // Always invoke Android Package Installer callback on Dispatchers.Main!
                withContext(Dispatchers.Main) {
                    onReadyToInstall(ready)
                }
            } catch (ce: CancellationException) {
                runCatching { partFile.delete() }
                DownloadNotificationHelper.cancelApkNotification(context)
                _states.update { it - release.tagName }
                throw ce
            } catch (e: Exception) {
                runCatching { partFile.delete() }
                val msg = e.localizedMessage ?: "Download failed. Try again or use Browser."
                _states.update { it + (release.tagName to ApkDownloadState.Failed(msg)) }
                DownloadNotificationHelper.notifyApkProgress(
                    context = context,
                    versionTag = release.tagName,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    error = msg
                )
                withContext(Dispatchers.Main) {
                    onError(msg)
                }
            } finally {
                activeJobs.remove(release.tagName)
            }
        }
    }

    fun cancelDownload(tagName: String) {
        activeJobs.remove(tagName)?.cancel()
        DownloadNotificationHelper.cancelApkNotification(context)
        _states.update { it - tagName }
    }

    private fun fetchChecksumText(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TEWW-Music-Android-Updater/2.3")
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()

    fun release() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    companion object {
        private val ALLOWED_HOSTS = setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com"
        )

        fun isTrustedGitHubUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            val host = trimmed.substringAfter("://").substringBefore('/').substringBefore('?').lowercase()
            if (host.isBlank()) return false
            return host in ALLOWED_HOSTS ||
                host.endsWith(".githubusercontent.com") ||
                host.endsWith(".github.com")
        }

        fun isTrustedReleaseApkUrl(rawUrl: String): Boolean {
            if (!isTrustedGitHubUrl(rawUrl)) return false
            val path = rawUrl.trim()
                .substringAfter("://")
                .substringAfter('/', "")
                .substringBefore('?')
                .lowercase()
            return path.endsWith(".apk")
        }

        fun sanitizeApkFileName(rawName: String): String {
            val cleaned = rawName.trim()
                .replace(Regex("[^A-Za-z0-9._-]"), "-")
                .trim('-', '.')
            val base = if (cleaned.isBlank()) "TEWW-Music-update" else cleaned
            return if (base.lowercase().endsWith(".apk")) base else "$base.apk"
        }

        fun parseExpectedSha256(checksumsText: String, apkFileName: String): String? {
            val targetLower = apkFileName.lowercase()
            val lines = checksumsText.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
            val shaRegex = Regex("^([a-fA-F0-9]{64})\\s+\\*?(.+)$")
            var singleApkFallback: String? = null
            for (line in lines) {
                val match = shaRegex.matchEntire(line) ?: continue
                val hash = match.groupValues[1].lowercase()
                val name = match.groupValues[2].trim().substringAfterLast('/').lowercase()
                if (name == targetLower) return hash
                if (name.endsWith(".apk") && singleApkFallback == null) {
                    singleApkFallback = hash
                }
            }
            return singleApkFallback
        }

        fun canInstallUnknownApps(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            } else {
                true
            }
        }

        fun openUnknownAppSourcesSettings(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        fun launchApkInstaller(context: Context, apkFilePath: String): Boolean {
            val file = File(apkFilePath)
            if (!file.exists()) return false
            return runCatching {
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
                true
            }.getOrDefault(false)
        }
    }
}
