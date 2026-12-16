package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TewwDao {
    @Query("SELECT * FROM songs ORDER BY createdAt DESC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isLiked = 1 ORDER BY createdAt DESC")
    fun observeLikedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 25")
    fun observeRecentlyPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getSongById(id: Long): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSong(song: SongEntity): Long

    @Query("UPDATE songs SET isLiked = :isLiked WHERE id = :songId")
    suspend fun updateSongLiked(songId: Long, isLiked: Boolean)

    @Query("UPDATE songs SET lastPlayedAt = :playedAt, playCount = playCount + 1 WHERE id = :songId")
    suspend fun markSongPlayed(songId: Long, playedAt: Long)

    @Query("UPDATE songs SET title = :title, artist = :artist, album = :album WHERE id = :songId")
    suspend fun updateSongMetadata(songId: Long, title: String, artist: String, album: String)

    @Query(
        "UPDATE songs SET title = :title, artist = :artist, album = :album, " +
            "year = :year, genre = :genre, artworkPath = :artworkPath WHERE id = :songId"
    )
    suspend fun updateSongFullTags(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        year: String,
        genre: String,
        artworkPath: String?
    )

    @Query("UPDATE songs SET lyricsText = :lyrics WHERE id = :songId")
    suspend fun updateSongLyrics(songId: Long, lyrics: String?)

    @Query("UPDATE songs SET bpm = :bpm WHERE id = :songId")
    suspend fun updateSongBpm(songId: Long, bpm: Int)

    @Query("UPDATE songs SET isLiked = 0")
    suspend fun clearAllLikes()

    @Query("DELETE FROM songs WHERE id = :songId")
    suspend fun deleteSongById(songId: Long)

    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE name = :name LIMIT 1")
    suspend fun findPlaylistByName(name: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: Long)

    @Query("SELECT * FROM playlist_items ORDER BY addedAt DESC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity): Long

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    suspend fun deletePlaylistItemById(itemId: Long)

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun countSongInPlaylist(playlistId: Long, songId: Long): Int

    @Query("DELETE FROM songs")
    suspend fun deleteAllSongs()

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()

    // Download Manager records
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadRecordEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getDownloadById(id: Long): DownloadRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(record: DownloadRecordEntity): Long

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total, status = :status WHERE id = :id")
    suspend fun updateDownloadProgress(id: Long, downloaded: Long, total: Long, status: String)

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, finalFilePath = :finalPath, downloadedBytes = :downloaded, totalBytes = :total WHERE id = :id")
    suspend fun updateDownloadResult(
        id: Long,
        status: String,
        errorMessage: String?,
        finalPath: String?,
        downloaded: Long,
        total: Long
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: Long)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELED')")
    suspend fun clearFinishedDownloads()
}
