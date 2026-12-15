package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AudioFileImporter
import com.example.data.EqSettings
import com.example.data.LibraryRepository
import com.example.data.SelfHostedServerType
import com.example.data.SettingsDataStore
import com.example.data.TracklistParser
import com.example.data.UserPreferences
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SongEntity
import com.example.data.local.TewwDatabase
import com.example.network.ApkDownloadState
import com.example.network.ApkUpdateDownloader
import com.example.network.DownloadManagerEngine
import com.example.network.GitHubReleaseItem
import com.example.network.GitHubUpdateChecker
import com.example.network.LinkImportService
import com.example.network.LinkInspectResult
import com.example.network.OpenCatalogProvider
import com.example.network.OpenCatalogResult
import com.example.network.OpenCatalogTrack
import com.example.network.OpenMusicCatalogService
import com.example.network.ReleasesListResult
import com.example.network.ResolvedLinkPreview
import com.example.network.SelfHostedServerClient
import com.example.network.ServerAlbum
import com.example.network.ServerLibrarySnapshot
import com.example.network.ServerResult
import com.example.network.ServerTrack
import com.example.playback.EqHardwareInfo
import com.example.playback.PlaybackUiState
import com.example.playback.PlayerController
import com.example.playback.TewwAudioEffectsEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TewwTab(val index: Int) {
    HOME(0),
    DISCOVER(1), // Dedicated YouTube Hub
    SEARCH(2),
    LIBRARY(3),
    PROFILE(4)
}

enum class ProfileSubScreen {
    NONE,
    RELEASES,
    DOWNLOADS,
    SELF_HOSTED
}

enum class SearchSubTab { OPEN_MUSIC, LINK, YOUTUBE }
enum class LibrarySubTab { ALL, LIKED, RECENT, LISTS }

data class OpenCatalogUiState(
    val provider: OpenCatalogProvider = OpenCatalogProvider.AUDIUS,
    val selectedGenre: String = "All",
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val tracks: List<OpenCatalogTrack> = emptyList(),
    val errorMessage: String? = null
)

enum class LibrarySortOrder(val label: String) {
    NEWEST("Newest"),
    TITLE("Title"),
    ARTIST("Artist"),
    RECENT("Recent"),
    DURATION("Duration")
}

data class YouTubeActiveVideo(
    val videoId: String,
    val title: String,
    val artist: String,
    val sourceUrl: String
)

data class YouTubeHubUiState(
    val query: String = "",
    val isResolvingLink: Boolean = false,
    val activeVideo: YouTubeActiveVideo? = null
)

