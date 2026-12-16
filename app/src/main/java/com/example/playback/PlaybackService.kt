package com.example.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.data.AudioDeviceRoute
import com.example.data.SettingsDataStore
import com.example.data.UserPreferences
import com.example.network.StreamHeaderRegistry
import com.example.widget.TewwPlayerWidgetProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Foreground Media3 MediaSessionService for uninterrupted background audio playback.
 * Integrates lock-screen controls, media notification with artwork + Favorite/Repeat quick actions,
 * Home Screen Widget sync, AudioDeviceCallback per-device EQ auto-switching + headset auto-play,
 * Equal-Power Crossfade + Sleep Timer fade-out, A-B loop precision monitor,
 * and Adaptive 5/10-band EQ + Loudness Normalization.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var crossfadeSeconds: Int = 0
    @Volatile
    private var gaplessEnabled: Boolean = true
    @Volatile
    private var latestPrefs: UserPreferences = UserPreferences()
    private var fadeJob: Job? = null
    private var fadeInUntilMs: Long = 0L

    private var audioManager: AudioManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(StreamHeaderRegistry.DEFAULT_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)

        val dynamicHttpFactory = DataSource.Factory {
            val base = httpFactory.createDataSource()
            HeaderAwareHttpDataSource(base)
        }
        val dataSourceFactory = DefaultDataSource.Factory(this, dynamicHttpFactory)
        val renderersFactory = AudioSpectrumAnalyzer.createRenderersFactory(this)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        if (player.audioSessionId > 0) {
            TewwAudioEffectsEngine.attachToSession(player.audioSessionId)
        }

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    TewwAudioEffectsEngine.attachToSession(audioSessionId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                AudioSpectrumAnalyzer.setPlaying(isPlaying)
                if (!isPlaying && PlaybackControlBridge.sleepFadeMultiplier >= 0.99f) {
                    if (player.volume < 1f) player.volume = 1f
                }
                pushWidgetUpdate(player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val cfSec = crossfadeSeconds
                if (cfSec > 0 && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    val fadeInMs = (cfSec * 500L).coerceIn(800L, 2500L)
                    fadeInUntilMs = System.currentTimeMillis() + fadeInMs
                    player.volume = 0.08f * PlaybackControlBridge.sleepFadeMultiplier
                } else {
                    fadeInUntilMs = 0L
                    val targetVol = 1f * PlaybackControlBridge.sleepFadeMultiplier
                    if (player.volume != targetVol) player.volume = targetVol
                }
                pushWidgetUpdate(player)
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    fadeInUntilMs = 0L
                    val targetVol = 1f * PlaybackControlBridge.sleepFadeMultiplier
                    if (player.volume != targetVol) player.volume = targetVol
                }
            }
        })

        val settingsStore = SettingsDataStore(applicationContext)
        serviceScope.launch {
            settingsStore.preferencesFlow.collect { prefs ->
                latestPrefs = prefs
                val route = TewwAudioEffectsEngine.activeDeviceRoute.value
                val effectiveEq = prefs.perDeviceEqProfiles[route] ?: prefs.eqSettings
                TewwAudioEffectsEngine.applySettings(effectiveEq)
            }
        }

        serviceScope.launch {
            settingsStore.preferencesFlow
                .map { Triple(it.gaplessPlayback, it.crossfadeSeconds, it.playbackPitch) }
                .distinctUntilChanged()
                .collect { (gapless, cfSeconds, pitch) ->
                    gaplessEnabled = gapless
                    crossfadeSeconds = cfSeconds
                    player.pauseAtEndOfMediaItems = false
                    val currentSpeed = player.playbackParameters.speed
                    if (player.playbackParameters.pitch != pitch) {
                        player.setPlaybackParameters(
                            androidx.media3.common.PlaybackParameters(currentSpeed, pitch)
                        )
                    }
                    if (cfSeconds == 0) {
                        fadeInUntilMs = 0L
                        player.volume = 1f * PlaybackControlBridge.sleepFadeMultiplier
                    }
                }
        }

        // AudioDeviceCallback: per-device EQ auto-switch + optional auto-play on headset connect
        TewwAudioEffectsEngine.refreshOutputDevices(applicationContext)
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager = am
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                val route = TewwAudioEffectsEngine.refreshOutputDevices(applicationContext)
                applyProfileForRoute(route)
                val headsetConnected = addedDevices.any { dev ->
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
                if (headsetConnected &&
                    latestPrefs.autoPlayOnHeadsetConnect &&
                    player.mediaItemCount > 0 &&
                    !player.isPlaying
                ) {
                    if (player.playbackState == Player.STATE_ENDED) {
                        player.seekTo(0L)
                    }
                    player.play()
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                val route = TewwAudioEffectsEngine.refreshOutputDevices(applicationContext)
                applyProfileForRoute(route)
            }
        }
        audioDeviceCallback = callback
        am?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))

        // Unified precision loop: Harmonic Equal-Power Crossfade + Sleep Timer Fade-Out + A-B Loop
        fadeJob = serviceScope.launch {
            while (isActive) {
                val ab = PlaybackControlBridge.abLoopState.value
                if (ab.isReady && player.isPlaying) {
                    val pointA = ab.pointAMs ?: 0L
                    val pointB = ab.pointBMs ?: Long.MAX_VALUE
                    if (player.currentPosition >= pointB) {
                        player.seekTo(pointA)
                    }
                }

                val sleepMul = PlaybackControlBridge.sleepFadeMultiplier
                var xfadeMul = 1.0f
                val cfSec = crossfadeSeconds
                if (cfSec > 0 && player.isPlaying) {
                    val now = System.currentTimeMillis()
                    val duration = player.duration
                    val position = player.currentPosition
                    val crossfadeMs = cfSec * 1000L

                    if (fadeInUntilMs > now) {
                        val fadeInTotal = (cfSec * 500L).coerceIn(800L, 2500L)
                        val elapsed = (fadeInTotal - (fadeInUntilMs - now)).coerceAtLeast(0L)
                        val progress = (elapsed.toFloat() / fadeInTotal.toFloat()).coerceIn(0f, 1f)
                        xfadeMul = computeCrossfadeFadeInVolume(progress)
                    } else if (duration > crossfadeMs + 2000L &&
                        position > 0L &&
                        (player.hasNextMediaItem() || player.repeatMode != Player.REPEAT_MODE_OFF)
                    ) {
                        val remaining = duration - position
                        if (remaining in 1L..crossfadeMs) {
                            val progress = (1f - remaining.toFloat() / crossfadeMs.toFloat()).coerceIn(0f, 1f)
                            xfadeMul = computeCrossfadeFadeOutVolume(progress)
                        } else if (fadeInUntilMs != 0L) {
                            fadeInUntilMs = 0L
                        }
                    } else if (fadeInUntilMs != 0L) {
                        fadeInUntilMs = 0L
                    }
                }

                val targetVolume = (xfadeMul * sleepMul).coerceIn(0f, 1f)
                if (kotlin.math.abs(player.volume - targetVolume) > 0.01f) {
                    player.volume = targetVolume
                }
                delay(75L)
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val favCommand = SessionCommand(ACTION_CUSTOM_FAVORITE, Bundle.EMPTY)
        val repeatCommand = SessionCommand(ACTION_CUSTOM_REPEAT, Bundle.EMPTY)
        val customButtons = listOf(
            CommandButton.Builder()
                .setDisplayName("Favorite")
                .setIconResId(R.drawable.ic_notif_favorite)
                .setSessionCommand(favCommand)
                .build(),
            CommandButton.Builder()
                .setDisplayName("Repeat")
                .setIconResId(R.drawable.ic_notif_repeat)
                .setSessionCommand(repeatCommand)
                .build()
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val baseCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(favCommand)
                    .add(repeatCommand)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(baseCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_CUSTOM_FAVORITE -> {
                        PlaybackControlBridge.notificationFavoriteHandler?.invoke()
                    }
                    ACTION_CUSTOM_REPEAT -> {
                        player.repeatMode = when (player.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(sessionCallback)
            .setCustomLayout(customButtons)
            .build()
    }

    private fun applyProfileForRoute(route: AudioDeviceRoute) {
        val profile = latestPrefs.perDeviceEqProfiles[route] ?: latestPrefs.eqSettings
        TewwAudioEffectsEngine.applySettings(profile)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = mediaSession?.player
        if (player != null && intent?.action != null) {
            when (intent.action) {
                TewwPlayerWidgetProvider.ACTION_PLAY_PAUSE -> {
                    if (player.isPlaying) {
                        player.pause()
                    } else if (player.mediaItemCount > 0) {
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                        player.play()
                    }
                    pushWidgetUpdate(player)
                }
                TewwPlayerWidgetProvider.ACTION_NEXT -> {
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                        player.play()
                    }
                    pushWidgetUpdate(player)
                }
                TewwPlayerWidgetProvider.ACTION_PREV -> {
                    if (player.currentPosition > 3_500L) {
                        player.seekTo(0L)
                    } else if (player.hasPreviousMediaItem()) {
                        player.seekToPreviousMediaItem()
                        player.play()
                    }
                    pushWidgetUpdate(player)
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun pushWidgetUpdate(player: Player) {
        val meta = player.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString().orEmpty()
        val artist = meta?.artist?.toString().orEmpty()
        val artPath = meta?.extras?.getString(EXTRA_ARTWORK_PATH)
        val dur = player.duration.coerceAtLeast(1L)
        val pos = player.currentPosition.coerceIn(0L, dur)
        val pct = ((pos.toFloat() / dur.toFloat()) * 100f).toInt().coerceIn(0, 100)
        TewwPlayerWidgetProvider.updateWidgets(
            context = applicationContext,
            title = title,
            artist = artist,
            artworkPath = artPath,
            isPlaying = player.isPlaying,
            progressPercent = pct
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        audioDeviceCallback?.let { cb ->
            runCatching { audioManager?.unregisterAudioDeviceCallback(cb) }
        }
        audioDeviceCallback = null
        fadeJob?.cancel()
        serviceScope.cancel()
        AudioSpectrumAnalyzer.setPlaying(false)
        TewwAudioEffectsEngine.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ARTWORK_PATH = "teww_artwork_path"
        const val ACTION_CUSTOM_FAVORITE = "com.example.playback.ACTION_TOGGLE_FAVORITE"
        const val ACTION_CUSTOM_REPEAT = "com.example.playback.ACTION_CYCLE_REPEAT"

        /**
         * Equal-power harmonic fade-out curve: cos(p * PI/2) preserves constant acoustic energy
         * across overlapping transitions, tapering smoothly to a gentle 0.08 floor.
         */
        fun computeCrossfadeFadeOutVolume(progress01: Float): Float {
            val p = progress01.coerceIn(0f, 1f)
            val eased = cos(p * (PI * 0.5)).toFloat().coerceIn(0f, 1f)
            return (0.08f + eased * 0.92f).coerceIn(0.08f, 1.0f)
        }

        /**
         * Equal-power harmonic fade-in curve: sin(p * PI/2) matching computeCrossfadeFadeOutVolume
         * so cos^2 + sin^2 = 1 constant-power transition.
         */
        fun computeCrossfadeFadeInVolume(progress01: Float): Float {
            val p = progress01.coerceIn(0f, 1f)
            val eased = sin(p * (PI * 0.5)).toFloat().coerceIn(0f, 1f)
            return (0.08f + eased * 0.92f).coerceIn(0.08f, 1.0f)
        }
    }
}

@UnstableApi
private class HeaderAwareHttpDataSource(
    private val delegate: DefaultHttpDataSource
) : DataSource by delegate {
    override fun addTransferListener(transferListener: TransferListener) {
        delegate.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val url = dataSpec.uri.toString()
        val ua = StreamHeaderRegistry.getUserAgent(url)
        delegate.setRequestProperty("User-Agent", ua)
        StreamHeaderRegistry.getExtraHeaders(url).forEach { (k, v) ->
            delegate.setRequestProperty(k, v)
        }
        return delegate.open(dataSpec)
    }
}
