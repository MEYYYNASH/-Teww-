package com.example.network

import com.example.data.AudioFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class OpenCatalogProvider(val label: String) {
    AUDIUS("Audius Open"),
    INTERNET_ARCHIVE("Open Archive")
}

data class OpenCatalogTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val streamUrl: String,
    val downloadUrl: String,
    val formatLabel: String = "MP3",
    val provider: OpenCatalogProvider = OpenCatalogProvider.AUDIUS,
    val hue: Float = 240f
)

sealed interface OpenCatalogResult {
    data class Success(val tracks: List<OpenCatalogTrack>) : OpenCatalogResult
    data class Error(val message: String) : OpenCatalogResult
}

/**
 * Free, zero-API-key open-licensed music discovery & download client.
 * - Audius Public REST API (https://api.audius.co/v1): trending charts, genre discovery,
 *   live search, full-length streaming, and direct in-app offline downloads.
 * - Internet Archive Open Audio (https://archive.org): Creative Commons & public-domain tracks.
 */
class OpenMusicCatalogService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun fetchTrending(
        provider: OpenCatalogProvider,
        genre: String = "All"
    ): OpenCatalogResult = withContext(Dispatchers.IO) {
        when (provider) {
            OpenCatalogProvider.AUDIUS -> fetchAudiusTrending(genre)
            OpenCatalogProvider.INTERNET_ARCHIVE -> fetchArchiveCatalog(
                query = if (genre == "All") "lofi ambient instrumental" else genre
            )
        }
    }

    suspend fun searchTracks(
        provider: OpenCatalogProvider,
        query: String
    ): OpenCatalogResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext fetchTrending(provider)
        when (provider) {
            OpenCatalogProvider.AUDIUS -> searchAudius(clean)
            OpenCatalogProvider.INTERNET_ARCHIVE -> fetchArchiveCatalog(clean)
        }
    }

    private fun fetchAudiusTrending(genre: String): OpenCatalogResult {
        val genreParam = if (genre.equals("All", ignoreCase = true)) {
            ""
        } else {
            "&genre=${URLEncoder.encode(genre, "UTF-8")}"
        }
        val url = "https://api.audius.co/v1/tracks/trending?time=week&limit=25$genreParam"
        return queryAudiusEndpoint(url)
    }

    private fun searchAudius(query: String): OpenCatalogResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.audius.co/v1/tracks/search?query=$encoded&limit=25"
        return queryAudiusEndpoint(url)
    }

    private fun queryAudiusEndpoint(url: String): OpenCatalogResult {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "TEWW-Music-Android/2.2")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return OpenCatalogResult.Error("Audius returned HTTP ${response.code}. Try switching source or retry.")
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val data = root.optJSONArray("data")
                    ?: return OpenCatalogResult.Success(emptyList())

                val items = mutableListOf<OpenCatalogTrack>()
                for (i in 0 until data.length()) {
                    val obj = data.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    if (id.isBlank() || title.isBlank()) continue
                    if (obj.optBoolean("is_stream_gated", false)) continue

                    val user = obj.optJSONObject("user")
                    val artist = user?.optString("name")?.trim()?.ifBlank { null }
                        ?: user?.optString("handle")?.trim()?.ifBlank { null }
                        ?: "Independent Artist"
                    val genre = obj.optString("genre").trim().ifBlank { "Open Music" }
                    val durationSec = obj.optLong("duration", 0L).coerceAtLeast(0L)
                    val artObj = obj.optJSONObject("artwork")
                    val artworkUrl = artObj?.optString("480x480")?.trim()?.takeIf { it.startsWith("https://") }
                        ?: artObj?.optString("150x150")?.trim()?.takeIf { it.startsWith("https://") }

                    val streamUrl = "https://api.audius.co/v1/tracks/$id/stream"
                    items.add(
                        OpenCatalogTrack(
                            id = "audius_$id",
                            title = title,
                            artist = artist,
                            genre = genre,
                            durationMs = durationSec * 1_000L,
                            artworkUrl = artworkUrl,
                            streamUrl = streamUrl,
                            downloadUrl = streamUrl,
                            formatLabel = "MP3",
                            provider = OpenCatalogProvider.AUDIUS,
                            hue = AudioFileImporter.deterministicHue("$title::$artist")
                        )
                    )
                }
                OpenCatalogResult.Success(items)
            }
        } catch (e: Exception) {
            OpenCatalogResult.Error(
                "Could not reach Audius Open catalog: ${e.localizedMessage ?: "Check connection"}"
            )
        }
    }

    private fun fetchArchiveCatalog(query: String): OpenCatalogResult {
        val safeQuery = query.replace("\"", "").trim()
        val lucene = "mediatype:(audio) AND format:(VBR MP3) AND ($safeQuery)"
        val encodedQ = URLEncoder.encode(lucene, "UTF-8")
        val searchUrl = "https://archive.org/advancedsearch.php?q=$encodedQ" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&rows=12&page=1&output=json"

        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", "TEWW-Music-Android/2.2")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return OpenCatalogResult.Error("Open Archive returned HTTP ${response.code}.")
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val docs = root.optJSONObject("response")?.optJSONArray("docs")
                    ?: return OpenCatalogResult.Success(emptyList())

                val tracks = mutableListOf<OpenCatalogTrack>()
                for (i in 0 until docs.length()) {
                    if (tracks.size >= 10) break
                    val doc = docs.optJSONObject(i) ?: continue
                    val identifier = doc.optString("identifier").trim()
                    if (identifier.isBlank()) continue
                    val fallbackTitle = doc.optString("title").trim().ifBlank { identifier }
                    val creatorRaw = doc.opt("creator")
                    val fallbackArtist = when (creatorRaw) {
                        is String -> creatorRaw.trim()
                        else -> "Internet Archive"
                    }.ifBlank { "Internet Archive" }

                    val resolved = resolveArchiveFirstMp3(identifier, fallbackTitle, fallbackArtist)
                    if (resolved != null) tracks.add(resolved)
                }
                OpenCatalogResult.Success(tracks)
            }
        } catch (e: Exception) {
            OpenCatalogResult.Error(
                "Could not reach Open Archive: ${e.localizedMessage ?: "Check connection"}"
            )
        }
    }

    private fun resolveArchiveFirstMp3(
        identifier: String,
        fallbackTitle: String,
        fallbackArtist: String
    ): OpenCatalogTrack? = runCatching {
        val req = Request.Builder()
            .url("https://archive.org/metadata/$identifier/files")
            .header("User-Agent", "TEWW-Music-Android/2.2")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val root = JSONObject(resp.body?.string().orEmpty())
            val files = root.optJSONArray("result") ?: return@use null
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name").trim()
                if (!name.lowercase().endsWith(".mp3")) continue
                val encodedPath = name.split('/').joinToString("/") { seg ->
                    URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
                }
                val fileUrl = "https://archive.org/download/$identifier/$encodedPath"
                val trackTitle = f.optString("title").trim().ifBlank { fallbackTitle }
                val trackArtist = f.optString("artist").trim()
                    .ifBlank { f.optString("creator").trim() }
                    .ifBlank { fallbackArtist }
                val durSec = f.optString("length").trim().toDoubleOrNull() ?: 0.0
                return@use OpenCatalogTrack(
                    id = "ia_${identifier}_${name.hashCode()}",
                    title = trackTitle,
                    artist = trackArtist,
                    genre = "Open Archive",
                    durationMs = (durSec * 1_000.0).toLong().coerceAtLeast(0L),
                    artworkUrl = "https://archive.org/services/img/$identifier",
                    streamUrl = fileUrl,
                    downloadUrl = fileUrl,
                    formatLabel = "MP3",
                    provider = OpenCatalogProvider.INTERNET_ARCHIVE,
                    hue = AudioFileImporter.deterministicHue("$trackTitle::$trackArtist")
                )
            }
            null
        }
    }.getOrNull()

    companion object {
        val GENRES = listOf("All", "Lo-Fi", "Electronic", "Hip-Hop/Rap", "Ambient", "R&B/Soul", "Acoustic")
    }
}
