package com.example.network

import android.net.Uri
import com.example.data.AudioFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class StreamingProvider(val displayName: String) {
    YOUTUBE("YouTube"),
    YOUTUBE_MUSIC("YouTube Music"),
    SPOTIFY("Spotify"),
    APPLE_MUSIC("Apple Music"),
    DEEZER("Deezer"),
    SOUNDCLOUD("SoundCloud"),
    DIRECT_AUDIO("Direct Audio")
}

enum class LinkContentType(val label: String) {
    SONG("Song"),
    ALBUM("Album"),
    PLAYLIST("Playlist"),
    VIDEO("Video"),
    ARTIST("Artist"),
    DIRECT_FILE("Direct Audio File")
}

data class ResolvedLinkPreview(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val provider: StreamingProvider,
    val contentType: LinkContentType,
    val sourceUrl: String,
    val isDirectDownloadable: Boolean,
    val formatLabel: String = "MP3"
)

sealed interface LinkInspectResult {
    data class Ready(val preview: ResolvedLinkPreview) : LinkInspectResult
    data class Failure(val message: String) : LinkInspectResult
}

/**
 * Universal Link Inspector & Metadata Extractor (OkHttp, zero paid APIs/keys).
 * Recognizes YouTube, YouTube Music, Spotify (song/album/playlist), Apple Music,
 * Deezer, SoundCloud, and direct authorized audio URLs.
 * Strictly respects platform terms: streaming links resolve permitted oEmbed metadata
 * and open the original platform rather than extracting restricted audio streams.
 */
