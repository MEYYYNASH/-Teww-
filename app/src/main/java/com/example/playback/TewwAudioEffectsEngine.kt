package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import com.example.data.EqSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int = 0,
    val reverbPreset: Int = 0
)

data class ReverbPresetOption(
    val presetId: Short,
    val label: String
)

data class EqHardwareInfo(
    val isAttached: Boolean = false,
    val bandLabels: List<String> = DEFAULT_BAND_LABELS,
    val minLevelMb: Int = -1200,
    val maxLevelMb: Int = 1200,
    val virtualizerSupported: Boolean = false,
    val reverbSupported: Boolean = false
)

val DEFAULT_BAND_LABELS = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

val REVERB_PRESET_OPTIONS = listOf(
    ReverbPresetOption(PresetReverb.PRESET_NONE, "Off"),
    ReverbPresetOption(PresetReverb.PRESET_SMALLROOM, "Small Room"),
    ReverbPresetOption(PresetReverb.PRESET_MEDIUMROOM, "Medium Room"),
    ReverbPresetOption(PresetReverb.PRESET_LARGEROOM, "Studio Room"),
    ReverbPresetOption(PresetReverb.PRESET_MEDIUMHALL, "Concert Hall"),
    ReverbPresetOption(PresetReverb.PRESET_LARGEHALL, "Arena Hall"),
    ReverbPresetOption(PresetReverb.PRESET_PLATE, "Plate Reverb")
)

val TEWW_EQ_PRESETS = listOf(
    EqPreset("Flat", listOf(0, 0, 0, 0, 0), 0, 0, 0),
    EqPreset("Bass Boost", listOf(650, 420, 80, 120, 200), 650, 180, 0),
    EqPreset("Vocal", listOf(-180, 120, 480, 420, 180), 100, 140, 1),
    EqPreset("Warm Vinyl", listOf(320, 260, 120, -140, -240), 300, 240, 1),
    EqPreset("Electronic", listOf(540, 320, -60, 360, 520), 550, 380, 2),
    EqPreset("Acoustic", listOf(240, 180, 260, 300, 220), 180, 280, 4)
)

/**
 * Manages real native Android Equalizer + BassBoost + Virtualizer + PresetReverb DSP effects
 * attached directly to ExoPlayer's live audioSessionId inside PlaybackService.
 */
object TewwAudioEffectsEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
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
        val virt = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
        val reverb = runCatching { PresetReverb(0, audioSessionId) }.getOrNull()
            ?: runCatching { PresetReverb(0, 0) }.getOrNull()

        equalizer = eq
        bassBoost = bass
        virtualizer = virt
        presetReverb = reverb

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
                maxLevelMb = maxMb,
                virtualizerSupported = virt != null && runCatching { virt.strengthSupported }.getOrDefault(false),
                reverbSupported = reverb != null
            )
        } else {
            _hardwareInfo.value = EqHardwareInfo(
                isAttached = false,
                virtualizerSupported = virt != null && runCatching { virt.strengthSupported }.getOrDefault(false),
                reverbSupported = reverb != null
            )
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
        virtualizer?.let { virt ->
            runCatching {
                val enableVirt = settings.enabled && settings.virtualizerStrength > 0
                virt.enabled = enableVirt
                if (virt.strengthSupported) {
                    virt.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        presetReverb?.let { reverb ->
            runCatching {
                val presetId = settings.reverbPreset.coerceIn(0, 6).toShort()
                val enableReverb = settings.enabled && presetId != PresetReverb.PRESET_NONE
                reverb.preset = if (enableReverb) presetId else PresetReverb.PRESET_NONE
                reverb.enabled = enableReverb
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
        runCatching { virtualizer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        presetReverb = null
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
