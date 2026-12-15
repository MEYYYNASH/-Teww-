package com.example.network

import android.content.Context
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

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

/**
 * Reliable Audio Stream Downloader Engine:
 * - Downloads audio in 512 KB HTTP Range chunks (`Range: bytes=start-end`) via OkHttp.
 * - Registers & sends required User-Agent headers per stream URL from `StreamHeaderRegistry`.
 * - Automatically falls back across ranked `AudioStreamCandidate` entries (NewPipe primary +
 *   fallback mirrors, or fresh re-resolution) whenever a stream returns HTTP 403/410 or expires mid-download.
 * - Runs up to 3 concurrent transfers inside `BackgroundDownloadService` with live notifications.
 * - Verifies downloaded audio with `MediaMetadataRetriever`, caches cover art locally,
 *   saves cleanly to `Music/TEWW Music/` via Android 10+ `MediaStore.Audio`, and indexes into Room.
 * - Enforces optional Wi-Fi-only guard and duplicate detection.
 */
class DownloadManagerEngine(
    private val appContext: Context,
    private val repository: LibraryRepository,
    private val settingsStore: SettingsDataStore,
    private val newPipeEngine: NewPipeMusicEngine = NewPipeMusicEngine(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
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

            // Build ranked candidate list (primary pre-resolved + fresh NewPipe resolution + mirrors)
            val candidates = resolveCandidatesForRecord(record, ctx)
            if (candidates.isEmpty()) {
                throw IllegalStateException("No downloadable audio stream could be resolved for this song.")
            }

            var chosenCandidate: AudioStreamCandidate? = null
            var lastError: Exception? = null

            for (candidate in candidates) {
                StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
                try {
                    downloadCandidateWithChunkedRange(
                        downloadId = downloadId,
                        candidate = candidate,
                        partFile = partFile,
                        authHeader = ctx?.authHeader
                    )
                    chosenCandidate = candidate
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: StreamExpiredOrForbiddenException) {
                    // HTTP 403 / 410 or expired URL mid-download -> clear partial and try next candidate
                    runCatching { partFile.delete() }
                    lastError = e
                } catch (e: Exception) {
                    runCatching { partFile.delete() }
                    lastError = e
                }
            }

            // Last-chance fresh stream re-resolution if a YouTube URL expired between preview and download
            if (chosenCandidate == null && isYouTubeOrSoundCloudUrl(record.sourceUrl)) {
                val refreshed = newPipeEngine.extractTrackWithStreams(
                    sourceUrl = record.sourceUrl,
                    preferredTitle = record.title,
                    preferredArtist = record.artist,
                    preferredArtworkUrl = record.artworkUrl
                ).getOrNull()?.streamCandidates.orEmpty()

                for (candidate in refreshed) {
                    StreamHeaderRegistry.register(candidate.url, candidate.userAgent)
                    try {
                        runCatching { partFile.delete() }
                        downloadCandidateWithChunkedRange(
                            downloadId = downloadId,
                            candidate = candidate,
                            partFile = partFile,
                            authHeader = ctx?.authHeader
                        )
                        chosenCandidate = candidate
                        break
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        lastError = e
                    }
                }
            }

            val finalCandidate = chosenCandidate
                ?: throw (lastError ?: IllegalStateException("All audio stream candidates failed."))

            if (!partFile.exists() || partFile.length() < 1024L) {
                throw IllegalStateException("Downloaded audio file was empty or incomplete.")
            }

            val finalExt = finalCandidate.extension.ifBlank { "m4a" }
            val finalFile = File(
                repository.importer.audioDir,
                "${partFile.nameWithoutExtension.removeSuffix(".part")}.$finalExt"
            )
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            // Verify real audio duration & MIME using MediaMetadataRetriever
            val verification = MediaStoreAudioSaver.verifyAudioFile(finalFile)
            if (!verification.isValid) {
                runCatching { finalFile.delete() }
                throw IllegalStateException("Downloaded file wasn't valid playable audio.")
            }

            // Cache high-resolution album cover art locally in app storage
            val artPath = record.artworkUrl?.let { url ->
                downloadArtwork(url, finalFile.nameWithoutExtension)
            }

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
    ): List<AudioStreamCandidate> {
        if (ctx != null && ctx.candidates.isNotEmpty()) {
            return ctx.candidates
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
                return extracted.streamCandidates
            }
        }

        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            val isKnownStreamingPage = LinkImportService.detectStreamingProvider(
                runCatching { android.net.Uri.parse(url).host.orEmpty() }.getOrDefault("")
            ) != null
            if (!isKnownStreamingPage) {
                val ext = guessExt(url, record.qualityLabel)
                return listOf(
                    AudioStreamCandidate(
                        url = url,
                        mimeType = MediaStoreAudioSaver.mimeForExtension(ext),
                        formatLabel = ext.uppercase(),
                        extension = ext,
                        bitrateKbps = 0,
                        userAgent = StreamHeaderRegistry.getUserAgent(url),
                        sourceLabel = "Direct"
                    )
                )
            }
        }

        // Metadata-only track (Spotify / Apple Music / Deezer / Pasted Tracklist item): auto-match via NewPipe
        val matched = newPipeEngine.matchBestTrackForMetadata(
            title = record.title,
            artist = record.artist,
            artworkUrl = record.artworkUrl
        ).getOrNull()
        return matched?.streamCandidates.orEmpty()
    }

    /**
     * Downloads an audio stream using OkHttp in 512 KB HTTP Range chunks (`Range: bytes=start-end`)
     * with automatic fallback to single-stream GET if a direct server returns HTTP 200 instead of 206.
     * Throws `StreamExpiredOrForbiddenException` immediately on HTTP 403/410 so the caller switches
     * seamlessly to the next ranked `AudioStreamCandidate`.
     */
    private suspend fun downloadCandidateWithChunkedRange(
        downloadId: Long,
        candidate: AudioStreamCandidate,
        partFile: File,
        authHeader: Pair<String, String>?
    ) {
        val userAgent = StreamHeaderRegistry.getUserAgent(candidate.url)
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
                        // Range not satisfiable -> either already complete or stale partial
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

                // If server ignored Range and sent full 200 OK stream, write full stream and finish
                if (response.code == 200) {
                    val fullLen = body.contentLength().coerceAtLeast(0L)
                    if (fullLen > 0L) totalBytes = fullLen
                    var written = 0L
                    val buf = ByteArray(16 * 1024)
                    body.byteStream().use { input ->
                        FileOutputStream(partFile, false).use { output ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                written += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 200L) {
                                    lastReportMs = now
                                    repository.dao.updateDownloadProgress(
                                        id = downloadId,
                                        downloaded = written,
                                        total = totalBytes.coerceAtLeast(written),
                                        status = DownloadStatus.DOWNLOADING
                                    )
                                }
                            }
                            output.flush()
                        }
                    }
                    return
                }

                // HTTP 206 Partial Content — parse total size from `Content-Range: bytes start-end/total`
                val contentRange = response.header("Content-Range").orEmpty()
                val parsedTotal = parseContentRangeTotal(contentRange)
                if (parsedTotal > 0L) {
                    totalBytes = parsedTotal
                }

                val append = offset > 0L
                var chunkReadBytes = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(partFile, append).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            offset += read
                            chunkReadBytes += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 180L) {
                                lastReportMs = now
                                repository.dao.updateDownloadProgress(
                                    id = downloadId,
                                    downloaded = offset,
                                    total = totalBytes,
                                    status = DownloadStatus.DOWNLOADING
                                )
                            }
                        }
                        output.flush()
                    }
                }

                repository.dao.updateDownloadProgress(
                    id = downloadId,
                    downloaded = offset,
                    total = totalBytes,
                    status = DownloadStatus.DOWNLOADING
                )

                // Done when we reached totalBytes or server returned less than a full 512 KB chunk
                if ((totalBytes > 0L && offset >= totalBytes) || chunkReadBytes < CHUNK_SIZE_BYTES) {
                    return
                }
            }
        }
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
            var downloaded = 0L
            var lastEmit = 0L
            val buf = ByteArray(16 * 1024)
            body.byteStream().use { input ->
                FileOutputStream(partFile, false).use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 200L) {
                            lastEmit = now
                            repository.dao.updateDownloadProgress(
                                id = downloadId,
                                downloaded = downloaded,
                                total = total,
                                status = DownloadStatus.DOWNLOADING
                            )
                        }
                    }
                    output.flush()
                }
            }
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

    private fun downloadArtwork(artworkUrl: String, baseName: String): String? = runCatching {
        val req = Request.Builder()
            .url(artworkUrl)
            .header("User-Agent", StreamHeaderRegistry.DEFAULT_USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val ct = resp.header("Content-Type").orEmpty().lowercase()
            if (!ct.startsWith("image/")) return@use null
            val bytes = resp.body?.bytes() ?: return@use null
            if (bytes.size < 512) return@use null
            val out = File(repository.importer.artworkDir, "$baseName.jpg")
            FileOutputStream(out).use { it.write(bytes) }
            out.absolutePath
        }
    }.getOrNull()

    private class StreamExpiredOrForbiddenException(message: String) : IOException(message)

    companion object {
        const val CHUNK_SIZE_BYTES: Long = 512L * 1024L
        private const val MAX_CONCURRENT_DOWNLOADS = 3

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
