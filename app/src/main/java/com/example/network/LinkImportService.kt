package com.example.network

import android.net.Uri
import com.example.data.AudioFileImporter
import com.example.data.TracklistParser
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
    DIRECT_AUDIO("Direct Audio"),
    TRACKLIST("Tracklist")
}

enum class LinkContentType(val label: String) {
    SONG("Song"),
    ALBUM("Album"),
    PLAYLIST("Playlist"),
    VIDEO("Video"),
    ARTIST("Artist"),
    DIRECT_FILE("Direct Audio File"),
    TRACKLIST("Pasted Tracklist")
}

data class ResolvedLinkTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val sourceUrl: String? = null,
    val directDownloadUrl: String? = null,
    val streamCandidates: List<AudioStreamCandidate> = emptyList()
)

data class ResolvedLinkPreview(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationMs: Long = 0L,
    val provider: StreamingProvider,
    val contentType: LinkContentType,
    val sourceUrl: String,
    val isDirectDownloadable: Boolean,
    val formatLabel: String = "M4A",
    val youtubeVideoId: String? = null,
    val previewAudioUrl: String? = null,
    val streamCandidates: List<AudioStreamCandidate> = emptyList(),
    val playlistTracks: List<ResolvedLinkTrackItem> = emptyList()
) {
    val isCollection: Boolean
        get() = playlistTracks.isNotEmpty() &&
            (contentType == LinkContentType.PLAYLIST ||
                contentType == LinkContentType.ALBUM ||
                contentType == LinkContentType.TRACKLIST)
}

sealed interface LinkInspectResult {
    data class Ready(val preview: ResolvedLinkPreview) : LinkInspectResult
    data class Failure(val message: String) : LinkInspectResult
}

/**
 * Universal Download-by-Link Importer (zero API keys required):
 * - YouTube & YouTube Music tracks and playlists (via NewPipeMusicEngine)
 * - Spotify track / album / playlist links (oEmbed + public embed metadata -> auto-matched stream)
 * - Apple Music track / album / playlist links (public iTunes Lookup API -> auto-matched stream)
 * - Deezer track / album / playlist links (public Deezer JSON API -> auto-matched stream)
 * - SoundCloud tracks & playlists (NewPipeExtractor SoundCloud + auto-matched fallback)
 * - Direct audio URLs (.mp3, .m4a, .flac, .wav, .ogg, .aac, .opus) + Google Drive / Dropbox links
 * - Multi-line pasted tracklists ("Artist - Title" lines)
 */
