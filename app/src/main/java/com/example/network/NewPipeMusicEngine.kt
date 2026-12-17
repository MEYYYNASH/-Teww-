package com.example.network

import com.example.data.AudioFileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class MusicSearchFilter(val label: String) {
    SONGS("Songs"),
    PLAYLISTS("Playlists")
}

data class AudioStreamCandidate(
    val url: String,
    val mimeType: String,
    val formatLabel: String,
    val extension: String,
    val bitrateKbps: Int,
    val contentLengthBytes: Long = 0L,
    val userAgent: String = StreamHeaderRegistry.DEFAULT_USER_AGENT,
    val sourceLabel: String = "NewPipe"
) {
    val qualityChipLabel: String
        get() = if (bitrateKbps > 0) "$formatLabel · ${bitrateKbps}k" else formatLabel
}

data class MusicSearchTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val sourceUrl: String,
    val hue: Float,
    val providerLabel: String = "YouTube Music",
    val streamCandidates: List<AudioStreamCandidate> = emptyList()
)

data class MusicSearchPlaylist(
    val id: String,
    val title: String,
    val uploader: String,
    val trackCount: Long,
    val artworkUrl: String?,
    val sourceUrl: String,
    val hue: Float
)

sealed interface MusicSearchResult {
    data class Success(
        val tracks: List<MusicSearchTrack>,
        val playlists: List<MusicSearchPlaylist>
    ) : MusicSearchResult

    data class Error(val message: String) : MusicSearchResult
}

data class ExtractedPlaylistBundle(
    val title: String,
    val uploader: String,
    val artworkUrl: String?,
    val sourceUrl: String,
    val tracks: List<MusicSearchTrack>
)

/**
 * OkHttp-backed NewPipeExtractor Downloader implementation (zero API keys required).
 */
private class NewPipeOkHttpDownloader(
    private val client: OkHttpClient
) : Downloader() {
    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: NpRequest): NpResponse {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val body = if (dataToSend != null) {
            dataToSend.toRequestBody(null)
        } else if (httpMethod.equals("POST", ignoreCase = true) ||
            httpMethod.equals("PUT", ignoreCase = true)
        ) {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }

        val reqBuilder = Request.Builder()
            .method(httpMethod, body)
            .url(url)
            .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)

        for ((headerName, headerValues) in headers) {
            if (headerValues.size > 1) {
                reqBuilder.removeHeader(headerName)
                for (value in headerValues) {
                    reqBuilder.addHeader(headerName, value)
                }
            } else if (headerValues.size == 1) {
                reqBuilder.header(headerName, headerValues[0])
            }
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }
            val bodyString = response.body?.string()
            val latestUrl = response.request.url.toString()
            return NpResponse(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyString,
                latestUrl
            )
        }
    }
}

/**
 * Open-source Song Search & Audio Stream Extraction Engine powered by NewPipeExtractor + OkHttp.
 * Searches YouTube / YouTube Music for full songs & playlists, cleans noisy video titles into
 * crisp Title + Artist metadata, resolves multiple ranked audio stream candidates (NewPipe primary
 * + Piped fallback mirrors), and registers required User-Agent headers per stream URL.
 */
