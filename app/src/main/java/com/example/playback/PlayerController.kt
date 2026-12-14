package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.SongEntity
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val currentSong: SongEntity? = null,
    val queue: List<SongEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null
)

class PlayerController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var pendingQueue: Pair<List<SongEntity>, Int>? = null
    private var activeQueue: List<SongEntity> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressLoop() else stopProgressLoop()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = controller ?: return
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: it.currentSong?.durationMs ?: 0L,
                    positionMs = ctrl.currentPosition.coerceAtLeast(0L)
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = controller ?: return
            syncCurrentTrackFromController(ctrl)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Playback error: ${error.localizedMessage ?: "Unsupported audio"}"
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mediaController ->
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    syncFromController(mediaController)
                    pendingQueue?.let { (songs, index) ->
                        pendingQueue = null
                        playQueueInternal(mediaController, songs, index)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun playQueue(songs: List<SongEntity>, startIndex: Int) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        activeQueue = songs
        val ctrl = controller
        if (ctrl == null) {
            pendingQueue = songs to safeIndex
            connect()
            _state.update {
                it.copy(
                    queue = songs,
                    currentIndex = safeIndex,
                    currentSong = songs[safeIndex],
                    durationMs = songs[safeIndex].durationMs,
                    positionMs = 0L,
                    errorMessage = null
                )
            }
            return
        }
        playQueueInternal(ctrl, songs, safeIndex)
    }

    private fun playQueueInternal(ctrl: MediaController, songs: List<SongEntity>, startIndex: Int) {
        val mediaItems = songs.map { it.toMediaItem() }
        ctrl.setMediaItems(mediaItems, startIndex, 0L)
        ctrl.prepare()
        ctrl.play()
        _state.update {
            it.copy(
                queue = songs,
                currentIndex = startIndex,
                currentSong = songs[startIndex],
                durationMs = songs[startIndex].durationMs,
                positionMs = 0L,
                errorMessage = null
            )
        }
        startProgressLoop()
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0L)
            }
            ctrl.play()
        }
    }

    fun next() {
        val ctrl = controller ?: return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
            ctrl.play()
        } else if (activeQueue.isNotEmpty()) {
            ctrl.seekTo(0, 0L)
            ctrl.play()
        }
    }

    fun previous() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 3_500L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
            ctrl.play()
        } else {
            ctrl.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val ctrl = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        ctrl.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = controller ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun refreshSongMetadata(updatedSongs: List<SongEntity>) {
        if (activeQueue.isEmpty()) return
        val map = updatedSongs.associateBy { it.id }
        val refreshedQueue = activeQueue.mapNotNull { existing ->
            if (existing.id == -1L) existing else map[existing.id]
        }
        activeQueue = refreshedQueue
        val currentId = _state.value.currentSong?.id
        val updatedCurrent = if (currentId == -1L) _state.value.currentSong else map[currentId]
        _state.update {
            it.copy(
                queue = refreshedQueue,
                currentSong = updatedCurrent
            )
        }
    }

    fun onSongDeleted(songId: Long) {
        if (_state.value.currentSong?.id == songId) {
            stopAndClear()
        }
    }

    fun stopAndClear() {
        controller?.stop()
        controller?.clearMediaItems()
        activeQueue = emptyList()
        stopProgressLoop()
        _state.update {
            it.copy(
                currentSong = null,
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        stopProgressLoop()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    private fun syncFromController(ctrl: MediaController) {
        syncCurrentTrackFromController(ctrl)
        _state.update {
            it.copy(
                isPlaying = ctrl.isPlaying,
                shuffleEnabled = ctrl.shuffleModeEnabled,
                repeatMode = ctrl.repeatMode,
                positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: it.currentSong?.durationMs ?: 0L
            )
        }
        if (ctrl.isPlaying) startProgressLoop()
    }

    private fun syncCurrentTrackFromController(ctrl: MediaController) {
        val index = ctrl.currentMediaItemIndex
        val matched = activeQueue.getOrNull(index)
            ?: ctrl.currentMediaItem?.mediaId?.toLongOrNull()?.let { id ->
                activeQueue.firstOrNull { it.id == id }
            }
        if (matched != null) {
            _state.update {
                it.copy(
                    currentSong = matched,
                    currentIndex = index,
                    durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: matched.durationMs,
                    positionMs = ctrl.currentPosition.coerceAtLeast(0L)
                )
            }
        }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { d -> d > 0 }
                        ?: _state.value.currentSong?.durationMs
                        ?: 0L
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun SongEntity.toMediaItem(): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album.ifBlank { "Teww Library" })

        artworkPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                runCatching { file.readBytes() }.onSuccess { bytes ->
                    metaBuilder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
        }

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.fromFile(File(filePath)))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }
}
