package com.example.network

import com.example.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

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
 * Queries the GitHub Releases API for AppConfig.GITHUB_REPO, compares semver tags
 * against the installed versionName, and returns release notes + external release/APK link.
 */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun checkForUpdates(currentVersionName: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            try {
                val json = fetchSingleRelease(AppConfig.GITHUB_RELEASES_API_URL, currentVersionName)
                    ?: fetchFirstReleaseFromList(currentVersionName)
                    ?: return@withContext UpdateCheckResult.Error(
                        "No published releases found yet for ${AppConfig.GITHUB_REPO}."
                    )

                val tagName = json.optString("tag_name").trim()
                if (tagName.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Release response had no version tag.")
                }

                val releaseTitle = json.optString("name").trim().ifBlank { tagName }
                val notes = json.optString("body").trim()
                    .ifBlank { "Bug fixes and performance improvements." }
                val htmlUrl = json.optString("html_url").trim()

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name").lowercase()
                        val url = asset.optString("browser_download_url")
                        if (name.endsWith(".apk") && url.startsWith("https://")) {
                            apkUrl = url
                            break
                        }
                    }
                }

                val normalizedLatest = tagName.removePrefix("v").removePrefix("V")
                if (isNewerVersion(normalizedLatest, currentVersionName)) {
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = normalizedLatest,
                        releaseTitle = releaseTitle,
                        releaseNotes = notes,
                        downloadUrl = apkUrl ?: htmlUrl
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersionName)
                }
            } catch (e: Exception) {
                UpdateCheckResult.Error(
                    "Unable to reach GitHub Releases: ${e.localizedMessage ?: "Offline"}"
                )
            }
        }

    private fun fetchSingleRelease(url: String, currentVersionName: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TEWW-Music-Android/$currentVersionName")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }

    private fun fetchFirstReleaseFromList(currentVersionName: String): JSONObject? {
        val listUrl = "https://api.github.com/repos/${AppConfig.GITHUB_REPO}/releases?per_page=1"
        val request = Request.Builder()
            .url(listUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TEWW-Music-Android/$currentVersionName")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body?.string().orEmpty()
            val arr = JSONArray(body)
            if (arr.length() > 0) arr.optJSONObject(0) else null
        }
    }

    companion object {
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
