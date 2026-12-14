package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.SongEntity
import com.example.ui.LibrarySubTab
import com.example.ui.TewwTab
import com.example.ui.TewwViewModel
import com.example.ui.components.AddToListDialog
import com.example.ui.components.AmbientOrbsBackground
import com.example.ui.components.ConfirmRemoveSongDialog
import com.example.ui.components.DraggableGlassNavBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TracklistImportSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.TewwAppTheme
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        setContent {
            TewwApp()
        }
    }
}

@Composable
fun TewwApp(
    viewModel: TewwViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistItems by viewModel.playlistItems.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val searchSubTab by viewModel.searchSubTab.collectAsStateWithLifecycle()
    val librarySubTab by viewModel.librarySubTab.collectAsStateWithLifecycle()
    val openPlaylistId by viewModel.openPlaylistId.collectAsStateWithLifecycle()
    val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isImportingFiles by viewModel.isImportingFiles.collectAsStateWithLifecycle()
    val linkImportState by viewModel.linkImportState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var showTracklistSheet by remember { mutableStateOf(false) }
    var tracklistNameInput by remember { mutableStateOf("") }
    var tracklistBodyInput by remember { mutableStateOf("") }
    var songToRemove by remember { mutableStateOf<SongEntity?>(null) }
    var songToAddToList by remember { mutableStateOf<SongEntity?>(null) }

    var hasNotificationPermission by remember {
        mutableStateOf(checkNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    }

    // Zero-permission SAF multi-file audio picker
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalAudioFiles(uris)
        }
    }

    // Zero-permission SAF picker for CSV / M3U / TXT tracklist files
    val tracklistFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = readTextFromUri(context, uri)
            if (text != null) {
                tracklistBodyInput = text
                if (tracklistNameInput.isBlank()) {
                    tracklistNameInput = readFileNameWithoutExt(context, uri) ?: "Spotify list"
                }
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearPlaybackError()
        }
    }

    // Status bar icons follow theme: dark icons on Vinyl (light paper), light icons on dark themes
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = preferences.theme.isLightSurface
            controller.isAppearanceLightNavigationBars = preferences.theme.isLightSurface
        }
    }

    // Hardware back: close open sheet/Now Playing -> open list -> go Home tab -> exit
    val canHandleTabBack = selectedTab != TewwTab.HOME &&
        !isNowPlayingOpen &&
        !showTracklistSheet &&
        !(selectedTab == TewwTab.LIBRARY && librarySubTab == LibrarySubTab.LISTS && openPlaylistId != null)

    BackHandler(enabled = canHandleTabBack) {
        viewModel.selectTab(TewwTab.HOME)
    }

    val ensureNotificationPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val dynamicHue = if (preferences.songColorsEnabled) playbackState.currentSong?.hue else null

    TewwAppTheme(
        selectedTheme = preferences.theme,
        dynamicSongHue = dynamicHue,
        animationsEnabled = preferences.animationsEnabled,
        glassBlurAmount = preferences.glassBlurAmount
    ) {
        val c = LocalTewwColors.current
        val hasMiniPlayer = playbackState.currentSong != null
        val bottomContentPadding = if (hasMiniPlayer) 186.dp else 112.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
        ) {
            // Drifting ambient glow orbs behind all frosted glass surfaces
            AmbientOrbsBackground(
                enabled = preferences.ambientGlowEnabled,
                animationsEnabled = preferences.animationsEnabled
            )

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (hasMiniPlayer) 160.dp else 90.dp)
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (!preferences.animationsEnabled) {
                                fadeIn(tween(1)).togetherWith(fadeOut(tween(1)))
                            } else {
                                val forward = targetState.index >= initialState.index
                                val slideIn = slideInHorizontally(tween(240)) { w -> if (forward) w / 4 else -w / 4 }
                                val slideOut = slideOutHorizontally(tween(200)) { w -> if (forward) -w / 4 else w / 4 }
                                (slideIn + fadeIn(tween(220))).togetherWith(slideOut + fadeOut(tween(160)))
                            }
                        },
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            TewwTab.HOME -> HomeScreen(
                                songs = songs,
                                currentSong = playbackState.currentSong,
                                isPlaying = playbackState.isPlaying,
                                animationsEnabled = preferences.animationsEnabled,
                                showUpdateBanner = preferences.seenBannerVersion != BuildConfig.VERSION_NAME,
                                isImportingFiles = isImportingFiles,
                                bottomContentPadding = bottomContentPadding,
                                onImportAudioClick = {
                                    audioPickerLauncher.launch(arrayOf("audio/*"))
                                },
                                onOpenSettings = { viewModel.selectTab(TewwTab.SETTINGS) },
                                onDismissBanner = viewModel::dismissUpdateBanner,
                                onHeroClick = { song ->
                                    ensureNotificationPermissionIfNeeded()
                                    if (playbackState.currentSong == null) {
                                        viewModel.playSongFromList(songs, song, openPlayer = true)
                                    } else {
                                        viewModel.openNowPlaying()
                                    }
                                },
                                onPlaySong = { song ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playSongFromList(songs, song)
                                },
                                onToggleLike = viewModel::toggleLike,
                                onRequestAddToList = { songToAddToList = it },
                                onRequestRemoveSong = { songToRemove = it }
                            )

                            TewwTab.SEARCH -> SearchScreen(
                                subTab = searchSubTab,
                                searchQuery = searchQuery,
                                songs = songs,
                                currentSongId = playbackState.currentSong?.id,
                                linkState = linkImportState,
                                bottomContentPadding = bottomContentPadding,
                                onSelectSubTab = viewModel::selectSearchSubTab,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSearchYouTube = { query -> openYouTubeSearch(context, query) },
                                onPlaySong = { song ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playSongFromList(songs, song)
                                },
                                onToggleLike = viewModel::toggleLike,
                                onRequestAddToList = { songToAddToList = it },
                                onRequestRemoveSong = { songToRemove = it },
                                onLinkUrlChange = viewModel::updateLinkInput,
                                onSaveCopyChange = viewModel::setSaveCopyToLibrary,
                                onSubmitLink = {
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.submitLinkImport()
                                },
                                onOpenTracklistSheet = { showTracklistSheet = true }
                            )

                            TewwTab.LIBRARY -> LibraryScreen(
                                songs = songs,
                                likedSongs = likedSongs,
                                playlists = playlists,
                                playlistItems = playlistItems,
                                subTab = librarySubTab,
                                openPlaylistId = openPlaylistId,
                                currentSongId = playbackState.currentSong?.id,
                                bottomContentPadding = bottomContentPadding,
                                onSelectSubTab = viewModel::selectLibrarySubTab,
                                onOpenPlaylist = viewModel::openPlaylist,
                                onImportAudioClick = {
                                    audioPickerLauncher.launch(arrayOf("audio/*"))
                                },
                                onOpenTracklistSheet = { showTracklistSheet = true },
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onPlayFromQueue = { queue, song ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playSongFromList(queue, song)
                                },
                                onToggleLike = viewModel::toggleLike,
                                onRequestAddToList = { songToAddToList = it },
                                onRequestRemoveSong = { songToRemove = it },
                                onSearchYouTube = { query -> openYouTubeSearch(context, query) }
                            )

                            TewwTab.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                isPlaying = playbackState.isPlaying,
                                hasActiveSong = playbackState.currentSong != null,
                                shuffleEnabled = playbackState.shuffleEnabled,
                                repeatMode = playbackState.repeatMode,
                                trackCount = songs.size,
                                likedCount = likedSongs.size,
                                storageBytes = storageBytes,
                                updateState = updateState,
                                needsNotificationPermission =
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission,
                                bottomContentPadding = bottomContentPadding,
                                onSelectTheme = viewModel::selectTheme,
                                onToggleAnimations = viewModel::setAnimationsEnabled,
                                onToggleSongColors = viewModel::setSongColorsEnabled,
                                onToggleAmbientGlow = viewModel::setAmbientGlowEnabled,
                                onGlassBlurChange = viewModel::setGlassBlurAmount,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onCycleRepeat = viewModel::cycleRepeatMode,
                                onToggleKeepAwake = viewModel::setKeepScreenAwakeInPlayer,
                                onClearLikes = viewModel::clearAllLikes,
                                onRequestNotificationPermission = ensureNotificationPermissionIfNeeded,
                                onCheckForUpdates = viewModel::checkForUpdates,
                                onOpenUrl = { url -> openExternalUrl(context, url) }
                            )
                        }
                    }
                }
            }

            // Floating dock (.dock) with bottom gradient fade + Mini Player + Draggable Glass Nav
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, c.bg.copy(alpha = 0.86f))
                        )
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                AnimatedVisibility(
                    visible = hasMiniPlayer && !isNowPlayingOpen,
                    enter = slideInVertically(tween(240)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(150))
                ) {
                    Column {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            animationsEnabled = preferences.animationsEnabled,
                            onOpenNowPlaying = viewModel::openNowPlaying,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onPrevious = viewModel::previousTrack,
                            onNext = viewModel::nextTrack
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                DraggableGlassNavBar(
                    selectedTab = selectedTab,
                    onTabSelected = { tab ->
                        if (tab != TewwTab.LIBRARY) viewModel.openPlaylist(null)
                        viewModel.selectTab(tab)
                    }
                )
            }

            // Full-Screen Turntable Now Playing Sheet (#np)
            AnimatedVisibility(
                visible = isNowPlayingOpen && playbackState.currentSong != null,
                enter = slideInVertically(tween(if (preferences.animationsEnabled) 320 else 1)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(if (preferences.animationsEnabled) 260 else 1)) { it } + fadeOut(tween(160))
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    animationsEnabled = preferences.animationsEnabled,
                    keepScreenAwake = preferences.keepScreenAwakeInPlayer,
                    onClose = viewModel::closeNowPlaying,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::nextTrack,
                    onPrevious = viewModel::previousTrack,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleLike = viewModel::toggleLike
                )
            }

            // Tracklist Import Bottom Sheet (#sheet)
            AnimatedVisibility(
                visible = showTracklistSheet,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                TracklistImportSheet(
                    listName = tracklistNameInput,
                    tracklistText = tracklistBodyInput,
                    onListNameChange = { tracklistNameInput = it },
                    onTracklistTextChange = { tracklistBodyInput = it },
                    onChooseCsvClick = {
                        tracklistFileLauncher.launch(
                            arrayOf("text/csv", "text/plain", "text/comma-separated-values", "*/*")
                        )
                    },
                    onAddListClick = {
                        if (viewModel.importTracklistText(tracklistNameInput, tracklistBodyInput)) {
                            tracklistNameInput = ""
                            tracklistBodyInput = ""
                            showTracklistSheet = false
                        }
                    },
                    onDismiss = { showTracklistSheet = false }
                )
            }
        }

        // Confirmation dialogs
        songToRemove?.let { song ->
            ConfirmRemoveSongDialog(
                song = song,
                onConfirm = {
                    viewModel.removeSong(song)
                    songToRemove = null
                },
                onDismiss = { songToRemove = null }
            )
        }

        songToAddToList?.let { song ->
            AddToListDialog(
                song = song,
                playlists = playlists,
                onSelectPlaylist = { playlist ->
                    viewModel.addSongToPlaylist(playlist, song)
                    songToAddToList = null
                },
                onOpenImportTracklist = {
                    songToAddToList = null
                    showTracklistSheet = true
                },
                onDismiss = { songToAddToList = null }
            )
        }
    }
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun readTextFromUri(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
}.getOrNull()

private fun readFileNameWithoutExt(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) c.getString(idx)?.substringBeforeLast('.') else null
        } else null
    }
}.getOrNull()

private fun openYouTubeSearch(context: Context, query: String) {
    val encoded = URLEncoder.encode(query.ifBlank { "music" }, "UTF-8")
    openExternalUrl(context, "https://www.youtube.com/results?search_query=$encoded")
}

private fun openExternalUrl(context: Context, url: String) {
    val safeUrl = url.trim()
    if (!safeUrl.startsWith("https://", ignoreCase = true) &&
        !safeUrl.startsWith("http://", ignoreCase = true)
    ) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
