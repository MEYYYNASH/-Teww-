package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.example.data.EqSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int
)

data class EqHardwareInfo(
    val isAttached: Boolean = false,
    val bandLabels: List<String> = DEFAULT_BAND_LABELS,
    val minLevelMb: Int = -1200,
    val maxLevelMb: Int = 1200
)

val DEFAULT_BAND_LABELS = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

val TEWW_EQ_PRESETS = listOf(
    EqPreset("Flat", listOf(0, 0, 0, 0, 0), 0),
    EqPreset("Bass Boost", listOf(650, 420, 80, 120, 200), 650),
    EqPreset("Vocal", listOf(-180, 120, 480, 420, 180), 100),
    EqPreset("Warm Vinyl", listOf(320, 260, 120, -140, -240), 300),
    EqPreset("Electronic", listOf(540, 320, -60, 360, 520), 550),
    EqPreset("Acoustic", listOf(240, 180, 260, 300, 220), 180)
)

/**
 * Manages real native Android Equalizer + BassBoost DSP effects attached directly to
 * ExoPlayer's live audioSessionId inside PlaybackService.
 */
object TewwAudioEffectsEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var latestSettings: EqSettings = EqSettings()

    private val _hardwareInfo = MutableStateFlow(EqHardwareInfo())
    val hardwareInfo: StateFlow<EqHardwareInfo> = _hardwareInfo.asStateFlow()

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffectsOnly()
        currentSessionId = audioSessionId

        val eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        val bass = runCatching { BassBoost(0, audioSessionId) }.getOrNull()

        equalizer = eq
        bassBoost = bass

        if (eq != null) {
            val bandsCount = runCatching { eq.numberOfBands.toInt() }.getOrDefault(5).coerceIn(1, 5)
            val range = runCatching { eq.bandLevelRange }.getOrNull()
            val minMb = range?.getOrNull(0)?.toInt() ?: -1200
            val maxMb = range?.getOrNull(1)?.toInt() ?: 1200
            val labels = List(5) { idx ->
                if (idx < bandsCount) {
                    val milliHz = runCatching { eq.getCenterFreq(idx.toShort()) }.getOrDefault(0)
                    formatFreqHz(milliHz / 1000)
                } else {
                    DEFAULT_BAND_LABELS[idx]
                }
            }
            _hardwareInfo.value = EqHardwareInfo(
                isAttached = true,
                bandLabels = labels,
                minLevelMb = minMb,
                maxLevelMb = maxMb
            )
        } else {
            _hardwareInfo.value = EqHardwareInfo(isAttached = false)
        }

        applySettingsInternal(latestSettings)
    }

    @Synchronized
    fun applySettings(settings: EqSettings) {
        latestSettings = settings
        applySettingsInternal(settings)
    }

    private fun applySettingsInternal(settings: EqSettings) {
        equalizer?.let { eq ->
            runCatching {
                eq.enabled = settings.enabled
                val hwBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until minOf(hwBands, 5)) {
                    val target = (settings.bandLevelsMb.getOrNull(i) ?: 0).coerceIn(minMb, maxMb)
                    eq.setBandLevel(i.toShort(), target.toShort())
                }
            }
        }
        bassBoost?.let { bass ->
            runCatching {
                val enableBass = settings.enabled && settings.bassBoostStrength > 0
                bass.enabled = enableBass
                if (bass.strengthSupported) {
                    bass.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    @Synchronized
    fun release() {
        releaseEffectsOnly()
        currentSessionId = 0
        _hardwareInfo.value = EqHardwareInfo(isAttached = false)
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    private fun formatFreqHz(hz: Int): String = when {
        hz <= 0 -> "Band"
        hz >= 1000 -> {
            val khz = hz / 1000f
            if (khz == khz.toInt().toFloat()) "${khz.toInt()}kHz"
            else String.format(java.util.Locale.US, "%.1fkHz", khz)
        }
        else -> "${hz}Hz"
    }
}
