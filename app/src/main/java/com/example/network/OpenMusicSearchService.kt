package com.example.network

import com.example.data.AudioFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class OpenMusicTrack(
    val identifier: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val hue: Float
)

data class ResolvedAudioAsset(
    val downloadUrl: String,
    val fileName: String,
    val title: String,
    val artist: String
)

sealed interface MusicSearchResult {
    data class Success(val tracks: List<OpenMusicTrack>) : MusicSearchResult
    data class Error(val message: String) : MusicSearchResult
}

sealed interface TrackDownloadResult {
    data class Success(
        val audioFile: File,
        val artworkPath: String?,
        val title: String,
        val artist: String,
        val sourceUrl: String
    ) : TrackDownloadResult

    data class Failure(val message: String) : TrackDownloadResult
}

/**
 * Searches and downloads legal, open-licensed & public-domain audio tracks from
 * Internet Archive (archive.org) with zero API keys required.
 */
class OpenMusicSearchService(
    private val importer: AudioFileImporter,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun searchTracks(rawQuery: String): MusicSearchResult = withContext(Dispatchers.IO) {
        val cleaned = rawQuery.trim()
        if (cleaned.isEmpty()) {
            return@withContext MusicSearchResult.Success(emptyList())
        }

        val safeTerms = cleaned
            .replace(Regex("[\"():{}\\[\\]^~*?\\\\]"), " ")
            .trim()
            .ifBlank { cleaned }

        val luceneQuery =
            "mediatype:(audio) AND format:(VBR MP3) AND (title:($safeTerms) OR creator:($safeTerms) OR $safeTerms)"
        val encodedQuery = URLEncoder.encode(luceneQuery, "UTF-8")
        val url =
            "https://archive.org/advancedsearch.php?q=$encodedQuery" +
                "&fl[]=identifier&fl[]=title&fl[]=creator" +
                "&sort[]=downloads+desc&rows=20&page=1&output=json"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TEWW-Music-Android/1.1")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext MusicSearchResult.Error(
                        "Search returned HTTP ${response.code}. Please try again."
                    )
                }
                val body = response.body?.string().orEmpty()
                val root = JSONObject(body)
                val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: JSONArray()
                val tracks = mutableListOf<OpenMusicTrack>()

                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    val id = doc.optString("identifier").trim()
                    if (id.isEmpty()) continue
                    val title = extractFirstString(doc, "title")
                        ?.takeIf { it.isNotBlank() } ?: id
                    val artist = extractFirstString(doc, "creator")
                        ?.takeIf { it.isNotBlank() } ?: "Internet Archive"
                    tracks.add(
                        OpenMusicTrack(
                            identifier = id,
                            title = title,
                            artist = artist,
                            artworkUrl = "https://archive.org/services/img/$id",
                            hue = AudioFileImporter.deterministicHue("$title::$artist::$id")
                        )
                    )
                }
                MusicSearchResult.Success(tracks)
            }
        } catch (e: Exception) {
            MusicSearchResult.Error(
                "Could not search open music catalog: ${e.localizedMessage ?: "Check your connection"}"
            )
        }
    }

    suspend fun downloadTrack(
        track: OpenMusicTrack,
        saveCopyToLibrary: Boolean,
        onProgress: (Float) -> Unit
    ): TrackDownloadResult = withContext(Dispatchers.IO) {
        try {
            onProgress(0.06f)
            val asset = resolveBestMp3Asset(track)
                ?: return@withContext TrackDownloadResult.Failure(
                    "No playable MP3 file was found in \"${track.title}\"."
                )

            onProgress(0.14f)
            val targetDir = if (saveCopyToLibrary) importer.audioDir else importer.tempAudioDir
            val ext = asset.fileName.substringAfterLast('.', "mp3")
                .lowercase()
                .filter { it.isLetterOrDigit() }
                .ifBlank { "mp3" }
                .take(8)
            val destFile = File(targetDir, "${UUID.randomUUID()}.$ext")

            val request = Request.Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "TEWW-Music-Android/1.1")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext TrackDownloadResult.Failure(
                        "Download failed (HTTP ${response.code})."
                    )
                }
                val body = response.body
                    ?: return@withContext TrackDownloadResult.Failure("Empty audio response.")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val fraction = 0.14f + (downloaded.toFloat() / totalBytes.toFloat()) * 0.80f
                                onProgress(fraction.coerceIn(0.14f, 0.94f))
                            }
                        }
                    }
                }
            }

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                return@withContext TrackDownloadResult.Failure("Downloaded audio file was empty.")
            }

            // Optionally save cover thumbnail locally if the MP3 lacks embedded art
            val artPath = if (saveCopyToLibrary) {
                downloadCoverArtIfPresent(track.artworkUrl, destFile.nameWithoutExtension)
            } else {
                null
            }

            onProgress(1f)
            TrackDownloadResult.Success(
                audioFile = destFile,
                artworkPath = artPath,
                title = asset.title,
                artist = asset.artist,
                sourceUrl = asset.downloadUrl
            )
        } catch (e: Exception) {
            TrackDownloadResult.Failure(
                "Download failed: ${e.localizedMessage ?: "Network error"}"
            )
        }
    }

    private fun resolveBestMp3Asset(track: OpenMusicTrack): ResolvedAudioAsset? {
        val metaUrl = "https://archive.org/metadata/${URLEncoder.encode(track.identifier, "UTF-8")}"
        val request = Request.Builder()
            .url(metaUrl)
            .header("User-Agent", "TEWW-Music-Android/1.1")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val root = JSONObject(response.body?.string().orEmpty())
            val files = root.optJSONArray("files") ?: return null

            var bestFile: JSONObject? = null
            var bestScore = Int.MIN_VALUE

            for (i in 0 until files.length()) {
                val item = files.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                val lower = name.lowercase()
                val isAudio = lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".ogg")
                if (!isAudio) continue
                if (lower.contains("_sample") || lower.endsWith("_64kb.mp3")) continue

                val format = item.optString("format").lowercase()
                var score = 0
                if (lower.endsWith(".mp3")) score += 50
                if (format.contains("vbr mp3")) score += 30
                if (format.contains("128kbps") || format.contains("320kbps")) score += 20
                if (item.optString("source").equals("original", ignoreCase = true)) score += 10

                val sizeBytes = item.optString("size").toLongOrNull() ?: 0L
                // Avoid massive multi-hour files (> 40 MB) when smaller single tracks exist
                if (sizeBytes in 100_000L..25_000_000L) score += 15
                if (sizeBytes > 45_000_000L) score -= 40

                if (score > bestScore) {
                    bestScore = score
                    bestFile = item
                }
            }

            val chosen = bestFile ?: return null
            val fileName = chosen.optString("name").trim()
            val encodedPath = fileName.split('/').joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
            val downloadUrl = "https://archive.org/download/${track.identifier}/$encodedPath"
            val itemTitle = chosen.optString("title").trim().ifBlank { track.title }
            val itemArtist = chosen.optString("creator").trim().ifBlank { track.artist }

            return ResolvedAudioAsset(
                downloadUrl = downloadUrl,
                fileName = fileName,
                title = itemTitle,
                artist = itemArtist
            )
        }
    }

    private fun downloadCoverArtIfPresent(artworkUrl: String, baseName: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(artworkUrl)
                .header("User-Agent", "TEWW-Music-Android/1.1")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (!contentType.startsWith("image/")) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                if (bytes.size < 512) return@use null
                val out = File(importer.artworkDir, "$baseName.jpg")
                FileOutputStream(out).use { it.write(bytes) }
                out.absolutePath
            }
        }.getOrNull()
    }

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
