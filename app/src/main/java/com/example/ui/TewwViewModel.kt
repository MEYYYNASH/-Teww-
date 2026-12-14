package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AudioFileImporter
import com.example.data.LibraryRepository
import com.example.data.SettingsDataStore
import com.example.data.TewwTheme
import com.example.data.TracklistParser
import com.example.data.UserPreferences
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SongEntity
import com.example.data.local.TewwDatabase
import com.example.network.GitHubUpdateChecker
import com.example.network.LinkImportResult
import com.example.network.LinkImportService
import com.example.network.StreamingProvider
import com.example.network.UpdateCheckResult
import com.example.playback.PlaybackUiState
import com.example.playback.PlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TewwTab(val index: Int) {
    HOME(0),
    SEARCH(1),
    LIBRARY(2),
    SETTINGS(3)
}

enum class SearchSubTab { YOUTUBE, LINK }
enum class LibrarySubTab { ALL, LIKED, LISTS }

data class LinkImportUiState(
    val urlInput: String = "",
    val saveCopyToLibrary: Boolean = true,
    val isImporting: Boolean = false,
    val progress: Float = 0f,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastStreamingReference: StreamingReferenceBanner? = null
)

data class StreamingReferenceBanner(
    val title: String,
    val artist: String,
    val provider: StreamingProvider,
    val sourceUrl: String
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val result: UpdateCheckResult? = null
)

class TewwViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TewwDatabase.getInstance(application)
    private val importer = AudioFileImporter(application)
    private val repository = LibraryRepository(database.tewwDao(), importer)
    private val settingsStore = SettingsDataStore(application)
    private val linkImportService = LinkImportService(importer)
    private val updateChecker = GitHubUpdateChecker()
    private val playerController = PlayerController(application, viewModelScope)

    val preferences: StateFlow<UserPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val songs: StateFlow<List<SongEntity>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedSongs: StateFlow<List<SongEntity>> = repository.likedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlistItems: StateFlow<List<PlaylistItemEntity>> = repository.playlistItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playbackState: StateFlow<PlaybackUiState> = playerController.state

    private val _selectedTab = MutableStateFlow(TewwTab.HOME)
    val selectedTab: StateFlow<TewwTab> = _selectedTab.asStateFlow()

    private val _searchSubTab = MutableStateFlow(SearchSubTab.YOUTUBE)
    val searchSubTab: StateFlow<SearchSubTab> = _searchSubTab.asStateFlow()

    private val _librarySubTab = MutableStateFlow(LibrarySubTab.ALL)
    val librarySubTab: StateFlow<LibrarySubTab> = _librarySubTab.asStateFlow()

    private val _openPlaylistId = MutableStateFlow<Long?>(null)
    val openPlaylistId: StateFlow<Long?> = _openPlaylistId.asStateFlow()

    private val _isNowPlayingOpen = MutableStateFlow(false)
    val isNowPlayingOpen: StateFlow<Boolean> = _isNowPlayingOpen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isImportingFiles = MutableStateFlow(false)
    val isImportingFiles: StateFlow<Boolean> = _isImportingFiles.asStateFlow()

    private val _linkImportState = MutableStateFlow(LinkImportUiState())
    val linkImportState: StateFlow<LinkImportUiState> = _linkImportState.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        playerController.connect()
        refreshStorageFootprint()
        viewModelScope.launch {
            songs.collect { updated ->
                playerController.refreshSongMetadata(updated)
            }
        }
    }

    fun selectTab(tab: TewwTab) {
        _selectedTab.value = tab
        if (tab == TewwTab.SETTINGS) {
            refreshStorageFootprint()
        }
    }

    fun selectSearchSubTab(subTab: SearchSubTab) {
        _searchSubTab.value = subTab
    }

    fun selectLibrarySubTab(subTab: LibrarySubTab) {
        _librarySubTab.value = subTab
        if (subTab != LibrarySubTab.LISTS) {
            _openPlaylistId.value = null
        }
    }

    fun openPlaylist(playlistId: Long?) {
        _openPlaylistId.value = playlistId
    }

    fun openNowPlaying() {
        if (playbackState.value.currentSong != null) {
            _isNowPlayingOpen.value = true
        }
    }

    fun closeNowPlaying() {
        _isNowPlayingOpen.value = false
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun importLocalAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImportingFiles.value = true
            runCatching { repository.importLocalFiles(uris) }
                .onSuccess { imported ->
                    refreshStorageFootprint()
                    val count = imported.size
                    _snackbarMessage.value = if (count == 1) {
                        "Imported “${imported.first().title}”"
                    } else {
                        "Imported $count songs to your crate"
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Import failed: ${err.localizedMessage ?: "Unsupported file"}"
                }
            _isImportingFiles.value = false
        }
    }

    fun playSongFromList(list: List<SongEntity>, song: SongEntity, openPlayer: Boolean = false) {
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playerController.playQueue(list, index)
        if (openPlayer) {
            _isNowPlayingOpen.value = true
        }
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun nextTrack() = playerController.next()
    fun previousTrack() = playerController.previous()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun clearPlaybackError() = playerController.clearError()

    fun toggleLike(song: SongEntity) {
        if (song.id <= 0L) return
        viewModelScope.launch {
            repository.toggleLike(song)
        }
    }

    fun clearAllLikes() {
        viewModelScope.launch {
            repository.clearAllLikes()
            _snackbarMessage.value = "Cleared liked songs"
        }
    }

    fun removeSong(song: SongEntity) {
        viewModelScope.launch {
            playerController.onSongDeleted(song.id)
            if (playbackState.value.currentSong == null) {
                _isNowPlayingOpen.value = false
            }
            repository.removeSong(song)
            refreshStorageFootprint()
            _snackbarMessage.value = "Removed “${song.title}” and deleted saved file"
        }
    }

    fun importTracklistText(name: String, rawText: String): Boolean {
        val entries = TracklistParser.parse(rawText)
        if (entries.isEmpty()) {
            _snackbarMessage.value = "No songs found in that tracklist."
            return false
        }
        viewModelScope.launch {
            val id = repository.importTracklist(name, entries)
            _selectedTab.value = TewwTab.LIBRARY
            _librarySubTab.value = LibrarySubTab.LISTS
            _openPlaylistId.value = id
            _snackbarMessage.value = "Imported ${entries.size} tracks into “${name.ifBlank { "Spotify list" }}”"
        }
        return true
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if (_openPlaylistId.value == playlist.id) {
                _openPlaylistId.value = null
            }
            _snackbarMessage.value = "Removed list “${playlist.name}”"
        }
    }

    fun addSongToPlaylist(playlist: PlaylistEntity, song: SongEntity) {
        viewModelScope.launch {
            val added = repository.addSongToPlaylist(playlist.id, song.id)
            _snackbarMessage.value = if (added) {
                "Added “${song.title}” to ${playlist.name}"
            } else {
                "“${song.title}” is already in ${playlist.name}"
            }
        }
    }

    fun updateLinkInput(value: String) {
        _linkImportState.update {
            it.copy(urlInput = value, errorMessage = null, statusMessage = null)
        }
    }

    fun setSaveCopyToLibrary(enabled: Boolean) {
        _linkImportState.update { it.copy(saveCopyToLibrary = enabled) }
    }

    fun submitLinkImport() {
        val current = _linkImportState.value
        if (current.isImporting) return

        viewModelScope.launch {
            _linkImportState.update {
                it.copy(
                    isImporting = true,
                    progress = 0.08f,
                    errorMessage = null,
                    statusMessage = null,
                    lastStreamingReference = null
                )
            }

            val result = linkImportService.processLink(
                rawUrl = current.urlInput,
                saveCopyToLibrary = current.saveCopyToLibrary,
                onProgress = { progress ->
                    _linkImportState.update { it.copy(progress = progress) }
                }
            )

            when (result) {
                is LinkImportResult.DirectAudioDownloaded -> {
                    if (result.savedToLibrary) {
                        val saved = repository.saveDownloadedSong(
                            file = result.file,
                            fallbackTitle = result.fallbackTitle,
                            sourceUrl = result.sourceUrl
                        )
                        refreshStorageFootprint()
                        val updatedQueue = listOf(saved) + songs.value.filter { it.id != saved.id }
                        playerController.playQueue(updatedQueue, 0)
                        _linkImportState.update {
                            it.copy(
                                urlInput = "",
                                isImporting = false,
                                progress = 1f,
                                statusMessage = "Downloaded “${saved.title}” and added it to your library."
                            )
                        }
                    } else {
                        val meta = importer.extractMetadata(
                            file = result.file,
                            fallbackTitle = result.fallbackTitle,
                            saveArtwork = false
                        )
                        val tempSong = SongEntity(
                            id = -1L,
                            title = meta.title,
                            artist = meta.artist,
                            album = meta.album,
                            durationMs = meta.durationMs,
                            hue = meta.hue,
                            filePath = result.file.absolutePath,
                            artworkPath = null,
                            sourceUrl = result.sourceUrl
                        )
                        playerController.playQueue(listOf(tempSong), 0)
                        _linkImportState.update {
                            it.copy(
                                urlInput = "",
                                isImporting = false,
                                progress = 1f,
                                statusMessage = "Playing “${tempSong.title}” without saving a copy."
                            )
                        }
                    }
                }

                is LinkImportResult.StreamingTrackReference -> {
                    repository.addStreamingReferenceToList(
                        title = result.title,
                        artist = result.artist,
                        sourceUrl = result.sourceUrl,
                        provider = result.provider.displayName
                    )
                    _linkImportState.update {
                        it.copy(
                            urlInput = "",
                            isImporting = false,
                            progress = 1f,
                            statusMessage = "Saved “${result.title}” to Lists in Library. Import its MP3 and it matches automatically.",
                            lastStreamingReference = StreamingReferenceBanner(
                                title = result.title,
                                artist = result.artist,
                                provider = result.provider,
                                sourceUrl = result.sourceUrl
                            )
                        )
                    }
                }

                is LinkImportResult.Failure -> {
                    _linkImportState.update {
                        it.copy(
                            isImporting = false,
                            progress = 0f,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    // Visual & playback settings
    fun selectTheme(theme: TewwTheme) {
        viewModelScope.launch {
            settingsStore.setTheme(theme)
            if (preferences.value.songColorsEnabled && playbackState.value.currentSong != null) {
                settingsStore.setSongColorsEnabled(false)
            }
        }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAnimationsEnabled(enabled) }
    }

    fun setSongColorsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSongColorsEnabled(enabled) }
    }

    fun setAmbientGlowEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAmbientGlowEnabled(enabled) }
    }

    fun setGlassBlurAmount(amount: Int) {
        viewModelScope.launch { settingsStore.setGlassBlurAmount(amount) }
    }

    fun setKeepScreenAwakeInPlayer(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setKeepScreenAwakeInPlayer(enabled) }
    }

    fun dismissUpdateBanner() {
        viewModelScope.launch { settingsStore.setSeenBannerVersion(BuildConfig.VERSION_NAME) }
    }

    fun checkForUpdates() {
        if (_updateState.value.isChecking) return
        viewModelScope.launch {
            _updateState.value = UpdateUiState(isChecking = true, result = null)
            val result = updateChecker.checkForUpdates(BuildConfig.VERSION_NAME)
            _updateState.value = UpdateUiState(isChecking = false, result = result)
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun refreshStorageFootprint() {
        viewModelScope.launch {
            _storageBytes.value = repository.getStorageBytes()
        }
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }
}
