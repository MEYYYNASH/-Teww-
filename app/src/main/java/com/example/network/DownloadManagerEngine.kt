package com.example.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.AudioFileImporter
import com.example.data.LibraryRepository
import com.example.data.MediaStoreAudioSaver
import com.example.data.SettingsDataStore
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.SongEntity
import com.example.data.local.TewwDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class DownloadForegroundSnapshot(
    val hasActiveOrPaused: Boolean = false,
    val activeCount: Int = 0,
    val allPaused: Boolean = false,
    val currentTitle: String = "",
    val subtitle: String = "",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L
)

private data class DownloadTaskContext(
    val candidates: List<AudioStreamCandidate>,
    val authHeader: Pair<String, String>?,
    val resolveViaSearchIfEmpty: Boolean,
    val onCompleted: (SongEntity) -> Unit,
    val onError: (String) -> Unit
)

private data class ResolvedDownloadPlan(
    val candidates: List<AudioStreamCandidate>,
    val resolvedArtworkUrl: String?
)

/**
 * High-Speed Audio Stream Downloader Engine:
 * - Parallel multi-segment HTTP Range transfers (up to 3 concurrent connections per track via
 *   `FileChannel` positional writes) with automatic failover to sequential 2 MB chunks or 200 OK stream.
 * - Connection-pooled OkHttp client (`maxRequestsPerHost = 12`) + 64 KB I/O buffers.
 * - Concurrent high-res artwork fetching with normalized JPEG caching & multi-tier YouTube thumbnail fallback.
 * - Lazy Piped mirror failover only if primary NewPipe streams return HTTP 403/410.
 * - Runs up to 4 concurrent track downloads inside `BackgroundDownloadService`.
 */
