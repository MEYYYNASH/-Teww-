package com.example.data

import android.net.Uri
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SongEntity
import com.example.data.local.TewwDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class LibraryRepository(
    val dao: TewwDao,
    val importer: AudioFileImporter
) {
    val allSongs: Flow<List<SongEntity>> = dao.observeAllSongs()
    val likedSongs: Flow<List<SongEntity>> = dao.observeLikedSongs()
    val recentlyPlayed: Flow<List<SongEntity>> = dao.observeRecentlyPlayed()
    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val playlistItems: Flow<List<PlaylistItemEntity>> = dao.observeAllPlaylistItems()
    val downloads: Flow<List<DownloadRecordEntity>> = dao.observeDownloads()

    suspend fun importLocalFiles(uris: List<Uri>): List<SongEntity> {
        val imported = mutableListOf<SongEntity>()
        for (uri in uris) {
            runCatching {
                val entity = importer.importFromUri(uri)
                val id = dao.insertSong(entity)
                imported.add(entity.copy(id = id))
            }
        }
        return imported
    }

    suspend fun scanAndImportFolder(treeUri: Uri): List<SongEntity> {
        val audioUris = importer.scanFolderTreeForAudioUris(treeUri)
        if (audioUris.isEmpty()) return emptyList()
        return importLocalFiles(audioUris)
    }

    suspend fun saveDownloadedSong(
        file: File,
        fallbackTitle: String,
        sourceUrl: String,
        fallbackArtist: String = "Imported",
        fallbackArtworkPath: String? = null,
        verifiedDurationMs: Long = 0L
    ): SongEntity {
        val meta = importer.extractMetadata(
            file = file,
            fallbackTitle = fallbackTitle,
            fallbackArtist = fallbackArtist,
            saveArtwork = true
        )
        val resolvedArt = meta.artworkPath ?: fallbackArtworkPath
        val ext = file.extension.uppercase().ifBlank { "M4A" }
        val resolvedDuration = if (meta.durationMs > 0L) meta.durationMs else verifiedDurationMs
        val estimatedBpm = estimateTrackBpm(meta.title, meta.genre, resolvedDuration)
        val entity = SongEntity(
            title = meta.title,
            artist = meta.artist,
            album = meta.album,
            durationMs = resolvedDuration,
            hue = meta.hue,
            filePath = file.absolutePath,
            artworkPath = resolvedArt,
            sourceUrl = sourceUrl,
            fileSizeBytes = file.length(),
            formatLabel = ext,
            genre = meta.genre,
            bpm = estimatedBpm
        )
        val id = dao.insertSong(entity)
        return entity.copy(id = id)
    }

    suspend fun toggleLike(song: SongEntity) {
        dao.updateSongLiked(song.id, !song.isLiked)
    }

    suspend fun markSongPlayed(songId: Long) {
        if (songId > 0L) {
            dao.markSongPlayed(songId, System.currentTimeMillis())
        }
    }

    suspend fun updateSongMetadata(songId: Long, title: String, artist: String, album: String) {
        val cleanTitle = title.trim().ifBlank { "Untitled Track" }
        val cleanArtist = artist.trim().ifBlank { "Unknown Artist" }
        dao.updateSongMetadata(songId, cleanTitle, cleanArtist, album.trim())
    }

    suspend fun updateSongFullTags(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        year: String,
        genre: String,
        artworkPath: String?
    ) {
        val cleanTitle = title.trim().ifBlank { "Untitled Track" }
        val cleanArtist = artist.trim().ifBlank { "Unknown Artist" }
        dao.updateSongFullTags(
            songId = songId,
            title = cleanTitle,
            artist = cleanArtist,
            album = album.trim(),
            year = year.trim().take(12),
            genre = genre.trim().take(48),
            artworkPath = artworkPath?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    suspend fun saveCustomArtworkFromUri(uri: Uri): String? {
        return importer.saveArtworkFromUri(uri)
    }

    suspend fun updateSongLyrics(songId: Long, lyrics: String?) {
        val cleaned = lyrics?.trim()?.takeIf { it.isNotEmpty() }
        dao.updateSongLyrics(songId, cleaned)
    }

    suspend fun updateSongBpm(songId: Long, bpm: Int) {
        if (songId > 0L) {
            dao.updateSongBpm(songId, bpm.coerceIn(40, 240))
        }
    }

    companion object {
        fun estimateTrackBpm(title: String, genre: String, durationMs: Long): Int {
            val combined = "$title $genre".lowercase()
            val explicitMatch = Regex("\\b([6-9][0-9]|1[0-9]{2})\\s*bpm\\b").find(combined)
            explicitMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
                return it.coerceIn(55, 200)
            }
            val seed = (combined.hashCode() and 0x7fffffff) % 15
            return when {
                combined.contains("super slowed") -> 68 + seed / 2
                combined.contains("slowed") || combined.contains("lofi") || combined.contains("ballad") ->
                    74 + seed
                combined.contains("acoustic") || combined.contains("chill") || combined.contains("ambient") ->
                    82 + seed
                combined.contains("nightcore") || combined.contains("speed up") || combined.contains("sped up") ->
                    142 + seed
                combined.contains("edm") || combined.contains("dance") || combined.contains("house") ||
                    combined.contains("techno") || combined.contains("phonk") || combined.contains("remix") ->
                    124 + seed
                combined.contains("hip hop") || combined.contains("rap") || combined.contains("trap") ->
                    92 + seed
                combined.contains("pop") || combined.contains("rock") -> 112 + seed
                durationMs > 300_000L -> 86 + seed
                else -> 98 + (seed * 2)
            }.coerceIn(60, 175)
        }
    }

    suspend fun removeSong(song: SongEntity) = withContext(Dispatchers.IO) {
        dao.deleteSongById(song.id)
        importer.deleteSongFiles(song)
    }

    suspend fun clearLibrary() = withContext(Dispatchers.IO) {
        dao.deleteAllSongs()
        dao.deleteAllPlaylists()
        dao.clearFinishedDownloads()
        importer.deleteAllLocalFiles()
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "List name cannot be empty" }
        return dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun importTracklist(name: String, entries: List<ParsedTrackEntry>): Long {
        val listName = name.trim().ifBlank { "Imported list" }
        val playlistId = dao.insertPlaylist(PlaylistEntity(name = listName))
        for (entry in entries) {
            dao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = playlistId,
                    songId = null,
                    refTitle = entry.title,
                    refArtist = entry.artist.ifBlank { "Unknown artist" },
                    refProvider = "Tracklist",
                    refHue = AudioFileImporter.deterministicHue("${entry.title}::${entry.artist}")
                )
            )
        }
        return playlistId
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long): Boolean {
        if (dao.countSongInPlaylist(playlistId, songId) > 0) return false
        dao.insertPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                songId = songId
            )
        )
        return true
    }

    suspend fun addStreamingReferenceToList(
        title: String,
        artist: String,
        sourceUrl: String,
        provider: String,
        targetPlaylistId: Long? = null,
        targetPlaylistName: String = "Saved Links"
    ): Long {
        val playlistId = targetPlaylistId
            ?: dao.findPlaylistByName(targetPlaylistName)?.id
            ?: dao.insertPlaylist(PlaylistEntity(name = targetPlaylistName))
        val hue = AudioFileImporter.deterministicHue("$title::$artist::$provider")
        return dao.insertPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                songId = null,
                refTitle = title,
                refArtist = artist,
                refSourceUrl = sourceUrl,
                refProvider = provider,
                refHue = hue
            )
        )
    }

    suspend fun clearFinishedDownloads() {
        dao.clearFinishedDownloads()
    }

    suspend fun getStorageBytes(): Long = withContext(Dispatchers.IO) {
        importer.computeStorageBytes()
    }
}
