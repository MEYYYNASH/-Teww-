package com.example.network

import android.net.Uri
import com.example.data.AudioFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class StreamingProvider(val displayName: String) {
    YOUTUBE("YouTube"),
    SPOTIFY("Spotify"),
    APPLE_MUSIC("Apple Music"),
    DEEZER("Deezer"),
    SOUNDCLOUD("SoundCloud")
}

sealed interface LinkImportResult {
    data class DirectAudioDownloaded(
        val file: File,
        val fallbackTitle: String,
        val sourceUrl: String,
        val savedToLibrary: Boolean
    ) : LinkImportResult

    data class StreamingTrackReference(
        val title: String,
        val artist: String,
        val provider: StreamingProvider,
        val sourceUrl: String
    ) : LinkImportResult

    data class Failure(val message: String) : LinkImportResult
}

/**
 * Native OkHttp-powered link resolver & audio downloader (no browser CORS limitations).
 * Streaming platforms (YouTube, Spotify, Apple Music, Deezer, SoundCloud) are strictly
 * limited to metadata/oEmbed lookup so song titles are saved to Lists without audio extraction.
 */
class LinkImportService(
    private val importer: AudioFileImporter,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun processLink(
        rawUrl: String,
        saveCopyToLibrary: Boolean,
        onProgress: (Float) -> Unit
    ): LinkImportResult = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext LinkImportResult.Failure("Paste an audio or track link first.")
        }

        val normalizedUrl = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = runCatching { Uri.parse(normalizedUrl) }.getOrNull()
            ?: return@withContext LinkImportResult.Failure("That doesn't look like a valid URL.")

        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return@withContext LinkImportResult.Failure("Could not read a valid domain from this link.")
        }

        // Enforce strict policy: never extract or download audio from streaming platforms.
        val streamingProvider = detectStreamingProvider(host)
        if (streamingProvider != null) {
            onProgress(0.35f)
            val resolved = resolveStreamingMetadata(normalizedUrl, streamingProvider)
            onProgress(1f)
            return@withContext resolved
        }

        // Direct audio download via native OkHttp
        downloadDirectAudio(normalizedUrl, saveCopyToLibrary, onProgress)
    }

    private fun resolveStreamingMetadata(
        url: String,
        provider: StreamingProvider
    ): LinkImportResult {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val oEmbedUrl = when (provider) {
            StreamingProvider.YOUTUBE -> "https://www.youtube.com/oembed?url=$encoded&format=json"
            StreamingProvider.SPOTIFY -> "https://open.spotify.com/oembed?url=$encoded"
            StreamingProvider.SOUNDCLOUD -> "https://soundcloud.com/oembed?format=json&url=$encoded"
            StreamingProvider.APPLE_MUSIC, StreamingProvider.DEEZER -> null
        }

        if (oEmbedUrl != null) {
            val request = Request.Builder()
                .url(oEmbedUrl)
                .header("User-Agent", "Teww-Android/1.0")
                .build()

            runCatching {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val title = json.optString("title").trim()
                        val author = json.optString("author_name").trim()
                        if (title.isNotBlank()) {
                            return LinkImportResult.StreamingTrackReference(
                                title = title,
                                artist = author.ifBlank { provider.displayName },
                                provider = provider,
                                sourceUrl = url
                            )
                        }
                    }
                }
            }
        }

        // Fallback: parse readable slug from Apple Music / Deezer or any streaming URL
        val fallbackTitle = extractReadableSlug(url)
            ?: "${provider.displayName} Track"
        return LinkImportResult.StreamingTrackReference(
            title = fallbackTitle,
            artist = provider.displayName,
            provider = provider,
            sourceUrl = url
        )
    }

    private fun downloadDirectAudio(
        url: String,
        saveCopyToLibrary: Boolean,
        onProgress: (Float) -> Unit
    ): LinkImportResult {
        if (!url.startsWith("https://", ignoreCase = true)) {
            return LinkImportResult.Failure("For security, direct downloads require an HTTPS link.")
        }

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Teww-Android/1.0")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return LinkImportResult.Failure(
                        "Server responded with HTTP ${response.code}. Check the link and try again."
                    )
                }

                val body = response.body
                    ?: return LinkImportResult.Failure("Empty response from server.")

                val contentType = response.header("Content-Type")?.lowercase().orEmpty()
                val looksLikeAudio = contentType.startsWith("audio/") ||
                    contentType.contains("octet-stream") ||
                    hasAudioExtension(url)

                if (!looksLikeAudio) {
                    return LinkImportResult.Failure(
                        "This link doesn't point to a direct audio file (received ${contentType.ifBlank { "web page" }})."
                    )
                }

                val ext = guessExtension(url, contentType)
                val targetDir = if (saveCopyToLibrary) importer.audioDir else importer.tempAudioDir
                val destFile = File(targetDir, "${UUID.randomUUID()}.$ext")
                val totalBytes = body.contentLength()

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0L) {
                                onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.98f))
                            } else {
                                onProgress(0.5f)
                            }
                        }
                    }
                }

                if (destFile.length() == 0L) {
                    destFile.delete()
                    return LinkImportResult.Failure("Downloaded audio file was empty.")
                }

                onProgress(1f)
                val lastSegment = Uri.parse(url).lastPathSegment.orEmpty()
                val fallbackTitle = AudioFileImporter.cleanFilenameToTitle(
                    lastSegment.ifBlank { "Downloaded Track" }
                )

                LinkImportResult.DirectAudioDownloaded(
                    file = destFile,
                    fallbackTitle = fallbackTitle,
                    sourceUrl = url,
                    savedToLibrary = saveCopyToLibrary
                )
            }
        } catch (e: Exception) {
            LinkImportResult.Failure(
                "Download failed: ${e.localizedMessage ?: "Network unavailable"}"
            )
        }
    }

    companion object {
        private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")

        fun detectStreamingProvider(host: String): StreamingProvider? {
            val h = host.lowercase()
            return when {
                h == "youtu.be" || h.endsWith(".youtu.be") ||
                    h == "youtube.com" || h.endsWith(".youtube.com") -> StreamingProvider.YOUTUBE
                h == "spotify.com" || h.endsWith(".spotify.com") ||
                    h == "spotify.link" -> StreamingProvider.SPOTIFY
                h == "music.apple.com" || h.endsWith(".music.apple.com") -> StreamingProvider.APPLE_MUSIC
                h == "deezer.com" || h.endsWith(".deezer.com") ||
                    h == "deezer.page.link" -> StreamingProvider.DEEZER
                h == "soundcloud.com" || h.endsWith(".soundcloud.com") ||
                    h == "on.soundcloud.com" -> StreamingProvider.SOUNDCLOUD
                else -> null
            }
        }

        fun hasAudioExtension(url: String): Boolean {
            val path = Uri.parse(url).path?.lowercase().orEmpty()
            val ext = path.substringAfterLast('.', "")
            return ext in AUDIO_EXTENSIONS
        }

        private fun guessExtension(url: String, contentType: String): String {
            val fromUrl = Uri.parse(url).path?.substringAfterLast('.', "")?.lowercase().orEmpty()
            if (fromUrl in AUDIO_EXTENSIONS) return fromUrl
            return when {
                contentType.contains("mpeg") || contentType.contains("mp3") -> "mp3"
                contentType.contains("mp4") || contentType.contains("m4a") || contentType.contains("aac") -> "m4a"
                contentType.contains("wav") -> "wav"
                contentType.contains("ogg") -> "ogg"
                contentType.contains("flac") -> "flac"
                else -> "mp3"
            }
        }

        fun extractReadableSlug(url: String): String? {
            val segments = Uri.parse(url).pathSegments.orEmpty()
            val candidate = segments.lastOrNull { seg ->
                seg.length > 2 && !seg.all { it.isDigit() } && seg.lowercase() !in setOf("track", "album", "watch", "playlist")
            } ?: return null
            return candidate
                .replace('-', ' ')
                .replace('_', ' ')
                .trim()
                .replaceFirstChar { it.uppercase() }
                .takeIf { it.isNotBlank() }
        }
    }
}
