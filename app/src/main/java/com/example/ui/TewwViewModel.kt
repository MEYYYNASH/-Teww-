package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import androidx.media3.common.Player
import com.example.data.AudioDeviceRoute
import com.example.data.AudioFileImporter
import com.example.data.DailyMix
import com.example.data.DuplicateGroup
import com.example.data.DuplicateScanner
import com.example.data.EqSettings
import com.example.data.LibraryRepository
import com.example.data.ListeningStatsStore
import com.example.data.ListeningWrappedSummary
import com.example.data.LyricsParser
import com.example.data.MissingFileScanner
import com.example.data.PlaybackResumeSnapshot
import com.example.data.SelfHostedServerType
import com.example.data.SettingsDataStore
import com.example.data.SmartAutoplayPicker
import com.example.data.SmartMixGenerator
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
import com.example.network.KhmerLyricsTranslator
import com.example.network.KhmerTranslationResult
import com.example.network.LinkContentType
import com.example.network.LinkImportService
import com.example.network.LinkInspectResult
import com.example.network.LyricsFetchResult
import com.example.network.LyricsFetchService
import com.example.network.MusicSearchFilter
import com.example.network.MusicSearchPlaylist
import com.example.network.MusicSearchResult
import com.example.network.MusicSearchTrack
import com.example.network.NewPipeMusicEngine
import com.example.network.ReleasesListResult
import com.example.network.ResolvedLinkPreview
import com.example.network.ResolvedLinkTrackItem
import com.example.network.SelfHostedServerClient
import com.example.network.ServerAlbum
import com.example.network.ServerLibrarySnapshot
import com.example.network.ServerResult
import com.example.network.ServerTrack
import com.example.network.StreamingProvider
import com.example.playback.AbLoopState
import com.example.playback.AudioSpectrumAnalyzer
import com.example.playback.AudioSpectrumFrame
import com.example.playback.ConnectedAudioOutput
import com.example.playback.EqHardwareInfo
import com.example.playback.PlaybackControlBridge
import com.example.playback.PlaybackUiState
import com.example.playback.PlayerController
import com.example.playback.TewwAudioEffectsEngine
import com.example.ui.components.KhmerTranslationUiState
import com.example.ui.components.MoodSoundPreset
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.NavDensity
import com.example.ui.theme.NavHighlightStyle
import com.example.ui.theme.NavLabelMode
import com.example.ui.theme.PlayerSkinId
import com.example.widget.TewwPlayerWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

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

enum class SearchSubTab { SEARCH, LINK }
enum class LibrarySubTab { ALL, LIKED, RECENT, LYRICS, ALBUMS, ARTISTS, FOLDERS, LISTS }