class LinkImportService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun inspectLink(rawUrl: String): LinkInspectResult = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext LinkInspectResult.Failure("Paste a music or direct audio link first.")
        }

        val normalizedUrl = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = runCatching { Uri.parse(normalizedUrl) }.getOrNull()
            ?: return@withContext LinkInspectResult.Failure("That doesn't look like a valid URL.")

        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return@withContext LinkInspectResult.Failure("Could not read a valid domain from this link.")
        }

        val provider = detectStreamingProvider(host)
        if (provider != null) {
            val linkType = detectLinkType(uri, provider)
            return@withContext LinkInspectResult.Ready(
                resolveStreamingMetadata(normalizedUrl, provider, linkType)
            )
        }

        if (!normalizedUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext LinkInspectResult.Failure("Direct audio downloads require an HTTPS link.")
        }

        val path = uri.path?.lowercase().orEmpty()
        val ext = path.substringAfterLast('.', "")
        val looksLikeAudio = ext in AUDIO_EXTENSIONS
        val lastSeg = uri.lastPathSegment.orEmpty()
        val title = AudioFileImporter.cleanFilenameToTitle(lastSeg.ifBlank { "Direct Audio" })

        if (looksLikeAudio) {
            return@withContext LinkInspectResult.Ready(
                ResolvedLinkPreview(
                    title = title,
                    artist = host,
                    artworkUrl = null,
                    provider = StreamingProvider.DIRECT_AUDIO,
                    contentType = LinkContentType.DIRECT_FILE,
                    sourceUrl = normalizedUrl,
                    isDirectDownloadable = true,
                    formatLabel = ext.uppercase()
                )
            )
        }

        // Verify Content-Type via HEAD for extensionless direct audio links
        val headCheck = runCatching {
            val req = Request.Builder()
                .url(normalizedUrl)
                .head()
                .header("User-Agent", "TEWW-Music-Android/2.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.header("Content-Type")?.lowercase().orEmpty()
            }
        }.getOrNull()

        if (headCheck != null && (headCheck.startsWith("audio/") || headCheck.contains("octet-stream"))) {
            return@withContext LinkInspectResult.Ready(
                ResolvedLinkPreview(
                    title = title,
                    artist = host,
                    artworkUrl = null,
                    provider = StreamingProvider.DIRECT_AUDIO,
                    contentType = LinkContentType.DIRECT_FILE,
                    sourceUrl = normalizedUrl,
                    isDirectDownloadable = true,
                    formatLabel = guessFormatFromMime(headCheck)
                )
            )
        }

        LinkInspectResult.Failure(
            "Link is not a supported platform or direct audio file (.mp3, .flac, .wav, .m4a, .aac, .ogg)."
        )
    }

    private fun resolveStreamingMetadata(
        url: String,
        provider: StreamingProvider,
        linkType: LinkContentType
    ): ResolvedLinkPreview {
        val canonicalForOEmbed = if (provider == StreamingProvider.YOUTUBE_MUSIC) {
            url.replace("music.youtube.com", "www.youtube.com", ignoreCase = true)
        } else {
            url
        }
        val encoded = URLEncoder.encode(canonicalForOEmbed, "UTF-8")
        val oEmbedUrl = when (provider) {
            StreamingProvider.YOUTUBE, StreamingProvider.YOUTUBE_MUSIC ->
                "https://www.youtube.com/oembed?url=$encoded&format=json"
            StreamingProvider.SPOTIFY ->
                "https://open.spotify.com/oembed?url=$encoded"
            StreamingProvider.SOUNDCLOUD ->
                "https://soundcloud.com/oembed?format=json&url=$encoded"
            else -> null
        }

        if (oEmbedUrl != null) {
            val request = Request.Builder()
                .url(oEmbedUrl)
                .header("User-Agent", "TEWW-Music-Android/2.0")
                .build()

            runCatching {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val json = JSONObject(response.body?.string().orEmpty())
                        val title = json.optString("title").trim()
                        val author = json.optString("author_name").trim()
                        val thumb = json.optString("thumbnail_url").trim().takeIf { it.startsWith("http") }
                        if (title.isNotBlank()) {
                            return ResolvedLinkPreview(
                                title = title,
                                artist = author.ifBlank { provider.displayName },
                                artworkUrl = thumb,
                                provider = provider,
                                contentType = linkType,
                                sourceUrl = url,
                                isDirectDownloadable = false
                            )
                        }
                    }
                }
            }
        }

        val fallbackTitle = extractReadableSlug(url) ?: "${provider.displayName} ${linkType.label}"
        return ResolvedLinkPreview(
            title = fallbackTitle,
            artist = provider.displayName,
            artworkUrl = null,
            provider = provider,
            contentType = linkType,
            sourceUrl = url,
            isDirectDownloadable = false
        )
    }

    private fun detectLinkType(uri: Uri, provider: StreamingProvider): LinkContentType {
        val path = uri.path?.lowercase().orEmpty()
        val hasListParam = !uri.getQueryParameter("list").isNullOrBlank()
        return when (provider) {
            StreamingProvider.SPOTIFY -> when {
                path.contains("/playlist/") -> LinkContentType.PLAYLIST
                path.contains("/album/") -> LinkContentType.ALBUM
                path.contains("/artist/") -> LinkContentType.ARTIST
                else -> LinkContentType.SONG
            }
            StreamingProvider.YOUTUBE_MUSIC -> when {
                path.contains("/playlist") || hasListParam -> LinkContentType.PLAYLIST
                path.contains("/browse/") -> LinkContentType.ALBUM
                else -> LinkContentType.SONG
            }
            StreamingProvider.YOUTUBE -> when {
                path.contains("/playlist") || (hasListParam && !path.contains("/watch")) -> LinkContentType.PLAYLIST
                else -> LinkContentType.VIDEO
            }
            StreamingProvider.APPLE_MUSIC, StreamingProvider.DEEZER -> when {
                path.contains("/playlist/") -> LinkContentType.PLAYLIST
                path.contains("/album/") -> LinkContentType.ALBUM
                else -> LinkContentType.SONG
            }
            StreamingProvider.SOUNDCLOUD -> if (path.contains("/sets/")) LinkContentType.PLAYLIST else LinkContentType.SONG
            StreamingProvider.DIRECT_AUDIO -> LinkContentType.DIRECT_FILE
        }
    }

    companion object {
        private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")

        fun detectStreamingProvider(host: String): StreamingProvider? {
            val h = host.lowercase()
            return when {
                h == "music.youtube.com" -> StreamingProvider.YOUTUBE_MUSIC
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

        private fun guessFormatFromMime(mime: String): String = when {
            mime.contains("flac") -> "FLAC"
            mime.contains("wav") -> "WAV"
            mime.contains("ogg") -> "OGG"
            mime.contains("aac") || mime.contains("mp4") -> "M4A"
            else -> "MP3"
        }

        fun extractReadableSlug(url: String): String? {
            val segments = Uri.parse(url).pathSegments.orEmpty()
            val candidate = segments.lastOrNull { seg ->
                seg.length > 2 && !seg.all { it.isDigit() } &&
                    seg.lowercase() !in setOf("track", "album", "watch", "playlist", "artist")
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
