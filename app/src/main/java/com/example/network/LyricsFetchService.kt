package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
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
 * Zero-API-key synced lyrics fetcher backed by the public LRCLIB catalog (https://lrclib.net).
 * Queries exact metadata match first (/api/get), then falls back to fuzzy search (/api/search)
 * preferring timestamped .lrc synced lyrics over plain lyrics.
 */
class LyricsFetchService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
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
        val (cleanTitle, cleanArtist) = NewPipeMusicEngine.cleanTrackMetadata(rawTitle, rawArtist)
        if (cleanTitle.isBlank()) {
            return@withContext LyricsFetchResult.NotFound("Missing song title")
        }

        val durationSec = (durationMs / 1000L).toInt().takeIf { it > 0 }

        // 1. Exact lookup via /api/get when artist is known
        if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
            val exact = queryExactGet(cleanTitle, cleanArtist, album.trim(), durationSec)
            if (exact != null) return@withContext exact
        }

        // 2. Fuzzy search via /api/search
        val searchQuery = if (cleanArtist.isNotBlank() &&
            !cleanArtist.equals("Unknown Artist", ignoreCase = true)
        ) {
            "$cleanArtist $cleanTitle"
        } else {
            cleanTitle
        }
        val fuzzy = querySearch(searchQuery, durationSec)
        if (fuzzy != null) return@withContext fuzzy

        // 3. Title-only fallback search
        if (searchQuery != cleanTitle) {
            val titleOnly = querySearch(cleanTitle, durationSec)
            if (titleOnly != null) return@withContext titleOnly
        }

        LyricsFetchResult.NotFound("No lyrics found on LRCLIB for \"$cleanTitle\".")
    }

    private fun queryExactGet(
        title: String,
        artist: String,
        album: String,
        durationSec: Int?
    ): LyricsFetchResult.Found? = runCatching {
        val urlBuilder = "$BASE_URL/api/get".toHttpUrl().newBuilder()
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
            parseLyricsObject(JSONObject(body))
        }
    }.getOrNull()

    private fun querySearch(
        query: String,
        targetDurationSec: Int?
    ): LyricsFetchResult.Found? = runCatching {
        val url = "$BASE_URL/api/search".toHttpUrl().newBuilder()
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
            pickBestFromSearchArray(JSONArray(body), targetDurationSec)
        }
    }.getOrNull()

    companion object {
        private const val BASE_URL = "https://lrclib.net"
        private const val USER_AGENT = "TEWW-Music/2.4.0 (https://github.com/MEYYYNASH/-Teww-)"

        fun parseLyricsObject(obj: JSONObject): LyricsFetchResult.Found? {
            if (obj.optBoolean("instrumental", false)) return null
            val synced = obj.optString("syncedLyrics", "").trim()
            if (synced.isNotEmpty() && !synced.equals("null", ignoreCase = true)) {
                return LyricsFetchResult.Found(
                    lyricsText = synced,
                    isSynced = true,
                    sourceLabel = "LRCLIB · Synced"
                )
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

        fun pickBestFromSearchArray(
            array: JSONArray,
            targetDurationSec: Int?
        ): LyricsFetchResult.Found? {
            data class Scored(val found: LyricsFetchResult.Found, val score: Int)
            val candidates = mutableListOf<Scored>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val found = parseLyricsObject(obj) ?: continue
                var score = if (found.isSynced) 1000 else 200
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
    }
}
