package com.example.network

import com.example.data.AudioFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class OpenSearchMode(val label: String) {
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums")
}

data class OpenMusicTrack(
    val identifier: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val hue: Float,
    val downloads: Long = 0L,
    val year: String = ""
)

data class ResolvedAudioAsset(
    val downloadUrl: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val qualityLabel: String
)

sealed interface MusicSearchResult {
    data class Success(val tracks: List<OpenMusicTrack>) : MusicSearchResult
    data class Error(val message: String) : MusicSearchResult
}

/**
 * Open-source / public-domain music discovery & asset resolver backed by Internet Archive
 * (archive.org). Requires zero API keys, zero accounts, and returns real errors if unreachable.
 */
class OpenMusicSearchService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun fetchTrending(): MusicSearchResult = queryArchive(
        luceneQuery = "mediatype:(audio) AND collection:(netlabels OR audio_music) AND format:(VBR MP3)",
        sort = "week desc",
        rows = 12
    )

    suspend fun fetchNewReleases(): MusicSearchResult = queryArchive(
        luceneQuery = "mediatype:(audio) AND collection:(netlabels OR audio_music) AND format:(VBR MP3)",
        sort = "publicdate desc",
        rows = 12
    )

    suspend fun fetchByGenre(genre: String): MusicSearchResult {
        val safe = sanitize(genre)
        return queryArchive(
            luceneQuery = "mediatype:(audio) AND format:(VBR MP3) AND (subject:($safe) OR title:($safe) OR $safe)",
            sort = "downloads desc",
            rows = 16
        )
    }

    suspend fun searchTracks(
        rawQuery: String,
        mode: OpenSearchMode = OpenSearchMode.SONGS
    ): MusicSearchResult {
        val cleaned = rawQuery.trim()
        if (cleaned.isEmpty()) return MusicSearchResult.Success(emptyList())
        val safe = sanitize(cleaned)
        val fieldFilter = when (mode) {
            OpenSearchMode.SONGS -> "(title:($safe) OR $safe)"
            OpenSearchMode.ARTISTS -> "(creator:($safe))"
            OpenSearchMode.ALBUMS -> "(title:($safe) AND collection:(netlabels OR audio_music))"
        }
        return queryArchive(
            luceneQuery = "mediatype:(audio) AND format:(VBR MP3) AND $fieldFilter",
            sort = "downloads desc",
            rows = 20
        )
    }

    suspend fun resolveBestAudioAsset(track: OpenMusicTrack): ResolvedAudioAsset? =
        withContext(Dispatchers.IO) {
            val metaUrl = "https://archive.org/metadata/${URLEncoder.encode(track.identifier, "UTF-8")}"
            val request = Request.Builder()
                .url(metaUrl)
                .header("User-Agent", "TEWW-Music-Android/2.0")
                .build()

            runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val root = JSONObject(response.body?.string().orEmpty())
                    val files = root.optJSONArray("files") ?: return@use null

                    var bestFile: JSONObject? = null
                    var bestScore = Int.MIN_VALUE

                    for (i in 0 until files.length()) {
                        val item = files.optJSONObject(i) ?: continue
                        val name = item.optString("name").trim()
                        if (name.isEmpty()) continue
                        val lower = name.lowercase()
                        val isAudio = lower.endsWith(".mp3") || lower.endsWith(".flac") ||
                            lower.endsWith(".m4a") || lower.endsWith(".ogg")
                        if (!isAudio) continue
                        if (lower.contains("_sample") || lower.endsWith("_64kb.mp3")) continue

                        val format = item.optString("format").lowercase()
                        var score = 0
                        if (lower.endsWith(".mp3")) score += 50
                        if (format.contains("vbr mp3")) score += 30
                        if (format.contains("320kbps") || format.contains("128kbps")) score += 20
                        if (lower.endsWith(".flac")) score += 18
                        if (item.optString("source").equals("original", ignoreCase = true)) score += 10

                        val sizeBytes = item.optString("size").toLongOrNull() ?: 0L
                        if (sizeBytes in 100_000L..25_000_000L) score += 15
                        if (sizeBytes > 45_000_000L) score -= 40

                        if (score > bestScore) {
                            bestScore = score
                            bestFile = item
                        }
                    }

                    val chosen = bestFile ?: return@use null
                    val fileName = chosen.optString("name").trim()
                    val encodedPath = fileName.split('/').joinToString("/") { segment ->
                        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                    }
                    val downloadUrl = "https://archive.org/download/${track.identifier}/$encodedPath"
                    val itemTitle = chosen.optString("title").trim().ifBlank { track.title }
                    val itemArtist = chosen.optString("creator").trim().ifBlank { track.artist }
                    val ext = fileName.substringAfterLast('.', "mp3").uppercase()

                    ResolvedAudioAsset(
                        downloadUrl = downloadUrl,
                        fileName = fileName,
                        title = itemTitle,
                        artist = itemArtist,
                        qualityLabel = ext
                    )
                }
            }.getOrNull()
        }

    private suspend fun queryArchive(
        luceneQuery: String,
        sort: String,
        rows: Int
    ): MusicSearchResult = withContext(Dispatchers.IO) {
        val encodedQ = URLEncoder.encode(luceneQuery, "UTF-8")
        val encodedSort = URLEncoder.encode(sort, "UTF-8")
        val url =
            "https://archive.org/advancedsearch.php?q=$encodedQ" +
                "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=downloads&fl[]=year" +
                "&sort[]=$encodedSort&rows=$rows&page=1&output=json"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TEWW-Music-Android/2.0")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext MusicSearchResult.Error(
                        "Open catalog returned HTTP ${response.code}. Please try again."
                    )
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: JSONArray()
                val tracks = mutableListOf<OpenMusicTrack>()

                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    val id = doc.optString("identifier").trim()
                    if (id.isEmpty()) continue
                    val title = extractFirstString(doc, "title")?.takeIf { it.isNotBlank() } ?: id
                    val artist = extractFirstString(doc, "creator")?.takeIf { it.isNotBlank() }
                        ?: "Internet Archive"
                    tracks.add(
                        OpenMusicTrack(
                            identifier = id,
                            title = title,
                            artist = artist,
                            artworkUrl = "https://archive.org/services/img/$id",
                            hue = AudioFileImporter.deterministicHue("$title::$artist::$id"),
                            downloads = doc.optLong("downloads", 0L),
                            year = doc.optString("year").trim()
                        )
                    )
                }
                MusicSearchResult.Success(tracks)
            }
        } catch (e: Exception) {
            MusicSearchResult.Error(
                "Discovery source unavailable: ${e.localizedMessage ?: "Check your connection"}"
            )
        }
    }

    private fun sanitize(input: String): String =
        input.replace(Regex("[\"():{}\\[\\]^~*?\\\\]"), " ").trim().ifBlank { input }

    private fun extractFirstString(obj: JSONObject, key: String): String? {
        val raw = obj.opt(key) ?: return null
        return when (raw) {
            is String -> raw.trim()
            is JSONArray -> (0 until raw.length())
                .mapNotNull { raw.optString(it)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .firstOrNull()
            else -> raw.toString().trim()
        }
    }
}
