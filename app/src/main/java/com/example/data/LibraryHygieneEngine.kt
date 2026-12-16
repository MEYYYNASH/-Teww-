package com.example.data

import com.example.data.local.SongEntity
import com.example.network.NewPipeMusicEngine
import java.io.File
import kotlin.math.abs

data class DuplicateCandidate(
    val song: SongEntity,
    val keepRecommended: Boolean,
    val reasonTag: String
)

data class DuplicateGroup(
    val groupId: String,
    val displayTitle: String,
    val displayArtist: String,
    val candidates: List<DuplicateCandidate>,
    val reclaimableBytes: Long
)

/**
 * Scans the local library for redundant duplicate audio tracks and recommends
 * keeping the highest-quality / liked / largest file copy.
 */
object DuplicateScanner {

    private fun qualityRank(formatLabel: String): Int {
        return when (formatLabel.uppercase().trim()) {
            "FLAC", "ALAC", "WAV", "AIFF" -> 4
            "M4A", "AAC", "OPUS", "OGG" -> 3
            "MP3" -> 2
            else -> 1
        }
    }

    fun normalizeTrackTitle(rawTitle: String): String {
        return rawTitle
            .lowercase()
            .replace(Regex("\\((official.*?|audio|lyrics?|video|mv|hd|hq|remaster.*?)\\)"), " ")
            .replace(Regex("\\[(official.*?|audio|lyrics?|video|mv|hd|hq)\\]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun findDuplicateGroups(songs: List<SongEntity>): List<DuplicateGroup> {
        if (songs.size < 2) return emptyList()

        // Primary pass: normalized (title + artist)
        val grouped = songs.groupBy { song ->
            val cleanTitle = normalizeTrackTitle(song.title).ifBlank { song.title.lowercase().trim() }
            val cleanArtist = NewPipeMusicEngine.normalizeDuplicateKey("", song.artist)
            "$cleanTitle::$cleanArtist"
        }

        val duplicateClusters = mutableListOf<List<SongEntity>>()
        val alreadyGroupedIds = mutableSetOf<Long>()

        for ((_, cluster) in grouped) {
            if (cluster.size >= 2) {
                duplicateClusters += cluster
                cluster.forEach { alreadyGroupedIds.add(it.id) }
            }
        }

        // Secondary pass on ungrouped songs: exact clean title + duration within 2500ms
        val remaining = songs.filter { it.id !in alreadyGroupedIds }
        val byCleanTitle = remaining.groupBy {
            normalizeTrackTitle(it.title).ifBlank { it.title.lowercase().trim() }
        }
        for ((titleKey, titleGroup) in byCleanTitle) {
            if (titleKey.isBlank() || titleGroup.size < 2) continue
            val used = BooleanArray(titleGroup.size)
            for (i in titleGroup.indices) {
                if (used[i]) continue
                val anchor = titleGroup[i]
                if (anchor.durationMs <= 0L) continue
                val subCluster = mutableListOf(anchor)
                used[i] = true
                for (j in i + 1 until titleGroup.size) {
                    if (used[j]) continue
                    val other = titleGroup[j]
                    if (other.durationMs > 0L && abs(anchor.durationMs - other.durationMs) <= 2_500L) {
                        subCluster += other
                        used[j] = true
                    }
                }
                if (subCluster.size >= 2) {
                    duplicateClusters += subCluster
                }
            }
        }

        return duplicateClusters.mapIndexed { idx, rawCluster ->
            val ranked = rawCluster.sortedWith(
                compareByDescending<SongEntity> { qualityRank(it.formatLabel) }
                    .thenByDescending { it.isLiked }
                    .thenByDescending { !it.lyricsText.isNullOrBlank() }
                    .thenByDescending { it.fileSizeBytes }
                    .thenByDescending { it.playCount }
                    .thenBy { it.id }
            )
            val best = ranked.first()
            val candidates = ranked.mapIndexed { pos, item ->
                val tag = if (pos == 0) {
                    buildString {
                        append("Keep · ${item.formatLabel.uppercase()}")
                        if (item.isLiked) append(" ♥")
                    }
                } else {
                    when {
                        item.filePath == best.filePath -> "Exact Path Duplicate"
                        qualityRank(item.formatLabel) < qualityRank(best.formatLabel) ->
                            "Lower Quality (${item.formatLabel.uppercase()})"
                        item.fileSizeBytes < best.fileSizeBytes -> "Smaller Copy"
                        else -> "Extra Duplicate"
                    }
                }
                DuplicateCandidate(
                    song = item,
                    keepRecommended = pos == 0,
                    reasonTag = tag
                )
            }
            val reclaimBytes = candidates.drop(1).sumOf { it.song.fileSizeBytes.coerceAtLeast(0L) }
            DuplicateGroup(
                groupId = "dup_${best.id}_$idx",
                displayTitle = best.title,
                displayArtist = best.artist.ifBlank { "Unknown Artist" },
                candidates = candidates,
                reclaimableBytes = reclaimBytes
            )
        }.sortedByDescending { it.candidates.size }
    }
}

/**
 * Picks up to [count] compatible tracks from the user's library to extend the queue smoothly
 * when playback reaches the end of a queue with Repeat OFF and Smart Autoplay ON.
 */
object SmartAutoplayPicker {

    fun pickRecommendations(
        currentSong: SongEntity?,
        currentQueue: List<SongEntity>,
        library: List<SongEntity>,
        count: Int = 4
    ): List<SongEntity> {
        if (library.isEmpty() || count <= 0) return emptyList()
        val queuedIds = currentQueue.mapTo(mutableSetOf()) { it.id }
        val pool = library.filter { it.id > 0L && it.id !in queuedIds }
            .ifEmpty {
                library.filter { it.id > 0L && it.id != currentSong?.id }
            }
        if (pool.isEmpty()) return emptyList()

        val currentIsKhmer = currentSong?.let { ListeningStatsStore.isKhmerSong(it) } ?: false
        val currentArtist = currentSong?.artist?.trim().orEmpty()
        val currentGenre = currentSong?.genre?.trim().orEmpty()
        val currentHue = currentSong?.hue ?: 200f

        return pool.sortedWith(
            compareByDescending<SongEntity> { candidate ->
                var score = 0
                if (currentArtist.isNotEmpty() && candidate.artist.equals(currentArtist, ignoreCase = true)) {
                    score += 40
                }
                if (currentGenre.isNotEmpty() && candidate.genre.equals(currentGenre, ignoreCase = true)) {
                    score += 30
                }
                if (ListeningStatsStore.isKhmerSong(candidate) == currentIsKhmer) {
                    score += 22
                }
                val hueDiff = abs(candidate.hue - currentHue)
                if (minOf(hueDiff, 360f - hueDiff) <= 45f) {
                    score += 14
                }
                if (candidate.isLiked) score += 12
                if (candidate.playCount <= 2) score += 8
                score
            }.thenBy { it.lastPlayedAt }
        ).take(count)
    }
}

/**
 * Identifies library song records whose underlying local audio file was moved or deleted from storage.
 */
object MissingFileScanner {

    fun findMissingFiles(songs: List<SongEntity>): List<SongEntity> {
        return songs.filter { song ->
            val path = song.filePath.trim()
            song.id > 0L &&
                path.isNotEmpty() &&
                !path.startsWith("http://", ignoreCase = true) &&
                !path.startsWith("https://", ignoreCase = true) &&
                !path.startsWith("content://", ignoreCase = true) &&
                !File(path).exists()
        }
    }
}
