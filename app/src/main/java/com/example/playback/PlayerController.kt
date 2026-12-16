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
import android.os.Bundle
import com.example.data.local.SongEntity
import com.example.widget.TewwPlayerWidgetProvider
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
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null
)

class PlayerController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTrackStarted: (Long) -> Unit = {},
    private val onAutoTrackChanged: () -> Unit = {}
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
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                onAutoTrackChanged()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            _state.update {
                it.copy(
                    playbackSpeed = playbackParameters.speed,
                    playbackPitch = playbackParameters.pitch
                )
            }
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
            val selected = songs[safeIndex]
            _state.update {
                it.copy(
                    queue = songs,
                    currentIndex = safeIndex,
                    currentSong = selected,
                    durationMs = selected.durationMs,
                    positionMs = 0L,
                    errorMessage = null
                )
            }
            if (selected.id > 0L) onTrackStarted(selected.id)
            return
        }
        playQueueInternal(ctrl, songs, safeIndex)
    }

    fun playQueueIndex(index: Int) {
        val ctrl = controller ?: return
        if (index !in activeQueue.indices) return
        ctrl.seekTo(index, 0L)
        ctrl.play()
        val selected = activeQueue[index]
        _state.update {
            it.copy(
                currentIndex = index,
                currentSong = selected,
                durationMs = selected.durationMs,
                positionMs = 0L,
                errorMessage = null
            )
        }
        if (selected.id > 0L) onTrackStarted(selected.id)
        startProgressLoop()
    }

    private fun playQueueInternal(ctrl: MediaController, songs: List<SongEntity>, startIndex: Int) {
        val mediaItems = songs.map { it.toMediaItem() }
        ctrl.setMediaItems(mediaItems, startIndex, 0L)
        ctrl.prepare()
        ctrl.play()
        val selected = songs[startIndex]
        _state.update {
            it.copy(
                queue = songs,
                currentIndex = startIndex,
                currentSong = selected,
                durationMs = selected.durationMs,
                positionMs = 0L,
                errorMessage = null
            )
        }
        if (selected.id > 0L) onTrackStarted(selected.id)
        startProgressLoop()
    }

    fun appendToQueue(newSongs: List<SongEntity>) {
        if (newSongs.isEmpty()) return
        val existingIds = activeQueue.mapTo(mutableSetOf()) { it.id }
        val uniqueAdditions = newSongs.filter { it.id !in existingIds || it.id <= 0L }
        if (uniqueAdditions.isEmpty()) return

        activeQueue = activeQueue + uniqueAdditions
        val ctrl = controller
        if (ctrl != null) {
            ctrl.addMediaItems(uniqueAdditions.map { it.toMediaItem() })
        }
        _state.update { it.copy(queue = activeQueue) }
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

    fun pause() {
        controller?.pause()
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

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        val currentPitch = _state.value.playbackPitch
        controller?.setPlaybackParameters(
            androidx.media3.common.PlaybackParameters(clamped, currentPitch)
        )
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.25f)
        val currentSpeed = _state.value.playbackSpeed
        controller?.setPlaybackParameters(
            androidx.media3.common.PlaybackParameters(currentSpeed, clamped)
        )
        _state.update { it.copy(playbackPitch = clamped) }
    }

    fun setVolume(volume: Float) {
        controller?.volume = volume.coerceIn(0f, 1f)
    }

    fun refreshSongMetadata(updatedSongs: List<SongEntity>) {
        if (activeQueue.isEmpty()) return
        val map = updatedSongs.associateBy { it.id }
        val refreshedQueue = activeQueue.mapNotNull { existing ->
            if (existing.id <= 0L) existing else map[existing.id]
        }
        activeQueue = refreshedQueue
        val currentId = _state.value.currentSong?.id
        val updatedCurrent = if (currentId == null || currentId <= 0L) {
            _state.value.currentSong
        } else {
            map[currentId]
        }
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
                playbackSpeed = ctrl.playbackParameters.speed,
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
            val prevId = _state.value.currentSong?.id
            _state.update {
                it.copy(
                    currentSong = matched,
                    currentIndex = index,
                    durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: matched.durationMs,
                    positionMs = ctrl.currentPosition.coerceAtLeast(0L)
                )
            }
            if (matched.id > 0L && matched.id != prevId) {
                onTrackStarted(matched.id)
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
        val extras = Bundle().apply {
            artworkPath?.let { putString(PlaybackService.EXTRA_ARTWORK_PATH, it) }
        }
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album.ifBlank { "TEWW Music" })
            .setExtras(extras)

        artworkPath?.let { path ->
            if (path.startsWith("http://", ignoreCase = true) ||
                path.startsWith("https://", ignoreCase = true)
            ) {
                metaBuilder.setArtworkUri(Uri.parse(path))
            } else {
                val file = File(path)
                if (file.exists()) {
                    runCatching { file.readBytes() }.onSuccess { bytes ->
                        metaBuilder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    }
                }
            }
        }

        val mediaUri = if (filePath.startsWith("http://", ignoreCase = true) ||
            filePath.startsWith("https://", ignoreCase = true)
        ) {
            Uri.parse(filePath)
        } else {
            Uri.fromFile(File(filePath))
        }

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(mediaUri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }
}