class NewPipeMusicEngine(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private fun ensureInitialized() {
        synchronized(INIT_LOCK) {
            if (!initialized) {
                NewPipe.init(
                    NewPipeOkHttpDownloader(client),
                    Localization.DEFAULT,
                    ContentCountry.DEFAULT
                )
                initialized = true
            }
        }
    }

    suspend fun search(
        rawQuery: String,
        filter: MusicSearchFilter = MusicSearchFilter.SONGS
    ): MusicSearchResult = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return@withContext MusicSearchResult.Success(emptyList(), emptyList())
        }

        try {
            ensureInitialized()
            val ytService = ServiceList.YouTube
            val contentFilters = when (filter) {
                MusicSearchFilter.SONGS -> listOf("music_songs")
                MusicSearchFilter.PLAYLISTS -> listOf("music_playlists")
            }

            val items = mutableListOf<InfoItem>()
            runCatching {
                val handler = ytService.searchQHFactory.fromQuery(query, contentFilters, "")
                val info = SearchInfo.getInfo(ytService, handler)
                items.addAll(info.relatedItems)
            }

            // Fallback to standard YouTube search when YTMusic filter returns sparse results
            if (items.isEmpty()) {
                val fallbackFilter = when (filter) {
                    MusicSearchFilter.SONGS -> listOf("videos")
                    MusicSearchFilter.PLAYLISTS -> listOf("playlists")
                }
                val handler = ytService.searchQHFactory.fromQuery(query, fallbackFilter, "")
                val info = SearchInfo.getInfo(ytService, handler)
                items.addAll(info.relatedItems)
            }

            val tracks = mutableListOf<MusicSearchTrack>()
            val playlists = mutableListOf<MusicSearchPlaylist>()

            for (item in items) {
                when (item) {
                    is StreamInfoItem -> {
                        if (item.duration <= 0L) continue
                        val url = item.url.orEmpty()
                        val vid = LinkImportService.extractYouTubeVideoId(url) ?: url.hashCode().toString()
                        val (cleanTitle, cleanArtist) = cleanTrackMetadata(
                            rawTitle = item.name.orEmpty(),
                            rawUploader = item.uploaderName.orEmpty()
                        )
                        val art = pickBestThumbnailUrl(
                            item.thumbnails.map { it.url to (it.width * it.height) },
                            youtubeVideoId = LinkImportService.extractYouTubeVideoId(url)
                        )
                        tracks.add(
                            MusicSearchTrack(
                                id = vid,
                                title = cleanTitle,
                                artist = cleanArtist,
                                durationMs = item.duration * 1_000L,
                                artworkUrl = art,
                                sourceUrl = url,
                                hue = AudioFileImporter.deterministicHue("$cleanTitle::$cleanArtist"),
                                providerLabel = if (filter == MusicSearchFilter.SONGS) "YouTube Music" else "YouTube"
                            )
                        )
                    }
                    is PlaylistInfoItem -> {
                        val url = item.url.orEmpty()
                        val art = pickBestThumbnailUrl(
                            item.thumbnails.map { it.url to (it.width * it.height) },
                            youtubeVideoId = null
                        )
                        val title = item.name.orEmpty().trim().ifBlank { "Untitled Playlist" }
                        val uploader = cleanArtistName(item.uploaderName.orEmpty()).ifBlank { "YouTube" }
                        playlists.add(
                            MusicSearchPlaylist(
                                id = url.hashCode().toString(),
                                title = title,
                                uploader = uploader,
                                trackCount = item.streamCount.coerceAtLeast(0L),
                                artworkUrl = art,
                                sourceUrl = url,
                                hue = AudioFileImporter.deterministicHue("$title::$uploader")
                            )
                        )
                    }
                }
            }

            MusicSearchResult.Success(
                tracks = tracks.distinctBy { it.id }.take(30),
                playlists = playlists.distinctBy { it.sourceUrl }.take(20)
            )
        } catch (e: Exception) {
            MusicSearchResult.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not reach YouTube search right now. Check your connection and try again."
            )
        }
    }

    /**
     * Resolves clean metadata + ranked audio stream candidates for a YouTube / SoundCloud track URL.
     * Primary: NewPipeExtractor audio streams (M4A/AAC + WebM/Opus ranked by bitrate).
     * Fallback: Public Piped mirror audio streams appended as backup candidates for 403/410 failover.
     */
    suspend fun extractTrackWithStreams(
        sourceUrl: String,
        preferredTitle: String? = null,
        preferredArtist: String? = null,
        preferredArtworkUrl: String? = null
    ): Result<MusicSearchTrack> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val videoId = LinkImportService.extractYouTubeVideoId(sourceUrl)
            val isSoundCloud = sourceUrl.contains("soundcloud.com", ignoreCase = true)
            val service = if (isSoundCloud) ServiceList.SoundCloud else ServiceList.YouTube
            val canonicalUrl = if (!isSoundCloud && videoId != null) {
                "https://www.youtube.com/watch?v=$videoId"
            } else {
                sourceUrl
            }

            val candidates = mutableListOf<AudioStreamCandidate>()
            var resolvedTitle = preferredTitle.orEmpty()
            var resolvedArtist = preferredArtist.orEmpty()
            var resolvedArt = preferredArtworkUrl
            var resolvedDurationMs = 0L

            val npResult = runCatching { StreamInfo.getInfo(service, canonicalUrl) }
            npResult.onSuccess { info ->
                val (cleanedTitle, cleanedArtist) = cleanTrackMetadata(
                    rawTitle = info.name.orEmpty(),
                    rawUploader = info.uploaderName.orEmpty()
                )
                if (resolvedTitle.isBlank()) resolvedTitle = cleanedTitle
                if (resolvedArtist.isBlank()) resolvedArtist = cleanedArtist
                if (resolvedDurationMs <= 0L && info.duration > 0L) {
                    resolvedDurationMs = info.duration * 1_000L
                }
                if (resolvedArt.isNullOrBlank()) {
                    resolvedArt = pickBestThumbnailUrl(
                        info.thumbnails.map { it.url to (it.width * it.height) },
                        youtubeVideoId = videoId
                    )
                }

                val ranked = rankAudioStreams(info.audioStreams)
                candidates.addAll(ranked)
            }

            // Only query Piped fallback mirrors synchronously when NewPipe yielded zero streams
            if (videoId != null && candidates.isEmpty()) {
                val mirrorStreams = fetchPipedFallbackStreams(videoId)
                for (m in mirrorStreams) {
                    if (candidates.none { it.url == m.url }) {
                        candidates.add(m)
                    }
                }
            }

            if (candidates.isEmpty()) {
                val cause = npResult.exceptionOrNull()?.localizedMessage
                throw IllegalStateException(
                    cause ?: "No playable audio stream candidates were found for this link."
                )
            }

            candidates.forEach { candidate ->
                StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
            }

            val finalTitle = resolvedTitle.ifBlank { "Untitled Track" }
            val finalArtist = resolvedArtist.ifBlank { if (isSoundCloud) "SoundCloud" else "YouTube" }
            val safeArtwork = normalizeYouTubeArtworkUrl(resolvedArt, videoId)
                ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            MusicSearchTrack(
                id = videoId ?: canonicalUrl.hashCode().toString(),
                title = finalTitle,
                artist = finalArtist,
                durationMs = resolvedDurationMs,
                artworkUrl = safeArtwork,
                sourceUrl = canonicalUrl,
                hue = AudioFileImporter.deterministicHue("$finalTitle::$finalArtist"),
                providerLabel = if (isSoundCloud) "SoundCloud" else "YouTube Music",
                streamCandidates = candidates
            )
        }
    }

    /**
     * Extracts all tracks inside a YouTube / YouTube Music playlist URL using NewPipeExtractor.
     */
    suspend fun extractPlaylistTracks(playlistUrl: String): Result<ExtractedPlaylistBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInitialized()
                val normalized = playlistUrl.replace("music.youtube.com", "www.youtube.com", ignoreCase = true)
                val info = PlaylistInfo.getInfo(ServiceList.YouTube, normalized)
                val allItems = mutableListOf<StreamInfoItem>()
                allItems.addAll(info.relatedItems.filterIsInstance<StreamInfoItem>())

                // Pull up to 2 additional pages (up to ~100 tracks)
                var nextPage = info.nextPage
                var pagesFetched = 0
                while (nextPage != null && pagesFetched < 2 && allItems.size < 100) {
                    val more = runCatching {
                        PlaylistInfo.getMoreItems(ServiceList.YouTube, normalized, nextPage)
                    }.getOrNull() ?: break
                    allItems.addAll(more.items.filterIsInstance<StreamInfoItem>())
                    nextPage = more.nextPage
                    pagesFetched++
                }

                val tracks = allItems.mapNotNull { item ->
                    val url = item.url.orEmpty()
                    if (url.isBlank()) return@mapNotNull null
                    val vid = LinkImportService.extractYouTubeVideoId(url) ?: url.hashCode().toString()
                    val (cleanTitle, cleanArtist) = cleanTrackMetadata(
                        rawTitle = item.name.orEmpty(),
                        rawUploader = item.uploaderName.orEmpty()
                    )
                    val art = pickBestThumbnailUrl(
                        item.thumbnails.map { it.url to (it.width * it.height) },
                        youtubeVideoId = LinkImportService.extractYouTubeVideoId(url)
                    )
                    MusicSearchTrack(
                        id = vid,
                        title = cleanTitle,
                        artist = cleanArtist,
                        durationMs = (item.duration.coerceAtLeast(0L)) * 1_000L,
                        artworkUrl = art,
                        sourceUrl = url,
                        hue = AudioFileImporter.deterministicHue("$cleanTitle::$cleanArtist"),
                        providerLabel = "YouTube Playlist"
                    )
                }.distinctBy { it.id }

                val playlistArt = pickBestThumbnailUrl(
                    info.thumbnails.map { it.url to (it.width * it.height) },
                    youtubeVideoId = null
                ) ?: tracks.firstOrNull()?.artworkUrl

                ExtractedPlaylistBundle(
                    title = info.name.orEmpty().trim().ifBlank { "YouTube Playlist" },
                    uploader = cleanArtistName(info.uploaderName.orEmpty()).ifBlank { "YouTube" },
                    artworkUrl = playlistArt,
                    sourceUrl = normalized,
                    tracks = tracks
                )
            }
        }

    /**
     * Automatically finds and resolves the best matching full audio stream on YouTube Music
     * for tracks imported from Spotify, Apple Music, Deezer, SoundCloud, or pasted tracklists.
     */
    suspend fun matchBestTrackForMetadata(
        title: String,
        artist: String,
        artworkUrl: String? = null,
        durationHintMs: Long = 0L
    ): Result<MusicSearchTrack> = withContext(Dispatchers.IO) {
        val searchQuery = buildString {
            if (artist.isNotBlank() && !artist.equals("Unknown Artist", ignoreCase = true)) {
                append(artist.trim())
                append(' ')
            }
            append(title.trim())
        }.trim()

        if (searchQuery.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Track title is empty"))
        }

        when (val searchRes = search(searchQuery, MusicSearchFilter.SONGS)) {
            is MusicSearchResult.Error -> Result.failure(IllegalStateException(searchRes.message))
            is MusicSearchResult.Success -> {
                val candidates = searchRes.tracks
                if (candidates.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("No matching audio stream found for \"$title\"")
                    )
                }
                val best = if (durationHintMs > 0L) {
                    candidates.minByOrNull { kotlin.math.abs(it.durationMs - durationHintMs) }
                        ?: candidates.first()
                } else {
                    candidates.first()
                }

                extractTrackWithStreams(
                    sourceUrl = best.sourceUrl,
                    preferredTitle = title.ifBlank { best.title },
                    preferredArtist = artist.ifBlank { best.artist },
                    preferredArtworkUrl = artworkUrl ?: best.artworkUrl
                )
            }
        }
    }

    private fun rankAudioStreams(streams: List<AudioStream>): List<AudioStreamCandidate> {
        val mapped = streams.mapNotNull { stream ->
            val streamUrl = runCatching { stream.content }.getOrNull()?.trim().orEmpty()
            if (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://")) {
                return@mapNotNull null
            }
            val format = stream.format
            val mime = format?.mimeType?.lowercase().orEmpty()
            val suffix = format?.suffix?.lowercase().orEmpty()
            val (ext, label) = when {
                mime.contains("mp4") || mime.contains("m4a") || suffix == "m4a" -> "m4a" to "M4A · AAC"
                mime.contains("webm") || mime.contains("opus") || suffix == "webm" -> "webm" to "WebM · Opus"
                mime.contains("ogg") || suffix == "ogg" -> "ogg" to "OGG · Opus"
                mime.contains("mpeg") || suffix == "mp3" -> "mp3" to "MP3"
                else -> "m4a" to "M4A · AAC"
            }
            val bitrate = stream.averageBitrate.coerceAtLeast(0)
            AudioStreamCandidate(
                url = streamUrl,
                mimeType = mime.ifBlank { if (ext == "m4a") "audio/mp4" else "audio/webm" },
                formatLabel = label,
                extension = ext,
                bitrateKbps = bitrate,
                userAgent = StreamHeaderRegistry.DEFAULT_USER_AGENT,
                sourceLabel = "NewPipe"
            )
        }

        // Prefer high-bitrate M4A/AAC (widest Android & MediaStore compatibility) followed by WebM/Opus
        return mapped.sortedWith(
            compareByDescending<AudioStreamCandidate> { if (it.extension == "m4a") 1 else 0 }
                .thenByDescending { it.bitrateKbps }
        ).distinctBy { "${it.extension}_${it.bitrateKbps}" }
    }

    private val fastMirrorClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchPipedFallbackStreamsForVideo(videoId: String): List<AudioStreamCandidate> =
        withContext(Dispatchers.IO) {
            fetchPipedFallbackStreams(videoId)
        }

    private fun fetchPipedFallbackStreams(videoId: String): List<AudioStreamCandidate> {
        for (base in PIPED_FALLBACK_INSTANCES) {
            val result = runCatching {
                val req = Request.Builder()
                    .url("$base/streams/$videoId")
                    .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)
                    .build()
                fastMirrorClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use emptyList()
                    val root = JSONObject(body)
                    val arr = root.optJSONArray("audioStreams") ?: return@use emptyList()
                    val list = mutableListOf<AudioStreamCandidate>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("url").trim()
                        if (!url.startsWith("https://")) continue
                        val mime = obj.optString("mimeType").lowercase()
                        val bitrate = (obj.optInt("bitrate", 0) / 1000).coerceAtLeast(0)
                        val contentLen = obj.optLong("contentLength", 0L).coerceAtLeast(0L)
                        val (ext, label) = if (mime.contains("mp4") || mime.contains("m4a")) {
                            "m4a" to "M4A · AAC"
                        } else {
                            "webm" to "WebM · Opus"
                        }
                        list.add(
                            AudioStreamCandidate(
                                url = url,
                                mimeType = mime.ifBlank { "audio/mp4" },
                                formatLabel = label,
                                extension = ext,
                                bitrateKbps = bitrate,
                                contentLengthBytes = contentLen,
                                userAgent = StreamHeaderRegistry.DEFAULT_USER_AGENT,
                                sourceLabel = "Mirror"
                            )
                        )
                    }
                    list.sortedWith(
                        compareByDescending<AudioStreamCandidate> { if (it.extension == "m4a") 1 else 0 }
                            .thenByDescending { it.bitrateKbps }
                    ).take(3)
                }
            }.getOrDefault(emptyList())

            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    companion object {
        private val INIT_LOCK = Any()
        @Volatile
        private var initialized = false

        private val PIPED_FALLBACK_INSTANCES = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de",
            "https://api.piped.private.coffee"
        )

        private val NOISE_BRACKETS_REGEX = Regex(
            pattern = """\s*[\(\[\{](?:official\s*(?:music\s*)?(?:video|audio|lyric(?:s)?\s*video|visualizer|mv|hd|4k)|lyric(?:s)?(?:\s*video)?|audio(?:\s*only)?|music\s*video|hd|hq|4k|8k|mv|visualizer|full\s*(?:song|audio|hd)|video\s*clip|explicit|clean\s*version|prod\.?\s*by\s*[^)\]}]+)[\)\]\}]""",
            option = RegexOption.IGNORE_CASE
        )

        private val TRAILING_PIPE_REGEX = Regex(
            pattern = """\s*\|\s*(?:official|lyric|audio|music\s*video|hd|4k).*$""",
            option = RegexOption.IGNORE_CASE
        )

        private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")

        private val THUMB_VIDEO_ID_REGEX = Regex("""/(?:vi|vi_webp)/([A-Za-z0-9_-]{11})/""")
        private val CORRUPTED_YT_THUMB_REGEX = Regex("""/(?:hq|sd|mq|maxres)hqdefault\.(?:jpg|webp)""")
        private val LOW_YT_THUMB_REGEX = Regex("""/(?:default|mqdefault)\.jpg(?=(\?|$))""")

        fun cleanArtistName(rawUploader: String): String {
            return rawUploader
                .trim()
                .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""VEVO$"""), "")
                .replace(Regex("""\s+Official$""", RegexOption.IGNORE_CASE), "")
                .trim()
        }

        /**
         * Strips noisy YouTube tags like "[Official Video]", "(Lyrics)", "(4K)", etc.
         * and extracts clean (Title, Artist) metadata.
         */
        fun cleanTrackMetadata(rawTitle: String, rawUploader: String): Pair<String, String> {
            var title = rawTitle.trim()
            var artist = cleanArtistName(rawUploader)

            title = NOISE_BRACKETS_REGEX.replace(title, "")
            title = TRAILING_PIPE_REGEX.replace(title, "")
            title = MULTI_SPACE_REGEX.replace(title, " ").trim().trim('-', '|', '•', ' ')

            // Split "Artist - Track Title" if uploader is blank or different from standard Topic channel
            val dashSplit = Regex("""\s+[-–—]\s+""").split(title, limit = 2)
            if (dashSplit.size == 2) {
                val left = dashSplit[0].trim()
                val right = dashSplit[1].trim()
                if (left.length in 2..48 && right.length >= 2) {
                    if (artist.isBlank() ||
                        artist.equals("YouTube", ignoreCase = true) ||
                        !rawUploader.endsWith(" - Topic", ignoreCase = true)
                    ) {
                        artist = left
                        title = right
                    }
                }
            }

            // Re-clean right side in case tags followed the dash split
            title = NOISE_BRACKETS_REGEX.replace(title, "")
            title = MULTI_SPACE_REGEX.replace(title, " ").trim()

            return title.ifBlank { rawTitle.ifBlank { "Untitled Track" } } to
                artist.ifBlank { "Unknown Artist" }
        }

        fun normalizeDuplicateKey(title: String, artist: String): String {
            val cleanT = title.lowercase().replace(Regex("[^a-z0-9]"), "")
            val cleanA = artist.lowercase().replace(Regex("[^a-z0-9]"), "")
            return "$cleanT::$cleanA"
        }

        fun extractVideoIdFromThumbnailUrl(url: String?): String? {
            val raw = url?.trim().orEmpty()
            if (raw.isEmpty()) return null
            return THUMB_VIDEO_ID_REGEX.find(raw)?.groupValues?.getOrNull(1)
        }

        fun normalizeYouTubeArtworkUrl(
            rawUrl: String?,
            youtubeVideoId: String? = null
        ): String? {
            val trimmed = rawUrl?.trim().orEmpty()
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                return youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
            }
            var fixed = trimmed
                .replace(Regex("""=w\d+-h\d+"""), "=w544-h544")
                .replace("vi_webp/", "vi/")
                .replace(".webp", ".jpg")

            // Repair previously corrupted "hqhqdefault.jpg" / "sdhqdefault.jpg" URLs
            if (CORRUPTED_YT_THUMB_REGEX.containsMatchIn(fixed)) {
                val vid = youtubeVideoId ?: extractVideoIdFromThumbnailUrl(fixed)
                if (vid != null) {
                    return "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                }
                fixed = fixed
                    .replace("/maxreshqdefault.jpg", "/maxresdefault.jpg")
                    .replace("/sdhqdefault.jpg", "/sddefault.jpg")
                    .replace("/hqhqdefault.jpg", "/hqdefault.jpg")
                    .replace("/mqhqdefault.jpg", "/hqdefault.jpg")
            }

            // Upgrade only exact low-res `/default.jpg` or `/mqdefault.jpg` path segments
            return LOW_YT_THUMB_REGEX.replace(fixed, "/hqdefault.jpg")
        }

        fun buildYouTubeThumbnailCandidates(
            primaryArtworkUrl: String?,
            sourceUrl: String?
        ): List<String> {
            val vid = sourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) }
                ?: extractVideoIdFromThumbnailUrl(primaryArtworkUrl)
            val ordered = LinkedHashSet<String>()
            if (vid != null) {
                ordered.add("https://i.ytimg.com/vi/$vid/maxresdefault.jpg")
            }
            normalizeYouTubeArtworkUrl(primaryArtworkUrl, vid)?.let { ordered.add(it) }
            if (vid != null) {
                ordered.add("https://i.ytimg.com/vi/$vid/sddefault.jpg")
                ordered.add("https://i.ytimg.com/vi/$vid/hqdefault.jpg")
                ordered.add("https://i.ytimg.com/vi/$vid/mqdefault.jpg")
            }
            return ordered.toList()
        }

        fun pickBestThumbnailUrl(
            candidates: List<Pair<String, Int>>,
            youtubeVideoId: String?
        ): String? {
            val best = candidates
                .filter { it.first.startsWith("http://") || it.first.startsWith("https://") }
                .maxByOrNull { it.second }
                ?.first
            return normalizeYouTubeArtworkUrl(best, youtubeVideoId)
        }
    }
}
