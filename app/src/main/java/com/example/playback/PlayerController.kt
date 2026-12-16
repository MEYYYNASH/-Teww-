package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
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
    private var pendingQueue: Triple<List<SongEntity>, Int, Long>? = null
    private var pendingPlayWhenReady: Boolean = true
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
                PlaybackControlBridge.clearAbLoop()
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
                    pendingQueue?.let { (songs, index, posMs) ->
                        val shouldPlay = pendingPlayWhenReady
                        pendingQueue = null
                        pendingPlayWhenReady = true
                        playQueueInternal(mediaController, songs, index, posMs, autoPlay = shouldPlay)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun playQueue(songs: List<SongEntity>, startIndex: Int, startPositionMs: Long = 0L) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        activeQueue = songs
        PlaybackControlBridge.clearAbLoop()
        val ctrl = controller
        if (ctrl == null) {
            pendingQueue = Triple(songs, safeIndex, startPositionMs.coerceAtLeast(0L))
            pendingPlayWhenReady = true
            connect()
            val selected = songs[safeIndex]
            _state.update {
                it.copy(
                    queue = songs,
                    currentIndex = safeIndex,
                    currentSong = selected,
                    durationMs = selected.durationMs,
                    positionMs = startPositionMs.coerceAtLeast(0L),
                    errorMessage = null
                )
            }
            if (selected.id > 0L) onTrackStarted(selected.id)
            return
        }
        playQueueInternal(ctrl, songs, safeIndex, startPositionMs, autoPlay = true)
    }

    /**
     * Restores the last session queue cleanly on cold start without unexpected audible playback
     * until the user taps Play.
     */
    fun restoreQueuePaused(songs: List<SongEntity>, startIndex: Int, positionMs: Long) {
        if (songs.isEmpty() || activeQueue.isNotEmpty() || _state.value.currentSong != null) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val safePos = positionMs.coerceAtLeast(0L)
        activeQueue = songs
        val ctrl = controller
        if (ctrl == null) {
            pendingQueue = Triple(songs, safeIndex, safePos)
            pendingPlayWhenReady = false
            val selected = songs[safeIndex]
            _state.update {
                it.copy(
                    queue = songs,
                    currentIndex = safeIndex,
                    currentSong = selected,
                    durationMs = selected.durationMs,
                    positionMs = safePos,
                    isPlaying = false
                )
            }
            connect()
            return
        }
        if (ctrl.mediaItemCount == 0) {
            playQueueInternal(ctrl, songs, safeIndex, safePos, autoPlay = false)
        }
    }

    fun playQueueIndex(index: Int) {
        val ctrl = controller ?: return
        if (index !in activeQueue.indices) return
        PlaybackControlBridge.clearAbLoop()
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

    private fun playQueueInternal(
        ctrl: MediaController,
        songs: List<SongEntity>,
        startIndex: Int,
        startPosMs: Long,
        autoPlay: Boolean
    ) {
        val mediaItems = songs.map { it.toMediaItem() }
        ctrl.setMediaItems(mediaItems, startIndex, startPosMs.coerceAtLeast(0L))
        ctrl.prepare()
        if (autoPlay) {
            ctrl.play()
        } else {
            ctrl.pause()
        }
        val selected = songs[startIndex]
        _state.update {
            it.copy(
                queue = songs,
                currentIndex = startIndex,
                currentSong = selected,
                durationMs = selected.durationMs,
                positionMs = startPosMs.coerceAtLeast(0L),
                isPlaying = autoPlay,
                errorMessage = null
            )
        }
        if (autoPlay && selected.id > 0L) onTrackStarted(selected.id)
        if (autoPlay) startProgressLoop()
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

    fun playNext(song: SongEntity) {
        val ctrl = controller
        if (activeQueue.isEmpty()) {
            playQueue(listOf(song), 0)
            return
        }
        val curIdx = _state.value.currentIndex.coerceIn(0, activeQueue.lastIndex)
        val existingIdx = activeQueue.indexOfFirst { it.id == song.id && song.id > 0L }
        if (existingIdx == curIdx) return

        val insertIdx = (curIdx + 1).coerceAtMost(activeQueue.size)
        val updated = activeQueue.toMutableList()
        if (existingIdx >= 0) {
            val moved = updated.removeAt(existingIdx)
            val targetIdx = if (existingIdx < insertIdx) insertIdx - 1 else insertIdx
            updated.add(targetIdx, moved)
            activeQueue = updated
            if (ctrl != null && existingIdx < ctrl.mediaItemCount && targetIdx < ctrl.mediaItemCount) {
                ctrl.moveMediaItem(existingIdx, targetIdx)
            }
        } else {
            updated.add(insertIdx, song)
            activeQueue = updated
            ctrl?.addMediaItem(insertIdx, song.toMediaItem())
        }
        val newCurIdx = activeQueue.indexOfFirst { it.id == _state.value.currentSong?.id }.takeIf { it >= 0 } ?: curIdx
        _state.update { it.copy(queue = activeQueue, currentIndex = newCurIdx) }
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in activeQueue.indices || toIndex !in activeQueue.indices || fromIndex == toIndex) return
        val mutable = activeQueue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        activeQueue = mutable

        val ctrl = controller
        if (ctrl != null && fromIndex < ctrl.mediaItemCount && toIndex < ctrl.mediaItemCount) {
            ctrl.moveMediaItem(fromIndex, toIndex)
        }
        val currentId = _state.value.currentSong?.id
        val newCurrentIndex = if (currentId != null && currentId > 0L) {
            activeQueue.indexOfFirst { it.id == currentId }
        } else {
            ctrl?.currentMediaItemIndex ?: _state.value.currentIndex
        }
        _state.update { it.copy(queue = activeQueue, currentIndex = newCurrentIndex) }
    }

    fun removeFromQueue(index: Int) {
        if (index !in activeQueue.indices) return
        if (activeQueue.size == 1) {
            stopAndClear()
            return
        }
        val mutable = activeQueue.toMutableList()
        mutable.removeAt(index)
        activeQueue = mutable

        val ctrl = controller
        if (ctrl != null && index < ctrl.mediaItemCount) {
            ctrl.removeMediaItem(index)
        }
        val nextIdx = (ctrl?.currentMediaItemIndex ?: _state.value.currentIndex).coerceIn(0, activeQueue.lastIndex)
        val nextSong = activeQueue.getOrNull(nextIdx)
        _state.update {
            it.copy(
                queue = activeQueue,
                currentIndex = nextIdx,
                currentSong = nextSong
            )
        }
    }

    /**
     * Sorts all upcoming tracks strictly AFTER the current playing track by BPM
     * without interrupting the active track playback.
     */
    fun sortUpcomingByBpm(ascending: Boolean = true) {
        val curIdx = _state.value.currentIndex
        if (curIdx !in activeQueue.indices || curIdx >= activeQueue.lastIndex - 1) return

        val prefix = activeQueue.take(curIdx + 1)
        val upcoming = activeQueue.drop(curIdx + 1)
        val sortedUpcoming = if (ascending) {
            upcoming.sortedWith(compareBy<SongEntity> { if (it.bpm > 0) it.bpm else 110 }.thenBy { it.title })
        } else {
            upcoming.sortedWith(compareByDescending<SongEntity> { if (it.bpm > 0) it.bpm else 110 }.thenBy { it.title })
        }
        val updated = prefix + sortedUpcoming
        val ctrl = controller
        if (ctrl != null && ctrl.mediaItemCount > curIdx + 1) {
            // Re-order MediaItems in place after curIdx without stopping current playback
            for (targetOffset in sortedUpcoming.indices) {
                val targetId = sortedUpcoming[targetOffset].id.toString()
                val desiredPos = curIdx + 1 + targetOffset
                val currentPos = (desiredPos until ctrl.mediaItemCount).firstOrNull { idx ->
                    ctrl.getMediaItemAt(idx).mediaId == targetId
                } ?: continue
                if (currentPos != desiredPos) {
                    ctrl.moveMediaItem(currentPos, desiredPos)
                }
            }
        }
        activeQueue = updated
        _state.update { it.copy(queue = updated) }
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
        PlaybackControlBridge.clearAbLoop()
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
        PlaybackControlBridge.clearAbLoop()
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
        PlaybackControlBridge.updateSleepFadeMultiplier(volume)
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
        PlaybackControlBridge.clearAbLoop()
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
                PlaybackControlBridge.clearAbLoop()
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
                delay(180L)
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