data class SongSearchUiState(
    val filter: MusicSearchFilter = MusicSearchFilter.SONGS,
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val resolvingTrackId: String? = null,
    val tracks: List<MusicSearchTrack> = emptyList(),
    val playlists: List<MusicSearchPlaylist> = emptyList(),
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
    val selectedQualityIndex: Int = 0,
    val selectedTrackIds: Set<String> = emptySet(),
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

data class LyricsFetchUiState(
    val fetchingSongKey: String? = null,
    val statusBySongKey: Map<String, String> = emptyMap(),
    val sourceBySongKey: Map<String, String> = emptyMap(),
    val liveLyricsBySongKey: Map<String, String> = emptyMap()
) {
    fun isFetchingFor(songKey: String): Boolean = fetchingSongKey == songKey
    fun statusFor(songKey: String): String? = statusBySongKey[songKey]
    fun sourceFor(songKey: String): String? = sourceBySongKey[songKey]
}

class TewwViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TewwDatabase.getInstance(application)
    private val importer = AudioFileImporter(application)
    private val repository = LibraryRepository(database.tewwDao(), importer)
    private val settingsStore = SettingsDataStore(application)
    private val newPipeEngine = NewPipeMusicEngine()
    private val linkImportService = LinkImportService(newPipeEngine)
    private val lyricsFetchService = LyricsFetchService()
    private val khmerTranslator = KhmerLyricsTranslator(
        cacheFile = File(application.filesDir, "khmer_lyrics_cache_v1.json")
    )
    private val statsStore = ListeningStatsStore(
        storageFile = File(application.filesDir, "listening_stats_v1.json")
    )
    private val downloadEngine = DownloadManagerEngine.getInstance(application)
    private val selfHostedClient = SelfHostedServerClient()
    private val updateChecker = GitHubUpdateChecker()
    private val apkUpdateDownloader = ApkUpdateDownloader(application, viewModelScope)
    private val playerController: PlayerController = PlayerController(
        context = application,
        scope = viewModelScope,
        onTrackStarted = { songId ->
            viewModelScope.launch {
                repository.markSongPlayed(songId)
                songs.value.firstOrNull { it.id == songId }?.let { played ->
                    statsStore.recordPlayStarted(played)
                }
            }
        },
        onAutoTrackChanged = {
            if (_sleepTimerEndOfTrack.value) {
                _sleepTimerEndOfTrack.value = false
                playerController.pause()
                _snackbarMessage.value = "Sleep timer paused at end of track"
            }
        }
    )

    val preferences: StateFlow<UserPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _preferencesReady = MutableStateFlow(false)
    val preferencesReady: StateFlow<Boolean> = _preferencesReady.asStateFlow()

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
    val spectrumFrame: StateFlow<AudioSpectrumFrame> = AudioSpectrumAnalyzer.spectrumFlow
    val activeDeviceRoute: StateFlow<AudioDeviceRoute> = TewwAudioEffectsEngine.activeDeviceRoute
    val connectedOutputs: StateFlow<List<ConnectedAudioOutput>> = TewwAudioEffectsEngine.connectedOutputs
    val abLoopState: StateFlow<AbLoopState> = PlaybackControlBridge.abLoopState

    val dailyMixes: StateFlow<List<DailyMix>> = songs
        .map { SmartMixGenerator.generateMixes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val wrappedSummary: StateFlow<ListeningWrappedSummary> = combine(
        statsStore.snapshotFlow,
        songs
    ) { snap, library ->
        ListeningStatsStore.buildWrappedSummary(snap, library)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListeningWrappedSummary())

    val duplicateGroups: StateFlow<List<DuplicateGroup>> = songs
        .map { DuplicateScanner.findDuplicateGroups(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val missingFileSongs: StateFlow<List<SongEntity>> = songs
        .map { MissingFileScanner.findMissingFiles(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedTab = MutableStateFlow(TewwTab.HOME)
    val selectedTab: StateFlow<TewwTab> = _selectedTab.asStateFlow()

    private val _profileSubScreen = MutableStateFlow(ProfileSubScreen.NONE)
    val profileSubScreen: StateFlow<ProfileSubScreen> = _profileSubScreen.asStateFlow()

    private val _searchSubTab = MutableStateFlow(SearchSubTab.SEARCH)
    val searchSubTab: StateFlow<SearchSubTab> = _searchSubTab.asStateFlow()

    private val _songSearchState = MutableStateFlow(SongSearchUiState())
    val songSearchState: StateFlow<SongSearchUiState> = _songSearchState.asStateFlow()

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

    private val _isDownloadQueueSheetOpen = MutableStateFlow(false)
    val isDownloadQueueSheetOpen: StateFlow<Boolean> = _isDownloadQueueSheetOpen.asStateFlow()

    private val _pendingInstallApkPath = MutableStateFlow<String?>(null)
    val pendingInstallApkPath: StateFlow<String?> = _pendingInstallApkPath.asStateFlow()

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

    private val _sleepTimerEndOfTrack = MutableStateFlow(false)
    val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

    private val _lyricsFetchState = MutableStateFlow(LyricsFetchUiState())
    val lyricsFetchState: StateFlow<LyricsFetchUiState> = _lyricsFetchState.asStateFlow()

    private val _khmerTranslationState = MutableStateFlow(KhmerTranslationUiState())
    val khmerTranslationState: StateFlow<KhmerTranslationUiState> = _khmerTranslationState.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var sleepTimerJob: Job? = null
    private var lyricsFetchJob: Job? = null
    private var khmerTranslateJob: Job? = null
    private val autoFetchedLyricsKeys = mutableSetOf<String>()
    private val attemptedArtworkBackfillIds = mutableSetOf<Long>()
    private val artworkBackfillMutex = Mutex()
    private var lastAutoplayTriggerKey: String? = null

    init {
        playerController.connect()
        TewwAudioEffectsEngine.refreshOutputDevices(getApplication())
        PlaybackControlBridge.notificationFavoriteHandler = {
            playbackState.value.currentSong?.let { toggleLike(it) }
        }
        refreshStorageFootprint()
        loadReleases(force = false)

        viewModelScope.launch {
            settingsStore.preferencesFlow.first()
            _preferencesReady.value = true
        }

        // Cold-start playback resumption: restore last queue & exact track position cleanly (paused)
        viewModelScope.launch {
            val snapshot = settingsStore.readPlaybackResumeSnapshot()
            if (snapshot != null && snapshot.songIds.isNotEmpty()) {
                val librarySongs = songs.first { it.isNotEmpty() }
                if (playbackState.value.currentSong == null) {
                    val byId = librarySongs.associateBy { it.id }
                    val restoredQueue = snapshot.songIds.mapNotNull { byId[it] }
                    if (restoredQueue.isNotEmpty()) {
                        val safeIdx = snapshot.currentIndex.coerceIn(0, restoredQueue.lastIndex)
                        playerController.restoreQueuePaused(restoredQueue, safeIdx, snapshot.positionMs)
                    }
                }
            }
        }

        // Persist cold-start resume snapshot periodically & on track changes
        viewModelScope.launch {
            var lastSavedKey = ""
            while (true) {
                delay(4_000L)
                val st = playbackState.value
                val song = st.currentSong
                val ids = st.queue.map { it.id }.filter { it > 0L }
                if (song != null && song.id > 0L && ids.isNotEmpty()) {
                    val key = "${song.id}_${st.currentIndex}_${st.positionMs / 2000L}_${ids.size}"
                    if (key != lastSavedKey) {
                        lastSavedKey = key
                        settingsStore.savePlaybackResumeSnapshot(
                            PlaybackResumeSnapshot(
                                songIds = ids,
                                currentIndex = st.currentIndex.coerceIn(0, ids.lastIndex),
                                positionMs = st.positionMs
                            )
                        )
                    }
                }
            }
        }

        // Per-device EQ switching & optional auto-play when headphones connect
        viewModelScope.launch {
            var previousRoute: AudioDeviceRoute? = null
            val initTime = System.currentTimeMillis()
            TewwAudioEffectsEngine.activeDeviceRoute.collect { route ->
                val prefs = preferences.value
                val profileEq = prefs.perDeviceEqProfiles[route] ?: prefs.eqSettings
                TewwAudioEffectsEngine.applySettings(profileEq)
                if (previousRoute != null &&
                    previousRoute != route &&
                    System.currentTimeMillis() - initTime > 2_000L &&
                    route != AudioDeviceRoute.SPEAKER &&
                    prefs.autoPlayOnHeadsetConnect &&
                    playbackState.value.currentSong != null &&
                    !playbackState.value.isPlaying
                ) {
                    playerController.togglePlayPause()
                    _snackbarMessage.value = "Auto-playing on ${route.label}"
                }
                previousRoute = route
            }
        }

        // Live sync active lyric line, theme mode, and progress to Home Widgets
        viewModelScope.launch {
            var lastWidgetKey = ""
            while (true) {
                delay(900L)
                val st = playbackState.value
                val song = st.currentSong
                val prefs = preferences.value
                if (song != null) {
                    val key = songLyricsKey(song)
                    val rawLyrics = _lyricsFetchState.value.liveLyricsBySongKey[key]?.takeIf { it.isNotBlank() }
                        ?: song.lyricsText?.takeIf { it.isNotBlank() }
                    val activeLyricLine = rawLyrics?.let {
                        val parsed = LyricsParser.parse(it)
                        val idx = LyricsParser.findActiveLineIndex(
                            parsed.lines,
                            st.positionMs,
                            manualOffsetMs = prefs.lyricsOffsetMs
                        )
                        parsed.lines.getOrNull(idx)?.text
                    }
                    val pct = if (st.durationMs > 0L) ((st.positionMs * 100L) / st.durationMs).toInt().coerceIn(0, 100) else 0
                    val sig = "${song.id}|${st.isPlaying}|$pct|${activeLyricLine.orEmpty()}|${prefs.glassTheme.isDark}"
                    if (sig != lastWidgetKey) {
                        lastWidgetKey = sig
                        TewwPlayerWidgetProvider.updateWidgets(
                            context = getApplication(),
                            title = song.title,
                            artist = song.artist,
                            artworkPath = song.artworkPath,
                            isPlaying = st.isPlaying,
                            progressPercent = pct,
                            lyricLine = activeLyricLine,
                            isDarkTheme = prefs.glassTheme.isDark
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            songs.collect { updated ->
                playerController.refreshSongMetadata(updated)
                backfillMissingYouTubeArtwork(updated)
            }
        }
        // Listening Wrapped local tracker: logs active listening every 5s without cloud telemetry
        viewModelScope.launch {
            var tickCount = 0
            while (true) {
                delay(5_000L)
                val state = playbackState.value
                val song = state.currentSong
                if (state.isPlaying && song != null) {
                    tickCount++
                    statsStore.recordListeningTick(
                        song = song,
                        deltaSeconds = 5,
                        persistNow = (tickCount % 3 == 0)
                    )
                }
            }
        }
        // Smart Queue Autoplay: seamlessly queues similar tracks when reaching end of final queue item
        viewModelScope.launch {
            playbackState.collect { st ->
                val activeSong = st.currentSong
                val atTail = st.queue.isNotEmpty() && st.currentIndex == st.queue.lastIndex
                val nearEnd = st.durationMs > 15_000L &&
                    st.positionMs > 0L &&
                    (st.durationMs - st.positionMs) <= 12_000L
                if (preferences.value.smartAutoplayEnabled &&
                    st.repeatMode == Player.REPEAT_MODE_OFF &&
                    st.isPlaying &&
                    atTail &&
                    nearEnd &&
                    activeSong != null
                ) {
                    val triggerKey = "${activeSong.id}_${st.queue.size}"
                    if (lastAutoplayTriggerKey != triggerKey) {
                        lastAutoplayTriggerKey = triggerKey
                        val picks = SmartAutoplayPicker.pickRecommendations(
                            currentSong = activeSong,
                            currentQueue = st.queue,
                            library = songs.value,
                            count = 4
                        )
                        if (picks.isNotEmpty()) {
                            playerController.appendToQueue(picks)
                            _snackbarMessage.value = "Auto-queued ${picks.size} similar tracks"
                        }
                    }
                }
            }
        }
        // Automatically fetch synced online lyrics whenever the active playing track changes
        viewModelScope.launch {
            playbackState
                .map { it.currentSong }
                .distinctUntilChangedBy { song -> song?.let { songLyricsKey(it) } }
                .collect { activeSong ->
                    if (activeSong != null && preferences.value.autoFetchLyrics) {
                        val key = songLyricsKey(activeSong)
                        val existing = activeSong.lyricsText?.takeIf { it.isNotBlank() }
                            ?: _lyricsFetchState.value.liveLyricsBySongKey[key]
                        if (existing.isNullOrBlank()) {
                            fetchLyricsOnline(activeSong, force = false)
                        }
                    }
                }
        }
        // Automatically translate active track lyrics to Khmer (ខ្មែរ) whenever Inline Translation is ON
        viewModelScope.launch {
            combine(
                playbackState.map { it.currentSong },
                _lyricsFetchState.map { it.liveLyricsBySongKey },
                preferences.map { it.inlineKhmerTranslation }
            ) { activeSong, liveMap, enabled ->
                if (!enabled || activeSong == null) {
                    Triple<String?, String?, Boolean>(null, null, enabled)
                } else {
                    val key = songLyricsKey(activeSong)
                    val lyrics = liveMap[key]?.takeIf { it.isNotBlank() }
                        ?: activeSong.lyricsText?.takeIf { it.isNotBlank() }
                    Triple(key, lyrics, true)
                }
            }
                .distinctUntilChanged()
                .collect { (songKey, rawLyrics, enabled) ->
                    if (!enabled || songKey == null || rawLyrics.isNullOrBlank()) {
                        if (!enabled) {
                            khmerTranslateJob?.cancel()
                            _khmerTranslationState.update { it.copy(isTranslating = false, errorMessage = null) }
                        }
                    } else {
                        translateLyricsToKhmer(songKey, rawLyrics, forceRefresh = false)
                    }
                }
        }
    }

    // ---- Navigation ----

    fun selectTab(tab: TewwTab) {
        _selectedTab.value = tab
        if (tab != TewwTab.PROFILE) {
            _profileSubScreen.value = ProfileSubScreen.NONE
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
    }

    fun openSearchLinkTab() {
        _searchSubTab.value = SearchSubTab.LINK
        _selectedTab.value = TewwTab.SEARCH
    }

    fun openDownloadQueueSheet() {
        _isDownloadQueueSheetOpen.value = true
    }

    fun closeDownloadQueueSheet() {
        _isDownloadQueueSheetOpen.value = false
    }

    // ---- Song Search Engine (NewPipeExtractor + OkHttp) ----

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectSearchFilter(filter: MusicSearchFilter) {
        if (_songSearchState.value.filter == filter) return
        _songSearchState.update { it.copy(filter = filter) }
        if (_searchQuery.value.isNotBlank()) {
            searchMusic()
        }
    }

    fun searchMusic(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _searchQuery.value).trim()
        if (overrideQuery != null) _searchQuery.value = q
        if (q.isEmpty()) return

        // If user pasted a direct URL into Search bar, route seamlessly to Paste Link analyzer!
        if (q.startsWith("http://", ignoreCase = true) || q.startsWith("https://", ignoreCase = true)) {
            _searchSubTab.value = SearchSubTab.LINK
            updateLinkInput(q)
            inspectLinkUrl()
            return
        }

        val currentFilter = _songSearchState.value.filter
        viewModelScope.launch {
            _songSearchState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = newPipeEngine.search(q, currentFilter)) {
                is MusicSearchResult.Success -> _songSearchState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        tracks = res.tracks,
                        playlists = res.playlists,
                        errorMessage = null
                    )
                }
                is MusicSearchResult.Error -> _songSearchState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun streamSearchTrack(track: MusicSearchTrack) {
        if (_songSearchState.value.resolvingTrackId != null) return
        // If already downloaded locally, play the local file immediately!
        val existingLocal = findAlreadyDownloadedSong(track.title, track.artist, track.sourceUrl)
        if (existingLocal != null) {
            playSongFromList(songs.value, existingLocal, openPlayer = true)
            return
        }

        viewModelScope.launch {
            _songSearchState.update { it.copy(resolvingTrackId = track.id) }
            val resolved = if (track.streamCandidates.isNotEmpty()) {
                Result.success(track)
            } else {
                newPipeEngine.extractTrackWithStreams(
                    sourceUrl = track.sourceUrl,
                    preferredTitle = track.title,
                    preferredArtist = track.artist,
                    preferredArtworkUrl = track.artworkUrl
                )
            }
            _songSearchState.update { it.copy(resolvingTrackId = null) }

            resolved.onSuccess { readyTrack ->
                val primary = readyTrack.streamCandidates.firstOrNull()
                if (primary == null) {
                    _snackbarMessage.value = "Could not load playable audio stream for \"${track.title}\""
                    return@onSuccess
                }
                val streamingSong = SongEntity(
                    id = -(track.id.hashCode().toLong().let { if (it == 0L) 1L else kotlin.math.abs(it) }),
                    title = readyTrack.title,
                    artist = readyTrack.artist,
                    album = readyTrack.providerLabel,
                    durationMs = readyTrack.durationMs,
                    hue = readyTrack.hue,
                    filePath = primary.url,
                    artworkPath = readyTrack.artworkUrl,
                    sourceUrl = readyTrack.sourceUrl,
                    formatLabel = primary.extension.uppercase()
                )
                playerController.playQueue(listOf(streamingSong), 0)
                _isNowPlayingOpen.value = true
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to stream \"${track.title}\""
            }
        }
    }

    fun downloadSearchTrack(track: MusicSearchTrack) {
        if (findAlreadyDownloadedSong(track.title, track.artist, track.sourceUrl) != null) {
            _snackbarMessage.value = "\"${track.title}\" is already in your library"
            return
        }
        _snackbarMessage.value = "Queued \"${track.title}\" for download"
        downloadEngine.enqueueDownload(
            title = track.title,
            artist = track.artist,
            sourceUrl = track.sourceUrl,
            artworkUrl = track.artworkUrl,
            qualityLabel = track.streamCandidates.firstOrNull()?.qualityChipLabel ?: "M4A",
            streamCandidates = track.streamCandidates,
            onCompleted = { saved ->
                refreshStorageFootprint()
                _snackbarMessage.value = "Saved \"${saved.title}\" offline"
            },
            onError = { err ->
                _snackbarMessage.value = err
            }
        )
    }

    fun openSearchPlaylist(playlist: MusicSearchPlaylist) {
        _searchSubTab.value = SearchSubTab.LINK
        updateLinkInput(playlist.sourceUrl)
        inspectLinkUrl()
    }

    // ---- Universal Download-by-Link Importer ----

    fun updateLinkInput(value: String) {
        _linkImportState.update {
            it.copy(urlInput = value, errorMessage = null, statusMessage = null)
        }
    }

    fun inspectLinkUrl() {
        val current = _linkImportState.value
        if (current.isInspecting) return
        val input = current.urlInput.trim()
        if (input.isEmpty()) return

        viewModelScope.launch {
            _linkImportState.update {
                it.copy(
                    isInspecting = true,
                    errorMessage = null,
                    statusMessage = null,
                    preview = null,
                    selectedQualityIndex = 0,
                    selectedTrackIds = emptySet()
                )
            }
            when (val res = linkImportService.inspectLink(input)) {
                is LinkInspectResult.Ready -> {
                    val allTrackIds = res.preview.playlistTracks.map { it.id }.toSet()
                    val statusMsg = when {
                        res.preview.isCollection ->
                            "Loaded ${res.preview.playlistTracks.size} tracks from ${res.preview.provider.displayName}"
                        res.preview.streamCandidates.isNotEmpty() ->
                            "Ready to stream or download (${res.preview.streamCandidates.size} quality options)"
                        else -> "Detected ${res.preview.provider.displayName} ${res.preview.contentType.label}"
                    }
                    _linkImportState.update {
                        it.copy(
                            isInspecting = false,
                            preview = res.preview,
                            selectedQualityIndex = 0,
                            selectedTrackIds = allTrackIds,
                            statusMessage = statusMsg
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

    fun selectLinkQuality(index: Int) {
        _linkImportState.update { it.copy(selectedQualityIndex = index.coerceAtLeast(0)) }
    }

    fun toggleLinkTrackSelection(trackId: String) {
        _linkImportState.update { state ->
            val updated = if (trackId in state.selectedTrackIds) {
                state.selectedTrackIds - trackId
            } else {
                state.selectedTrackIds + trackId
            }
            state.copy(selectedTrackIds = updated)
        }
    }

    fun toggleSelectAllLinkTracks() {
        _linkImportState.update { state ->
            val allIds = state.preview?.playlistTracks?.map { it.id }?.toSet().orEmpty()
            val next = if (state.selectedTrackIds.size == allIds.size) emptySet() else allIds
            state.copy(selectedTrackIds = next)
        }
    }

    fun playLinkPreviewAudio(preview: ResolvedLinkPreview) {
        val existingLocal = findAlreadyDownloadedSong(preview.title, preview.artist, preview.sourceUrl)
        if (existingLocal != null) {
            playSongFromList(songs.value, existingLocal, openPlayer = true)
            return
        }
        val selectedCandidate = preview.streamCandidates
            .getOrNull(_linkImportState.value.selectedQualityIndex)
            ?: preview.streamCandidates.firstOrNull()
        val streamUrl = selectedCandidate?.url ?: preview.previewAudioUrl
        if (streamUrl.isNullOrBlank()) {
            _snackbarMessage.value = "No audio preview available for this link"
            return
        }
        val tempSong = SongEntity(
            id = -999L,
            title = preview.title,
            artist = preview.artist,
            album = preview.provider.displayName,
            durationMs = preview.durationMs,
            hue = AudioFileImporter.deterministicHue("${preview.title}::${preview.artist}"),
            filePath = streamUrl,
            artworkPath = preview.artworkUrl,
            sourceUrl = preview.sourceUrl,
            formatLabel = selectedCandidate?.extension?.uppercase() ?: preview.formatLabel
        )
        playerController.playQueue(listOf(tempSong), 0)
        _isNowPlayingOpen.value = true
    }

    fun downloadLinkPreview(preview: ResolvedLinkPreview) {
        if (preview.isCollection) {
            val selectedIds = _linkImportState.value.selectedTrackIds
            val toDownload = preview.playlistTracks.filter {
                selectedIds.isEmpty() || it.id in selectedIds
            }
            if (toDownload.isEmpty()) {
                _snackbarMessage.value = "Select at least one song to download"
                return
            }
            var queuedCount = 0
            var skippedDupes = 0
            for (item in toDownload) {
                if (findAlreadyDownloadedSong(item.title, item.artist, item.sourceUrl) != null) {
                    skippedDupes++
                    continue
                }
                queuedCount++
                downloadEngine.enqueueDownload(
                    title = item.title,
                    artist = item.artist,
                    sourceUrl = item.sourceUrl ?: item.directDownloadUrl.orEmpty(),
                    artworkUrl = item.artworkUrl ?: preview.artworkUrl,
                    qualityLabel = "M4A",
                    streamCandidates = item.streamCandidates,
                    resolveViaSearchIfEmpty = true,
                    onCompleted = { refreshStorageFootprint() },
                    onError = { err -> _snackbarMessage.value = err }
                )
            }
            val msg = when {
                queuedCount == 0 && skippedDupes > 0 -> "All selected songs are already downloaded"
                skippedDupes > 0 -> "Queued $queuedCount songs ($skippedDupes already downloaded)"
                else -> "Queued $queuedCount songs in background downloader"
            }
            _snackbarMessage.value = msg
            if (queuedCount > 0) _isDownloadQueueSheetOpen.value = true
            return
        }

        // Single track download
        if (findAlreadyDownloadedSong(preview.title, preview.artist, preview.sourceUrl) != null) {
            _snackbarMessage.value = "\"${preview.title}\" is already downloaded"
            return
        }
        val selectedIdx = _linkImportState.value.selectedQualityIndex
        val orderedCandidates = if (preview.streamCandidates.isNotEmpty()) {
            val chosen = preview.streamCandidates.getOrNull(selectedIdx)
            if (chosen != null) {
                listOf(chosen) + preview.streamCandidates.filter { it.url != chosen.url }
            } else preview.streamCandidates
        } else emptyList()

        _snackbarMessage.value = "Downloading \"${preview.title}\"..."
        downloadEngine.enqueueDownload(
            title = preview.title,
            artist = preview.artist,
            sourceUrl = preview.sourceUrl,
            artworkUrl = preview.artworkUrl,
            qualityLabel = orderedCandidates.firstOrNull()?.qualityChipLabel ?: preview.formatLabel,
            streamCandidates = orderedCandidates,
            resolveViaSearchIfEmpty = true,
            onCompleted = { savedSong ->
                refreshStorageFootprint()
                _snackbarMessage.value = "Downloaded \"${savedSong.title}\" to Library & Music/TEWW Music"
            },
            onError = { err ->
                _snackbarMessage.value = "Download failed: $err"
            }
        )
    }

    fun downloadSingleCollectionTrack(item: ResolvedLinkTrackItem, fallbackArtwork: String?) {
        if (findAlreadyDownloadedSong(item.title, item.artist, item.sourceUrl) != null) {
            _snackbarMessage.value = "\"${item.title}\" is already downloaded"
            return
        }
        _snackbarMessage.value = "Queued \"${item.title}\""
        downloadEngine.enqueueDownload(
            title = item.title,
            artist = item.artist,
            sourceUrl = item.sourceUrl ?: item.directDownloadUrl.orEmpty(),
            artworkUrl = item.artworkUrl ?: fallbackArtwork,
            qualityLabel = "M4A",
            streamCandidates = item.streamCandidates,
            resolveViaSearchIfEmpty = true,
            onCompleted = { saved ->
                refreshStorageFootprint()
                _snackbarMessage.value = "Saved \"${saved.title}\" offline"
            },
            onError = { err ->
                _snackbarMessage.value = err
            }
        )
    }

    fun saveLinkCollectionAsPlaylist(preview: ResolvedLinkPreview) {
        val selectedIds = _linkImportState.value.selectedTrackIds
        val tracks = preview.playlistTracks.filter { selectedIds.isEmpty() || it.id in selectedIds }
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            val listName = preview.title.ifBlank { "${preview.provider.displayName} Playlist" }
            val playlistId = repository.createPlaylist(listName)
            for (t in tracks) {
                val localSong = findAlreadyDownloadedSong(t.title, t.artist, t.sourceUrl)
                if (localSong != null) {
                    repository.addSongToPlaylist(playlistId, localSong.id)
                } else {
                    repository.addStreamingReferenceToList(
                        title = t.title,
                        artist = t.artist,
                        sourceUrl = t.sourceUrl ?: preview.sourceUrl,
                        provider = preview.provider.displayName,
                        targetPlaylistId = playlistId,
                        targetPlaylistName = listName
                    )
                }
            }
            _snackbarMessage.value = "Saved ${tracks.size} tracks to playlist \"$listName\""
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

    fun findAlreadyDownloadedSong(title: String, artist: String, sourceUrl: String?): SongEntity? {
        val targetKey = NewPipeMusicEngine.normalizeDuplicateKey(title, artist)
        val targetVideoId = sourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) }
        return songs.value.firstOrNull { song ->
            val songVideoId = song.sourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) }
            (targetVideoId != null && songVideoId == targetVideoId) ||
                (!sourceUrl.isNullOrBlank() && song.sourceUrl == sourceUrl) ||
                NewPipeMusicEngine.normalizeDuplicateKey(song.title, song.artist) == targetKey
        }
    }

    // ---- Library Navigation ----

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

    // ---- YouTube Hub & In-App Player ----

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
            // Route plain song queries directly to in-app NewPipe Song Search instead of leaving the app!
            _selectedTab.value = TewwTab.SEARCH
            _searchSubTab.value = SearchSubTab.SEARCH
            searchMusic(trimmed)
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
                _snackbarMessage.value = err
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

    fun updateSongFullTags(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        year: String,
        genre: String,
        bpm: Int = 0,
        artworkPath: String?
    ) {
        viewModelScope.launch {
            repository.updateSongFullTags(
                songId = songId,
                title = title,
                artist = artist,
                album = album,
                year = year,
                genre = genre,
                artworkPath = artworkPath
            )
            if (bpm > 0) {
                repository.updateSongBpm(songId, bpm)
            }
            refreshStorageFootprint()
            _snackbarMessage.value = "Saved audio tags & cover art"
        }
    }

    fun importArtworkUriForEditor(uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            val savedPath = repository.saveCustomArtworkFromUri(uri)
            if (savedPath != null) {
                onSaved(savedPath)
            } else {
                _snackbarMessage.value = "Could not load selected image"
            }
        }
    }

    fun saveSongLyrics(songId: Long, lyrics: String) {
        if (songId <= 0L) return
        val current = playbackState.value.currentSong
        val currentKey = current?.takeIf { it.id == songId }?.let { songLyricsKey(it) }
        viewModelScope.launch {
            repository.updateSongLyrics(songId, lyrics)
            if (currentKey != null) {
                _lyricsFetchState.update { state ->
                    if (lyrics.isBlank()) {
                        state.copy(
                            liveLyricsBySongKey = state.liveLyricsBySongKey - currentKey,
                            sourceBySongKey = state.sourceBySongKey - currentKey,
                            statusBySongKey = state.statusBySongKey - currentKey
                        )
                    } else {
                        state.copy(
                            liveLyricsBySongKey = state.liveLyricsBySongKey + (currentKey to lyrics),
                            sourceBySongKey = state.sourceBySongKey + (currentKey to "Saved Locally")
                        )
                    }
                }
            }
            _snackbarMessage.value = if (lyrics.isBlank()) "Cleared lyrics" else "Saved synced lyrics"
        }
    }

    fun fetchLyricsOnline(
        song: SongEntity,
        force: Boolean = false,
        overrideTitle: String? = null,
        overrideArtist: String? = null
    ) {
        val songKey = songLyricsKey(song)
        val hasCustomQuery = !overrideTitle.isNullOrBlank() || !overrideArtist.isNullOrBlank()
        if (!force && !hasCustomQuery && songKey in autoFetchedLyricsKeys) return
        if (!force && !hasCustomQuery && _lyricsFetchState.value.fetchingSongKey == songKey) return
        autoFetchedLyricsKeys.add(songKey)

        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch {
            val lookupTitle = overrideTitle?.trim().takeUnless { it.isNullOrBlank() } ?: song.title
            val lookupArtist = overrideArtist?.trim().takeUnless { it.isNullOrBlank() } ?: song.artist
            _lyricsFetchState.update { state ->
                state.copy(
                    fetchingSongKey = songKey,
                    statusBySongKey = state.statusBySongKey + (
                        songKey to "Searching synced lyrics (LRCLIB, NetEase, Lyrics.ovh)..."
                    )
                )
            }
            when (
                val res = lyricsFetchService.fetchLyrics(
                    rawTitle = lookupTitle,
                    rawArtist = lookupArtist,
                    album = if (hasCustomQuery) "" else song.album,
                    durationMs = if (hasCustomQuery) 0L else song.durationMs
                )
            ) {
                is LyricsFetchResult.Found -> {
                    if (song.id > 0L) {
                        repository.updateSongLyrics(song.id, res.lyricsText)
                    }
                    _lyricsFetchState.update { state ->
                        state.copy(
                            fetchingSongKey = if (state.fetchingSongKey == songKey) null else state.fetchingSongKey,
                            liveLyricsBySongKey = state.liveLyricsBySongKey + (songKey to res.lyricsText),
                            sourceBySongKey = state.sourceBySongKey + (songKey to res.sourceLabel),
                            statusBySongKey = state.statusBySongKey + (songKey to res.sourceLabel)
                        )
                    }
                    if (force || hasCustomQuery) {
                        _snackbarMessage.value = "Loaded ${res.sourceLabel}"
                    }
                }
                is LyricsFetchResult.NotFound -> {
                    _lyricsFetchState.update { state ->
                        state.copy(
                            fetchingSongKey = if (state.fetchingSongKey == songKey) null else state.fetchingSongKey,
                            statusBySongKey = state.statusBySongKey + (songKey to res.reason)
                        )
                    }
                    if (force || hasCustomQuery) {
                        _snackbarMessage.value = res.reason
                    }
                }
            }
        }
    }

    fun updateEqSettings(eq: EqSettings) {
        TewwAudioEffectsEngine.applySettings(eq)
        val activeRoute = activeDeviceRoute.value
        viewModelScope.launch {
            settingsStore.saveEqSettings(eq, route = activeRoute)
        }
    }

    fun selectDeviceProfile(route: AudioDeviceRoute) {
        TewwAudioEffectsEngine.updateManualRouteOverride(route)
        val profileEq = preferences.value.perDeviceEqProfiles[route] ?: preferences.value.eqSettings
        TewwAudioEffectsEngine.applySettings(profileEq)
        _snackbarMessage.value = "Active EQ profile: ${route.label}"
    }

    fun refreshConnectedOutputs() {
        TewwAudioEffectsEngine.refreshOutputDevices(getApplication())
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
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playerController.reorderQueue(fromIndex, toIndex)
    fun removeQueueIndex(index: Int) = playerController.removeFromQueue(index)
    fun sortUpcomingByBpm(ascending: Boolean = true) {
        playerController.sortUpcomingByBpm(ascending)
        _snackbarMessage.value = if (ascending) {
            "Up Next sorted by BPM (low → high)"
        } else {
            "Up Next sorted by BPM (high → low)"
        }
    }

    fun setAbPointA() {
        PlaybackControlBridge.setPointA(playbackState.value.positionMs)
        _snackbarMessage.value = "A–B Loop point A set"
    }

    fun setAbPointB() {
        val st = playbackState.value
        PlaybackControlBridge.setPointB(st.positionMs, st.durationMs)
        _snackbarMessage.value = "A–B Loop active"
    }

    fun nudgeAbA(deltaMs: Long) {
        PlaybackControlBridge.nudgeA(deltaMs, playbackState.value.durationMs.coerceAtLeast(1_000L))
    }

    fun nudgeAbB(deltaMs: Long) {
        PlaybackControlBridge.nudgeB(deltaMs, playbackState.value.durationMs.coerceAtLeast(1_000L))
    }

    fun toggleAbLoop() = PlaybackControlBridge.toggleEnabled()

    fun clearAbLoop() {
        PlaybackControlBridge.clearAbLoop()
        _snackbarMessage.value = "A–B Loop cleared"
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun nextTrack() = playerController.next()
    fun previousTrack() = playerController.previous()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playerController.setPlaybackSpeed(speed)
    fun setPlaybackPitch(pitch: Float) {
        playerController.setPlaybackPitch(pitch)
        viewModelScope.launch { settingsStore.setPlaybackPitch(pitch) }
    }

    fun applyMoodSoundPreset(preset: MoodSoundPreset) {
        playerController.setPlaybackSpeed(preset.speed)
        playerController.setPlaybackPitch(preset.pitch)
        val currentEq = preferences.value.eqSettings
        val nextEnabled = if (preset.reverbPreset > 0) true else currentEq.enabled
        val updatedEq = currentEq.copy(
            enabled = nextEnabled,
            reverbPreset = preset.reverbPreset
        )
        TewwAudioEffectsEngine.applySettings(updatedEq)
        val activeRoute = activeDeviceRoute.value
        viewModelScope.launch {
            settingsStore.setPlaybackPitch(preset.pitch)
            settingsStore.saveEqSettings(updatedEq, route = activeRoute)
        }
        _snackbarMessage.value = "Sound mode: ${preset.label}"
    }

    fun clearPlaybackError() = playerController.clearError()

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        PlaybackControlBridge.resetSleepFade()
        playerController.setVolume(1.0f)
        if (minutes == SLEEP_TIMER_END_OF_TRACK) {
            _sleepTimerSeconds.value = null
            _sleepTimerEndOfTrack.value = true
            _snackbarMessage.value = "Sleep timer set for end of current track"
            return
        }
        _sleepTimerEndOfTrack.value = false
        if (minutes <= 0) {
            _sleepTimerSeconds.value = null
            _snackbarMessage.value = "Sleep timer turned off"
            return
        }
        val totalSeconds = minutes * 60
        _sleepTimerSeconds.value = totalSeconds
        _snackbarMessage.value = "Sleep timer set for $minutes min (with 8s smooth fade-out)"
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _sleepTimerSeconds.value = remaining
                if (remaining in 1..8) {
                    val ratio = remaining / 8f
                    playerController.setVolume(ratio * ratio)
                }
            }
            playerController.pause()
            delay(250L)
            PlaybackControlBridge.resetSleepFade()
            playerController.setVolume(1.0f)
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

    fun setPendingInstallApkPath(path: String?) {
        _pendingInstallApkPath.value = path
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
                    "SHA-256 verified! Launching installer for ${release.tagName}"
                } else {
                    "Downloaded ${release.tagName} — launching installer"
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

    fun setGlassTheme(theme: GlassThemeId) {
        viewModelScope.launch {
            settingsStore.setGlassTheme(theme)
            _snackbarMessage.value = "Theme switched to ${theme.displayName}"
        }
    }

    fun setPlayerSkin(skin: PlayerSkinId) {
        viewModelScope.launch {
            settingsStore.setPlayerSkin(skin)
            _snackbarMessage.value = "Player skin: ${skin.displayName}"
        }
    }

    fun setSyncAppThemeWithAlbumArt(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setSyncAppThemeWithAlbumArt(enabled)
        }
    }

    fun setClassicGlassVinylMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setClassicGlassVinylMode(enabled)
        }
    }

    fun setNavBarStyle(style: NavBarStyle) {
        viewModelScope.launch {
            settingsStore.setNavBarStyle(style)
            _snackbarMessage.value = "Navigation: ${style.displayName}"
        }
    }

    fun setNavLabelMode(mode: NavLabelMode) {
        viewModelScope.launch {
            settingsStore.setNavLabelMode(mode)
        }
    }

    fun setNavHighlightStyle(style: NavHighlightStyle) {
        viewModelScope.launch {
            settingsStore.setNavHighlightStyle(style)
        }
    }

    fun setNavDensity(density: NavDensity) {
        viewModelScope.launch {
            settingsStore.setNavDensity(density)
        }
    }

    private fun backfillMissingYouTubeArtwork(librarySongs: List<SongEntity>) {
        val candidates = librarySongs.filter { song ->
            song.id > 0L &&
                song.id !in attemptedArtworkBackfillIds &&
                (song.artworkPath.isNullOrBlank() || !File(song.artworkPath).exists()) &&
                !song.sourceUrl.isNullOrBlank() &&
                LinkImportService.extractYouTubeVideoId(song.sourceUrl) != null
        }
        if (candidates.isEmpty()) return
        viewModelScope.launch {
            artworkBackfillMutex.withLock {
                for (song in candidates) {
                    if (song.id in attemptedArtworkBackfillIds) continue
                    attemptedArtworkBackfillIds.add(song.id)
                    val src = song.sourceUrl ?: continue
                    val baseName = File(song.filePath).nameWithoutExtension.ifBlank { "yt_art_${song.id}" }
                    val cachedPath = runCatching {
                        downloadEngine.fetchAndCacheArtwork(
                            artworkUrl = null,
                            sourceUrl = src,
                            baseName = baseName
                        )
                    }.getOrNull()
                    if (!cachedPath.isNullOrBlank()) {
                        repository.updateSongFullTags(
                            songId = song.id,
                            title = song.title,
                            artist = song.artist,
                            album = song.album,
                            year = song.year,
                            genre = song.genre,
                            artworkPath = cachedPath
                        )
                    }
                }
            }
        }
    }

    fun setLyricsAnimationStyle(style: LyricsAnimationStyle) {
        viewModelScope.launch {
            settingsStore.setLyricsAnimationStyle(style)
            _snackbarMessage.value = "Lyrics animation: ${style.displayName}"
        }
    }

    fun setKhmerFontOption(option: KhmerFontOption) {
        viewModelScope.launch {
            settingsStore.setKhmerFontOption(option)
            _snackbarMessage.value = "Khmer font: ${option.displayName}"
        }
    }

    fun setInlineKhmerTranslation(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setInlineKhmerTranslation(enabled)
            if (enabled) {
                val activeSong = playbackState.value.currentSong
                if (activeSong != null) {
                    val key = songLyricsKey(activeSong)
                    val raw = _lyricsFetchState.value.liveLyricsBySongKey[key]?.takeIf { it.isNotBlank() }
                        ?: activeSong.lyricsText?.takeIf { it.isNotBlank() }
                    if (!raw.isNullOrBlank()) {
                        translateLyricsToKhmer(key, raw, forceRefresh = false)
                    }
                }
            }
        }
    }

    fun setLyricsOffsetMs(offsetMs: Long) {
        viewModelScope.launch {
            settingsStore.setLyricsOffsetMs(offsetMs)
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setReducedMotion(enabled)
        }
    }

    fun retryKhmerTranslation() {
        val activeSong = playbackState.value.currentSong ?: return
        val key = songLyricsKey(activeSong)
        val raw = _lyricsFetchState.value.liveLyricsBySongKey[key]?.takeIf { it.isNotBlank() }
            ?: activeSong.lyricsText?.takeIf { it.isNotBlank() }
            ?: return
        translateLyricsToKhmer(key, raw, forceRefresh = true)
    }

    private fun translateLyricsToKhmer(songKey: String, rawLyrics: String, forceRefresh: Boolean) {
        val parsed = LyricsParser.parse(rawLyrics)
        if (parsed.lines.isEmpty()) return

        khmerTranslateJob?.cancel()
        khmerTranslateJob = viewModelScope.launch {
            _khmerTranslationState.value = KhmerTranslationUiState(
                songKey = songKey,
                isTranslating = true,
                translation = _khmerTranslationState.value.takeIf { it.songKey == songKey }?.translation,
                alreadyInKhmer = false,
                errorMessage = null
            )
            when (
                val res = khmerTranslator.translateLinesToKhmer(
                    songKey = songKey,
                    lines = parsed.lines.map { it.text },
                    forceRefresh = forceRefresh
                )
            ) {
                is KhmerTranslationResult.Success -> {
                    _khmerTranslationState.value = KhmerTranslationUiState(
                        songKey = songKey,
                        isTranslating = false,
                        translation = res.translation,
                        alreadyInKhmer = false,
                        errorMessage = null
                    )
                }
                is KhmerTranslationResult.AlreadyInKhmer -> {
                    _khmerTranslationState.value = KhmerTranslationUiState(
                        songKey = songKey,
                        isTranslating = false,
                        translation = res.translation,
                        alreadyInKhmer = true,
                        errorMessage = null
                    )
                }
                is KhmerTranslationResult.Error -> {
                    _khmerTranslationState.value = KhmerTranslationUiState(
                        songKey = songKey,
                        isTranslating = false,
                        translation = null,
                        alreadyInKhmer = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDarkMode(enabled)
            _snackbarMessage.value = if (enabled) "Midnight Dark theme on" else "Arctic Light theme on"
        }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setGaplessPlayback(enabled)
            _snackbarMessage.value = if (enabled) "Gapless playback enabled" else "Gapless playback disabled"
        }
    }

    fun setAutoFetchLyrics(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoFetchLyrics(enabled)
            _snackbarMessage.value = if (enabled) {
                "Auto-fetch synced lyrics enabled"
            } else {
                "Auto-fetch synced lyrics disabled"
            }
            if (enabled) {
                val activeSong = playbackState.value.currentSong
                if (activeSong != null) {
                    val key = songLyricsKey(activeSong)
                    val existing = activeSong.lyricsText?.takeIf { it.isNotBlank() }
                        ?: _lyricsFetchState.value.liveLyricsBySongKey[key]
                    if (existing.isNullOrBlank()) {
                        fetchLyricsOnline(activeSong, force = false)
                    }
                }
            }
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch {
            settingsStore.setCrossfadeSeconds(seconds)
            _snackbarMessage.value = if (seconds == 0) {
                "Crossfade turned off"
            } else {
                "Crossfade set to ${seconds}s"
            }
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

    fun setExportToMusicFolder(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setExportToMusicFolder(enabled)
            _snackbarMessage.value = if (enabled) {
                "Downloads will also save to Music/TEWW Music"
            } else {
                "Downloads will stay private inside TEWW Music"
            }
        }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setWifiOnlyDownloads(enabled)
            _snackbarMessage.value = if (enabled) {
                "Wi-Fi only downloads enabled"
            } else {
                "Downloads allowed on Wi-Fi and mobile data"
            }
        }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setVisualizerEnabled(enabled) }
    }

    fun setBeatGlowEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBeatGlowEnabled(enabled) }
    }

    fun setBackdropBlurDp(blurDp: Float) {
        viewModelScope.launch { settingsStore.setBackdropBlurDp(blurDp) }
    }

    fun setGlassOpacity(opacity: Float) {
        viewModelScope.launch { settingsStore.setGlassOpacity(opacity) }
    }

    fun setPerformanceModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setPerformanceModeEnabled(enabled)
            _snackbarMessage.value = if (enabled) {
                "Performance Mode enabled (low-overhead glass)"
            } else {
                "Performance Mode off (full optical blur)"
            }
        }
    }

    fun setAutoPlayOnHeadsetConnect(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoPlayOnHeadsetConnect(enabled)
            _snackbarMessage.value = if (enabled) {
                "Auto-play on headset connect enabled"
            } else {
                "Auto-play on headset connect disabled"
            }
        }
    }

    fun setFloatingMiniLyricsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setFloatingMiniLyricsEnabled(enabled) }
    }

    fun completeWelcome() {
        viewModelScope.launch { settingsStore.setHasCompletedWelcome(true) }
    }

    fun setSmartAutoplayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setSmartAutoplayEnabled(enabled)
            _snackbarMessage.value = if (enabled) {
                "Smart Queue Autoplay enabled"
            } else {
                "Smart Queue Autoplay off"
            }
        }
    }

    fun playDailyMix(mix: DailyMix) {
        if (mix.songs.isEmpty()) return
        playerController.playQueue(mix.songs, 0)
        _isNowPlayingOpen.value = true
    }

    fun saveDailyMixAsPlaylist(mix: DailyMix) {
        if (mix.songs.isEmpty()) return
        viewModelScope.launch {
            val playlistId = repository.createPlaylist(mix.title)
            for (track in mix.songs) {
                if (track.id > 0L) {
                    repository.addSongToPlaylist(playlistId, track.id)
                }
            }
            _snackbarMessage.value = "Saved \"${mix.title}\" as a playlist"
        }
    }

    fun playNextBatch(batch: List<SongEntity>) {
        if (batch.isEmpty()) return
        batch.asReversed().forEach { playerController.playNext(it) }
        _snackbarMessage.value = "Queued ${batch.size} ${if (batch.size == 1) "track" else "tracks"} to Play Next"
    }

    fun favoriteBatch(batch: List<SongEntity>) {
        if (batch.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            batch.filter { !it.isLiked && it.id > 0L }.forEach {
                repository.toggleLike(it)
                count++
            }
            _snackbarMessage.value = if (count > 0) "Added $count tracks to Favorites" else "Selected tracks already favorited"
        }
    }

    fun deleteSongsBatch(batch: List<SongEntity>) {
        if (batch.isEmpty()) return
        viewModelScope.launch {
            val currentId = playbackState.value.currentSong?.id
            batch.forEach { song ->
                if (currentId == song.id) playerController.onSongDeleted(song.id)
                repository.removeSong(song)
            }
            if (playbackState.value.currentSong == null) {
                _isNowPlayingOpen.value = false
            }
            refreshStorageFootprint()
            _snackbarMessage.value = "Deleted ${batch.size} ${if (batch.size == 1) "track" else "tracks"}"
        }
    }

    fun addSongsToPlaylistBatch(playlist: PlaylistEntity, batch: List<SongEntity>) {
        if (batch.isEmpty()) return
        viewModelScope.launch {
            var added = 0
            batch.filter { it.id > 0L }.forEach { song ->
                if (repository.addSongToPlaylist(playlist.id, song.id)) added++
            }
            _snackbarMessage.value = "Added $added ${if (added == 1) "track" else "tracks"} to ${playlist.name}"
        }
    }

    fun removeMissingFiles(missing: List<SongEntity>) {
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val currentId = playbackState.value.currentSong?.id
            missing.forEach { song ->
                if (currentId == song.id) playerController.onSongDeleted(song.id)
                repository.removeSong(song)
            }
            if (playbackState.value.currentSong == null) {
                _isNowPlayingOpen.value = false
            }
            refreshStorageFootprint()
            _snackbarMessage.value = "Pruned ${missing.size} missing file ${if (missing.size == 1) "entry" else "entries"}"
        }
    }

    fun removeDuplicateSongs(songsToRemove: List<SongEntity>) {
        if (songsToRemove.isEmpty()) return
        viewModelScope.launch {
            val currentId = playbackState.value.currentSong?.id
            var removedCount = 0
            var freedBytes = 0L
            for (s in songsToRemove) {
                if (currentId == s.id) {
                    playerController.onSongDeleted(s.id)
                }
                repository.removeSong(s)
                removedCount++
                freedBytes += s.fileSizeBytes.coerceAtLeast(0L)
            }
            if (playbackState.value.currentSong == null) {
                _isNowPlayingOpen.value = false
            }
            refreshStorageFootprint()
            val mb = freedBytes / (1024.0 * 1024.0)
            _snackbarMessage.value = String.format(
                java.util.Locale.US,
                "Cleaned $removedCount duplicate tracks (%.1f MB freed)",
                mb
            )
        }
    }

    fun clearListeningStats() {
        statsStore.clearStats()
        _snackbarMessage.value = "Listening stats cleared"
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
        lyricsFetchJob?.cancel()
        khmerTranslateJob?.cancel()
        apkUpdateDownloader.release()
        playerController.release()
        super.onCleared()
    }

    companion object {
        const val SLEEP_TIMER_END_OF_TRACK = -1

        fun songLyricsKey(song: SongEntity): String = "${song.id}_${song.title}_${song.artist}"
    }
}
