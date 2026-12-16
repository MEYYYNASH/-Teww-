package com.example.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

data class AudioVerificationResult(
    val isValid: Boolean,
    val durationMs: Long,
    val mimeType: String?
)

/**
 * Zero-permission scoped storage audio exporter (Android 10+ MediaStore.Audio)
 * saving completed tracks to `Music/TEWW Music/` with verified duration & MIME type.
 */
object MediaStoreAudioSaver {

    fun verifyAudioFile(file: File): AudioVerificationResult {
        if (!file.exists() || file.length() < 1024L) {
            return AudioVerificationResult(isValid = false, durationMs = 0L, mimeType = null)
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            val valid = durationMs > 0L || hasAudio == "yes" || mime?.startsWith("audio/") == true
            AudioVerificationResult(isValid = valid, durationMs = durationMs, mimeType = mime)
        } catch (_: Exception) {
            // Container may still be playable by ExoPlayer even if platform MMR misses Opus-in-WebM
            AudioVerificationResult(isValid = file.length() > 8 * 1024L, durationMs = 0L, mimeType = null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Copies a verified audio file into the phone's public `Music/TEWW Music/` folder via
     * Android `MediaStore.Audio` (Android 10+ scoped storage — zero broad storage permissions).
     */
    suspend fun saveToPublicMusicFolder(
        context: Context,
        sourceFile: File,
        title: String,
        artist: String,
        album: String = "TEWW Music",
        durationMs: Long = 0L,
        mimeType: String? = null
    ): Uri? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
        if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null

        val ext = sourceFile.extension.lowercase().ifBlank { "m4a" }
        val resolvedMime = mimeType?.takeIf { it.startsWith("audio/") } ?: mimeForExtension(ext)
        val safeBase = sanitizeFilename("$artist - $title")
        val displayName = "$safeBase.$ext"

        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, resolvedMime)
            put(MediaStore.Audio.Media.TITLE, title.ifBlank { safeBase })
            put(MediaStore.Audio.Media.ARTIST, artist.ifBlank { "Unknown Artist" })
            put(MediaStore.Audio.Media.ALBUM, album.ifBlank { "TEWW Music" })
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            if (durationMs > 0L) {
                put(MediaStore.Audio.Media.DURATION, durationMs)
            }
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/TEWW Music")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val insertedUri = runCatching { resolver.insert(collection, values) }.getOrNull()
            ?: return@withContext null

        try {
            resolver.openOutputStream(insertedUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: error("Failed to open MediaStore output stream")

            val publishValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)
            insertedUri
        } catch (_: Exception) {
            runCatching { resolver.delete(insertedUri, null, null) }
            null
        }
    }

    fun mimeForExtension(ext: String): String = when (ext.lowercase()) {
        "m4a", "aac", "mp4" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        "webm" -> "audio/webm"
        else -> "audio/mpeg"
    }

    fun sanitizeFilename(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .take(80)
        return cleaned.ifBlank { "TEWW_Track_${System.currentTimeMillis()}" }
    }
}
