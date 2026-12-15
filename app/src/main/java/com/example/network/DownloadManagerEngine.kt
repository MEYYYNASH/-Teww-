package com.example.network

import com.example.data.LibraryRepository
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.SongEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Real resumable OkHttp Download Manager with Pause, Resume (HTTP Range), Cancel,
 * persistent history in Room, file size & audio format tracking, and automatic
 * integration into the offline local music library.
 */
class DownloadManagerEngine(
    private val repository: LibraryRepository,
    private val scope: CoroutineScope,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    fun enqueueDownload(
        title: String,
        artist: String,
        sourceUrl: String,
        artworkUrl: String? = null,
        qualityLabel: String = "MP3",
        authHeader: Pair<String, String>? = null,
        onCompleted: (SongEntity) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        scope.launch(Dispatchers.IO) {
            val ext = guessExt(sourceUrl, qualityLabel)
            val partFile = File(repository.importer.audioDir, "${UUID.randomUUID()}.$ext.part")
            val recordId = repository.dao.insertDownload(
                DownloadRecordEntity(
                    title = title.ifBlank { "Downloaded Track" },
                    artist = artist.ifBlank { "Unknown Artist" },
                    sourceUrl = sourceUrl,
                    artworkUrl = artworkUrl,
                    partFilePath = partFile.absolutePath,
                    qualityLabel = ext.uppercase(),
                    status = DownloadStatus.DOWNLOADING
                )
            )
            startTransfer(recordId, authHeader, onCompleted, onError)
        }
    }

    fun pauseDownload(downloadId: Long) {
        activeJobs.remove(downloadId)?.cancel()
        scope.launch(Dispatchers.IO) {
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

    fun resumeDownload(
        downloadId: Long,
        onCompleted: (SongEntity) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (activeJobs.containsKey(downloadId)) return
        startTransfer(downloadId, null, onCompleted, onError)
    }

    fun cancelDownload(downloadId: Long) {
        activeJobs.remove(downloadId)?.cancel()
        scope.launch(Dispatchers.IO) {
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

    fun deleteRecord(downloadId: Long) {
        activeJobs.remove(downloadId)?.cancel()
        scope.launch(Dispatchers.IO) {
            val existing = repository.dao.getDownloadById(downloadId)
            if (existing != null && existing.status != DownloadStatus.COMPLETED) {
                runCatching { File(existing.partFilePath).takeIf { it.exists() }?.delete() }
            }
            repository.dao.deleteDownloadById(downloadId)
        }
    }

    private fun startTransfer(
        downloadId: Long,
        authHeader: Pair<String, String>?,
        onCompleted: (SongEntity) -> Unit,
        onError: (String) -> Unit
    ) {
        val job = scope.launch(Dispatchers.IO) {
            val record = repository.dao.getDownloadById(downloadId) ?: return@launch
            val partFile = File(record.partFilePath)
            partFile.parentFile?.mkdirs()

            var existingBytes = if (partFile.exists()) partFile.length() else 0L
            repository.dao.updateDownloadProgress(
                id = downloadId,
                downloaded = existingBytes,
                total = record.totalBytes,
                status = DownloadStatus.DOWNLOADING
            )

            try {
                val reqBuilder = Request.Builder()
                    .url(record.sourceUrl)
                    .header("User-Agent", "TEWW-Music-Android/2.0")
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }
                if (authHeader != null) {
                    reqBuilder.header(authHeader.first, authHeader.second)
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        val msg = "Server returned HTTP ${response.code}"
                        repository.dao.updateDownloadResult(
                            id = downloadId,
                            status = DownloadStatus.FAILED,
                            errorMessage = msg,
                            finalPath = null,
                            downloaded = existingBytes,
                            total = record.totalBytes
                        )
                        onError(msg)
                        return@launch
                    }

                    val body = response.body ?: error("Empty download response")
                    val appendMode = response.code == 206 && existingBytes > 0L
                    if (!appendMode) {
                        existingBytes = 0L
                    }
                    val contentLen = body.contentLength()
                    val totalBytes = when {
                        contentLen > 0L -> existingBytes + contentLen
                        record.totalBytes > 0L -> record.totalBytes
                        else -> 0L
                    }

                    var downloaded = existingBytes
                    var lastReportMs = 0L
                    val buffer = ByteArray(16 * 1024)

                    body.byteStream().use { input ->
                        FileOutputStream(partFile, appendMode).use { output ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs > 220L) {
                                    lastReportMs = now
                                    repository.dao.updateDownloadProgress(
                                        id = downloadId,
                                        downloaded = downloaded,
                                        total = totalBytes,
                                        status = DownloadStatus.DOWNLOADING
                                    )
                                }
                            }
                        }
                    }

                    if (!partFile.exists() || partFile.length() == 0L) {
                        error("Downloaded file was empty")
                    }

                    val finalPath = partFile.absolutePath.removeSuffix(".part")
                    val finalFile = File(finalPath)
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }

                    val artPath = record.artworkUrl?.let { url ->
                        downloadArtwork(url, finalFile.nameWithoutExtension)
                    }

                    val savedSong = repository.saveDownloadedSong(
                        file = finalFile,
                        fallbackTitle = record.title,
                        sourceUrl = record.sourceUrl,
                        fallbackArtist = record.artist,
                        fallbackArtworkPath = artPath
                    )

                    repository.dao.updateDownloadResult(
                        id = downloadId,
                        status = DownloadStatus.COMPLETED,
                        errorMessage = null,
                        finalPath = finalFile.absolutePath,
                        downloaded = finalFile.length(),
                        total = finalFile.length()
                    )
                    onCompleted(savedSong)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Download interrupted"
                val bytesNow = partFile.takeIf { it.exists() }?.length() ?: existingBytes
                repository.dao.updateDownloadResult(
                    id = downloadId,
                    status = DownloadStatus.FAILED,
                    errorMessage = msg,
                    finalPath = null,
                    downloaded = bytesNow,
                    total = record.totalBytes
                )
                onError(msg)
            } finally {
                activeJobs.remove(downloadId)
            }
        }
        activeJobs[downloadId] = job
    }

    private fun downloadArtwork(artworkUrl: String, baseName: String): String? = runCatching {
        val req = Request.Builder()
            .url(artworkUrl)
            .header("User-Agent", "TEWW-Music-Android/2.0")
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

    private fun guessExt(url: String, fallback: String): String {
        val cleanPath = url.substringBefore('?').substringBefore('#')
        val ext = cleanPath.substringAfterLast('.', "").lowercase()
        return if (ext in setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus")) ext
        else fallback.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "mp3" }
    }
}
