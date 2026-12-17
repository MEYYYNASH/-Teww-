package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.AppConfig
import com.example.data.local.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs

data class ParsedAudioMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkPath: String?,
    val hue: Float,
    val genre: String = "",
    val year: String = ""
)

class AudioFileImporter(private val context: Context) {

    val audioDir: File
        get() = File(context.filesDir, AppConfig.AUDIO_DIR_NAME).apply { mkdirs() }

    val artworkDir: File
        get() = File(context.filesDir, AppConfig.ARTWORK_DIR_NAME).apply { mkdirs() }

    val tempAudioDir: File
        get() = File(context.cacheDir, AppConfig.TEMP_AUDIO_DIR_NAME).apply { mkdirs() }

    /**
     * Copies a SAF-picked audio Uri into private app storage and reads ID3 tags + cover art.
     */
    suspend fun importFromUri(uri: Uri): SongEntity = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "Track_${System.currentTimeMillis()}.mp3"
        val ext = displayName.substringAfterLast('.', "mp3")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .ifBlank { "mp3" }
            .take(8)
        val destFile = File(audioDir, "${UUID.randomUUID()}.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        } ?: error("Unable to read selected audio file.")

        val fallbackTitle = cleanFilenameToTitle(displayName)
        val meta = extractMetadata(destFile, fallbackTitle = fallbackTitle, saveArtwork = true)

        SongEntity(
            title = meta.title,
            artist = meta.artist,
            album = meta.album,
            durationMs = meta.durationMs,
            hue = meta.hue,
            filePath = destFile.absolutePath,
            artworkPath = meta.artworkPath,
            fileSizeBytes = destFile.length(),
            formatLabel = ext.uppercase(),
            year = meta.year,
            genre = meta.genre,
            bpm = LibraryRepository.estimateTrackBpm(meta.title, meta.genre, meta.durationMs)
        )
    }

    /**
     * Recursively scans a user-selected SAF music folder (zero broad storage permissions)
     * and imports all supported audio files (MP3, FLAC, WAV, AAC, OGG, M4A, OPUS).
     */
    suspend fun scanFolderTreeForAudioUris(treeUri: Uri): List<Uri> = withContext(Dispatchers.IO) {
        val found = mutableListOf<Uri>()
        val rootDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<String>()
        queue.add(rootDocId)
        val supportedExts = setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus")

        while (queue.isNotEmpty() && found.size < 250) {
            val currentDocId = queue.removeFirst()
            val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                currentDocId
            )
            runCatching {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (cursor.moveToNext() && found.size < 250) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                        if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.add(docId)
                        } else {
                            val ext = name.substringAfterLast('.', "").lowercase()
                            if (mime.startsWith("audio/") || ext in supportedExts) {
                                found.add(
                                    android.provider.DocumentsContract.buildDocumentUriUsingTree(
                                        treeUri,
                                        docId
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        found
    }

    /**
     * Extracts ID3 title, artist, album, duration, and embedded cover art from a local audio file.
     */
    suspend fun extractMetadata(
        file: File,
        fallbackTitle: String,
        fallbackArtist: String = "Imported",
        saveArtwork: Boolean = true
    ): ParsedAudioMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var genre: String? = null
        var year: String? = null
        var durationMs = 0L
        var artworkBytes: ByteArray? = null

        try {
            retriever.setDataSource(file.absolutePath)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotBlank() }
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() }
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim().orEmpty()
            genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim().orEmpty()
            year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.trim().orEmpty()
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            artworkBytes = retriever.embeddedPicture
        } catch (_: Exception) {
            // Fall back cleanly if the container lacks readable ID3 tags
        } finally {
            runCatching { retriever.release() }
        }

        val resolvedTitle = title ?: fallbackTitle.ifBlank { "Untitled Track" }
        val resolvedArtist = artist ?: fallbackArtist

        var artworkPath: String? = null
        var extractedHue: Float? = null

        if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            extractedHue = extractDominantHue(artworkBytes)
            if (saveArtwork) {
                val artFile = File(artworkDir, "${file.nameWithoutExtension}.jpg")
                runCatching {
                    val decoded = BitmapFactory.decodeByteArray(artworkBytes, 0, artworkBytes.size)
                    if (decoded != null) {
                        val trimmed = ArtworkFramingEngine.trimLetterboxAndPillarbox(decoded)
                        if (trimmed !== decoded) decoded.recycle()
                        val maxDim = 1024
                        val scaled = if (trimmed.width > maxDim || trimmed.height > maxDim) {
                            val scale = maxDim.toFloat() / maxOf(trimmed.width, trimmed.height).toFloat()
                            Bitmap.createScaledBitmap(
                                trimmed,
                                (trimmed.width * scale).toInt().coerceAtLeast(1),
                                (trimmed.height * scale).toInt().coerceAtLeast(1),
                                true
                            ).also { if (it !== trimmed) trimmed.recycle() }
                        } else {
                            trimmed
                        }
                        try {
                            FileOutputStream(artFile).use { out ->
                                scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            }
                        } finally {
                            scaled.recycle()
                        }
                    } else {
                        FileOutputStream(artFile).use { it.write(artworkBytes) }
                    }
                    artworkPath = artFile.absolutePath
                }
            }
        }

        val finalHue = extractedHue ?: deterministicHue("$resolvedTitle::$resolvedArtist")
        ParsedAudioMetadata(
            title = resolvedTitle,
            artist = resolvedArtist,
            album = album.orEmpty(),
            durationMs = durationMs,
            artworkPath = artworkPath,
            hue = finalHue,
            genre = genre.orEmpty(),
            year = year.orEmpty()
        )
    }

