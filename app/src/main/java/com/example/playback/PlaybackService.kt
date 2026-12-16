package com.example.playback

import android.app.PendingIntent
import android.content.Intent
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
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.data.SettingsDataStore
import com.example.network.StreamHeaderRegistry
import com.example.widget.TewwPlayerWidgetProvider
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

/**
 * Foreground Media3 MediaSessionService for uninterrupted background audio playback.
 * Integrates lock-screen controls, media notification with artwork, Home Screen Widget sync,
 * per-stream User-Agent header injection for NewPipeExtractor streaming previews,
 * Gapless & smooth Crossfade volume envelopes, and live hardware 5-band Equalizer + BassBoost.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var crossfadeSeconds: Int = 0
    @Volatile
    private var gaplessEnabled: Boolean = true
    private var fadeJob: Job? = null
    private var fadeInUntilMs: Long = 0L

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
                if (!isPlaying) {
                    if (player.volume < 1f) player.volume = 1f
                }
                pushWidgetUpdate(player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val cfSec = crossfadeSeconds
                if (cfSec > 0 && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    val fadeInMs = (cfSec * 500L).coerceIn(800L, 2500L)
                    fadeInUntilMs = System.currentTimeMillis() + fadeInMs
                    player.volume = 0.08f
                } else {
                    fadeInUntilMs = 0L
                    if (player.volume != 1f) player.volume = 1f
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
                    if (player.volume != 1f) player.volume = 1f
                }
            }
        })

        val settingsStore = SettingsDataStore(applicationContext)
        serviceScope.launch {
            settingsStore.preferencesFlow
                .map { it.eqSettings }
                .distinctUntilChanged()
                .collect { eq ->
                    TewwAudioEffectsEngine.applySettings(eq)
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
                        if (player.volume != 1f) player.volume = 1f
                    }
                }
        }

        // Crossfade smooth volume envelope loop
        fadeJob = serviceScope.launch {
            while (isActive) {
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
                        player.volume = computeCrossfadeFadeInVolume(progress)
                    } else if (duration > crossfadeMs + 2000L &&
                        position > 0L &&
                        (player.hasNextMediaItem() || player.repeatMode != Player.REPEAT_MODE_OFF)
                    ) {
                        val remaining = duration - position
                        if (remaining in 1L..crossfadeMs) {
                            val progress = (1f - remaining.toFloat() / crossfadeMs.toFloat()).coerceIn(0f, 1f)
                            player.volume = computeCrossfadeFadeOutVolume(progress)
                        } else if (fadeInUntilMs != 0L) {
                            fadeInUntilMs = 0L
                            player.volume = 1f
                        }
                    } else if (fadeInUntilMs != 0L) {
                        fadeInUntilMs = 0L
                        player.volume = 1f
                    }
                }
                delay(120L)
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

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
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
        TewwPlayerWidgetProvider.updateWidgets(
            context = applicationContext,
            title = title,
            artist = artist,
            artworkPath = artPath,
            isPlaying = player.isPlaying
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

        /** Smooth cosine fade-out curve from 1.0 down to 0.08 */
        fun computeCrossfadeFadeOutVolume(progress01: Float): Float {
            val p = progress01.coerceIn(0f, 1f)
            val eased = ((1.0 + cos(p * PI)) * 0.5).toFloat()
            return (0.08f + eased * 0.92f).coerceIn(0.08f, 1.0f)
        }

        /** Smooth cosine fade-in curve from 0.08 up to 1.0 */
        fun computeCrossfadeFadeInVolume(progress01: Float): Float {
            val p = progress01.coerceIn(0f, 1f)
            val eased = ((1.0 - cos(p * PI)) * 0.5).toFloat()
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