class LinkImportService(
    private val newPipeEngine: NewPipeMusicEngine = NewPipeMusicEngine(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun inspectLink(rawInput: String): LinkInspectResult = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return@withContext LinkInspectResult.Failure(
                "Paste a YouTube, Spotify, Apple Music, Deezer, SoundCloud, direct audio link, or tracklist."
            )
        }

        // Detect multi-line pasted tracklists (e.g. "Artist - Song\nArtist 2 - Song 2")
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size >= 2 && lines.none { it.startsWith("http://") || it.startsWith("https://") }) {
            val parsed = TracklistParser.parse(trimmed)
            if (parsed.isNotEmpty()) {
                val trackItems = parsed.mapIndexed { idx, entry ->
                    ResolvedLinkTrackItem(
                        id = "tl_${idx}_${entry.title.hashCode()}",
                        title = entry.title,
                        artist = entry.artist.ifBlank { "Unknown Artist" }
                    )
                }
                return@withContext LinkInspectResult.Ready(
                    ResolvedLinkPreview(
                        title = "Pasted Tracklist (${trackItems.size} songs)",
                        artist = "Auto-match full audio",
                        artworkUrl = null,
                        provider = StreamingProvider.TRACKLIST,
                        contentType = LinkContentType.TRACKLIST,
                        sourceUrl = "",
                        isDirectDownloadable = true,
                        formatLabel = "M4A",
                        playlistTracks = trackItems
                    )
                )
            }
        }

        val normalizedInput = normalizeCloudDownloadUrl(
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) trimmed else "https://$trimmed"
        )

        val uri = runCatching { Uri.parse(normalizedInput) }.getOrNull()
            ?: return@withContext LinkInspectResult.Failure("That doesn't look like a valid URL.")

        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return@withContext LinkInspectResult.Failure("Could not read a valid domain from this link.")
        }

        val provider = detectStreamingProvider(host)
        if (provider != null) {
            val linkType = detectLinkType(uri, provider)
            return@withContext resolveStreamingLink(normalizedInput, provider, linkType)
        }

        // Direct audio file link (.mp3, .m4a, .flac, .wav, .ogg, .aac, .opus)
        val path = uri.path?.lowercase().orEmpty()
        val ext = path.substringAfterLast('.', "")
        val looksLikeAudio = ext in AUDIO_EXTENSIONS
        val lastSeg = uri.lastPathSegment.orEmpty()
        val title = AudioFileImporter.cleanFilenameToTitle(lastSeg.ifBlank { "Direct Audio" })

        if (looksLikeAudio) {
            val candidate = AudioStreamCandidate(
                url = normalizedInput,
                mimeType = mimeFromExt(ext),
                formatLabel = ext.uppercase(),
                extension = ext,
                bitrateKbps = 0,
                sourceLabel = "Direct"
            )
            StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
            return@withContext LinkInspectResult.Ready(
                ResolvedLinkPreview(
                    title = title,
                    artist = host,
                    artworkUrl = null,
                    provider = StreamingProvider.DIRECT_AUDIO,
                    contentType = LinkContentType.DIRECT_FILE,
                    sourceUrl = normalizedInput,
                    isDirectDownloadable = true,
                    formatLabel = ext.uppercase(),
                    previewAudioUrl = normalizedInput,
                    streamCandidates = listOf(candidate)
                )
            )
        }

        // HEAD check for extensionless direct audio or cloud-shared audio files
        val headInfo = runCatching {
            val req = Request.Builder()
                .url(normalizedInput)
                .head()
                .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else {
                    Triple(
                        resp.header("Content-Type")?.lowercase().orEmpty(),
                        resp.header("Content-Length")?.toLongOrNull() ?: 0L,
                        resp.header("Content-Disposition").orEmpty()
                    )
                }
            }
        }.getOrNull()

        if (headInfo != null && (headInfo.first.startsWith("audio/") || headInfo.first.contains("octet-stream"))) {
            val guessedFmt = guessFormatFromMime(headInfo.first)
            val dispName = extractFilenameFromDisposition(headInfo.third)
            val cleanTitle = dispName?.let { AudioFileImporter.cleanFilenameToTitle(it) } ?: title
            val candidate = AudioStreamCandidate(
                url = normalizedInput,
                mimeType = headInfo.first.ifBlank { "audio/mpeg" },
                formatLabel = guessedFmt,
                extension = guessedFmt.lowercase(),
                bitrateKbps = 0,
                contentLengthBytes = headInfo.second,
                sourceLabel = "Direct"
            )
            StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
            return@withContext LinkInspectResult.Ready(
                ResolvedLinkPreview(
                    title = cleanTitle,
                    artist = host,
                    artworkUrl = null,
                    provider = StreamingProvider.DIRECT_AUDIO,
                    contentType = LinkContentType.DIRECT_FILE,
                    sourceUrl = normalizedInput,
                    isDirectDownloadable = true,
                    formatLabel = guessedFmt,
                    previewAudioUrl = normalizedInput,
                    streamCandidates = listOf(candidate)
                )
            )
        }

        LinkInspectResult.Failure(
            "Link isn't a supported music platform (YouTube, Spotify, Apple Music, Deezer, SoundCloud) or direct audio file."
        )
    }

    private suspend fun resolveStreamingLink(
        url: String,
        provider: StreamingProvider,
        linkType: LinkContentType
    ): LinkInspectResult {
        return when (provider) {
            StreamingProvider.YOUTUBE, StreamingProvider.YOUTUBE_MUSIC ->
                resolveYouTubeLink(url, provider, linkType)
            StreamingProvider.SPOTIFY ->
                resolveSpotifyLink(url, linkType)
            StreamingProvider.APPLE_MUSIC ->
                resolveAppleMusicLink(url, linkType)
            StreamingProvider.DEEZER ->
                resolveDeezerLink(url, linkType)
            StreamingProvider.SOUNDCLOUD ->
                resolveSoundCloudLink(url, linkType)
            else -> LinkInspectResult.Failure("Unsupported provider")
        }
    }

    private suspend fun resolveYouTubeLink(
        url: String,
        provider: StreamingProvider,
        linkType: LinkContentType
    ): LinkInspectResult {
        val videoId = extractYouTubeVideoId(url)
        val isPurePlaylist = linkType == LinkContentType.PLAYLIST && videoId == null

        if (isPurePlaylist) {
            val bundle = newPipeEngine.extractPlaylistTracks(url).getOrElse { err ->
                return LinkInspectResult.Failure(
                    err.localizedMessage ?: "Could not load YouTube playlist tracks."
                )
            }
            if (bundle.tracks.isEmpty()) {
                return LinkInspectResult.Failure("That YouTube playlist appears empty or private.")
            }
            val items = bundle.tracks.map { t ->
                ResolvedLinkTrackItem(
                    id = t.id,
                    title = t.title,
                    artist = t.artist,
                    durationMs = t.durationMs,
                    artworkUrl = t.artworkUrl,
                    sourceUrl = t.sourceUrl
                )
            }
            return LinkInspectResult.Ready(
                ResolvedLinkPreview(
                    title = bundle.title,
                    artist = bundle.uploader,
                    artworkUrl = bundle.artworkUrl,
                    provider = provider,
                    contentType = LinkContentType.PLAYLIST,
                    sourceUrl = bundle.sourceUrl,
                    isDirectDownloadable = true,
                    formatLabel = "M4A",
                    playlistTracks = items
                )
            )
        }

        val extracted = newPipeEngine.extractTrackWithStreams(url).getOrElse { err ->
            // Fallback to oEmbed metadata if stream extraction failed transiently
            val fallback = fetchOEmbedMetadata(url, provider)
            return if (fallback != null) {
                LinkInspectResult.Ready(
                    ResolvedLinkPreview(
                        title = fallback.first,
                        artist = fallback.second,
                        artworkUrl = fallback.third ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
                        provider = provider,
                        contentType = linkType,
                        sourceUrl = url,
                        isDirectDownloadable = false,
                        youtubeVideoId = videoId
                    )
                )
            } else {
                LinkInspectResult.Failure(
                    err.localizedMessage ?: "Failed to extract audio streams from YouTube."
                )
            }
        }

        val primary = extracted.streamCandidates.firstOrNull()
        return LinkInspectResult.Ready(
            ResolvedLinkPreview(
                title = extracted.title,
                artist = extracted.artist,
                artworkUrl = extracted.artworkUrl,
                durationMs = extracted.durationMs,
                provider = provider,
                contentType = if (provider == StreamingProvider.YOUTUBE_MUSIC) LinkContentType.SONG else LinkContentType.VIDEO,
                sourceUrl = extracted.sourceUrl,
                isDirectDownloadable = extracted.streamCandidates.isNotEmpty(),
                formatLabel = primary?.extension?.uppercase() ?: "M4A",
                youtubeVideoId = videoId,
                previewAudioUrl = primary?.url,
                streamCandidates = extracted.streamCandidates
            )
        )
    }

    private suspend fun resolveSpotifyLink(
        url: String,
        linkType: LinkContentType
    ): LinkInspectResult {
        val spotifyId = extractSpotifyId(url)

        // Album or Playlist: parse Spotify public embed JSON for full tracklist (zero API keys)
        if ((linkType == LinkContentType.ALBUM || linkType == LinkContentType.PLAYLIST) && spotifyId != null) {
            val embedType = if (linkType == LinkContentType.ALBUM) "album" else "playlist"
            val collection = fetchSpotifyEmbedCollection(embedType, spotifyId, url, linkType)
            if (collection != null && collection.playlistTracks.isNotEmpty()) {
                return LinkInspectResult.Ready(collection)
            }
        }

        // Single Spotify track: extract clean title, artist & hi-res cover art then match audio stream
        val trackMeta = spotifyId?.let { fetchSpotifyEmbedSingleTrack(it) }
        val oEmbed = fetchOEmbedMetadata(url, StreamingProvider.SPOTIFY)
        val rawTitle = trackMeta?.first ?: oEmbed?.first ?: extractReadableSlug(url) ?: "Spotify Track"
        val rawArtist = trackMeta?.second?.takeIf { it.isNotBlank() }
            ?: oEmbed?.second?.takeIf { it.isNotBlank() && !it.equals("Spotify", ignoreCase = true) }
            ?: ""
        val art = trackMeta?.third ?: oEmbed?.third

        val matched = newPipeEngine.matchBestTrackForMetadata(
            title = rawTitle,
            artist = rawArtist,
            artworkUrl = art
        ).getOrNull()

        val primary = matched?.streamCandidates?.firstOrNull()
        return LinkInspectResult.Ready(
            ResolvedLinkPreview(
                title = rawTitle,
                artist = rawArtist.ifBlank { matched?.artist ?: "Spotify" },
                artworkUrl = art ?: matched?.artworkUrl,
                durationMs = matched?.durationMs ?: 0L,
                provider = StreamingProvider.SPOTIFY,
                contentType = linkType,
                sourceUrl = matched?.sourceUrl ?: url,
                isDirectDownloadable = matched?.streamCandidates?.isNotEmpty() == true,
                formatLabel = primary?.extension?.uppercase() ?: "M4A",
                youtubeVideoId = matched?.id,
                previewAudioUrl = primary?.url,
                streamCandidates = matched?.streamCandidates.orEmpty()
            )
        )
    }

    private suspend fun resolveAppleMusicLink(
        url: String,
        linkType: LinkContentType
    ): LinkInspectResult {
        val appleId = extractAppleMusicId(url)
        if (appleId != null) {
            val lookup = fetchAppleItunesCollectionOrTrack(appleId, url, linkType)
            if (lookup != null) {
                if (lookup.isCollection) return LinkInspectResult.Ready(lookup)
                val matched = newPipeEngine.matchBestTrackForMetadata(
                    title = lookup.title,
                    artist = lookup.artist,
                    artworkUrl = lookup.artworkUrl,
                    durationHintMs = lookup.durationMs
                ).getOrNull()
                val primary = matched?.streamCandidates?.firstOrNull()
                return LinkInspectResult.Ready(
                    lookup.copy(
                        sourceUrl = matched?.sourceUrl ?: lookup.sourceUrl,
                        isDirectDownloadable = matched?.streamCandidates?.isNotEmpty() == true,
                        formatLabel = primary?.extension?.uppercase() ?: "M4A",
                        youtubeVideoId = matched?.id,
                        previewAudioUrl = primary?.url ?: lookup.previewAudioUrl,
                        streamCandidates = matched?.streamCandidates.orEmpty()
                    )
                )
            }
        }

        val slug = extractReadableSlug(url) ?: "Apple Music Track"
        val matched = newPipeEngine.matchBestTrackForMetadata(slug, "").getOrNull()
        val primary = matched?.streamCandidates?.firstOrNull()
        return LinkInspectResult.Ready(
            ResolvedLinkPreview(
                title = matched?.title ?: slug,
                artist = matched?.artist ?: "Apple Music",
                artworkUrl = matched?.artworkUrl,
                durationMs = matched?.durationMs ?: 0L,
                provider = StreamingProvider.APPLE_MUSIC,
                contentType = linkType,
                sourceUrl = matched?.sourceUrl ?: url,
                isDirectDownloadable = matched?.streamCandidates?.isNotEmpty() == true,
                formatLabel = primary?.extension?.uppercase() ?: "M4A",
                youtubeVideoId = matched?.id,
                previewAudioUrl = primary?.url,
                streamCandidates = matched?.streamCandidates.orEmpty()
            )
        )
    }

    private suspend fun resolveDeezerLink(
        url: String,
        linkType: LinkContentType
    ): LinkInspectResult {
        val resolvedUrl = if (url.contains("deezer.page.link", ignoreCase = true)) {
            resolveRedirectUrl(url) ?: url
        } else url

        val deezerId = extractNumericPathId(resolvedUrl)
        if (deezerId != null) {
            val apiType = when (linkType) {
                LinkContentType.ALBUM -> "album"
                LinkContentType.PLAYLIST -> "playlist"
                else -> "track"
            }
            val deezerPreview = fetchDeezerApi(apiType, deezerId, resolvedUrl, linkType)
            if (deezerPreview != null) {
                if (deezerPreview.isCollection) return LinkInspectResult.Ready(deezerPreview)
                val matched = newPipeEngine.matchBestTrackForMetadata(
                    title = deezerPreview.title,
                    artist = deezerPreview.artist,
                    artworkUrl = deezerPreview.artworkUrl,
                    durationHintMs = deezerPreview.durationMs
                ).getOrNull()
                val primary = matched?.streamCandidates?.firstOrNull()
                return LinkInspectResult.Ready(
                    deezerPreview.copy(
                        sourceUrl = matched?.sourceUrl ?: deezerPreview.sourceUrl,
                        isDirectDownloadable = matched?.streamCandidates?.isNotEmpty() == true,
                        formatLabel = primary?.extension?.uppercase() ?: "M4A",
                        youtubeVideoId = matched?.id,
                        previewAudioUrl = primary?.url ?: deezerPreview.previewAudioUrl,
                        streamCandidates = matched?.streamCandidates.orEmpty()
                    )
                )
            }
        }

        return LinkInspectResult.Failure("Could not load Deezer link metadata.")
    }

    private suspend fun resolveSoundCloudLink(
        url: String,
        linkType: LinkContentType
    ): LinkInspectResult {
        val resolvedUrl = if (url.contains("on.soundcloud.com", ignoreCase = true)) {
            resolveRedirectUrl(url) ?: url
        } else url

        // Primary: Extract direct SoundCloud streams via NewPipeExtractor
        val directSc = newPipeEngine.extractTrackWithStreams(resolvedUrl).getOrNull()
        if (directSc != null && directSc.streamCandidates.isNotEmpty()) {
            val primary = directSc.streamCandidates.first()
            return LinkInspectResult.Ready(
                ResolvedLinkPreview(
                    title = directSc.title,
                    artist = directSc.artist,
                    artworkUrl = directSc.artworkUrl,
                    durationMs = directSc.durationMs,
                    provider = StreamingProvider.SOUNDCLOUD,
                    contentType = linkType,
                    sourceUrl = resolvedUrl,
                    isDirectDownloadable = true,
                    formatLabel = primary.extension.uppercase(),
                    previewAudioUrl = primary.url,
                    streamCandidates = directSc.streamCandidates
                )
            )
        }

        // Fallback: oEmbed metadata -> auto-match stream via NewPipeMusicEngine
        val oEmbed = fetchOEmbedMetadata(resolvedUrl, StreamingProvider.SOUNDCLOUD)
        val title = oEmbed?.first ?: extractReadableSlug(resolvedUrl) ?: "SoundCloud Track"
        val artist = oEmbed?.second ?: "SoundCloud"
        val matched = newPipeEngine.matchBestTrackForMetadata(title, artist, oEmbed?.third).getOrNull()
        val primary = matched?.streamCandidates?.firstOrNull()

        return LinkInspectResult.Ready(
            ResolvedLinkPreview(
                title = title,
                artist = artist,
                artworkUrl = oEmbed?.third ?: matched?.artworkUrl,
                durationMs = matched?.durationMs ?: 0L,
                provider = StreamingProvider.SOUNDCLOUD,
                contentType = linkType,
                sourceUrl = matched?.sourceUrl ?: resolvedUrl,
                isDirectDownloadable = matched?.streamCandidates?.isNotEmpty() == true,
                formatLabel = primary?.extension?.uppercase() ?: "M4A",
                youtubeVideoId = matched?.id,
                previewAudioUrl = primary?.url,
                streamCandidates = matched?.streamCandidates.orEmpty()
            )
        )
    }

    private fun fetchSpotifyEmbedSingleTrack(trackId: String): Triple<String, String, String?>? = runCatching {
        val html = fetchText("https://open.spotify.com/embed/track/$trackId") ?: return@runCatching null
        val jsonStr = extractNextDataJson(html) ?: return@runCatching null
        val entity = JSONObject(jsonStr)
            .optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity") ?: return@runCatching null

        val title = entity.optString("name").trim().ifBlank { entity.optString("title").trim() }
        if (title.isBlank()) return@runCatching null
        val artistsArr = entity.optJSONArray("artists")
        val artist = buildString {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    val name = artistsArr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                    if (name.isNotBlank()) {
                        if (isNotEmpty()) append(", ")
                        append(name)
                    }
                }
            }
        }
        val coverArr = entity.optJSONObject("visualIdentity")?.optJSONArray("image")
        val art = coverArr?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
        Triple(title, artist, art)
    }.getOrNull()

    private fun fetchSpotifyEmbedCollection(
        type: String,
        id: String,
        sourceUrl: String,
        linkType: LinkContentType
    ): ResolvedLinkPreview? = runCatching {
        val html = fetchText("https://open.spotify.com/embed/$type/$id") ?: return@runCatching null
        val jsonStr = extractNextDataJson(html) ?: return@runCatching null
        val entity = JSONObject(jsonStr)
            .optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity") ?: return@runCatching null

        val name = entity.optString("name").trim().ifBlank { entity.optString("title").trim() }
            .ifBlank { "Spotify ${linkType.label}" }
        val subtitle = entity.optString("subtitle").trim().ifBlank { "Spotify" }
        val coverArr = entity.optJSONObject("visualIdentity")?.optJSONArray("image")
        val cover = coverArr?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
            ?: entity.optJSONObject("coverArt")?.optJSONArray("sources")
                ?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }

        val trackList = entity.optJSONArray("trackList") ?: return@runCatching null
        val items = mutableListOf<ResolvedLinkTrackItem>()
        for (i in 0 until trackList.length()) {
            val t = trackList.optJSONObject(i) ?: continue
            val tTitle = t.optString("title").trim()
            if (tTitle.isBlank()) continue
            val tArtist = t.optString("subtitle").trim().ifBlank { subtitle }
            val dur = t.optLong("duration", 0L).coerceAtLeast(0L)
            val uriId = t.optString("uri").ifBlank { "sp_${id}_$i" }
            items.add(
                ResolvedLinkTrackItem(
                    id = uriId,
                    title = tTitle,
                    artist = tArtist,
                    durationMs = dur,
                    artworkUrl = cover
                )
            )
        }
        if (items.isEmpty()) return@runCatching null
        ResolvedLinkPreview(
            title = name,
            artist = subtitle,
            artworkUrl = cover,
            provider = StreamingProvider.SPOTIFY,
            contentType = linkType,
            sourceUrl = sourceUrl,
            isDirectDownloadable = true,
            formatLabel = "M4A",
            playlistTracks = items
        )
    }.getOrNull()

    private fun fetchAppleItunesCollectionOrTrack(
        appleId: String,
        sourceUrl: String,
        linkType: LinkContentType
    ): ResolvedLinkPreview? = runCatching {
        val lookupUrl = if (linkType == LinkContentType.ALBUM) {
            "https://itunes.apple.com/lookup?id=$appleId&entity=song"
        } else {
            "https://itunes.apple.com/lookup?id=$appleId"
        }
        val body = fetchText(lookupUrl) ?: return@runCatching null
        val root = JSONObject(body)
        val results = root.optJSONArray("results") ?: return@runCatching null
        if (results.length() == 0) return@runCatching null

        val first = results.optJSONObject(0) ?: return@runCatching null
        val hiResArt = first.optString("artworkUrl100").trim()
            .replace("100x100bb", "600x600bb")
            .takeIf { it.startsWith("http") }

        if (linkType == LinkContentType.ALBUM && results.length() > 1) {
            val albumTitle = first.optString("collectionName").trim().ifBlank { "Apple Music Album" }
            val albumArtist = first.optString("artistName").trim().ifBlank { "Apple Music" }
            val tracks = mutableListOf<ResolvedLinkTrackItem>()
            for (i in 1 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                if (item.optString("wrapperType") != "track") continue
                val tTitle = item.optString("trackName").trim()
                if (tTitle.isBlank()) continue
                val tArtist = item.optString("artistName").trim().ifBlank { albumArtist }
                val dur = item.optLong("trackTimeMillis", 0L).coerceAtLeast(0L)
                val tArt = item.optString("artworkUrl100").trim()
                    .replace("100x100bb", "600x600bb")
                    .takeIf { it.startsWith("http") } ?: hiResArt
                tracks.add(
                    ResolvedLinkTrackItem(
                        id = "am_${item.optLong("trackId", i.toLong())}",
                        title = tTitle,
                        artist = tArtist,
                        durationMs = dur,
                        artworkUrl = tArt
                    )
                )
            }
            if (tracks.isNotEmpty()) {
                return@runCatching ResolvedLinkPreview(
                    title = albumTitle,
                    artist = albumArtist,
                    artworkUrl = hiResArt,
                    provider = StreamingProvider.APPLE_MUSIC,
                    contentType = LinkContentType.ALBUM,
                    sourceUrl = sourceUrl,
                    isDirectDownloadable = true,
                    formatLabel = "M4A",
                    playlistTracks = tracks
                )
            }
        }

        val title = first.optString("trackName").trim()
            .ifBlank { first.optString("collectionName").trim() }
        if (title.isBlank()) return@runCatching null
        val artist = first.optString("artistName").trim().ifBlank { "Apple Music" }
        val durationMs = first.optLong("trackTimeMillis", 0L).coerceAtLeast(0L)
        val preview = first.optString("previewUrl").trim().takeIf { it.startsWith("https://") }
        ResolvedLinkPreview(
            title = title,
            artist = artist,
            artworkUrl = hiResArt,
            durationMs = durationMs,
            provider = StreamingProvider.APPLE_MUSIC,
            contentType = linkType,
            sourceUrl = sourceUrl,
            isDirectDownloadable = false,
            previewAudioUrl = preview
        )
    }.getOrNull()

    private fun fetchDeezerApi(
        apiType: String,
        id: String,
        sourceUrl: String,
        linkType: LinkContentType
    ): ResolvedLinkPreview? = runCatching {
        val body = fetchText("https://api.deezer.com/$apiType/$id") ?: return@runCatching null
        val json = JSONObject(body)
        if (json.has("error")) return@runCatching null

        if (apiType == "album" || apiType == "playlist") {
            val title = json.optString("title").trim().ifBlank { "Deezer ${linkType.label}" }
            val artist = json.optJSONObject("artist")?.optString("name")?.trim()
                ?: json.optJSONObject("creator")?.optString("name")?.trim()
                ?: "Deezer"
            val cover = json.optString("cover_xl").ifBlank { json.optString("picture_xl") }
                .ifBlank { json.optString("cover_big") }
                .takeIf { it.startsWith("http") }
            val arr = json.optJSONObject("tracks")?.optJSONArray("data")
            val tracks = mutableListOf<ResolvedLinkTrackItem>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val t = arr.optJSONObject(i) ?: continue
                    val tTitle = t.optString("title").trim()
                    if (tTitle.isBlank()) continue
                    val tArtist = t.optJSONObject("artist")?.optString("name")?.trim() ?: artist
                    val dur = t.optLong("duration", 0L) * 1_000L
                    val tArt = t.optJSONObject("album")?.optString("cover_xl")
                        ?.takeIf { it.startsWith("http") } ?: cover
                    tracks.add(
                        ResolvedLinkTrackItem(
                            id = "dz_${t.optLong("id", i.toLong())}",
                            title = tTitle,
                            artist = tArtist,
                            durationMs = dur,
                            artworkUrl = tArt
                        )
                    )
                }
            }
            if (tracks.isEmpty()) return@runCatching null
            return@runCatching ResolvedLinkPreview(
                title = title,
                artist = artist,
                artworkUrl = cover,
                provider = StreamingProvider.DEEZER,
                contentType = linkType,
                sourceUrl = sourceUrl,
                isDirectDownloadable = true,
                formatLabel = "M4A",
                playlistTracks = tracks
            )
        }

        val title = json.optString("title").trim()
        if (title.isBlank()) return@runCatching null
        val artist = json.optJSONObject("artist")?.optString("name")?.trim().orEmpty().ifBlank { "Deezer" }
        val art = json.optJSONObject("album")?.optString("cover_xl")
            ?.takeIf { it.startsWith("http") }
            ?: json.optJSONObject("album")?.optString("cover_big")?.takeIf { it.startsWith("http") }
        val dur = json.optLong("duration", 0L) * 1_000L
        val preview = json.optString("preview").takeIf { it.startsWith("http") }

        ResolvedLinkPreview(
            title = title,
            artist = artist,
            artworkUrl = art,
            durationMs = dur,
            provider = StreamingProvider.DEEZER,
            contentType = LinkContentType.SONG,
            sourceUrl = sourceUrl,
            isDirectDownloadable = false,
            previewAudioUrl = preview
        )
    }.getOrNull()

    private fun fetchOEmbedMetadata(
        url: String,
        provider: StreamingProvider
    ): Triple<String, String, String?>? = runCatching {
        val canonical = if (provider == StreamingProvider.YOUTUBE_MUSIC) {
            url.replace("music.youtube.com", "www.youtube.com", ignoreCase = true)
        } else url
        val encoded = URLEncoder.encode(canonical, "UTF-8")
        val oEmbedUrl = when (provider) {
            StreamingProvider.YOUTUBE, StreamingProvider.YOUTUBE_MUSIC ->
                "https://www.youtube.com/oembed?url=$encoded&format=json"
            StreamingProvider.SPOTIFY ->
                "https://open.spotify.com/oembed?url=$encoded"
            StreamingProvider.SOUNDCLOUD ->
                "https://soundcloud.com/oembed?format=json&url=$encoded"
            else -> return@runCatching null
        }
        val body = fetchText(oEmbedUrl) ?: return@runCatching null
        val json = JSONObject(body)
        val title = json.optString("title").trim()
        if (title.isBlank()) return@runCatching null
        val author = json.optString("author_name").trim()
        val thumb = json.optString("thumbnail_url").trim().takeIf { it.startsWith("http") }
        Triple(title, author, thumb)
    }.getOrNull()

    private fun fetchText(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()

    private fun resolveRedirectUrl(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            resp.request.url.toString()
        }
    }.getOrNull()

    private fun detectLinkType(uri: Uri, provider: StreamingProvider): LinkContentType {
        val path = uri.path?.lowercase().orEmpty()
        val hasListParam = !uri.getQueryParameter("list").isNullOrBlank()
        val hasVideoParam = !uri.getQueryParameter("v").isNullOrBlank()
        return when (provider) {
            StreamingProvider.SPOTIFY -> when {
                path.contains("/playlist/") -> LinkContentType.PLAYLIST
                path.contains("/album/") -> LinkContentType.ALBUM
                path.contains("/artist/") -> LinkContentType.ARTIST
                else -> LinkContentType.SONG
            }
            StreamingProvider.YOUTUBE_MUSIC -> when {
                path.contains("/playlist") || (hasListParam && !hasVideoParam) -> LinkContentType.PLAYLIST
                path.contains("/browse/") -> LinkContentType.ALBUM
                else -> LinkContentType.SONG
            }
            StreamingProvider.YOUTUBE -> when {
                path.contains("/playlist") || (hasListParam && !hasVideoParam) -> LinkContentType.PLAYLIST
                else -> LinkContentType.VIDEO
            }
            StreamingProvider.APPLE_MUSIC -> when {
                !uri.getQueryParameter("i").isNullOrBlank() -> LinkContentType.SONG
                path.contains("/playlist/") -> LinkContentType.PLAYLIST
                path.contains("/album/") -> LinkContentType.ALBUM
                else -> LinkContentType.SONG
            }
            StreamingProvider.DEEZER -> when {
                path.contains("/playlist/") -> LinkContentType.PLAYLIST
                path.contains("/album/") -> LinkContentType.ALBUM
                else -> LinkContentType.SONG
            }
            StreamingProvider.SOUNDCLOUD -> if (path.contains("/sets/")) LinkContentType.PLAYLIST else LinkContentType.SONG
            else -> LinkContentType.DIRECT_FILE
        }
    }

    companion object {
        private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus", "webm")
        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

        fun detectStreamingProvider(host: String): StreamingProvider? {
            val h = host.lowercase()
            return when {
                h == "music.youtube.com" -> StreamingProvider.YOUTUBE_MUSIC
                h == "youtu.be" || h.endsWith(".youtu.be") ||
                    h == "youtube.com" || h.endsWith(".youtube.com") -> StreamingProvider.YOUTUBE
                h == "spotify.com" || h.endsWith(".spotify.com") ||
                    h == "spotify.link" -> StreamingProvider.SPOTIFY
                h == "music.apple.com" || h.endsWith(".music.apple.com") ||
                    h == "itunes.apple.com" -> StreamingProvider.APPLE_MUSIC
                h == "deezer.com" || h.endsWith(".deezer.com") ||
                    h == "deezer.page.link" -> StreamingProvider.DEEZER
                h == "soundcloud.com" || h.endsWith(".soundcloud.com") ||
                    h == "on.soundcloud.com" -> StreamingProvider.SOUNDCLOUD
                else -> null
            }
        }

        fun extractYouTubeVideoId(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            val patterns = listOf(
                Regex("[?&]v=([A-Za-z0-9_-]{11})"),
                Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
                Regex("youtube\\.com/(?:embed|shorts|live)/([A-Za-z0-9_-]{11})")
            )
            for (regex in patterns) {
                val id = regex.find(trimmed)?.groupValues?.getOrNull(1)
                if (id != null && YOUTUBE_ID_REGEX.matches(id)) return id
            }
            return null
        }

        fun extractAppleMusicId(rawUrl: String): String? {
            val trackParam = Regex("[?&]i=(\\d{5,})").find(rawUrl)?.groupValues?.getOrNull(1)
            if (trackParam != null) return trackParam
            val cleanPath = rawUrl.substringBefore('?').substringBefore('#')
            return Regex("/(\\d{5,})(?:/?$)").find(cleanPath)?.groupValues?.getOrNull(1)
        }

        fun extractSpotifyId(rawUrl: String): String? {
            return Regex("/(?:track|album|playlist)/([A-Za-z0-9]{16,32})")
                .find(rawUrl)?.groupValues?.getOrNull(1)
        }

        private fun extractNumericPathId(rawUrl: String): String? {
            val clean = rawUrl.substringBefore('?').substringBefore('#')
            return Regex("/(\\d{4,})(?:/?$)").find(clean)?.groupValues?.getOrNull(1)
        }

        private fun extractNextDataJson(html: String): String? {
            val regex = Regex("""<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            return regex.find(html)?.groupValues?.getOrNull(1)?.trim()
        }

        fun normalizeCloudDownloadUrl(url: String): String {
            // Google Drive share link -> direct download URL
            val driveMatch = Regex("""drive\.google\.com/file/d/([A-Za-z0-9_-]+)""").find(url)
            if (driveMatch != null) {
                val fileId = driveMatch.groupValues[1]
                return "https://drive.google.com/uc?export=download&id=$fileId"
            }
            // Dropbox share link -> direct download (?dl=1)
            if (url.contains("dropbox.com/", ignoreCase = true)) {
                return when {
                    url.contains("dl=0") -> url.replace("dl=0", "dl=1")
                    url.contains("dl=1") -> url
                    url.contains("?") -> "$url&dl=1"
                    else -> "$url?dl=1"
                }
            }
            return url
        }

        private fun extractFilenameFromDisposition(header: String): String? {
            val match = Regex("""filename\*?=(?:UTF-8'')?"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE)
                .find(header)
            return match?.groupValues?.getOrNull(1)?.trim()
        }

        private fun mimeFromExt(ext: String): String = when (ext.lowercase()) {
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            "webm" -> "audio/webm"
            else -> "audio/mpeg"
        }

        private fun guessFormatFromMime(mime: String): String = when {
            mime.contains("flac") -> "FLAC"
            mime.contains("wav") -> "WAV"
            mime.contains("ogg") -> "OGG"
            mime.contains("webm") -> "WEBM"
            mime.contains("aac") || mime.contains("mp4") -> "M4A"
            else -> "MP3"
        }

        fun extractReadableSlug(url: String): String? {
            val segments = Uri.parse(url).pathSegments.orEmpty()
            val candidate = segments.lastOrNull { seg ->
                seg.length > 2 && !seg.all { it.isDigit() } &&
                    seg.lowercase() !in setOf("track", "album", "watch", "playlist", "artist", "song")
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