    fun deleteSongFiles(song: SongEntity) {
        runCatching { File(song.filePath).takeIf { it.exists() }?.delete() }
        song.artworkPath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
    }

    fun deleteAllLocalFiles() {
        runCatching { audioDir.listFiles()?.forEach { it.delete() } }
        runCatching { artworkDir.listFiles()?.forEach { it.delete() } }
        runCatching { tempAudioDir.listFiles()?.forEach { it.delete() } }
    }

    fun computeStorageBytes(): Long {
        val audioBytes = audioDir.listFiles()?.sumOf { it.length() } ?: 0L
        val artBytes = artworkDir.listFiles()?.sumOf { it.length() } ?: 0L
        return audioBytes + artBytes
    }

    suspend fun saveArtworkFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            if (rawBytes.isEmpty()) return@withContext null
            val rawDecoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext null
            val trimmed = ArtworkFramingEngine.trimLetterboxAndPillarbox(rawDecoded)
            if (trimmed !== rawDecoded) rawDecoded.recycle()
            val maxDim = 1024
            val scaled = if (trimmed.width > maxDim || trimmed.height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(trimmed.width, trimmed.height).toFloat()
                Bitmap.createScaledBitmap(
                    trimmed,
                    (trimmed.width * scale).toInt().coerceAtLeast(1),
                    (trimmed.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== trimmed) trimmed.recycle() }
            } else {
                trimmed
            }
            val dest = File(artworkDir, "cover_${UUID.randomUUID()}.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            scaled.recycle()
            dest.absolutePath
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    companion object {
        fun cleanFilenameToTitle(filename: String): String {
            return filename
                .substringBeforeLast('.')
                .replace('_', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Untitled Track" }
        }

        fun deterministicHue(seed: String): Float {
            val hash = abs(seed.hashCode())
            return (hash % 360).toFloat()
        }

        /**
         * Samples downscaled embedded album artwork to derive an accent hue for cover-color theming.
         */
        fun extractDominantHue(bytes: ByteArray): Float? {
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            val bitmap: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                ?: return null
            return try {
                val hsv = FloatArray(3)
                var weightedX = 0.0
                var weightedY = 0.0
                var totalWeight = 0.0
                val stepX = (bitmap.width / 12).coerceAtLeast(1)
                val stepY = (bitmap.height / 12).coerceAtLeast(1)

                var x = 0
                while (x < bitmap.width) {
                    var y = 0
                    while (y < bitmap.height) {
                        val pixel = bitmap.getPixel(x, y)
                        Color.colorToHSV(pixel, hsv)
                        val sat = hsv[1]
                        val value = hsv[2]
                        if (sat > 0.18f && value > 0.15f && value < 0.95f) {
                            val weight = (sat * value).toDouble()
                            val rad = Math.toRadians(hsv[0].toDouble())
                            weightedX += kotlin.math.cos(rad) * weight
                            weightedY += kotlin.math.sin(rad) * weight
                            totalWeight += weight
                        }
                        y += stepY
                    }
                    x += stepX
                }
                if (totalWeight > 0.0) {
                    var angle = Math.toDegrees(kotlin.math.atan2(weightedY, weightedX)).toFloat()
                    if (angle < 0f) angle += 360f
                    angle
                } else {
                    null
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
