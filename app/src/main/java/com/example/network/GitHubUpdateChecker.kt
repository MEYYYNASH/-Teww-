package com.example.network

import com.example.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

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
 * Queries GitHub Releases for AppConfig.GITHUB_REPO (no API keys required) to power both
 * quick update checks and the dedicated Releases version history screen.
 *
 * Automatically falls back to the unauthenticated GitHub Atom feed + expanded_assets HTML
 * endpoint whenever api.github.com hits its 60 req/hr IP rate limit (HTTP 403/429) or fails.
 */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchAllReleases(currentVersionName: String): ReleasesListResult =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            var lastErrorMessage: String? = null

            // 1. Try REST API first unless we recently hit the unauthenticated rate limit
            if (now >= apiCooldownUntilMs) {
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
                        if (response.code == 403 || response.code == 429) {
                            // GitHub unauthenticated REST API rate-limits at 60 req/hr per IP.
                            // Back off API calls for 30 minutes and use the web Atom fallback instead.
                            apiCooldownUntilMs = System.currentTimeMillis() + API_COOLDOWN_MS
                            lastErrorMessage = "GitHub API rate limit (HTTP ${response.code})."
                        } else if (response.isSuccessful) {
                            val body = response.body?.string().orEmpty()
                            val items = parseReleasesJson(body, currentVersionName)
                            cachedReleases = items
                            return@withContext ReleasesListResult.Success(items)
                        } else {
                            lastErrorMessage = "GitHub returned HTTP ${response.code}."
                        }
                    }
                } catch (e: Exception) {
                    lastErrorMessage = e.localizedMessage ?: "Network error"
                }
            }

            // 2. Fallback: official github.com Atom feed + expanded_assets (not subject to 60/hr REST API limits)
            try {
                val atomUrl = "https://github.com/${AppConfig.GITHUB_REPO}/releases.atom"
                val atomRequest = Request.Builder()
                    .url(atomUrl)
                    .header("Accept", "application/atom+xml, application/xml, text/xml")
                    .header("User-Agent", "TEWW-Music-Android/$currentVersionName")
                    .build()

                client.newCall(atomRequest).execute().use { response ->
                    if (response.code == 404) {
                        return@withContext ReleasesListResult.Error(
                            "Repository ${AppConfig.GITHUB_REPO} has no published releases yet."
                        )
                    }
                    if (response.isSuccessful) {
                        val xml = response.body?.string().orEmpty()
                        val parsed = parseReleasesAtomXml(xml, currentVersionName)
                        val enriched = parsed.mapIndexed { index, item ->
                            if (index < 6) enrichReleaseAssetsFromWeb(item, currentVersionName) else item
                        }
                        if (enriched.isNotEmpty()) {
                            cachedReleases = enriched
                            return@withContext ReleasesListResult.Success(enriched)
                        }
                    } else {
                        lastErrorMessage = "GitHub returned HTTP ${response.code}. Try again in a moment."
                    }
                }
            } catch (e: Exception) {
                lastErrorMessage = e.localizedMessage ?: lastErrorMessage ?: "Offline"
            }

            // 3. Emergency stale in-memory fallback if both network paths fail mid-session
            cachedReleases?.takeIf { it.isNotEmpty() }?.let { cached ->
                val refreshedFlags = cached.map { item ->
                    item.copy(
                        isInstalled = isSameVersion(item.versionName, currentVersionName),
                        isNewerThanInstalled = isNewerVersion(item.versionName, currentVersionName)
                    )
                }
                return@withContext ReleasesListResult.Success(refreshedFlags)
            }

            ReleasesListResult.Error(
                "Unable to reach GitHub Releases: ${lastErrorMessage ?: "Offline"}"
            )
        }

    private fun enrichReleaseAssetsFromWeb(
        item: GitHubReleaseItem,
        currentVersionName: String
    ): GitHubReleaseItem {
        val assetsUrl = "https://github.com/${AppConfig.GITHUB_REPO}/releases/expanded_assets/${item.tagName}"
        val req = Request.Builder()
            .url(assetsUrl)
            .header("Accept", "text/html")
            .header("User-Agent", "TEWW-Music-Android/$currentVersionName")
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return item
                val html = resp.body?.string().orEmpty()
                val parsedAssets = parseExpandedAssetsHtml(html)
                item.copy(
                    apkDownloadUrl = parsedAssets.apkDownloadUrl ?: item.apkDownloadUrl,
                    apkFileName = parsedAssets.apkFileName ?: item.apkFileName,
                    apkSizeBytes = if (parsedAssets.apkSizeBytes > 0L) parsedAssets.apkSizeBytes else item.apkSizeBytes,
                    sha256AssetUrl = parsedAssets.sha256AssetUrl ?: item.sha256AssetUrl
                )
            }
        } catch (_: Exception) {
            item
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

    internal data class ParsedWebAssets(
        val apkDownloadUrl: String? = null,
        val apkFileName: String? = null,
        val apkSizeBytes: Long = 0L,
        val sha256AssetUrl: String? = null
    )

    companion object {
        private const val API_COOLDOWN_MS = 30 * 60 * 1000L

        @Volatile
        private var apiCooldownUntilMs: Long = 0L

        @Volatile
        private var cachedReleases: List<GitHubReleaseItem>? = null

        internal fun parseReleasesJson(
            body: String,
            currentVersionName: String
        ): List<GitHubReleaseItem> {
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
            return items
        }

        internal fun parseReleasesAtomXml(
            xml: String,
            currentVersionName: String
        ): List<GitHubReleaseItem> {
            if (xml.isBlank()) return emptyList()
            val factory = DocumentBuilderFactory.newInstance().apply {
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val entryNodes = doc.getElementsByTagName("entry")
            val items = mutableListOf<GitHubReleaseItem>()
            var latestAssigned = false

            for (i in 0 until entryNodes.length) {
                val entry = entryNodes.item(i) as? Element ?: continue
                val linkHref = firstChildAttr(entry, "link", "href").orEmpty().trim()
                val rawId = firstChildText(entry, "id").orEmpty().trim()
                val tag = linkHref.substringAfter("/releases/tag/", "")
                    .substringBefore('?')
                    .ifBlank { rawId.substringAfterLast('/') }
                    .trim()
                if (tag.isBlank()) continue

                val normalized = tag.removePrefix("v").removePrefix("V")
                val isPre = normalized.contains("-")
                val isLatest = if (!latestAssigned && !isPre) {
                    latestAssigned = true
                    true
                } else false

                val title = firstChildText(entry, "title")?.trim().orEmpty()
                    .ifBlank { "TEWW Music $tag" }
                val updatedRaw = firstChildText(entry, "updated")?.trim().orEmpty()
                val publishedDate = updatedRaw.substringBefore('T').ifBlank { "Published" }
                val rawHtmlContent = firstChildText(entry, "content").orEmpty()
                val changelog = stripHtmlTags(rawHtmlContent)
                    .ifBlank { "Performance improvements and fixes." }
                val releasePageUrl = linkHref.ifBlank {
                    "https://github.com/${AppConfig.GITHUB_REPO}/releases/tag/$tag"
                }

                items.add(
                    GitHubReleaseItem(
                        tagName = tag,
                        versionName = normalized,
                        title = title,
                        changelog = changelog,
                        publishedDate = publishedDate,
                        isPrerelease = isPre,
                        isLatest = isLatest,
                        isInstalled = isSameVersion(normalized, currentVersionName),
                        isNewerThanInstalled = isNewerVersion(normalized, currentVersionName),
                        apkDownloadUrl = "https://github.com/${AppConfig.GITHUB_REPO}/releases/download/$tag/TEWW-Music-$tag.apk",
                        apkFileName = "TEWW-Music-$tag.apk",
                        apkSizeBytes = 0L,
                        sha256AssetUrl = null,
                        releasePageUrl = releasePageUrl
                    )
                )
            }

            if (items.isNotEmpty() && !latestAssigned) {
                items[0] = items[0].copy(isLatest = true)
            }
            return items
        }

        internal fun parseExpandedAssetsHtml(html: String): ParsedWebAssets {
            if (html.isBlank()) return ParsedWebAssets()
            val hrefRegex = Regex("""href="(/[^"]+/releases/download/[^"]+)"""")
            val sizeRegex = Regex("""(\d+(?:\.\d+)?)\s*(Bytes|KB|MB|GB)\b""")

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            var sha256Url: String? = null

            for (match in hrefRegex.findAll(html)) {
                val path = match.groupValues[1]
                val fileName = path.substringAfterLast('/')
                val lower = fileName.lowercase()
                val fullUrl = "https://github.com$path"
                if (apkUrl == null && lower.endsWith(".apk")) {
                    apkUrl = fullUrl
                    apkName = fileName
                    val window = html.substring(
                        match.range.last,
                        minOf(html.length, match.range.last + 1200)
                    )
                    val sizeMatch = sizeRegex.find(window)
                    if (sizeMatch != null) {
                        val value = sizeMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                        val unit = sizeMatch.groupValues[2]
                        val mult = when (unit) {
                            "GB" -> 1024.0 * 1024.0 * 1024.0
                            "MB" -> 1024.0 * 1024.0
                            "KB" -> 1024.0
                            else -> 1.0
                        }
                        apkSize = (value * mult).toLong()
                    }
                } else if (sha256Url == null && (lower.contains("sha256") || lower.endsWith(".sha256"))) {
                    sha256Url = fullUrl
                }
            }

            return ParsedWebAssets(
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                sha256AssetUrl = sha256Url
            )
        }

        private fun firstChildText(parent: Element, tagName: String): String? {
            val nodes = parent.getElementsByTagName(tagName)
            return if (nodes.length > 0) nodes.item(0)?.textContent else null
        }

        private fun firstChildAttr(parent: Element, tagName: String, attr: String): String? {
            val nodes = parent.getElementsByTagName(tagName)
            val el = if (nodes.length > 0) nodes.item(0) as? Element else null
            return el?.getAttribute(attr)
        }

        private fun stripHtmlTags(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace(Regex("</(p|li|h[1-6]|blockquote|tr|div)>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }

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
