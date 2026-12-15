package com.example.network

import com.example.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GitHubReleaseItem(
    val tagName: String,
    val versionName: String,
    val title: String,
    val changelog: String,
    val publishedDate: String,
    val isPrerelease: Boolean,
    val isLatest: Boolean,
    val isInstalled: Boolean,
    val isNewerThanInstalled: Boolean,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val sha256AssetUrl: String? = null,
    val releasePageUrl: String
)

sealed interface ReleasesListResult {
    data class Success(val releases: List<GitHubReleaseItem>) : ReleasesListResult
    data class Error(val message: String) : ReleasesListResult
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val downloadUrl: String
    ) : UpdateCheckResult

    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Queries the public GitHub Releases REST API for AppConfig.GITHUB_REPO (no API keys required)
 * to power both quick update checks and the dedicated Releases version history screen.
 */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchAllReleases(currentVersionName: String): ReleasesListResult =
        withContext(Dispatchers.IO) {
            val listUrl = "https://api.github.com/repos/${AppConfig.GITHUB_REPO}/releases?per_page=25"
            val request = Request.Builder()
                .url(listUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TEWW-Music-Android/$currentVersionName")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.code == 404) {
                        return@withContext ReleasesListResult.Error(
                            "Repository ${AppConfig.GITHUB_REPO} has no published releases yet."
                        )
                    }
                    if (!response.isSuccessful) {
                        return@withContext ReleasesListResult.Error(
                            "GitHub returned HTTP ${response.code}. Try again in a moment."
                        )
                    }

                    val body = response.body?.string().orEmpty()
                    val array = JSONArray(body)
                    val items = mutableListOf<GitHubReleaseItem>()
                    var latestAssigned = false

                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        if (obj.optBoolean("draft", false)) continue
                        val tag = obj.optString("tag_name").trim()
                        if (tag.isBlank()) continue
                        val normalized = tag.removePrefix("v").removePrefix("V")
                        val isPre = obj.optBoolean("prerelease", false)
                        val isLatest = if (!latestAssigned && !isPre) {
                            latestAssigned = true
                            true
                        } else false

                        var apkUrl: String? = null
                        var apkName: String? = null
                        var apkSize = 0L
                        var sha256Url: String? = null
                        val assets = obj.optJSONArray("assets")
                        if (assets != null) {
                            for (a in 0 until assets.length()) {
                                val asset = assets.optJSONObject(a) ?: continue
                                val name = asset.optString("name").trim()
                                val lower = name.lowercase()
                                val url = asset.optString("browser_download_url").trim()
                                if (!url.startsWith("https://")) continue
                                if (apkUrl == null && lower.endsWith(".apk")) {
                                    apkUrl = url
                                    apkName = name
                                    apkSize = asset.optLong("size", 0L)
                                } else if (sha256Url == null && (lower.contains("sha256") || lower.endsWith(".sha256"))) {
                                    sha256Url = url
                                }
                            }
                        }

                        val publishedRaw = obj.optString("published_at").trim()
                        val publishedDate = publishedRaw.substringBefore('T').ifBlank { "Published" }

                        items.add(
                            GitHubReleaseItem(
                                tagName = tag,
                                versionName = normalized,
                                title = obj.optString("name").trim().ifBlank { "TEWW Music $tag" },
                                changelog = obj.optString("body").trim()
                                    .ifBlank { "Performance improvements and fixes." },
                                publishedDate = publishedDate,
                                isPrerelease = isPre,
                                isLatest = isLatest,
                                isInstalled = isSameVersion(normalized, currentVersionName),
                                isNewerThanInstalled = isNewerVersion(normalized, currentVersionName),
                                apkDownloadUrl = apkUrl,
                                apkFileName = apkName,
                                apkSizeBytes = apkSize,
                                sha256AssetUrl = sha256Url,
                                releasePageUrl = obj.optString("html_url").trim()
                            )
                        )
                    }

                    if (items.isNotEmpty() && !latestAssigned) {
                        items[0] = items[0].copy(isLatest = true)
                    }
                    ReleasesListResult.Success(items)
                }
            } catch (e: Exception) {
                ReleasesListResult.Error(
                    "Unable to reach GitHub Releases: ${e.localizedMessage ?: "Offline"}"
                )
            }
        }

    suspend fun checkForUpdates(currentVersionName: String): UpdateCheckResult {
        return when (val res = fetchAllReleases(currentVersionName)) {
            is ReleasesListResult.Error -> UpdateCheckResult.Error(res.message)
            is ReleasesListResult.Success -> {
                val top = res.releases.firstOrNull { it.isLatest } ?: res.releases.firstOrNull()
                    ?: return UpdateCheckResult.Error(
                        "No published releases found yet for ${AppConfig.GITHUB_REPO}."
                    )
                if (top.isNewerThanInstalled) {
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = top.versionName,
                        releaseTitle = top.title,
                        releaseNotes = top.changelog,
                        downloadUrl = top.apkDownloadUrl ?: top.releasePageUrl
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersionName)
                }
            }
        }
    }

    companion object {
        fun isSameVersion(a: String, b: String): Boolean =
            parseSemver(a) == parseSemver(b)

        fun isNewerVersion(latestRaw: String, currentRaw: String): Boolean {
            val latestParts = parseSemver(latestRaw)
            val currentParts = parseSemver(currentRaw)
            val maxLen = maxOf(latestParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val l = latestParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            return false
        }

        private fun parseSemver(version: String): List<Int> {
            return version
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .split('.')
                .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        }
    }
}
