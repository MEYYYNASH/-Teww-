package com.example

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.audiofx.AudioEffect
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
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.DailyMix
import com.example.data.LyricsParser
import com.example.data.local.DownloadStatus
import com.example.data.local.SongEntity
import com.example.ui.LibrarySubTab
import com.example.ui.ProfileSubScreen
import com.example.ui.SearchSubTab
import com.example.ui.TewwTab
import com.example.ui.TewwViewModel
import com.example.ui.components.AddToListDialog
import com.example.ui.components.AudioTagAndArtworkEditorDialog
import com.example.ui.components.ConfirmClearLibraryDialog
import com.example.ui.components.ConfirmRemoveSongDialog
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.DailyMixPreviewSheet
import com.example.ui.components.DownloadQueueSheet
import com.example.ui.components.DuplicateCleanerSheet
import com.example.ui.components.EditorialToastHost
import com.example.ui.components.FloatingMiniLyricsPill
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.ListeningWrappedDashboardSheet
import com.example.ui.components.NavigationCustomizerBottomSheet
import com.example.ui.components.rememberArtworkGlowPalette
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.SkinPickerBottomSheet
import com.example.ui.components.TewwBottomDockScrim
import com.example.ui.components.TracklistImportSheet
import com.example.network.ApkUpdateDownloader
import com.example.network.LinkImportService
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReleasesScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SelfHostedScreen
import com.example.ui.screens.TewwSplashScreen
import com.example.ui.screens.TewwWelcomeScreen
import com.example.ui.screens.YouTubeScreen
import com.example.ui.theme.DynamicGlassAccent
import com.example.ui.theme.LocalDynamicGlassAccent
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.NavDensity
import com.example.ui.theme.OpticalGlassConfig
import com.example.ui.theme.TewwAppTheme
import com.example.ui.theme.TewwGlassBackdrop
import com.example.widget.TewwPlayerWidgetProvider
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
    val preferencesReady by viewModel.preferencesReady.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistItems by viewModel.playlistItems.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val profileSubScreen by viewModel.profileSubScreen.collectAsStateWithLifecycle()
    val searchSubTab by viewModel.searchSubTab.collectAsStateWithLifecycle()
    val songSearchState by viewModel.songSearchState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val librarySubTab by viewModel.librarySubTab.collectAsStateWithLifecycle()
    val librarySearchQuery by viewModel.librarySearchQuery.collectAsStateWithLifecycle()
    val librarySortOrder by viewModel.librarySortOrder.collectAsStateWithLifecycle()
    val openPlaylistId by viewModel.openPlaylistId.collectAsStateWithLifecycle()
    val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
    val isDownloadQueueSheetOpen by viewModel.isDownloadQueueSheetOpen.collectAsStateWithLifecycle()
    val pendingInstallApkPath by viewModel.pendingInstallApkPath.collectAsStateWithLifecycle()
    val youtubeState by viewModel.youtubeState.collectAsStateWithLifecycle()
    val isImportingFiles by viewModel.isImportingFiles.collectAsStateWithLifecycle()
    val linkImportState by viewModel.linkImportState.collectAsStateWithLifecycle()
    val releasesState by viewModel.releasesState.collectAsStateWithLifecycle()
    val apkDownloadStates by viewModel.apkDownloadStates.collectAsStateWithLifecycle()
    val eqHardwareInfo by viewModel.eqHardwareInfo.collectAsStateWithLifecycle()
    val selfHostedState by viewModel.selfHostedState.collectAsStateWithLifecycle()
    val sleepTimerSeconds by viewModel.sleepTimerSeconds.collectAsStateWithLifecycle()
    val sleepTimerEndOfTrack by viewModel.sleepTimerEndOfTrack.collectAsStateWithLifecycle()
    val lyricsFetchState by viewModel.lyricsFetchState.collectAsStateWithLifecycle()
    val khmerTranslationState by viewModel.khmerTranslationState.collectAsStateWithLifecycle()
    val spectrumFrame by viewModel.spectrumFrame.collectAsStateWithLifecycle()
    val activeDeviceRoute by viewModel.activeDeviceRoute.collectAsStateWithLifecycle()
    val connectedOutputs by viewModel.connectedOutputs.collectAsStateWithLifecycle()
    val abLoopState by viewModel.abLoopState.collectAsStateWithLifecycle()
    val dailyMixes by viewModel.dailyMixes.collectAsStateWithLifecycle()
    val wrappedSummary by viewModel.wrappedSummary.collectAsStateWithLifecycle()
    val duplicateGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()
    val missingFileSongs by viewModel.missingFileSongs.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var showTracklistSheet by remember { mutableStateOf(false) }
    var showProfileSkinPicker by remember { mutableStateOf(false) }
    var showNavCustomizerSheet by remember { mutableStateOf(false) }
    var previewingMix by remember { mutableStateOf<DailyMix?>(null) }
    var showWrappedSheet by remember { mutableStateOf(false) }
    var showDuplicateCleanerSheet by remember { mutableStateOf(false) }
    var tracklistNameInput by remember { mutableStateOf("") }
    var tracklistBodyInput by remember { mutableStateOf("") }
    var songToRemove by remember { mutableStateOf<SongEntity?>(null) }
    var songToAddToList by remember { mutableStateOf<SongEntity?>(null) }
    var batchSongsToAdd by remember { mutableStateOf<List<SongEntity>>(emptyList()) }
    var songToEditMeta by remember { mutableStateOf<SongEntity?>(null) }
    var pendingEditedArtworkPath by remember { mutableStateOf<String?>(null) }
    var lrcTargetSongId by remember { mutableStateOf<Long?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showClearLibraryDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showLaunchSplash by remember { mutableStateOf(true) }
    var showReplaySplash by remember { mutableStateOf(false) }
    var showFirstWelcome by remember { mutableStateOf(false) }
    var showReplayWelcome by remember { mutableStateOf(false) }
    var welcomeLaunchEvaluated by remember { mutableStateOf(false) }

    LaunchedEffect(preferencesReady) {
        if (preferencesReady && !welcomeLaunchEvaluated) {
            welcomeLaunchEvaluated = true
            if (!preferences.hasCompletedWelcome) {
                showFirstWelcome = true
                showLaunchSplash = false
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var canInstallUnknownApps by remember {
        mutableStateOf(ApkUpdateDownloader.canInstallUnknownApps(context))
    }
    DisposableEffect(lifecycleOwner, pendingInstallApkPath) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val allowed = ApkUpdateDownloader.canInstallUnknownApps(context)
                canInstallUnknownApps = allowed
                val pendingPath = pendingInstallApkPath
                if (allowed && pendingPath != null) {
                    viewModel.setPendingInstallApkPath(null)
                    if (!ApkUpdateDownloader.launchApkInstaller(context, pendingPath)) {
                        viewModel.showToast("Could not open Android package installer for this APK")
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

    // Zero-permission SAF folder scanner (MP3, FLAC, WAV, AAC, OGG, M4A)
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.scanMusicFolder(treeUri)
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
                    tracklistNameInput = readFileNameWithoutExt(context, uri) ?: "Imported list"
                }
            }
        }
    }

    // Zero-permission SAF picker for synced .lrc / .txt lyrics files
    val lrcFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = lrcTargetSongId
        lrcTargetSongId = null
        if (uri != null && targetId != null) {
            val text = readTextFromUri(context, uri)
            if (!text.isNullOrBlank()) {
                viewModel.saveSongLyrics(targetId, text)
            } else {
                viewModel.showToast("Could not read lyrics file")
            }
        }
    }

    // Zero-permission Android Photo Picker for custom cover art in Tag Editor
    val coverPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importArtworkUriForEditor(uri) { savedPath ->
                pendingEditedArtworkPath = savedPath
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { err ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(err)
            viewModel.clearPlaybackError()
        }
    }

    val welcomeVisible = showFirstWelcome || showReplayWelcome
    val splashVisible = (preferencesReady && showLaunchSplash && !welcomeVisible) || showReplaySplash
    val startupHoldVisible = !preferencesReady
    val overlayVisible = welcomeVisible || splashVisible || startupHoldVisible

    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            val useLightBars = !overlayVisible && !preferences.darkMode
            controller.isAppearanceLightStatusBars = useLightBars
            controller.isAppearanceLightNavigationBars = useLightBars
        }
    }

    val canHandleTabBack = selectedTab != TewwTab.HOME &&
        !isNowPlayingOpen &&
        !showTracklistSheet &&
        !showProfileSkinPicker &&
        !showNavCustomizerSheet &&
        previewingMix == null &&
        !showWrappedSheet &&
        !showDuplicateCleanerSheet &&
        profileSubScreen == ProfileSubScreen.NONE &&
        !(selectedTab == TewwTab.LIBRARY && librarySubTab == LibrarySubTab.LISTS && openPlaylistId != null)

    BackHandler(enabled = canHandleTabBack) {
        viewModel.selectTab(TewwTab.HOME)
    }

    val ensureNotificationPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val activeDownloadCount = remember(downloads) {
        downloads.count {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }
    }

    val availableUpdate = remember(releasesState.releases) {
        val latest = releasesState.releases.firstOrNull { it.isLatest }
            ?: releasesState.releases.firstOrNull()
        latest?.takeIf { it.isNewerThanInstalled }
    }

    val activeSong = playbackState.currentSong
    val activeMusicPalette = if (activeSong != null) {
        rememberArtworkGlowPalette(
            artworkPath = activeSong.artworkPath,
            fallbackHue = activeSong.hue,
            isDark = preferences.glassTheme.isDark
        )
    } else null

    val shouldSyncAmbient = preferences.syncAppThemeWithAlbumArt || preferences.glassTheme.isDynamicAlbumArt

    TewwAppTheme(
        glassTheme = preferences.glassTheme,
        dynamicPrimary = activeMusicPalette?.primaryGlow,
        dynamicSecondary = activeMusicPalette?.secondaryGlow,
        syncWithAlbumArt = shouldSyncAmbient,
        opticalGlassConfig = OpticalGlassConfig(
            backdropBlurDp = preferences.backdropBlurDp,
            glassOpacity = preferences.glassOpacity,
            performanceMode = preferences.performanceModeEnabled
        )
    ) {
        val c = LocalTewwColors.current
        val hasMiniPlayer = activeSong != null
        val navExtraOffset = if (preferences.navDensity == NavDensity.COMPACT) 8.dp else 0.dp
        val bottomContentPadding = (if (hasMiniPlayer) 188.dp else 112.dp) - navExtraOffset

        CompositionLocalProvider(
            LocalDynamicGlassAccent provides DynamicGlassAccent(
                primary = if (shouldSyncAmbient) activeMusicPalette?.primaryGlow else null,
                secondary = if (shouldSyncAmbient) activeMusicPalette?.secondaryGlow else null,
                onPrimary = if (shouldSyncAmbient) activeMusicPalette?.onGlow else null
            )
        ) {
        TewwGlassBackdrop(
            musicOrbPrimary = activeMusicPalette?.primaryGlow,
            musicOrbSecondary = activeMusicPalette?.secondaryGlow,
            showAmbientGlow = shouldSyncAmbient,
            beatEnergy = if (preferences.beatGlowEnabled && !preferences.reducedMotion && !preferences.performanceModeEnabled) {
                spectrumFrame.bassEnergy
            } else 0f
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    EditorialToastHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (hasMiniPlayer) 168.dp else 94.dp)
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
                        targetState = Pair(selectedTab, profileSubScreen),
                        transitionSpec = {
                            val silkEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                            val isSubScreenPush = targetState.first == initialState.first &&
                                targetState.second != ProfileSubScreen.NONE &&
                                initialState.second == ProfileSubScreen.NONE
                            val isSubScreenPop = targetState.first == initialState.first &&
                                targetState.second == ProfileSubScreen.NONE &&
                                initialState.second != ProfileSubScreen.NONE

                            when {
                                isSubScreenPush -> {
                                    (slideInHorizontally(tween(340, easing = silkEase)) { (it * 0.24f).toInt() } +
                                        fadeIn(tween(260, easing = silkEase)) +
                                        scaleIn(initialScale = 0.96f, animationSpec = tween(340, easing = silkEase)))
                                        .togetherWith(
                                            slideOutHorizontally(tween(300, easing = silkEase)) { (-it * 0.08f).toInt() } +
                                                scaleOut(targetScale = 0.95f, animationSpec = tween(300, easing = silkEase)) +
                                                fadeOut(tween(200))
                                        )
                                }
                                isSubScreenPop -> {
                                    (slideInHorizontally(tween(340, easing = silkEase)) { (-it * 0.10f).toInt() } +
                                        scaleIn(initialScale = 0.95f, animationSpec = tween(340, easing = silkEase)) +
                                        fadeIn(tween(260, easing = silkEase)))
                                        .togetherWith(
                                            slideOutHorizontally(tween(300, easing = silkEase)) { (it * 0.22f).toInt() } +
                                                scaleOut(targetScale = 0.97f, animationSpec = tween(280, easing = silkEase)) +
                                                fadeOut(tween(200))
                                        )
                                }
                                else -> {
                                    val slideDelta = if (targetState.first.index >= initialState.first.index) 1 else -1
                                    (slideInHorizontally(
                                        animationSpec = tween(310, easing = silkEase),
                                        initialOffsetX = { (it * 0.10f * slideDelta).toInt() }
                                    ) + scaleIn(
                                        initialScale = 0.975f,
                                        animationSpec = tween(310, easing = silkEase)
                                    ) + fadeIn(tween(260, easing = silkEase)))
                                        .togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = tween(260, easing = silkEase),
                                                targetOffsetX = { (-it * 0.07f * slideDelta).toInt() }
                                            ) + scaleOut(
                                                targetScale = 0.98f,
                                                animationSpec = tween(260, easing = silkEase)
                                            ) + fadeOut(tween(180))
                                        )
                                }
                            }
                        },
                        label = "tabTransition"
                    ) { (tab, subScreen) ->
                        when {
                            tab == TewwTab.PROFILE && subScreen == ProfileSubScreen.RELEASES -> ReleasesScreen(
                                releasesState = releasesState,
                                apkDownloadStates = apkDownloadStates,
                                canInstallUnknownApps = canInstallUnknownApps,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { viewModel.openProfileSubScreen(ProfileSubScreen.NONE) },
                                onRefresh = { viewModel.loadReleases(force = true) },
                                onRequestUnknownAppsPermission = {
                                    if (!ApkUpdateDownloader.openUnknownAppSourcesSettings(context)) {
                                        viewModel.showToast("Open Android Settings → Apps → Special app access → Install unknown apps")
                                    }
                                },
                                onDownloadApkInApp = { release ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.downloadReleaseApk(release) { ready ->
                                        if (ApkUpdateDownloader.canInstallUnknownApps(context)) {
                                            if (!ApkUpdateDownloader.launchApkInstaller(context, ready.filePath)) {
                                                viewModel.showToast("Could not open Android package installer for this APK")
                                            }
                                        } else {
                                            viewModel.setPendingInstallApkPath(ready.filePath)
                                            ApkUpdateDownloader.openUnknownAppSourcesSettings(context)
                                            viewModel.showToast("Enable \"Allow from this source\" to install automatically")
                                        }
                                    }
                                },
                                onCancelApkDownload = viewModel::cancelReleaseApkDownload,
                                onInstallDownloadedApk = { ready ->
                                    if (!ApkUpdateDownloader.canInstallUnknownApps(context)) {
                                        viewModel.setPendingInstallApkPath(ready.filePath)
                                        ApkUpdateDownloader.openUnknownAppSourcesSettings(context)
                                    } else if (!ApkUpdateDownloader.launchApkInstaller(context, ready.filePath)) {
                                        viewModel.showToast("Could not open Android package installer for this APK")
                                    }
                                },
                                onOpenUrl = { url -> openExternalUrl(context, url) }
                            )

                            tab == TewwTab.PROFILE && subScreen == ProfileSubScreen.DOWNLOADS -> DownloadsScreen(
                                downloads = downloads,
                                storageBytes = storageBytes,
                                wifiOnlyDownloads = preferences.wifiOnlyDownloads,
                                exportToMusicFolder = preferences.exportToMusicFolder,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { viewModel.openProfileSubScreen(ProfileSubScreen.NONE) },
                                onToggleWifiOnly = viewModel::setWifiOnlyDownloads,
                                onToggleExportToMusicFolder = viewModel::setExportToMusicFolder,
                                onPause = viewModel::pauseDownload,
                                onResume = viewModel::resumeDownload,
                                onCancel = viewModel::cancelDownload,
                                onDeleteRecord = viewModel::deleteDownloadRecord,
                                onClearFinished = viewModel::clearFinishedDownloads,
                                onPlayCompleted = { record ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playCompletedDownload(record)
                                }
                            )

                            tab == TewwTab.PROFILE && subScreen == ProfileSubScreen.SELF_HOSTED -> SelfHostedScreen(
                                preferences = preferences,
                                serverState = selfHostedState,
                                bottomContentPadding = bottomContentPadding,
                                onBack = { viewModel.openProfileSubScreen(ProfileSubScreen.NONE) },
                                onConnect = viewModel::connectSelfHostedServer,
                                onDisconnect = viewModel::disconnectSelfHostedServer,
                                onOpenAlbum = viewModel::openServerAlbum,
                                onStreamTrack = { list, track ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.streamServerTrack(list, track)
                                },
                                onDownloadTrack = viewModel::downloadServerTrack
                            )

                            tab == TewwTab.HOME -> HomeScreen(
                                songs = songs,
                                recentlyPlayed = recentlyPlayed,
                                currentSong = playbackState.currentSong,
                                isPlaying = playbackState.isPlaying,
                                isImportingFiles = isImportingFiles,
                                availableUpdate = availableUpdate,
                                dynamicPalette = activeMusicPalette,
                                bottomContentPadding = bottomContentPadding,
                                onImportAudioClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                onScanFolderClick = { folderPickerLauncher.launch(null) },
                                onPasteLinkClick = viewModel::openSearchLinkTab,
                                onImportPlaylistClick = { showTracklistSheet = true },
                                onOpenReleasesClick = { viewModel.openProfileSubScreen(ProfileSubScreen.RELEASES) },
                                onJumpBackInClick = { song ->
                                    ensureNotificationPermissionIfNeeded()
                                    if (playbackState.currentSong?.id == song.id) {
                                        viewModel.openNowPlaying()
                                    } else {
                                        viewModel.playSongFromList(songs, song, openPlayer = true)
                                    }
                                },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onPlaySong = { song ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playSongFromList(songs, song, openPlayer = true)
                                },
                                onToggleLike = viewModel::toggleLike,
                                onRequestAddToList = { songToAddToList = it },
                                onRequestEditMetadata = { songToEditMeta = it },
                                onRequestRemoveSong = { songToRemove = it },
                                dailyMixes = dailyMixes,
                                wrappedSummary = wrappedSummary,
                                onOpenWrapped = { showWrappedSheet = true },
                                onPlayDailyMix = { mix ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playDailyMix(mix)
                                },
                                onPreviewDailyMix = { mix -> previewingMix = mix }
                            )

                            tab == TewwTab.DISCOVER -> {
                                val savedYouTube = remember(playlistItems) {
                                    playlistItems.filter { item ->
                                        item.refProvider?.contains("YouTube", ignoreCase = true) == true ||
                                            (item.refSourceUrl?.let { LinkImportService.extractYouTubeVideoId(it) } != null)
                                    }
                                }
                                YouTubeScreen(
                                    uiState = youtubeState,
                                    savedYouTubeItems = savedYouTube,
                                    bottomContentPadding = bottomContentPadding,
                                    onQueryChange = viewModel::updateYouTubeQuery,
                                    onSubmitQueryOrLink = { override ->
                                        val input = override ?: youtubeState.query
                                        viewModel.resolveAndPlayYouTubeLink(input) { query ->
                                            openYouTubeSearch(context, query)
                                        }
                                    },
                                    onPlaySavedItem = { item ->
                                        val url = item.refSourceUrl.orEmpty()
                                        val vid = LinkImportService.extractYouTubeVideoId(url)
                                        if (vid != null) {
                                            viewModel.openYouTubeVideoInApp(
                                                videoId = vid,
                                                title = item.refTitle ?: "YouTube Track",
                                                artist = item.refArtist ?: "YouTube",
                                                sourceUrl = url
                                            )
                                        } else if (url.isNotBlank()) {
                                            openExternalUrl(context, url)
                                        } else {
                                            openYouTubeSearch(context, "${item.refTitle.orEmpty()} ${item.refArtist.orEmpty()}".trim())
                                        }
                                    },
                                    onSaveActiveVideo = viewModel::saveActiveYouTubeVideo,
                                    onCloseActiveVideo = viewModel::closeActiveYouTubeVideo,
                                    onOpenYouTubeSearch = { q -> openYouTubeSearch(context, q) },
                                    onOpenExternalUrl = { url -> openExternalUrl(context, url) },
                                    onOpenLinkImportTab = viewModel::openSearchLinkTab,
                                    onShowToast = viewModel::showToast
                                )
                            }

                            tab == TewwTab.SEARCH -> SearchScreen(
                                subTab = searchSubTab,
                                searchQuery = searchQuery,
                                songSearchState = songSearchState,
                                songs = songs,
                                downloads = downloads,
                                playlists = playlists,
                                currentSongId = playbackState.currentSong?.id,
                                linkState = linkImportState,
                                bottomContentPadding = bottomContentPadding,
                                onSelectSubTab = viewModel::selectSearchSubTab,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectSearchFilter = viewModel::selectSearchFilter,
                                onSubmitSearch = viewModel::searchMusic,
                                onStreamSearchTrack = { track ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.streamSearchTrack(track)
                                },
                                onDownloadSearchTrack = { track ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.downloadSearchTrack(track)
                                },
                                onOpenSearchPlaylist = viewModel::openSearchPlaylist,
                                onOpenDownloadQueue = viewModel::openDownloadQueueSheet,
                                onPlaySong = { song ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playSongFromList(songs, song, openPlayer = true)
                                },
                                onToggleLike = viewModel::toggleLike,
                                onRequestAddToList = { songToAddToList = it },
                                onRequestEditMetadata = { songToEditMeta = it },
                                onRequestRemoveSong = { songToRemove = it },
                                onLinkUrlChange = viewModel::updateLinkInput,
                                onInspectLink = viewModel::inspectLinkUrl,
                                onSelectLinkQuality = viewModel::selectLinkQuality,
                                onToggleLinkTrackSelection = viewModel::toggleLinkTrackSelection,
                                onToggleSelectAllLinkTracks = viewModel::toggleSelectAllLinkTracks,
                                onPlayLinkPreview = { preview ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playLinkPreviewAudio(preview)
                                },
                                onDownloadLinkPreview = { preview ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.downloadLinkPreview(preview)
                                },
                                onDownloadSingleCollectionTrack = { item, fallbackArt ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.downloadSingleCollectionTrack(item, fallbackArt)
                                },
                                onSaveLinkCollectionAsPlaylist = viewModel::saveLinkCollectionAsPlaylist,
                                onSaveLinkPreview = viewModel::saveLinkPreviewToList,
                                onOpenTracklistSheet = { showTracklistSheet = true },
                                onShowToast = viewModel::showToast
                            )

                            tab == TewwTab.LIBRARY -> LibraryScreen(
                                songs = songs,
                                likedSongs = likedSongs,
                                recentlyPlayed = recentlyPlayed,
                                playlists = playlists,
                                playlistItems = playlistItems,
                                subTab = librarySubTab,
                                searchQuery = librarySearchQuery,
                                sortOrder = librarySortOrder,
                                openPlaylistId = openPlaylistId,
                                currentSongId = playbackState.currentSong?.id,
                                bottomContentPadding = bottomContentPadding,
                                onSelectSubTab = viewModel::selectLibrarySubTab,
                                onSearchQueryChange = viewModel::updateLibrarySearchQuery,
                                onSelectSortOrder = viewModel::selectLibrarySortOrder,
                                onOpenPlaylist = viewModel::openPlaylist,
                                onImportAudioClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                onScanFolderClick = { folderPickerLauncher.launch(null) },
                                onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                onOpenTracklistSheet = { showTracklistSheet = true },
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onPlayFromQueue = { queue, song ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playSongFromList(queue, song, openPlayer = true)
                                },
                                onToggleLike = viewModel::toggleLike,
                                onRequestAddToList = { songToAddToList = it },
                                onRequestEditMetadata = { songToEditMeta = it },
                                onRequestRemoveSong = { songToRemove = it },
                                onOpenExternalUrl = { url -> openExternalUrl(context, url) },
                                onSearchYouTube = { query ->
                                    viewModel.selectTab(TewwTab.SEARCH)
                                    viewModel.selectSearchSubTab(SearchSubTab.SEARCH)
                                    viewModel.searchMusic(query)
                                },
                                duplicateCount = duplicateGroups.sumOf { (it.candidates.size - 1).coerceAtLeast(0) },
                                missingFileCount = missingFileSongs.size,
                                onOpenDuplicateCleaner = { showDuplicateCleanerSheet = true },
                                onPlayNextBatch = { batch ->
                                    ensureNotificationPermissionIfNeeded()
                                    viewModel.playNextBatch(batch)
                                },
                                onFavoriteBatch = viewModel::favoriteBatch,
                                onDeleteBatch = viewModel::deleteSongsBatch,
                                onAddBatchToPlaylist = { batch -> batchSongsToAdd = batch }
                            )

                            else -> ProfileScreen(
                                preferences = preferences,
                                trackCount = songs.size,
                                likedCount = likedSongs.size,
                                activeDownloadCount = activeDownloadCount,
                                storageBytes = storageBytes,
                                releasesState = releasesState,
                                bottomContentPadding = bottomContentPadding,
                                onOpenReleases = { viewModel.openProfileSubScreen(ProfileSubScreen.RELEASES) },
                                onOpenDownloads = { viewModel.openProfileSubScreen(ProfileSubScreen.DOWNLOADS) },
                                onOpenSelfHosted = { viewModel.openProfileSubScreen(ProfileSubScreen.SELF_HOSTED) },
                                onOpenSkinPicker = { showProfileSkinPicker = true },
                                onScanFolder = { folderPickerLauncher.launch(null) },
                                onSelectGlassTheme = viewModel::setGlassTheme,
                                onToggleAutoFetchLyrics = viewModel::setAutoFetchLyrics,
                                onToggleInlineKhmer = viewModel::setInlineKhmerTranslation,
                                onSelectLyricsAnimation = viewModel::setLyricsAnimationStyle,
                                onSelectKhmerFont = viewModel::setKhmerFontOption,
                                onAdjustLyricsOffsetMs = viewModel::setLyricsOffsetMs,
                                onToggleReducedMotion = viewModel::setReducedMotion,
                                onToggleGaplessPlayback = viewModel::setGaplessPlayback,
                                onSelectCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                                onPinMiniPlayerWidget = {
                                    val pinned = requestPinMiniPlayerWidget(context)
                                    viewModel.showToast(
                                        if (pinned) {
                                            "Pin prompt opened for TEWW Mini Player widget"
                                        } else {
                                            "Long-press your home screen → Widgets → TEWW Mini Player"
                                        }
                                    )
                                },
                                onToggleSaveCopy = viewModel::setSaveCopyToLibrary,
                                onToggleExportToMusicFolder = viewModel::setExportToMusicFolder,
                                onToggleWifiOnlyDownloads = viewModel::setWifiOnlyDownloads,
                                onReplaySplash = { showReplaySplash = true },
                                onReplayWelcome = { showReplayWelcome = true },
                                onOpenLicenses = { showLicensesDialog = true },
                                onRequestClearLibrary = { showClearLibraryDialog = true },
                                wrappedSummary = wrappedSummary,
                                duplicateGroupsCount = duplicateGroups.size + missingFileSongs.size,
                                onOpenWrapped = { showWrappedSheet = true },
                                onOpenDuplicateCleaner = { showDuplicateCleanerSheet = true },
                                onToggleVisualizer = viewModel::setVisualizerEnabled,
                                onToggleBeatGlow = viewModel::setBeatGlowEnabled,
                                onToggleSmartAutoplay = viewModel::setSmartAutoplayEnabled,
                                onSelectNavBarStyle = viewModel::setNavBarStyle,
                                onSelectNavLabelMode = viewModel::setNavLabelMode,
                                onSelectNavHighlightStyle = viewModel::setNavHighlightStyle,
                                onSelectNavDensity = viewModel::setNavDensity,
                                onOpenNavCustomizerSheet = { showNavCustomizerSheet = true },
                                onChangeBackdropBlurDp = viewModel::setBackdropBlurDp,
                                onChangeGlassOpacity = viewModel::setGlassOpacity,
                                onTogglePerformanceMode = viewModel::setPerformanceModeEnabled,
                                onToggleAutoPlayOnHeadsetConnect = viewModel::setAutoPlayOnHeadsetConnect,
                                onToggleFloatingMiniLyrics = viewModel::setFloatingMiniLyricsEnabled,
                                onPinWidgetVariant = { variantId ->
                                    val pinned = TewwPlayerWidgetProvider.requestPinWidget(context, variantId)
                                    viewModel.showToast(
                                        if (pinned) {
                                            "Pin prompt opened for TEWW widget"
                                        } else {
                                            "Long-press your home screen → Widgets → TEWW Music"
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Soft bottom fade scrim so scrolling content dissolves cleanly behind the floating dock
            if (!isNowPlayingOpen) {
                TewwBottomDockScrim(
                    hasMiniPlayer = hasMiniPlayer,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            // Floating mini player (66dp pill) + 5-tab Floating pill bottom nav bar (66dp)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = hasMiniPlayer && !isNowPlayingOpen,
                    enter = slideInVertically(
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 400f)
                    ) { it / 2 } + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = tween(260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                    ) + fadeIn(tween(220)),
                    exit = slideOutVertically(
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ) { it / 2 } + scaleOut(
                        targetScale = 0.94f,
                        animationSpec = tween(200)
                    ) + fadeOut(tween(160))
                ) {
                    Column {
                        FloatingMiniPlayer(
                            playbackState = playbackState,
                            onOpenNowPlaying = viewModel::openNowPlaying,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNextTrack = viewModel::nextTrack,
                            onPreviousTrack = viewModel::previousTrack,
                            dynamicPalette = activeMusicPalette,
                            spectrumFrame = spectrumFrame,
                            visualizerEnabled = preferences.visualizerEnabled
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                AnimatedVisibility(
                    visible = !isNowPlayingOpen,
                    enter = slideInVertically(
                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 410f)
                    ) { it } + fadeIn(tween(220)),
                    exit = slideOutVertically(
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ) { it } + fadeOut(tween(150))
                ) {
                    FloatingPillNavBar(
                        selectedTab = selectedTab,
                        dynamicAccent = activeMusicPalette?.primaryGlow,
                        navBarStyle = preferences.navBarStyle,
                        navLabelMode = preferences.navLabelMode,
                        navHighlightStyle = preferences.navHighlightStyle,
                        navDensity = preferences.navDensity,
                        onLongPressCustomize = { showNavCustomizerSheet = true },
                        onTabSelected = { tab ->
                            if (tab != TewwTab.LIBRARY) viewModel.openPlaylist(null)
                            viewModel.selectTab(tab)
                        }
                    )
                }
            }

            // Floating Mini-Lyrics PiP Pill Overlay while browsing outside Now Playing
            if (preferences.floatingMiniLyricsEnabled && !isNowPlayingOpen && activeSong != null && !overlayVisible) {
                val songKey = TewwViewModel.songLyricsKey(activeSong)
                val rawLyrics = lyricsFetchState.liveLyricsBySongKey[songKey]?.takeIf { it.isNotBlank() }
                    ?: activeSong.lyricsText?.takeIf { it.isNotBlank() }
                val parsed = remember(rawLyrics) { rawLyrics?.let { LyricsParser.parse(it) } }
                val activeIdx = remember(parsed, playbackState.positionMs, preferences.lyricsOffsetMs) {
                    parsed?.let {
                        LyricsParser.findActiveLineIndex(it.lines, playbackState.positionMs, preferences.lyricsOffsetMs)
                    } ?: -1
                }
                val activeLineText = parsed?.lines?.getOrNull(activeIdx)?.text ?: "♪ ${activeSong.artist}"
                val activeKhmerLine = if (preferences.inlineKhmerTranslation &&
                    khmerTranslationState.songKey == songKey &&
                    activeIdx >= 0
                ) {
                    khmerTranslationState.translation?.resolveForLine(activeIdx, activeLineText)
                } else null

                FloatingMiniLyricsPill(
                    songTitle = activeSong.title,
                    lyricLine = activeLineText,
                    khmerLine = activeKhmerLine,
                    khmerFontOption = preferences.khmerFontOption,
                    accentColor = activeMusicPalette?.primaryGlow ?: c.accent,
                    onOpenPlayer = viewModel::openNowPlaying,
                    onCloseOverlay = { viewModel.setFloatingMiniLyricsEnabled(false) }
                )
            }

            // Silky spring-physics Slide-up Full Cover Player
            AnimatedVisibility(
                visible = isNowPlayingOpen && playbackState.currentSong != null,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 350f)
                ) { it } + scaleIn(
                    initialScale = 0.93f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f)
                ) + fadeIn(tween(240, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))),
                exit = slideOutVertically(
                    animationSpec = tween(280, easing = CubicBezierEasing(0.32f, 0f, 0.67f, 0f))
                ) { it } + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(240)
                ) + fadeOut(tween(190))
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    preferences = preferences,
                    sleepTimerSeconds = sleepTimerSeconds,
                    sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                    eqHardwareInfo = eqHardwareInfo,
                    lyricsFetchState = lyricsFetchState,
                    khmerTranslationState = khmerTranslationState,
                    dynamicPaletteOverride = activeMusicPalette,
                    onClose = viewModel::closeNowPlaying,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::nextTrack,
                    onPrevious = viewModel::previousTrack,
                    onSeekTo = viewModel::seekTo,
                    onToggleLike = viewModel::toggleLike,
                    onRequestEditTags = { song ->
                        pendingEditedArtworkPath = null
                        songToEditMeta = song
                    },
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onSelectQueueIndex = viewModel::playQueueIndex,
                    onSelectSpeed = viewModel::setPlaybackSpeed,
                    onSelectPitch = viewModel::setPlaybackPitch,
                    onSelectCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                    onToggleGapless = viewModel::setGaplessPlayback,
                    onSetSleepTimer = viewModel::setSleepTimer,
                    onUpdateEqSettings = viewModel::updateEqSettings,
                    onSelectPlayerSkin = viewModel::setPlayerSkin,
                    onSelectAppTheme = viewModel::setGlassTheme,
                    onToggleSyncAppTheme = viewModel::setSyncAppThemeWithAlbumArt,
                    onToggleClassicVinylMode = viewModel::setClassicGlassVinylMode,
                    onSelectLyricsAnimation = viewModel::setLyricsAnimationStyle,
                    onAdjustLyricsOffsetMs = viewModel::setLyricsOffsetMs,
                    onToggleInlineKhmer = viewModel::setInlineKhmerTranslation,
                    onRetryKhmerTranslation = viewModel::retryKhmerTranslation,
                    onFetchLyricsOnline = { song, force ->
                        viewModel.fetchLyricsOnline(song, force = force)
                    },
                    onSearchLyricsOnline = { song, title, artist ->
                        viewModel.fetchLyricsOnline(
                            song = song,
                            force = true,
                            overrideTitle = title,
                            overrideArtist = artist
                        )
                    },
                    onSaveSongLyrics = viewModel::saveSongLyrics,
                    onPickLrcFileForSong = { songId ->
                        lrcTargetSongId = songId
                        lrcFileLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                    },
                    spectrumFrame = spectrumFrame,
                    activeDeviceRoute = activeDeviceRoute,
                    connectedOutputs = connectedOutputs,
                    abLoopState = abLoopState,
                    onToggleVisualizer = viewModel::setVisualizerEnabled,
                    onToggleBeatGlow = viewModel::setBeatGlowEnabled,
                    onToggleSmartAutoplay = viewModel::setSmartAutoplayEnabled,
                    onToggleFloatingMiniLyrics = viewModel::setFloatingMiniLyricsEnabled,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onRemoveQueueIndex = viewModel::removeQueueIndex,
                    onSortUpcomingByBpm = viewModel::sortUpcomingByBpm,
                    onSelectDeviceProfile = viewModel::selectDeviceProfile,
                    onRefreshOutputs = viewModel::refreshConnectedOutputs,
                    onSetAbPointA = viewModel::setAbPointA,
                    onSetAbPointB = viewModel::setAbPointB,
                    onNudgeAbA = viewModel::nudgeAbA,
                    onNudgeAbB = viewModel::nudgeAbB,
                    onToggleAbLoop = viewModel::toggleAbLoop,
                    onClearAbLoop = viewModel::clearAbLoop,
                    onChangeBackdropBlurDp = viewModel::setBackdropBlurDp,
                    onChangeGlassOpacity = viewModel::setGlassOpacity,
                    onTogglePerformanceMode = viewModel::setPerformanceModeEnabled,
                    onApplyMoodPreset = viewModel::applyMoodSoundPreset,
                    onShowToast = viewModel::showToast
                )
            }

            // Profile Skin Picker Bottom Sheet
            AnimatedVisibility(
                visible = showProfileSkinPicker,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                SkinPickerBottomSheet(
                    selectedSkin = preferences.playerSkin,
                    selectedAppTheme = preferences.glassTheme,
                    syncAppThemeWithAlbumArt = preferences.syncAppThemeWithAlbumArt,
                    primaryGlow = activeMusicPalette?.primaryGlow ?: c.accent,
                    secondaryGlow = activeMusicPalette?.secondaryGlow ?: c.accentSecondary,
                    onSelectSkin = viewModel::setPlayerSkin,
                    onSelectAppTheme = viewModel::setGlassTheme,
                    onToggleSyncAppTheme = viewModel::setSyncAppThemeWithAlbumArt,
                    onDismiss = { showProfileSkinPicker = false }
                )
            }

            // Quick Navigation Dock Customizer Bottom Sheet (long-press nav bar or Profile studio)
            AnimatedVisibility(
                visible = showNavCustomizerSheet,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                NavigationCustomizerBottomSheet(
                    navBarStyle = preferences.navBarStyle,
                    navLabelMode = preferences.navLabelMode,
                    navHighlightStyle = preferences.navHighlightStyle,
                    navDensity = preferences.navDensity,
                    onSelectStyle = viewModel::setNavBarStyle,
                    onSelectLabelMode = viewModel::setNavLabelMode,
                    onSelectHighlightStyle = viewModel::setNavHighlightStyle,
                    onSelectDensity = viewModel::setNavDensity,
                    onDismiss = { showNavCustomizerSheet = false }
                )
            }

            // Download Queue Sheet (accessible directly from Song Search / Paste Link)
            AnimatedVisibility(
                visible = isDownloadQueueSheetOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                DownloadQueueSheet(
                    downloads = downloads,
                    wifiOnlyDownloads = preferences.wifiOnlyDownloads,
                    exportToMusicFolder = preferences.exportToMusicFolder,
                    onToggleWifiOnly = viewModel::setWifiOnlyDownloads,
                    onToggleExportToMusicFolder = viewModel::setExportToMusicFolder,
                    onPause = viewModel::pauseDownload,
                    onResume = viewModel::resumeDownload,
                    onCancel = viewModel::cancelDownload,
                    onClearFinished = viewModel::clearFinishedDownloads,
                    onPlayCompleted = { record ->
                        ensureNotificationPermissionIfNeeded()
                        viewModel.playCompletedDownload(record)
                    },
                    onDismiss = viewModel::closeDownloadQueueSheet
                )
            }

            // Playlist / Tracklist Import Sheet
            AnimatedVisibility(
                visible = showTracklistSheet,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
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

            // Daily Mix Preview Sheet
            AnimatedVisibility(
                visible = previewingMix != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                previewingMix?.let { mix ->
                    DailyMixPreviewSheet(
                        mix = mix,
                        onPlayAll = {
                            ensureNotificationPermissionIfNeeded()
                            viewModel.playDailyMix(mix)
                            previewingMix = null
                        },
                        onSaveAsPlaylist = {
                            viewModel.saveDailyMixAsPlaylist(mix)
                        },
                        onPlaySong = { song ->
                            ensureNotificationPermissionIfNeeded()
                            viewModel.playSongFromList(mix.songs, song, openPlayer = true)
                            previewingMix = null
                        },
                        onDismiss = { previewingMix = null }
                    )
                }
            }

            // Listening Wrapped & Music Stats Dashboard Sheet
            AnimatedVisibility(
                visible = showWrappedSheet,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                ListeningWrappedDashboardSheet(
                    summary = wrappedSummary,
                    songCount = songs.size,
                    likedCount = likedSongs.size,
                    onClearStats = viewModel::clearListeningStats,
                    onDismiss = { showWrappedSheet = false }
                )
            }

            // Duplicate Track Cleaner Sheet
            AnimatedVisibility(
                visible = showDuplicateCleanerSheet,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                DuplicateCleanerSheet(
                    groups = duplicateGroups,
                    onDeleteDuplicates = viewModel::removeDuplicateSongs,
                    onDismiss = { showDuplicateCleanerSheet = false },
                    missingFiles = missingFileSongs,
                    onRemoveMissingFiles = viewModel::removeMissingFiles
                )
            }

            // First-paint curtain while DataStore resolves first launch vs returning user
            if (startupHoldVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF100E18))
                )
            }

            // First-Launch / New-User 8.5s Liquid Glass Welcome Screen
            AnimatedVisibility(
                visible = welcomeVisible,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(420))
            ) {
                TewwWelcomeScreen(
                    selectedTheme = preferences.glassTheme,
                    reducedMotion = preferences.reducedMotion,
                    isReplayPreview = showReplayWelcome,
                    onSelectTheme = viewModel::setGlassTheme,
                    onFinish = {
                        if (showFirstWelcome) {
                            viewModel.completeWelcome()
                        }
                        showFirstWelcome = false
                        showReplayWelcome = false
                        showLaunchSplash = false
                    }
                )
            }

            // Animated Splash Screen on returning cold launch or Profile Replay preview
            AnimatedVisibility(
                visible = splashVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(420))
            ) {
                TewwSplashScreen(
                    useCreamTheme = false,
                    autoFinish = !showReplaySplash,
                    showReplayButton = showReplaySplash,
                    onFinished = {
                        showLaunchSplash = false
                        showReplaySplash = false
                    }
                )
            }
        }
        }

        // Dialogs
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

        songToEditMeta?.let { song ->
            AudioTagAndArtworkEditorDialog(
                song = song,
                pendingArtworkPath = pendingEditedArtworkPath,
                onPickCoverPhoto = {
                    coverPhotoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onClearPendingArtwork = { pendingEditedArtworkPath = null },
                onSave = { title, artist, album, year, genre, bpm, artworkPath ->
                    viewModel.updateSongFullTags(
                        songId = song.id,
                        title = title,
                        artist = artist,
                        album = album,
                        year = year,
                        genre = genre,
                        bpm = bpm,
                        artworkPath = artworkPath
                    )
                    pendingEditedArtworkPath = null
                    songToEditMeta = null
                },
                onDismiss = {
                    pendingEditedArtworkPath = null
                    songToEditMeta = null
                }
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
                    showCreatePlaylistDialog = true
                },
                onDismiss = { songToAddToList = null }
            )
        }

        if (batchSongsToAdd.isNotEmpty()) {
            AddToListDialog(
                song = batchSongsToAdd.first().copy(
                    title = "${batchSongsToAdd.size} selected tracks"
                ),
                playlists = playlists,
                onSelectPlaylist = { playlist ->
                    viewModel.addSongsToPlaylistBatch(playlist, batchSongsToAdd)
                    batchSongsToAdd = emptyList()
                },
                onOpenImportTracklist = {
                    batchSongsToAdd = emptyList()
                    showCreatePlaylistDialog = true
                },
                onDismiss = { batchSongsToAdd = emptyList() }
            )
        }

        if (showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                onCreate = { name ->
                    viewModel.createPlaylist(name)
                    showCreatePlaylistDialog = false
                },
                onDismiss = { showCreatePlaylistDialog = false }
            )
        }

        if (showClearLibraryDialog) {
            ConfirmClearLibraryDialog(
                songCount = songs.size,
                onConfirm = {
                    viewModel.clearLibrary()
                    showClearLibraryDialog = false
                },
                onDismiss = { showClearLibraryDialog = false }
            )
        }

        if (showLicensesDialog) {
            OpenSourceLicensesDialog(
                onDismiss = { showLicensesDialog = false }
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

private fun openSystemEqualizer(context: Context): Boolean {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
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

private fun requestPinMiniPlayerWidget(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val appWidgetManager = AppWidgetManager.getInstance(context) ?: return false
    if (!appWidgetManager.isRequestPinAppWidgetSupported) return false
    val provider = ComponentName(context, TewwPlayerWidgetProvider::class.java)
    return runCatching {
        appWidgetManager.requestPinAppWidget(provider, null, null)
    }.getOrDefault(false)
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
