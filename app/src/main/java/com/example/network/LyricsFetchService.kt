package com.example.network

import com.example.data.LyricsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

sealed interface LyricsFetchResult {
    data class Found(
        val lyricsText: String,
        val isSynced: Boolean,
        val sourceLabel: String
    ) : LyricsFetchResult

    data class NotFound(val reason: String) : LyricsFetchResult
}

/**
 * Multi-source, zero-API-key synced lyrics fetcher for the active playing track.
 * Queries public web lyric databases in priority order, always preferring timestamped
 * `.lrc` synced lyrics over plain text:
 * 1. LRCLIB exact metadata match (`/api/get`) & scored fuzzy search (`/api/search`)
 * 2. NetEase Cloud Music public synced `.lrc` catalog (`music.163.com/api`)
 * 3. Lyrics.ovh public plain-lyrics fallback (`api.lyrics.ovh/v1/{artist}/{title}`)
 */
class LyricsFetchService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun fetchLyrics(
        rawTitle: String,
        rawArtist: String,
        album: String = "",
        durationMs: Long = 0L
    ): LyricsFetchResult = withContext(Dispatchers.IO) {
        val (cleanTitle, cleanArtist) = normalizeForLyricsLookup(rawTitle, rawArtist)
        if (cleanTitle.isBlank()) {
            return@withContext LyricsFetchResult.NotFound("Missing song title")
        }

        val durationSec = (durationMs / 1000L).toInt().takeIf { it > 0 }
        val hasArtist = cleanArtist.isNotBlank() && !isPlaceholderArtist(cleanArtist)
        val primaryArtist = extractPrimaryArtist(cleanArtist)
        var bestPlainFallback: LyricsFetchResult.Found? = null

        // --- Source 1A: LRCLIB exact lookup (/api/get) ---
        if (hasArtist) {
            val exact = queryLrcLibExact(cleanTitle, cleanArtist, album.trim(), durationSec)
                ?: if (primaryArtist != cleanArtist && primaryArtist.isNotBlank()) {
                    queryLrcLibExact(cleanTitle, primaryArtist, album.trim(), durationSec)
                } else null
            if (exact != null) {
                if (exact.isSynced) return@withContext exact
                bestPlainFallback = exact
            }
        }

        // --- Source 1B: LRCLIB fuzzy search (/api/search) ---
        val combinedQuery = if (hasArtist) "$primaryArtist $cleanTitle" else cleanTitle
        val lrcSearch = queryLrcLibSearch(combinedQuery, cleanTitle, primaryArtist, durationSec)
            ?: if (combinedQuery != cleanTitle) {
                queryLrcLibSearch(cleanTitle, cleanTitle, primaryArtist, durationSec)
            } else null

        if (lrcSearch != null) {
            if (lrcSearch.isSynced) return@withContext lrcSearch
            if (bestPlainFallback == null) bestPlainFallback = lrcSearch
        }

        // --- Source 2: NetEase Cloud Music public synced .lrc catalog ---
        val netEase = queryNetEaseSynced(combinedQuery, cleanTitle, primaryArtist, durationSec)
            ?: if (combinedQuery != cleanTitle) {
                queryNetEaseSynced(cleanTitle, cleanTitle, primaryArtist, durationSec)
            } else null

        if (netEase != null) {
            if (netEase.isSynced) return@withContext netEase
            if (bestPlainFallback == null) bestPlainFallback = netEase
        }

        // If we already found clean plain lyrics from LRCLIB or NetEase, return them
        if (bestPlainFallback != null) {
            return@withContext bestPlainFallback
        }

        // --- Source 3: Lyrics.ovh public plain-lyrics fallback ---
        if (hasArtist) {
            val ovh = queryLyricsOvh(primaryArtist.ifBlank { cleanArtist }, cleanTitle)
            if (ovh != null) return@withContext ovh
        }

        LyricsFetchResult.NotFound("No online lyrics found for \"$cleanTitle\".")
    }

    private fun queryLrcLibExact(
        title: String,
        artist: String,
        album: String,
        durationSec: Int?
    ): LyricsFetchResult.Found? = runCatching {
        val urlBuilder = "$LRCLIB_BASE_URL/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
        if (album.isNotBlank() && !album.equals("TEWW Music", ignoreCase = true)) {
            urlBuilder.addQueryParameter("album_name", album)
        }
        if (durationSec != null) {
            urlBuilder.addQueryParameter("duration", durationSec.toString())
        }

        val req = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (!body.trimStart().startsWith("{")) return@use null
            parseLrcLibObject(JSONObject(body))
        }
    }.getOrNull()

    private fun queryLrcLibSearch(
        query: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int?
    ): LyricsFetchResult.Found? = runCatching {
        val url = "$LRCLIB_BASE_URL/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (!body.trimStart().startsWith("[")) return@use null
            pickBestFromLrcLibArray(
                array = JSONArray(body),
                targetTitle = targetTitle,
                targetArtist = targetArtist,
                targetDurationSec = targetDurationSec
            )
        }
    }.getOrNull()

    private fun queryNetEaseSynced(
        query: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int?
    ): LyricsFetchResult.Found? = runCatching {
        val searchUrl = "https://music.163.com/api/search/get".toHttpUrl().newBuilder()
            .addQueryParameter("s", query)
            .addQueryParameter("type", "1")
            .addQueryParameter("limit", "6")
            .addQueryParameter("offset", "0")
            .build()

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Referer", "https://music.163.com/")
            .header("Accept", "application/json")
            .build()

        val rankedSongIds = client.newCall(searchReq).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList<Long>()
            val body = resp.body?.string().orEmpty()
            if (!body.trimStart().startsWith("{")) return@use emptyList<Long>()
            pickNetEaseCandidateIds(
                root = JSONObject(body),
                targetTitle = targetTitle,
                targetArtist = targetArtist,
                targetDurationSec = targetDurationSec
            )
        }

        var plainFallback: LyricsFetchResult.Found? = null
        for (songId in rankedSongIds.take(3)) {
            val lyricUrl = "https://music.163.com/api/song/lyric".toHttpUrl().newBuilder()
                .addQueryParameter("id", songId.toString())
                .addQueryParameter("lv", "1")
                .addQueryParameter("tv", "-1")
                .build()
            val lyricReq = Request.Builder()
                .url(lyricUrl)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Referer", "https://music.163.com/")
                .header("Accept", "application/json")
                .build()

            val parsed = client.newCall(lyricReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (!body.trimStart().startsWith("{")) return@use null
                parseNetEaseLyricResponse(JSONObject(body))
            }
            if (parsed != null) {
                if (parsed.isSynced) return@runCatching parsed
                if (plainFallback == null) plainFallback = parsed
            }
        }
        plainFallback
    }.getOrNull()

    private fun queryLyricsOvh(
        artist: String,
        title: String
    ): LyricsFetchResult.Found? = runCatching {
        val url = "https://api.lyrics.ovh/v1".toHttpUrl().newBuilder()
            .addPathSegment(artist)
            .addPathSegment(title)
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (!body.trimStart().startsWith("{")) return@use null
            parseLyricsOvhResponse(JSONObject(body))
        }
    }.getOrNull()

    companion object {
        private const val LRCLIB_BASE_URL = "https://lrclib.net"
        private const val USER_AGENT = "TEWW-Music/2.4.0 (https://github.com/MEYYYNASH/-Teww-)"
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        private val FEAT_BRACKET_REGEX =
            Regex("""(?i)\s*[\[(](?:feat\.?|ft\.?|featuring|prod\.?|with)\s+[^\]\)]+[\])]""")
        private val FEAT_TRAILING_REGEX =
            Regex("""(?i)\s+(?:feat\.?|ft\.?|featuring)\s+.*$""")
        private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")

        fun normalizeForLyricsLookup(rawTitle: String, rawArtist: String): Pair<String, String> {
            val (baseTitle, baseArtist) = NewPipeMusicEngine.cleanTrackMetadata(rawTitle, rawArtist)
            val cleanedArtist = baseArtist
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
            var cleanedTitle = baseTitle
                .replace(FEAT_BRACKET_REGEX, "")
                .replace(FEAT_TRAILING_REGEX, "")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
            if (cleanedArtist.isNotBlank()) {
                val redundantPrefix = Regex(
                    "^${Regex.escape(cleanedArtist)}\\s*[-–—:]\\s+",
                    RegexOption.IGNORE_CASE
                )
                cleanedTitle = cleanedTitle.replace(redundantPrefix, "").trim()
            }
            cleanedTitle = cleanedTitle.ifBlank { baseTitle.trim() }
            return cleanedTitle to cleanedArtist
        }

        fun extractPrimaryArtist(artist: String): String {
            val trimmed = artist.trim()
            if (trimmed.isBlank()) return ""
            return trimmed
                .split(Regex("""(?i)(?:\s*[,&/;]\s*|\s+(?:x|feat\.?|ft\.?|featuring)\s+)"""))
                .firstOrNull()
                ?.trim()
                .orEmpty()
                .ifBlank { trimmed }
        }

        private fun isPlaceholderArtist(artist: String): Boolean {
            val lower = artist.trim().lowercase(Locale.ROOT)
            return lower.isBlank() ||
                lower == "unknown artist" ||
                lower == "unknown" ||
                lower == "teww music" ||
                lower == "various artists"
        }

        private fun normalizeToken(value: String): String =
            value.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\p{L}\\s]"), " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()

        private fun metadataMatchScore(
            candTitle: String,
            candArtist: String,
            targetTitle: String,
            targetArtist: String
        ): Int {
            var score = 0
            val nt = normalizeToken(targetTitle)
            val ct = normalizeToken(candTitle)
            if (nt.isNotBlank() && ct.isNotBlank()) {
                score += when {
                    ct == nt -> 350
                    ct.contains(nt) || nt.contains(ct) -> 180
                    else -> -120
                }
            }
            val na = normalizeToken(targetArtist)
            val ca = normalizeToken(candArtist)
            if (na.isNotBlank() && !isPlaceholderArtist(targetArtist) && ca.isNotBlank()) {
                score += when {
                    ca == na -> 260
                    ca.contains(na) || na.contains(ca) -> 140
                    else -> -90
                }
            }
            return score
        }

        fun parseLrcLibObject(obj: JSONObject): LyricsFetchResult.Found? {
            if (obj.optBoolean("instrumental", false)) return null
            val synced = obj.optString("syncedLyrics", "").trim()
            if (synced.isNotEmpty() && !synced.equals("null", ignoreCase = true)) {
                val parsed = LyricsParser.parse(synced)
                if (parsed.lines.isNotEmpty()) {
                    return LyricsFetchResult.Found(
                        lyricsText = synced,
                        isSynced = parsed.isSynced,
                        sourceLabel = if (parsed.isSynced) "LRCLIB · Synced" else "LRCLIB · Plain"
                    )
                }
            }
            val plain = obj.optString("plainLyrics", "").trim()
            if (plain.isNotEmpty() && !plain.equals("null", ignoreCase = true)) {
                return LyricsFetchResult.Found(
                    lyricsText = plain,
                    isSynced = false,
                    sourceLabel = "LRCLIB · Plain"
                )
            }
            return null
        }

        fun pickBestFromLrcLibArray(
            array: JSONArray,
            targetTitle: String = "",
            targetArtist: String = "",
            targetDurationSec: Int? = null
        ): LyricsFetchResult.Found? {
            data class Scored(val found: LyricsFetchResult.Found, val score: Int)
            val candidates = mutableListOf<Scored>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val found = parseLrcLibObject(obj) ?: continue
                var score = if (found.isSynced) 1000 else 200
                score += metadataMatchScore(
                    candTitle = obj.optString("trackName", ""),
                    candArtist = obj.optString("artistName", ""),
                    targetTitle = targetTitle,
                    targetArtist = targetArtist
                )
                val dur = obj.optDouble("duration", -1.0).toInt()
                if (targetDurationSec != null && dur > 0) {
                    val diff = abs(dur - targetDurationSec)
                    score += when {
                        diff <= 3 -> 400
                        diff <= 8 -> 220
                        diff <= 15 -> 80
                        else -> -diff.coerceAtMost(200)
                    }
                }
                candidates.add(Scored(found, score))
            }
            return candidates.maxByOrNull { it.score }?.found
        }

        fun pickNetEaseCandidateIds(
            root: JSONObject,
            targetTitle: String,
            targetArtist: String,
            targetDurationSec: Int?
        ): List<Long> {
            val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
            data class Candidate(val id: Long, val score: Int)
            val scored = mutableListOf<Candidate>()
            for (i in 0 until songs.length()) {
                val item = songs.optJSONObject(i) ?: continue
                val id = item.optLong("id", -1L)
                if (id <= 0L) continue
                val title = item.optString("name", "")
                val artistsArr = item.optJSONArray("artists")
                val artistNames = buildList {
                    if (artistsArr != null) {
                        for (j in 0 until artistsArr.length()) {
                            val n = artistsArr.optJSONObject(j)?.optString("name", "").orEmpty()
                            if (n.isNotBlank()) add(n)
                        }
                    }
                }.joinToString(", ")

                var score = metadataMatchScore(title, artistNames, targetTitle, targetArtist)
                val durSec = (item.optLong("duration", 0L) / 1000L).toInt()
                if (targetDurationSec != null && durSec > 0) {
                    val diff = abs(durSec - targetDurationSec)
                    score += when {
                        diff <= 3 -> 350
                        diff <= 8 -> 180
                        diff <= 15 -> 60
                        else -> -diff.coerceAtMost(180)
                    }
                }
                scored.add(Candidate(id, score))
            }
            return scored.sortedByDescending { it.score }.map { it.id }
        }

        fun parseNetEaseLyricResponse(root: JSONObject): LyricsFetchResult.Found? {
            if (root.optBoolean("nolyric", false) || root.optBoolean("uncollected", false)) {
                return null
            }
            val rawLrc = root.optJSONObject("lrc")?.optString("lyric", "")?.trim().orEmpty()
            if (rawLrc.isBlank() || rawLrc.equals("null", ignoreCase = true)) return null
            val parsed = LyricsParser.parse(rawLrc)
            if (parsed.lines.isEmpty()) return null
            // Reject instrumental-only notices often returned by NetEase
            if (parsed.lines.size <= 2 && parsed.lines.all {
                    it.text.contains("纯音乐") || it.text.equals("instrumental", ignoreCase = true)
                }
            ) {
                return null
            }
            return LyricsFetchResult.Found(
                lyricsText = rawLrc,
                isSynced = parsed.isSynced,
                sourceLabel = if (parsed.isSynced) "NetEase · Synced" else "NetEase · Plain"
            )
        }

        fun parseLyricsOvhResponse(root: JSONObject): LyricsFetchResult.Found? {
            val raw = root.optString("lyrics", "").trim()
            if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return null
            val cleaned = raw
                .replace("\r\n", "\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
            if (cleaned.length < 20) return null
            return LyricsFetchResult.Found(
                lyricsText = cleaned,
                isSynced = false,
                sourceLabel = "Lyrics.ovh · Plain"
            )
        }
    }
}