data class LinkImportUiState(
    val urlInput: String = "",
    val isInspecting: Boolean = false,
    val preview: ResolvedLinkPreview? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class ReleasesUiState(
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val releases: List<GitHubReleaseItem> = emptyList(),
    val errorMessage: String? = null
)

data class SelfHostedUiState(
    val isConnecting: Boolean = false,
    val isLoadingAlbum: Boolean = false,
    val snapshot: ServerLibrarySnapshot? = null,
    val openAlbum: ServerAlbum? = null,
    val openAlbumTracks: List<ServerTrack> = emptyList(),
    val errorMessage: String? = null
)

class TewwViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TewwDatabase.getInstance(application)
    private val importer = AudioFileImporter(application)
    private val repository = LibraryRepository(database.tewwDao(), importer)
    private val settingsStore = SettingsDataStore(application)
    private val linkImportService = LinkImportService()
    private val openCatalogService = OpenMusicCatalogService()
    private val downloadEngine = DownloadManagerEngine(repository, viewModelScope)
    private val selfHostedClient = SelfHostedServerClient()
    private val updateChecker = GitHubUpdateChecker()
    private val apkUpdateDownloader = ApkUpdateDownloader(application, viewModelScope)
    private val playerController = PlayerController(
        context = application,
        scope = viewModelScope,
        onTrackStarted = { songId ->
            viewModelScope.launch { repository.markSongPlayed(songId) }
        }
    )

    val preferences: StateFlow<UserPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val songs: StateFlow<List<SongEntity>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedSongs: StateFlow<List<SongEntity>> = repository.likedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlistItems: StateFlow<List<PlaylistItemEntity>> = repository.playlistItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloads: StateFlow<List<DownloadRecordEntity>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playbackState: StateFlow<PlaybackUiState> = playerController.state
    val apkDownloadStates: StateFlow<Map<String, ApkDownloadState>> = apkUpdateDownloader.states
    val eqHardwareInfo: StateFlow<EqHardwareInfo> = TewwAudioEffectsEngine.hardwareInfo

    private val _selectedTab = MutableStateFlow(TewwTab.HOME)
    val selectedTab: StateFlow<TewwTab> = _selectedTab.asStateFlow()

    private val _profileSubScreen = MutableStateFlow(ProfileSubScreen.NONE)
    val profileSubScreen: StateFlow<ProfileSubScreen> = _profileSubScreen.asStateFlow()

    private val _searchSubTab = MutableStateFlow(SearchSubTab.OPEN_MUSIC)
    val searchSubTab: StateFlow<SearchSubTab> = _searchSubTab.asStateFlow()

    private val _openCatalogState = MutableStateFlow(OpenCatalogUiState())
    val openCatalogState: StateFlow<OpenCatalogUiState> = _openCatalogState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _librarySubTab = MutableStateFlow(LibrarySubTab.ALL)
    val librarySubTab: StateFlow<LibrarySubTab> = _librarySubTab.asStateFlow()

    private val _librarySearchQuery = MutableStateFlow("")
    val librarySearchQuery: StateFlow<String> = _librarySearchQuery.asStateFlow()

    private val _librarySortOrder = MutableStateFlow(LibrarySortOrder.NEWEST)
    val librarySortOrder: StateFlow<LibrarySortOrder> = _librarySortOrder.asStateFlow()

    private val _openPlaylistId = MutableStateFlow<Long?>(null)
    val openPlaylistId: StateFlow<Long?> = _openPlaylistId.asStateFlow()

    private val _isNowPlayingOpen = MutableStateFlow(false)
    val isNowPlayingOpen: StateFlow<Boolean> = _isNowPlayingOpen.asStateFlow()

    private val _youtubeState = MutableStateFlow(YouTubeHubUiState())
    val youtubeState: StateFlow<YouTubeHubUiState> = _youtubeState.asStateFlow()

    private val _isImportingFiles = MutableStateFlow(false)
    val isImportingFiles: StateFlow<Boolean> = _isImportingFiles.asStateFlow()

    private val _linkImportState = MutableStateFlow(LinkImportUiState())
    val linkImportState: StateFlow<LinkImportUiState> = _linkImportState.asStateFlow()

    private val _releasesState = MutableStateFlow(ReleasesUiState())
    val releasesState: StateFlow<ReleasesUiState> = _releasesState.asStateFlow()

    private val _selfHostedState = MutableStateFlow(SelfHostedUiState())
    val selfHostedState: StateFlow<SelfHostedUiState> = _selfHostedState.asStateFlow()

    private val _sleepTimerSeconds = MutableStateFlow<Int?>(null)
    val sleepTimerSeconds: StateFlow<Int?> = _sleepTimerSeconds.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var sleepTimerJob: Job? = null

    init {
        playerController.connect()
        refreshStorageFootprint()
        loadReleases(force = false)
        viewModelScope.launch {
            songs.collect { updated ->
                playerController.refreshSongMetadata(updated)
            }
        }
    }

    // ---- Navigation ----

    fun selectTab(tab: TewwTab) {
        _selectedTab.value = tab
        if (tab != TewwTab.PROFILE) {
            _profileSubScreen.value = ProfileSubScreen.NONE
        }
        if (tab == TewwTab.SEARCH && _searchSubTab.value == SearchSubTab.OPEN_MUSIC && !_openCatalogState.value.hasLoadedOnce) {
            loadOpenCatalog(force = false)
        }
        if (tab == TewwTab.PROFILE) {
            refreshStorageFootprint()
            if (!_releasesState.value.hasLoadedOnce) {
                loadReleases(force = false)
            }
        }
    }

    fun openProfileSubScreen(subScreen: ProfileSubScreen) {
        _selectedTab.value = TewwTab.PROFILE
        _profileSubScreen.value = subScreen
        when (subScreen) {
            ProfileSubScreen.RELEASES -> loadReleases(force = !_releasesState.value.hasLoadedOnce)
            ProfileSubScreen.DOWNLOADS -> refreshStorageFootprint()
            ProfileSubScreen.SELF_HOSTED -> {
                val prefs = preferences.value
                if (_selfHostedState.value.snapshot == null &&
                    prefs.serverType != SelfHostedServerType.NONE &&
                    prefs.serverUrl.isNotBlank()
                ) {
                    connectSelfHostedServer(prefs.serverType, prefs.serverUrl, prefs.serverUsername, prefs.serverSecret)
                }
            }
            ProfileSubScreen.NONE -> refreshStorageFootprint()
        }
    }

    fun selectSearchSubTab(subTab: SearchSubTab) {
        _searchSubTab.value = subTab
        if (subTab == SearchSubTab.OPEN_MUSIC && !_openCatalogState.value.hasLoadedOnce) {
            loadOpenCatalog(force = false)
        }
    }

    fun selectOpenCatalogProvider(provider: OpenCatalogProvider) {
        if (_openCatalogState.value.provider == provider && _openCatalogState.value.hasLoadedOnce) return
        _openCatalogState.update { it.copy(provider = provider) }
        loadOpenCatalog(force = true)
    }

    fun selectOpenCatalogGenre(genre: String) {
        _openCatalogState.update { it.copy(selectedGenre = genre) }
        _searchQuery.value = ""
        loadOpenCatalog(force = true)
    }

    fun searchOpenCatalog() {
        loadOpenCatalog(force = true)
    }

    private fun loadOpenCatalog(force: Boolean) {
        val current = _openCatalogState.value
        if (current.isLoading) return
        if (!force && current.hasLoadedOnce) return
        val q = _searchQuery.value.trim()
        viewModelScope.launch {
            _openCatalogState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = if (q.isNotEmpty()) {
                openCatalogService.searchTracks(current.provider, q)
            } else {
                openCatalogService.fetchTrending(current.provider, current.selectedGenre)
            }
            when (result) {
                is OpenCatalogResult.Success -> _openCatalogState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        tracks = result.tracks,
                        errorMessage = null
                    )
                }
                is OpenCatalogResult.Error -> _openCatalogState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    fun streamOpenCatalogTrack(list: List<OpenCatalogTrack>, track: OpenCatalogTrack) {
        val queue = list.mapIndexed { idx, item ->
            SongEntity(
                id = -(idx + 500L),
                title = item.title,
                artist = item.artist,
                album = item.provider.label,
                durationMs = item.durationMs,
                hue = item.hue,
                filePath = item.streamUrl,
                artworkPath = item.artworkUrl,
                sourceUrl = item.streamUrl,
                formatLabel = item.formatLabel
            )
        }
        val startIndex = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playerController.playQueue(queue, startIndex)
        _isNowPlayingOpen.value = true
    }

    fun downloadOpenCatalogTrack(track: OpenCatalogTrack) {
        _snackbarMessage.value = "Downloading \"${track.title}\" to offline library..."
        downloadEngine.enqueueDownload(
            title = track.title,
            artist = track.artist,
            sourceUrl = track.downloadUrl,
            artworkUrl = track.artworkUrl,
            qualityLabel = track.formatLabel,
            onCompleted = { saved ->
                refreshStorageFootprint()
                _snackbarMessage.value = "Downloaded \"${saved.title}\" — ready offline"
            },
            onError = { err ->
                _snackbarMessage.value = "Download failed: $err"
            }
        )
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openSearchLinkTab() {
        _searchSubTab.value = SearchSubTab.LINK
        _selectedTab.value = TewwTab.SEARCH
    }

    fun selectLibrarySubTab(subTab: LibrarySubTab) {
        _librarySubTab.value = subTab
        if (subTab != LibrarySubTab.LISTS) {
            _openPlaylistId.value = null
        }
    }

    fun updateLibrarySearchQuery(query: String) {
        _librarySearchQuery.value = query
    }

    fun selectLibrarySortOrder(order: LibrarySortOrder) {
        _librarySortOrder.value = order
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

    // ---- YouTube Hub & Official In-App Embed Player ----

    fun updateYouTubeQuery(query: String) {
        _youtubeState.update { it.copy(query = query) }
    }

    fun openYouTubeVideoInApp(videoId: String, title: String, artist: String, sourceUrl: String) {
        playerController.pause()
        _youtubeState.update {
            it.copy(
                activeVideo = YouTubeActiveVideo(
                    videoId = videoId,
                    title = title,
                    artist = artist,
                    sourceUrl = sourceUrl
                )
            )
        }
        _selectedTab.value = TewwTab.DISCOVER
    }

    fun resolveAndPlayYouTubeLink(rawUrl: String, onFallbackSearch: (String) -> Unit) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return
        val directId = LinkImportService.extractYouTubeVideoId(trimmed)
        if (directId == null) {
            onFallbackSearch(trimmed)
            return
        }
        viewModelScope.launch {
            _youtubeState.update { it.copy(isResolvingLink = true) }
            when (val res = linkImportService.inspectLink(trimmed)) {
                is LinkInspectResult.Ready -> {
                    playerController.pause()
                    _youtubeState.update {
                        it.copy(
                            isResolvingLink = false,
                            activeVideo = YouTubeActiveVideo(
                                videoId = res.preview.youtubeVideoId ?: directId,
                                title = res.preview.title,
                                artist = res.preview.artist,
                                sourceUrl = res.preview.sourceUrl
                            )
                        )
                    }
                }
                is LinkInspectResult.Failure -> {
                    playerController.pause()
                    _youtubeState.update {
                        it.copy(
                            isResolvingLink = false,
                            activeVideo = YouTubeActiveVideo(
                                videoId = directId,
                                title = "YouTube Video",
                                artist = "YouTube",
                                sourceUrl = trimmed
                            )
                        )
                    }
                }
            }
        }
    }

    fun saveActiveYouTubeVideo() {
        val active = _youtubeState.value.activeVideo ?: return
        viewModelScope.launch {
            repository.addStreamingReferenceToList(
                title = active.title,
                artist = active.artist,
                sourceUrl = active.sourceUrl,
                provider = "YouTube",
                targetPlaylistName = "YouTube Saved"
            )
            _snackbarMessage.value = "Saved \"${active.title}\" to YouTube Saved"
        }
    }

    fun closeActiveYouTubeVideo() {
        _youtubeState.update { it.copy(activeVideo = null) }
    }

    fun playOfficialAudioPreview(preview: ResolvedLinkPreview) {
        val url = preview.previewAudioUrl ?: return
        val tempSong = SongEntity(
            id = -999L,
            title = "${preview.title} (30s Preview)",
            artist = preview.artist,
            album = preview.provider.displayName,
            durationMs = 30_000L,
            hue = AudioFileImporter.deterministicHue("${preview.title}::${preview.artist}"),
            filePath = url,
            artworkPath = preview.artworkUrl,
            sourceUrl = preview.sourceUrl,
            formatLabel = "PREVIEW"
        )
        playerController.playQueue(listOf(tempSong), 0)
        _isNowPlayingOpen.value = true
    }

    // ---- Universal Link Import ----

    fun updateLinkInput(value: String) {
        _linkImportState.update {
            it.copy(urlInput = value, errorMessage = null, statusMessage = null)
        }
    }

    fun inspectLinkUrl() {
        val current = _linkImportState.value
        if (current.isInspecting) return

        viewModelScope.launch {
            _linkImportState.update {
                it.copy(isInspecting = true, errorMessage = null, statusMessage = null, preview = null)
            }
            when (val res = linkImportService.inspectLink(current.urlInput)) {
                is LinkInspectResult.Ready -> {
                    _linkImportState.update {
                        it.copy(
                            isInspecting = false,
                            preview = res.preview,
                            statusMessage = "Detected ${res.preview.provider.displayName} ${res.preview.contentType.label}."
                        )
                    }
                }
                is LinkInspectResult.Failure -> {
                    _linkImportState.update {
                        it.copy(isInspecting = false, errorMessage = res.message)
                    }
                }
            }
        }
    }

    fun saveLinkPreviewToList(preview: ResolvedLinkPreview, targetPlaylist: PlaylistEntity? = null) {
        viewModelScope.launch {
            repository.addStreamingReferenceToList(
                title = preview.title,
                artist = preview.artist,
                sourceUrl = preview.sourceUrl,
                provider = "${preview.provider.displayName} · ${preview.contentType.label}",
                targetPlaylistId = targetPlaylist?.id,
                targetPlaylistName = targetPlaylist?.name ?: "Saved Links"
            )
            val listName = targetPlaylist?.name ?: "Saved Links"
            _linkImportState.update {
                it.copy(statusMessage = "Saved \"${preview.title}\" to $listName.")
            }
            _snackbarMessage.value = "Saved \"${preview.title}\" to $listName"
        }
    }

    fun downloadDirectLinkPreview(preview: ResolvedLinkPreview) {
        if (!preview.isDirectDownloadable) return
        _snackbarMessage.value = "Downloading \"${preview.title}\"..."
        downloadEngine.enqueueDownload(
            title = preview.title,
            artist = preview.artist,
            sourceUrl = preview.sourceUrl,
            artworkUrl = preview.artworkUrl,
            qualityLabel = preview.formatLabel,
            onCompleted = { savedSong ->
                refreshStorageFootprint()
                val updatedQueue = listOf(savedSong) + songs.value.filter { it.id != savedSong.id }
                playerController.playQueue(updatedQueue, 0)
                _isNowPlayingOpen.value = true
                _snackbarMessage.value = "Downloaded \"${savedSong.title}\" to library"
            },
            onError = { err ->
                _snackbarMessage.value = "Download failed: $err"
            }
        )
        _linkImportState.update {
            it.copy(urlInput = "", statusMessage = "Queued in Download Manager.")
        }
    }

    // ---- Download Manager Controls ----

    fun pauseDownload(downloadId: Long) {
        downloadEngine.pauseDownload(downloadId)
    }

    fun resumeDownload(downloadId: Long) {
        downloadEngine.resumeDownload(
            downloadId = downloadId,
            onCompleted = { saved ->
                refreshStorageFootprint()
                _snackbarMessage.value = "Finished downloading \"${saved.title}\""
            },
            onError = { err ->
                _snackbarMessage.value = "Resume failed: $err"
            }
        )
    }

    fun cancelDownload(downloadId: Long) {
        downloadEngine.cancelDownload(downloadId)
        _snackbarMessage.value = "Download canceled"
    }

    fun deleteDownloadRecord(downloadId: Long) {
        downloadEngine.deleteRecord(downloadId)
    }

    fun clearFinishedDownloads() {
        viewModelScope.launch {
            repository.clearFinishedDownloads()
            _snackbarMessage.value = "Cleared download history"
        }
    }

    fun playCompletedDownload(record: DownloadRecordEntity) {
        val path = record.finalFilePath ?: return
        val matched = songs.value.firstOrNull { it.filePath == path }
        if (matched != null) {
            playSongFromList(songs.value, matched, openPlayer = true)
        } else {
            _snackbarMessage.value = "Track file is no longer in library"
        }
    }

    // ---- Local Library & Folder Scan ----

    fun importLocalAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImportingFiles.value = true
            runCatching { repository.importLocalFiles(uris) }
                .onSuccess { imported ->
                    refreshStorageFootprint()
                    val count = imported.size
                    _snackbarMessage.value = when (count) {
                        0 -> "No supported audio files found"
                        1 -> "Added \"${imported.first().title}\" to your library"
                        else -> "Added $count songs to your library"
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Import failed: ${err.localizedMessage ?: "Unsupported file"}"
                }
            _isImportingFiles.value = false
        }
    }

    fun scanMusicFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isImportingFiles.value = true
            _snackbarMessage.value = "Scanning folder for audio files..."
            runCatching { repository.scanAndImportFolder(treeUri) }
                .onSuccess { imported ->
                    refreshStorageFootprint()
                    _snackbarMessage.value = when (imported.size) {
                        0 -> "No MP3, FLAC, WAV, AAC, OGG, or M4A files found in folder"
                        1 -> "Imported \"${imported.first().title}\" from folder"
                        else -> "Imported ${imported.size} songs from folder"
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Folder scan failed: ${err.localizedMessage ?: "Access error"}"
                }
            _isImportingFiles.value = false
        }
    }

    fun updateSongMetadata(songId: Long, title: String, artist: String, album: String) {
        viewModelScope.launch {
            repository.updateSongMetadata(songId, title, artist, album)
            _snackbarMessage.value = "Updated track details"
        }
    }

    fun saveSongLyrics(songId: Long, lyrics: String) {
        if (songId <= 0L) return
        viewModelScope.launch {
            repository.updateSongLyrics(songId, lyrics)
            _snackbarMessage.value = if (lyrics.isBlank()) "Cleared lyrics" else "Saved synced lyrics"
        }
    }

    fun updateEqSettings(eq: EqSettings) {
        TewwAudioEffectsEngine.applySettings(eq)
        viewModelScope.launch {
            settingsStore.saveEqSettings(eq)
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(clean)
            _selectedTab.value = TewwTab.LIBRARY
            _librarySubTab.value = LibrarySubTab.LISTS
            _openPlaylistId.value = id
            _snackbarMessage.value = "Created playlist \"$clean\""
        }
    }

    // ---- Playback & Player Tools ----

    fun playSongFromList(list: List<SongEntity>, song: SongEntity, openPlayer: Boolean = true) {
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playerController.playQueue(list, index)
        if (openPlayer) {
            _isNowPlayingOpen.value = true
        }
    }

    fun playQueueIndex(index: Int) = playerController.playQueueIndex(index)
    fun togglePlayPause() = playerController.togglePlayPause()
    fun nextTrack() = playerController.next()
    fun previousTrack() = playerController.previous()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playerController.setPlaybackSpeed(speed)
    fun clearPlaybackError() = playerController.clearError()

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerSeconds.value = null
            _snackbarMessage.value = "Sleep timer turned off"
            return
        }
        val totalSeconds = minutes * 60
        _sleepTimerSeconds.value = totalSeconds
        _snackbarMessage.value = "Sleep timer set for $minutes min"
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _sleepTimerSeconds.value = remaining
            }
            playerController.pause()
            _sleepTimerSeconds.value = null
            _snackbarMessage.value = "Sleep timer paused playback"
        }
    }

    // ---- Likes, Removals, Playlists ----

    fun toggleLike(song: SongEntity) {
        if (song.id <= 0L) return
        val willLike = !song.isLiked
        viewModelScope.launch {
            repository.toggleLike(song)
            _snackbarMessage.value = if (willLike) {
                "Added \"${song.title}\" to Favorites"
            } else {
                "Removed \"${song.title}\" from Favorites"
            }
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
            _snackbarMessage.value = "Removed \"${song.title}\""
        }
    }

    fun clearLibrary() {
        viewModelScope.launch {
            playerController.stopAndClear()
            _isNowPlayingOpen.value = false
            _openPlaylistId.value = null
            repository.clearLibrary()
            refreshStorageFootprint()
            _snackbarMessage.value = "Library cleared"
        }
    }

    fun importTracklistText(name: String, rawText: String): Boolean {
        val entries = TracklistParser.parse(rawText)
        if (entries.isEmpty()) {
            _snackbarMessage.value = "No songs found in that tracklist"
            return false
        }
        viewModelScope.launch {
            val id = repository.importTracklist(name, entries)
            _selectedTab.value = TewwTab.LIBRARY
            _librarySubTab.value = LibrarySubTab.LISTS
            _openPlaylistId.value = id
            val label = name.ifBlank { "Imported list" }
            _snackbarMessage.value = "Imported ${entries.size} tracks into \"$label\""
        }
        return true
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if (_openPlaylistId.value == playlist.id) {
                _openPlaylistId.value = null
            }
            _snackbarMessage.value = "Removed list \"${playlist.name}\""
        }
    }

    fun addSongToPlaylist(playlist: PlaylistEntity, song: SongEntity) {
        viewModelScope.launch {
            val added = repository.addSongToPlaylist(playlist.id, song.id)
            _snackbarMessage.value = if (added) {
                "Added \"${song.title}\" to ${playlist.name}"
            } else {
                "\"${song.title}\" is already in ${playlist.name}"
            }
        }
    }

    // ---- Dedicated Releases Screen ----

    fun loadReleases(force: Boolean = true) {
        if (_releasesState.value.isLoading) return
        if (!force && _releasesState.value.hasLoadedOnce) return
        viewModelScope.launch {
            _releasesState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = updateChecker.fetchAllReleases(BuildConfig.VERSION_NAME)) {
                is ReleasesListResult.Success -> _releasesState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        releases = res.releases,
                        errorMessage = null
                    )
                }
                is ReleasesListResult.Error -> _releasesState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun downloadReleaseApk(
        release: GitHubReleaseItem,
        onReadyToInstall: (ApkDownloadState.ReadyToInstall) -> Unit
    ) {
        _snackbarMessage.value = "Downloading TEWW Music ${release.tagName}..."
        apkUpdateDownloader.startDownload(
            release = release,
            onReadyToInstall = { ready ->
                _snackbarMessage.value = if (ready.sha256Verified) {
                    "SHA-256 verified! Ready to install ${release.tagName}"
                } else {
                    "Downloaded ${release.tagName} — ready to install"
                }
                onReadyToInstall(ready)
            },
            onError = { err ->
                _snackbarMessage.value = err
            }
        )
    }

    fun cancelReleaseApkDownload(tagName: String) {
        apkUpdateDownloader.cancelDownload(tagName)
        _snackbarMessage.value = "Canceled APK download"
    }

    // ---- Optional Self-Hosted Server (Navidrome/Subsonic & Jellyfin) ----

    fun connectSelfHostedServer(
        type: SelfHostedServerType,
        url: String,
        username: String,
        secret: String
    ) {
        if (_selfHostedState.value.isConnecting) return
        viewModelScope.launch {
            _selfHostedState.update { it.copy(isConnecting = true, errorMessage = null, openAlbum = null) }
            when (val res = selfHostedClient.connectAndBrowse(type, url, username, secret)) {
                is ServerResult.Success -> {
                    settingsStore.saveServerConfig(type, url.trim(), username.trim(), secret)
                    _selfHostedState.update {
                        it.copy(isConnecting = false, snapshot = res.data, errorMessage = null)
                    }
                    _snackbarMessage.value = "Connected to ${res.data.serverLabel}"
                }
                is ServerResult.Error -> {
                    _selfHostedState.update {
                        it.copy(isConnecting = false, errorMessage = res.message)
                    }
                }
            }
        }
    }

    fun disconnectSelfHostedServer() {
        viewModelScope.launch {
            settingsStore.clearServerConfig()
            _selfHostedState.value = SelfHostedUiState()
            _snackbarMessage.value = "Disconnected personal server"
        }
    }

    fun openServerAlbum(album: ServerAlbum?) {
        if (album == null) {
            _selfHostedState.update { it.copy(openAlbum = null, openAlbumTracks = emptyList()) }
            return
        }
        val prefs = preferences.value
        viewModelScope.launch {
            _selfHostedState.update { it.copy(openAlbum = album, isLoadingAlbum = true, errorMessage = null) }
            when (
                val res = selfHostedClient.fetchAlbumTracks(
                    type = prefs.serverType,
                    rawBaseUrl = prefs.serverUrl,
                    username = prefs.serverUsername,
                    secret = prefs.serverSecret,
                    albumId = album.id
                )
            ) {
                is ServerResult.Success -> _selfHostedState.update {
                    it.copy(isLoadingAlbum = false, openAlbumTracks = res.data)
                }
                is ServerResult.Error -> _selfHostedState.update {
                    it.copy(isLoadingAlbum = false, errorMessage = res.message)
                }
            }
        }
    }

    fun streamServerTrack(list: List<ServerTrack>, track: ServerTrack) {
        val entities = list.mapIndexed { idx, item ->
            SongEntity(
                id = -(idx + 100L),
                title = item.title,
                artist = item.artist,
                album = item.album,
                durationMs = item.durationMs,
                hue = item.hue,
                filePath = item.streamUrl,
                artworkPath = item.artworkUrl,
                sourceUrl = item.streamUrl,
                formatLabel = item.formatLabel
            )
        }
        val startIndex = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playerController.playQueue(entities, startIndex)
        _isNowPlayingOpen.value = true
    }

    fun downloadServerTrack(track: ServerTrack) {
        _snackbarMessage.value = "Queued \"${track.title}\" in Downloads"
        downloadEngine.enqueueDownload(
            title = track.title,
            artist = track.artist,
            sourceUrl = track.downloadUrl,
            artworkUrl = track.artworkUrl,
            qualityLabel = track.formatLabel,
            onCompleted = { saved ->
                refreshStorageFootprint()
                _snackbarMessage.value = "Downloaded \"${saved.title}\" to offline library"
            },
            onError = { err ->
                _snackbarMessage.value = "Download failed: $err"
            }
        )
    }

    // ---- Preferences ----

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDarkMode(enabled)
            _snackbarMessage.value = if (enabled) "AMOLED Dark mode on" else "Light editorial mode on"
        }
    }

    fun setSaveCopyToLibrary(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setSaveCopyToLibrary(enabled)
            _snackbarMessage.value = if (enabled) {
                "Downloaded tracks will save to library"
            } else {
                "Downloaded tracks will play without saving"
            }
        }
    }

    fun showToast(message: String) {
        _snackbarMessage.value = message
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
        sleepTimerJob?.cancel()
        apkUpdateDownloader.release()
        playerController.release()
        super.onCleared()
    }
}