class DownloadManagerEngine(
    private val appContext: Context,
    private val repository: LibraryRepository,
    private val settingsStore: SettingsDataStore,
    private val newPipeEngine: NewPipeMusicEngine = NewPipeMusicEngine(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .dispatcher(Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val taskContexts = ConcurrentHashMap<Long, DownloadTaskContext>()
    private val concurrencySemaphore = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    private val _foregroundState = MutableStateFlow(DownloadForegroundSnapshot())
    val foregroundState: StateFlow<DownloadForegroundSnapshot> = _foregroundState.asStateFlow()

    init {
        scope.launch {
            repository.downloads.collect { list ->
                refreshForegroundSnapshot(list)
            }
        }
    }

    /**
     * Enqueues a song download with optional pre-resolved stream candidates (or YouTube/metadata
     * resolution on demand). Automatically starts `BackgroundDownloadService`.
     */
    fun enqueueDownload(
        title: String,
        artist: String,
        sourceUrl: String,
        artworkUrl: String? = null,
        qualityLabel: String = "M4A",
        streamCandidates: List<AudioStreamCandidate> = emptyList(),
        resolveViaSearchIfEmpty: Boolean = false,
        authHeader: Pair<String, String>? = null,
        onCompleted: (SongEntity) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        scope.launch {
            val prefs = settingsStore.preferencesFlow.first()
            val cleanTitle = title.trim().ifBlank { "Downloaded Track" }
            val cleanArtist = artist.trim().ifBlank { "Unknown Artist" }

            val initialExt = streamCandidates.firstOrNull()?.extension
                ?: guessExt(sourceUrl, qualityLabel)
            val partFile = File(repository.importer.audioDir, "${UUID.randomUUID()}.$initialExt.part")
            val recordId = repository.dao.insertDownload(
                DownloadRecordEntity(
                    title = cleanTitle,
                    artist = cleanArtist,
                    sourceUrl = sourceUrl,
                    artworkUrl = artworkUrl,
                    partFilePath = partFile.absolutePath,
                    qualityLabel = streamCandidates.firstOrNull()?.qualityChipLabel
                        ?: qualityLabel.uppercase().ifBlank { initialExt.uppercase() },
                    status = DownloadStatus.QUEUED
                )
            )

            taskContexts[recordId] = DownloadTaskContext(
                candidates = streamCandidates,
                authHeader = authHeader,
                resolveViaSearchIfEmpty = resolveViaSearchIfEmpty,
                onCompleted = onCompleted,
                onError = onError
            )

            if (prefs.wifiOnlyDownloads && !isOnWifi(appContext)) {
                val msg = "Waiting for Wi-Fi (Wi-Fi only mode is enabled)"
                repository.dao.updateDownloadResult(
                    id = recordId,
                    status = DownloadStatus.PAUSED,
                    errorMessage = msg,
                    finalPath = null,
                    downloaded = 0L,
                    total = 0L
                )
                withContext(Dispatchers.Main) { onError(msg) }
                return@launch
            }

            BackgroundDownloadService.ensureRunning(appContext)
            startTransfer(recordId)
        }
    }

    fun pauseDownload(downloadId: Long) {
        activeJobs.remove(downloadId)?.cancel()
        scope.launch {
            val existing = repository.dao.getDownloadById(downloadId) ?: return@launch
            if (existing.status == DownloadStatus.DOWNLOADING || existing.status == DownloadStatus.QUEUED) {
                val bytesOnDisk = File(existing.partFilePath).takeIf { it.exists() }?.length()
                    ?: existing.downloadedBytes
                repository.dao.updateDownloadResult(
                    id = downloadId,
                    status = DownloadStatus.PAUSED,
                    errorMessage = null,
                    finalPath = null,
                    downloaded = bytesOnDisk,
                    total = existing.totalBytes
                )
            }
        }
    }

    fun pauseAllActive() {
        val ids = activeJobs.keys.toList()
        ids.forEach { pauseDownload(it) }
    }

    fun resumeDownload(
        downloadId: Long,
        onCompleted: (SongEntity) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (activeJobs.containsKey(downloadId)) return
        scope.launch {
            val prefs = settingsStore.preferencesFlow.first()
            if (prefs.wifiOnlyDownloads && !isOnWifi(appContext)) {
                val msg = "Connect to Wi-Fi or turn off Wi-Fi only downloads to resume"
                withContext(Dispatchers.Main) { onError(msg) }
                return@launch
            }
            val existingCtx = taskContexts[downloadId]
            if (existingCtx == null) {
                taskContexts[downloadId] = DownloadTaskContext(
                    candidates = emptyList(),
                    authHeader = null,
                    resolveViaSearchIfEmpty = true,
                    onCompleted = onCompleted,
                    onError = onError
                )
            } else {
                taskContexts[downloadId] = existingCtx.copy(
                    onCompleted = onCompleted,
                    onError = onError
                )
            }
            BackgroundDownloadService.ensureRunning(appContext)
            startTransfer(downloadId)
        }
    }

    fun resumeAllPaused() {
        scope.launch {
            val all = repository.downloads.first()
            all.filter { it.status == DownloadStatus.PAUSED }.forEach { rec ->
                resumeDownload(rec.id)
            }
        }
    }

    fun cancelDownload(downloadId: Long) {
        activeJobs.remove(downloadId)?.cancel()
        taskContexts.remove(downloadId)
        scope.launch {
            val existing = repository.dao.getDownloadById(downloadId) ?: return@launch
            runCatching { File(existing.partFilePath).takeIf { it.exists() }?.delete() }
            repository.dao.updateDownloadResult(
                id = downloadId,
                status = DownloadStatus.CANCELED,
                errorMessage = "Canceled by user",
                finalPath = null,
                downloaded = 0L,
                total = existing.totalBytes
            )
        }
    }

    fun cancelAllActive() {
        scope.launch {
            val all = repository.downloads.first()
            all.filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PAUSED
            }.forEach { cancelDownload(it.id) }
        }
    }

    fun deleteRecord(downloadId: Long) {
        activeJobs.remove(downloadId)?.cancel()
        taskContexts.remove(downloadId)
        scope.launch {
            val existing = repository.dao.getDownloadById(downloadId)
            if (existing != null && existing.status != DownloadStatus.COMPLETED) {
                runCatching { File(existing.partFilePath).takeIf { it.exists() }?.delete() }
            }
            repository.dao.deleteDownloadById(downloadId)
        }
    }

    private fun startTransfer(downloadId: Long) {
        val job = scope.launch {
            concurrencySemaphore.withPermit {
                executeTransfer(downloadId)
            }
        }
        activeJobs[downloadId] = job
    }

    private suspend fun executeTransfer(downloadId: Long) {
        val record = repository.dao.getDownloadById(downloadId) ?: return
        val ctx = taskContexts[downloadId]
        val partFile = File(record.partFilePath)
        partFile.parentFile?.mkdirs()

        repository.dao.updateDownloadProgress(
            id = downloadId,
            downloaded = partFile.takeIf { it.exists() }?.length() ?: 0L,
            total = record.totalBytes,
            status = DownloadStatus.DOWNLOADING
        )

        try {
            val prefs = settingsStore.preferencesFlow.first()
            if (prefs.wifiOnlyDownloads && !isOnWifi(appContext)) {
                val msg = "Paused — Wi-Fi only downloads enabled"
                repository.dao.updateDownloadResult(
                    id = downloadId,
                    status = DownloadStatus.PAUSED,
                    errorMessage = msg,
                    finalPath = null,
                    downloaded = partFile.takeIf { it.exists() }?.length() ?: 0L,
                    total = record.totalBytes
                )
                ctx?.onError?.let { cb -> withContext(Dispatchers.Main) { cb(msg) } }
                return
            }

            // Resolve candidates + best artwork URL cleanly
            val plan = resolveCandidatesForRecord(record, ctx)
            val candidates = plan.candidates
            val effectiveArtworkUrl = NewPipeMusicEngine.normalizeYouTubeArtworkUrl(
                rawUrl = plan.resolvedArtworkUrl ?: record.artworkUrl,
                youtubeVideoId = LinkImportService.extractYouTubeVideoId(record.sourceUrl)
            )
            if (candidates.isEmpty()) {
                throw IllegalStateException("No downloadable audio stream could be resolved for this song.")
            }

            val finalBaseName = partFile.nameWithoutExtension.removeSuffix(".part")
            // Fetch & cache cover artwork concurrently while audio downloads
            val artworkJob = scope.async {
                fetchAndCacheArtwork(
                    artworkUrl = effectiveArtworkUrl,
                    sourceUrl = record.sourceUrl,
                    baseName = finalBaseName
                )
            }

            var chosenCandidate: AudioStreamCandidate? = null
            var lastError: Exception? = null

            for (candidate in candidates) {
                StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
                try {
                    downloadCandidateFast(
                        downloadId = downloadId,
                        candidate = candidate,
                        partFile = partFile,
                        authHeader = ctx?.authHeader
                    )
                    chosenCandidate = candidate
                    break
                } catch (ce: CancellationException) {
                    artworkJob.cancel()
                    throw ce
                } catch (e: StreamExpiredOrForbiddenException) {
                    runCatching { partFile.delete() }
                    lastError = e
                } catch (e: Exception) {
                    runCatching { partFile.delete() }
                    lastError = e
                }
            }

            // Lazy failover to Piped mirrors / fresh NewPipe extraction only if primary candidates failed
            if (chosenCandidate == null && isYouTubeOrSoundCloudUrl(record.sourceUrl)) {
                val videoId = LinkImportService.extractYouTubeVideoId(record.sourceUrl)
                val backupCandidates = buildList {
                    if (videoId != null) {
                        addAll(newPipeEngine.fetchPipedFallbackStreamsForVideo(videoId))
                    }
                    val refreshed = newPipeEngine.extractTrackWithStreams(
                        sourceUrl = record.sourceUrl,
                        preferredTitle = record.title,
                        preferredArtist = record.artist,
                        preferredArtworkUrl = effectiveArtworkUrl
                    ).getOrNull()?.streamCandidates.orEmpty()
                    refreshed.forEach { cand ->
                        if (none { it.url == cand.url }) add(cand)
                    }
                }

                for (candidate in backupCandidates) {
                    StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
                    try {
                        runCatching { partFile.delete() }
                        downloadCandidateFast(
                            downloadId = downloadId,
                            candidate = candidate,
                            partFile = partFile,
                            authHeader = ctx?.authHeader
                        )
                        chosenCandidate = candidate
                        break
                    } catch (ce: CancellationException) {
                        artworkJob.cancel()
                        throw ce
                    } catch (e: Exception) {
                        lastError = e
                    }
                }
            }

            val finalCandidate = chosenCandidate
                ?: run {
                    artworkJob.cancel()
                    throw (lastError ?: IllegalStateException("All audio stream candidates failed."))
                }

            if (!partFile.exists() || partFile.length() < 1024L) {
                artworkJob.cancel()
                throw IllegalStateException("Downloaded audio file was empty or incomplete.")
            }

            val finalExt = finalCandidate.extension.ifBlank { "m4a" }
            val finalFile = File(repository.importer.audioDir, "$finalBaseName.$finalExt")
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            // Verify real audio duration & MIME using MediaMetadataRetriever
            val verification = MediaStoreAudioSaver.verifyAudioFile(finalFile)
            if (!verification.isValid) {
                artworkJob.cancel()
                runCatching { finalFile.delete() }
                throw IllegalStateException("Downloaded file wasn't valid playable audio.")
            }

            // Await artwork that started concurrently with the audio stream
            val artPath = runCatching { artworkJob.await() }.getOrNull()

            // Save cleanly to phone's Music/TEWW Music/ via MediaStore.Audio (zero broad permissions)
            var exportedToPublicMusic = false
            if (prefs.exportToMusicFolder) {
                val exportedUri = MediaStoreAudioSaver.saveToPublicMusicFolder(
                    context = appContext,
                    sourceFile = finalFile,
                    title = record.title,
                    artist = record.artist,
                    album = "TEWW Music",
                    durationMs = verification.durationMs,
                    mimeType = verification.mimeType ?: finalCandidate.mimeType
                )
                exportedToPublicMusic = exportedUri != null
            }

            // Immediately index into Room local "My Songs" library for instant offline playback
            val savedSong = repository.saveDownloadedSong(
                file = finalFile,
                fallbackTitle = record.title,
                sourceUrl = record.sourceUrl,
                fallbackArtist = record.artist,
                fallbackArtworkPath = artPath,
                verifiedDurationMs = verification.durationMs
            )

            repository.dao.updateDownloadResult(
                id = downloadId,
                status = DownloadStatus.COMPLETED,
                errorMessage = if (exportedToPublicMusic) "Saved to Music/TEWW Music" else null,
                finalPath = finalFile.absolutePath,
                downloaded = finalFile.length(),
                total = finalFile.length()
            )

            DownloadNotificationHelper.notifyDownloadComplete(
                context = appContext,
                title = savedSong.title,
                exportedToMusicFolder = exportedToPublicMusic
            )
            taskContexts.remove(downloadId)
            ctx?.onCompleted?.let { cb -> withContext(Dispatchers.Main) { cb(savedSong) } }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Download failed"
            val bytesNow = partFile.takeIf { it.exists() }?.length() ?: 0L
            repository.dao.updateDownloadResult(
                id = downloadId,
                status = DownloadStatus.FAILED,
                errorMessage = msg,
                finalPath = null,
                downloaded = bytesNow,
                total = record.totalBytes
            )
            ctx?.onError?.let { cb -> withContext(Dispatchers.Main) { cb(msg) } }
        } finally {
            activeJobs.remove(downloadId)
        }
    }

    private suspend fun resolveCandidatesForRecord(
        record: DownloadRecordEntity,
        ctx: DownloadTaskContext?
    ): ResolvedDownloadPlan {
        if (ctx != null && ctx.candidates.isNotEmpty()) {
            return ResolvedDownloadPlan(ctx.candidates, record.artworkUrl)
        }

        val url = record.sourceUrl.trim()
        if (url.isNotBlank() && isYouTubeOrSoundCloudUrl(url)) {
            val extracted = newPipeEngine.extractTrackWithStreams(
                sourceUrl = url,
                preferredTitle = record.title,
                preferredArtist = record.artist,
                preferredArtworkUrl = record.artworkUrl
            ).getOrNull()
            if (extracted != null && extracted.streamCandidates.isNotEmpty()) {
                return ResolvedDownloadPlan(
                    candidates = extracted.streamCandidates,
                    resolvedArtworkUrl = extracted.artworkUrl ?: record.artworkUrl
                )
            }
        }

        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            val isKnownStreamingPage = LinkImportService.detectStreamingProvider(
                runCatching { android.net.Uri.parse(url).host.orEmpty() }.getOrDefault("")
            ) != null
            if (!isKnownStreamingPage) {
                val ext = guessExt(url, record.qualityLabel)
                return ResolvedDownloadPlan(
                    candidates = listOf(
                        AudioStreamCandidate(
                            url = url,
                            mimeType = MediaStoreAudioSaver.mimeForExtension(ext),
                            formatLabel = ext.uppercase(),
                            extension = ext,
                            bitrateKbps = 0,
                            userAgent = StreamHeaderRegistry.getUserAgent(url),
                            sourceLabel = "Direct"
                        )
                    ),
                    resolvedArtworkUrl = record.artworkUrl
                )
            }
        }

        // Metadata-only track (Spotify / Apple Music / Deezer / Pasted Tracklist item): auto-match via NewPipe
        val matched = newPipeEngine.matchBestTrackForMetadata(
            title = record.title,
            artist = record.artist,
            artworkUrl = record.artworkUrl
        ).getOrNull()
        return ResolvedDownloadPlan(
            candidates = matched?.streamCandidates.orEmpty(),
            resolvedArtworkUrl = record.artworkUrl ?: matched?.artworkUrl
        )
    }

    /**
     * High-throughput downloader:
     * - On fresh downloads, fetches the first 1 MB chunk to probe Range support and total length.
     *   If HTTP 206 + total length is returned, downloads all remaining 1 MB segments across
     *   3 concurrent HTTP connections writing directly via `FileChannel.write(buf, pos)`.
     * - On paused/resumed partial files or servers without known `Content-Range` total,
     *   falls back seamlessly to sequential 2 MB chunked transfers or 200 OK full streaming.
     */
    private suspend fun downloadCandidateFast(
        downloadId: Long,
        candidate: AudioStreamCandidate,
        partFile: File,
        authHeader: Pair<String, String>?
    ) {
        val userAgent = StreamHeaderRegistry.getUserAgent(candidate.url)
        val existingOffset = if (partFile.exists()) partFile.length() else 0L
        if (existingOffset > 0L) {
            downloadSequentialChunked(downloadId, candidate, partFile, userAgent, authHeader)
            return
        }

        var totalBytes = candidate.contentLengthBytes.coerceAtLeast(0L)
        val firstChunkEnd = CHUNK_SIZE_BYTES - 1L
        val firstReqBuilder = Request.Builder()
            .url(candidate.url)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("Range", "bytes=0-$firstChunkEnd")
        if (authHeader != null) {
            firstReqBuilder.header(authHeader.first, authHeader.second)
        }

        var firstWritten = 0L
        var supportsPartialWithTotal = false

        client.newCall(firstReqBuilder.build()).execute().use { response ->
            when (response.code) {
                403, 410 -> throw StreamExpiredOrForbiddenException("Stream returned HTTP ${response.code}")
                416 -> {
                    downloadFullStreamFallback(downloadId, candidate, partFile, userAgent, authHeader)
                    return
                }
                !in 200..299 -> throw IOException("Server returned HTTP ${response.code}")
            }

            val contentType = response.header("Content-Type")?.lowercase().orEmpty()
            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                throw StreamExpiredOrForbiddenException("Stream returned non-audio response ($contentType)")
            }

            val body = response.body ?: throw IOException("Empty response body")

            if (response.code == 200) {
                val fullLen = body.contentLength().coerceAtLeast(0L)
                if (fullLen > 0L) totalBytes = fullLen
                streamBodyToFile(
                    downloadId = downloadId,
                    input = body.byteStream(),
                    partFile = partFile,
                    append = false,
                    startOffset = 0L,
                    totalBytes = totalBytes
                )
                return
            }

            // HTTP 206 Partial Content
            val contentRange = response.header("Content-Range").orEmpty()
            val parsedTotal = parseContentRangeTotal(contentRange)
            if (parsedTotal > 0L) {
                totalBytes = parsedTotal
                supportsPartialWithTotal = true
            }

            firstWritten = streamBodyToFile(
                downloadId = downloadId,
                input = body.byteStream(),
                partFile = partFile,
                append = false,
                startOffset = 0L,
                totalBytes = totalBytes
            )
        }

        // Complete in single initial chunk?
        if ((totalBytes > 0L && firstWritten >= totalBytes) || firstWritten < CHUNK_SIZE_BYTES) {
            repository.dao.updateDownloadProgress(
                id = downloadId,
                downloaded = firstWritten,
                total = totalBytes.coerceAtLeast(firstWritten),
                status = DownloadStatus.DOWNLOADING
            )
            return
        }

        // If server gave an exact total size and remaining bytes exist -> parallel multi-segment download!
        if (supportsPartialWithTotal && totalBytes > firstWritten) {
            downloadRemainingSegmentsInParallel(
                downloadId = downloadId,
                candidate = candidate,
                partFile = partFile,
                userAgent = userAgent,
                authHeader = authHeader,
                startOffset = firstWritten,
                totalBytes = totalBytes
            )
        } else {
            downloadSequentialChunked(downloadId, candidate, partFile, userAgent, authHeader)
        }
    }

    private suspend fun downloadRemainingSegmentsInParallel(
        downloadId: Long,
        candidate: AudioStreamCandidate,
        partFile: File,
        userAgent: String,
        authHeader: Pair<String, String>?,
        startOffset: Long,
        totalBytes: Long
    ) = coroutineScope {
        val segments = buildList {
            var cursor = startOffset
            while (cursor < totalBytes) {
                val end = (cursor + PARALLEL_SEGMENT_BYTES - 1L).coerceAtMost(totalBytes - 1L)
                add(cursor to end)
                cursor = end + 1L
            }
        }
        if (segments.isEmpty()) return@coroutineScope

        val downloadedAtomic = AtomicLong(startOffset)
        val lastProgressMs = AtomicLong(System.currentTimeMillis())
        val workerSemaphore = Semaphore(PARALLEL_SEGMENT_WORKERS)

        RandomAccessFile(partFile, "rw").use { raf ->
            raf.setLength(totalBytes)
            val channel = raf.channel
            segments.map { (segStart, segEnd) ->
                async(Dispatchers.IO) {
                    workerSemaphore.withPermit {
                        val reqBuilder = Request.Builder()
                            .url(candidate.url)
                            .header("User-Agent", userAgent)
                            .header("Accept", "*/*")
                            .header("Range", "bytes=$segStart-$segEnd")
                        if (authHeader != null) {
                            reqBuilder.header(authHeader.first, authHeader.second)
                        }

                        client.newCall(reqBuilder.build()).execute().use { resp ->
                            if (resp.code == 403 || resp.code == 410) {
                                throw StreamExpiredOrForbiddenException("Segment returned HTTP ${resp.code}")
                            }
                            if (resp.code != 206 && !resp.isSuccessful) {
                                throw IOException("Segment returned HTTP ${resp.code}")
                            }
                            val body = resp.body ?: throw IOException("Empty segment body")
                            val expectedLen = segEnd - segStart + 1L
                            var writePos = segStart
                            var segReadTotal = 0L
                            val buf = ByteArray(IO_BUFFER_BYTES)

                            body.byteStream().use { input ->
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    val bb = ByteBuffer.wrap(buf, 0, read)
                                    while (bb.hasRemaining()) {
                                        val written = channel.write(bb, writePos)
                                        writePos += written
                                    }
                                    segReadTotal += read
                                    val nowTotal = downloadedAtomic.addAndGet(read.toLong())
                                    val now = System.currentTimeMillis()
                                    val prevEmit = lastProgressMs.get()
                                    if (now - prevEmit >= 150L && lastProgressMs.compareAndSet(prevEmit, now)) {
                                        repository.dao.updateDownloadProgress(
                                            id = downloadId,
                                            downloaded = nowTotal.coerceAtMost(totalBytes),
                                            total = totalBytes,
                                            status = DownloadStatus.DOWNLOADING
                                        )
                                    }
                                }
                            }
                            if (segReadTotal < expectedLen) {
                                throw IOException("Incomplete segment ($segReadTotal < $expectedLen)")
                            }
                        }
                    }
                }
            }.awaitAll()
            channel.force(false)
        }

        repository.dao.updateDownloadProgress(
            id = downloadId,
            downloaded = totalBytes,
            total = totalBytes,
            status = DownloadStatus.DOWNLOADING
        )
    }

    private suspend fun downloadSequentialChunked(
        downloadId: Long,
        candidate: AudioStreamCandidate,
        partFile: File,
        userAgent: String,
        authHeader: Pair<String, String>?
    ) {
        var offset = if (partFile.exists()) partFile.length() else 0L
        var totalBytes = candidate.contentLengthBytes.coerceAtLeast(0L)
        var lastReportMs = 0L

        while (true) {
            val endByte = offset + CHUNK_SIZE_BYTES - 1L
            val reqBuilder = Request.Builder()
                .url(candidate.url)
                .header("User-Agent", userAgent)
                .header("Accept", "*/*")
                .header("Range", "bytes=$offset-$endByte")

            if (authHeader != null) {
                reqBuilder.header(authHeader.first, authHeader.second)
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                when (response.code) {
                    403, 410 -> throw StreamExpiredOrForbiddenException("Stream returned HTTP ${response.code}")
                    416 -> {
                        if (totalBytes > 0L && offset >= totalBytes) {
                            return
                        }
                        runCatching { partFile.delete() }
                        offset = 0L
                        if (totalBytes == 0L) {
                            downloadFullStreamFallback(downloadId, candidate, partFile, userAgent, authHeader)
                            return
                        }
                        return@use
                    }
                    !in 200..299 -> throw IOException("Server returned HTTP ${response.code}")
                }

                val contentType = response.header("Content-Type")?.lowercase().orEmpty()
                if (contentType.contains("text/html") || contentType.contains("application/json")) {
                    throw StreamExpiredOrForbiddenException("Stream returned non-audio response ($contentType)")
                }

                val body = response.body ?: throw IOException("Empty response body")

                if (response.code == 200) {
                    val fullLen = body.contentLength().coerceAtLeast(0L)
                    if (fullLen > 0L) totalBytes = fullLen
                    streamBodyToFile(downloadId, body.byteStream(), partFile, append = false, startOffset = 0L, totalBytes = totalBytes)
                    return
                }

                val contentRange = response.header("Content-Range").orEmpty()
                val parsedTotal = parseContentRangeTotal(contentRange)
                if (parsedTotal > 0L) {
                    totalBytes = parsedTotal
                }

                val append = offset > 0L
                val written = streamBodyToFile(
                    downloadId = downloadId,
                    input = body.byteStream(),
                    partFile = partFile,
                    append = append,
                    startOffset = offset,
                    totalBytes = totalBytes,
                    initialReportMs = lastReportMs
                )
                val chunkReadBytes = written - offset
                offset = written
                lastReportMs = System.currentTimeMillis()

                repository.dao.updateDownloadProgress(
                    id = downloadId,
                    downloaded = offset,
                    total = totalBytes,
                    status = DownloadStatus.DOWNLOADING
                )

                if ((totalBytes > 0L && offset >= totalBytes) || chunkReadBytes < CHUNK_SIZE_BYTES) {
                    return
                }
            }
        }
    }

    private suspend fun streamBodyToFile(
        downloadId: Long,
        input: java.io.InputStream,
        partFile: File,
        append: Boolean,
        startOffset: Long,
        totalBytes: Long,
        initialReportMs: Long = 0L
    ): Long {
        var offset = startOffset
        var lastReportMs = initialReportMs
        val buf = ByteArray(IO_BUFFER_BYTES)
        input.use { stream ->
            FileOutputStream(partFile, append).use { output ->
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    output.write(buf, 0, read)
                    offset += read
                    val now = System.currentTimeMillis()
                    if (now - lastReportMs >= 160L) {
                        lastReportMs = now
                        repository.dao.updateDownloadProgress(
                            id = downloadId,
                            downloaded = offset,
                            total = totalBytes.coerceAtLeast(offset),
                            status = DownloadStatus.DOWNLOADING
                        )
                    }
                }
                output.flush()
            }
        }
        return offset
    }

    private suspend fun downloadFullStreamFallback(
        downloadId: Long,
        candidate: AudioStreamCandidate,
        partFile: File,
        userAgent: String,
        authHeader: Pair<String, String>?
    ) {
        val reqBuilder = Request.Builder()
            .url(candidate.url)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
        if (authHeader != null) {
            reqBuilder.header(authHeader.first, authHeader.second)
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (resp.code == 403 || resp.code == 410) {
                throw StreamExpiredOrForbiddenException("Stream returned HTTP ${resp.code}")
            }
            if (!resp.isSuccessful) throw IOException("Server returned HTTP ${resp.code}")
            val body = resp.body ?: throw IOException("Empty stream body")
            val total = body.contentLength().coerceAtLeast(0L)
            streamBodyToFile(
                downloadId = downloadId,
                input = body.byteStream(),
                partFile = partFile,
                append = false,
                startOffset = 0L,
                totalBytes = total
            )
        }
    }

    private fun refreshForegroundSnapshot(records: List<DownloadRecordEntity>) {
        val active = records.filter {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }
        val paused = records.filter { it.status == DownloadStatus.PAUSED }
        if (active.isEmpty() && paused.isEmpty()) {
            _foregroundState.value = DownloadForegroundSnapshot(hasActiveOrPaused = false)
            return
        }

        val focusList = active.ifEmpty { paused }
        val primary = focusList.first()
        val sumDownloaded = focusList.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
        val sumTotal = focusList.sumOf { it.totalBytes.coerceAtLeast(0L) }
        val allPaused = active.isEmpty() && paused.isNotEmpty()

        val subtitle = when {
            allPaused -> "Paused · ${DownloadNotificationHelper.formatMb(sumDownloaded)}"
            sumTotal > 0L -> {
                val pct = ((sumDownloaded * 100L) / sumTotal).toInt().coerceIn(0, 100)
                "${DownloadNotificationHelper.formatMb(sumDownloaded)} / ${DownloadNotificationHelper.formatMb(sumTotal)} · $pct%"
            }
            sumDownloaded > 0L -> "Downloading · ${DownloadNotificationHelper.formatMb(sumDownloaded)}"
            else -> "Preparing stream..."
        }

        _foregroundState.value = DownloadForegroundSnapshot(
            hasActiveOrPaused = true,
            activeCount = focusList.size,
            allPaused = allPaused,
            currentTitle = primary.title,
            subtitle = subtitle,
            downloadedBytes = sumDownloaded,
            totalBytes = sumTotal
        )
    }

    /**
     * Fetches, validates, and caches high-resolution cover artwork locally as JPEG,
     * automatically falling back across YouTube thumbnail resolutions if the primary URL fails.
     */
    suspend fun fetchAndCacheArtwork(
        artworkUrl: String?,
        sourceUrl: String,
        baseName: String
    ): String? = withContext(Dispatchers.IO) {
        val candidates = NewPipeMusicEngine.buildYouTubeThumbnailCandidates(
            primaryArtworkUrl = artworkUrl,
            sourceUrl = sourceUrl
        )
        for (url in candidates) {
            val saved = downloadAndSaveSingleArtwork(url, baseName)
            if (saved != null) return@withContext saved
        }
        null
    }

    private fun downloadAndSaveSingleArtwork(artworkUrl: String, baseName: String): String? = runCatching {
        val req = Request.Builder()
            .url(artworkUrl)
            .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)
            .header("Accept", "image/jpeg,image/png,image/webp,image/*,*/*;q=0.8")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val ct = resp.header("Content-Type").orEmpty().lowercase()
            if (ct.contains("text/html") || ct.contains("application/json")) return@use null
            val bytes = resp.body?.bytes() ?: return@use null
            if (bytes.size < 512) return@use null

            val out = File(repository.importer.artworkDir, "$baseName.jpg")
            val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            if (decoded != null) {
                try {
                    // Reject tiny 120x90 YouTube gray placeholder thumbnails when better candidates exist
                    if (decoded.width < 160 && artworkUrl.contains("ytimg.com") && !artworkUrl.contains("mqdefault")) {
                        return@use null
                    }
                    val trimmed = com.example.data.ArtworkFramingEngine.trimLetterboxAndPillarbox(decoded)
                    val maxDim = 1024
                    val scaled = if (trimmed.width > maxDim || trimmed.height > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(trimmed.width, trimmed.height).toFloat()
                        Bitmap.createScaledBitmap(
                            trimmed,
                            (trimmed.width * scale).toInt().coerceAtLeast(1),
                            (trimmed.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        trimmed
                    }
                    try {
                        FileOutputStream(out).use { fos ->
                            scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                        }
                    } finally {
                        if (scaled !== trimmed && scaled !== decoded) scaled.recycle()
                        if (trimmed !== decoded) trimmed.recycle()
                    }
                } finally {
                    decoded.recycle()
                }
                return@use out.absolutePath
            }

            // Raw image header fallback (JPEG / PNG / WEBP)
            val isKnownImageBytes = bytes.size >= 12 && (
                (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) ||
                    (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte()) ||
                    (bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte())
                )
            if (isKnownImageBytes || ct.startsWith("image/")) {
                FileOutputStream(out).use { it.write(bytes) }
                out.absolutePath
            } else {
                null
            }
        }
    }.getOrNull()

    private class StreamExpiredOrForbiddenException(message: String) : IOException(message)

    companion object {
        const val CHUNK_SIZE_BYTES: Long = 2L * 1024L * 1024L
        private const val PARALLEL_SEGMENT_BYTES: Long = 1024L * 1024L
        private const val PARALLEL_SEGMENT_WORKERS = 3
        private const val IO_BUFFER_BYTES = 64 * 1024
        private const val MAX_CONCURRENT_DOWNLOADS = 4

        @Volatile
        private var INSTANCE: DownloadManagerEngine? = null

        fun getInstance(context: Context): DownloadManagerEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appCtx = context.applicationContext
                    val db = TewwDatabase.getInstance(appCtx)
                    val importer = AudioFileImporter(appCtx)
                    val repo = LibraryRepository(db.tewwDao(), importer)
                    val settings = SettingsDataStore(appCtx)
                    DownloadManagerEngine(appCtx, repo, settings)
                }.also { INSTANCE = it }
            }
        }

        fun parseContentRangeTotal(contentRange: String): Long {
            val slashIdx = contentRange.lastIndexOf('/')
            if (slashIdx == -1 || slashIdx >= contentRange.lastIndex) return 0L
            return contentRange.substring(slashIdx + 1).trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        }

        fun isOnWifi(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }

        private fun isYouTubeOrSoundCloudUrl(url: String): Boolean {
            val lower = url.lowercase()
            return lower.contains("youtube.com") ||
                lower.contains("youtu.be") ||
                lower.contains("soundcloud.com")
        }

        private fun guessExt(url: String, fallback: String): String {
            val cleanPath = url.substringBefore('?').substringBefore('#')
            val ext = cleanPath.substringAfterLast('.', "").lowercase()
            return if (ext in setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus", "webm")) ext
            else {
                val cleaned = fallback.lowercase().substringBefore(' ').filter { it.isLetterOrDigit() }
                if (cleaned in setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus", "webm")) cleaned
                else "m4a"
            }
        }
    }
}
