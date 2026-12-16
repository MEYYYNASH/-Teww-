package com.example.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import com.example.data.AudioDeviceRoute
import com.example.data.EqSettings
import com.example.data.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

data class EqPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
    val tenBandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int = 0,
    val reverbPreset: Int = 0
)

data class ReverbPresetOption(
    val presetId: Short,
    val label: String
)

data class ConnectedAudioOutput(
    val id: Int,
    val name: String,
    val route: AudioDeviceRoute,
    val typeLabel: String,
    val isActive: Boolean
)

data class EqHardwareInfo(
    val isAttached: Boolean = false,
    val hardwareBandCount: Int = 5,
    val bandLabels: List<String> = DEFAULT_BAND_LABELS,
    val hardwareCenterFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val minLevelMb: Int = -1200,
    val maxLevelMb: Int = 1200,
    val virtualizerSupported: Boolean = false,
    val reverbSupported: Boolean = false,
    val loudnessSupported: Boolean = false
)

val DEFAULT_BAND_LABELS = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
val TEN_BAND_FREQS_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
val TEN_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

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
    EqPreset(
        name = "Flat",
        bandLevelsMb = listOf(0, 0, 0, 0, 0),
        tenBandLevelsMb = List(10) { 0 },
        bassBoostStrength = 0
    ),
    EqPreset(
        name = "Bass Boost",
        bandLevelsMb = listOf(650, 420, 80, 120, 200),
        tenBandLevelsMb = listOf(720, 640, 480, 310, 140, 80, 100, 130, 170, 200),
        bassBoostStrength = 650,
        virtualizerStrength = 180
    ),
    EqPreset(
        name = "Vocal",
        bandLevelsMb = listOf(-180, 120, 480, 420, 180),
        tenBandLevelsMb = listOf(-240, -160, 0, 180, 390, 510, 470, 380, 240, 140),
        bassBoostStrength = 100,
        virtualizerStrength = 140,
        reverbPreset = 1
    ),
    EqPreset(
        name = "Warm Vinyl",
        bandLevelsMb = listOf(320, 260, 120, -140, -240),
        tenBandLevelsMb = listOf(340, 320, 270, 210, 130, 40, -80, -160, -220, -280),
        bassBoostStrength = 300,
        virtualizerStrength = 240,
        reverbPreset = 1
    ),
    EqPreset(
        name = "Electronic",
        bandLevelsMb = listOf(540, 320, -60, 360, 520),
        tenBandLevelsMb = listOf(580, 510, 350, 120, -80, -20, 190, 390, 480, 540),
        bassBoostStrength = 550,
        virtualizerStrength = 380,
        reverbPreset = 2
    ),
    EqPreset(
        name = "Acoustic",
        bandLevelsMb = listOf(240, 180, 260, 300, 220),
        tenBandLevelsMb = listOf(220, 240, 200, 170, 240, 280, 310, 280, 240, 190),
        bassBoostStrength = 180,
        virtualizerStrength = 280,
        reverbPreset = 4
    )
)

/**
 * Manages adaptive 5-band hardware / 10-band interpolated EQ, BassBoost, Virtualizer,
 * PresetReverb, LoudnessEnhancer normalization, and active AudioDeviceRoute detection.
 */
object TewwAudioEffectsEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var latestSettings: EqSettings = EqSettings()

    private val _hardwareInfo = MutableStateFlow(EqHardwareInfo())
    val hardwareInfo: StateFlow<EqHardwareInfo> = _hardwareInfo.asStateFlow()

    private val _activeDeviceRoute = MutableStateFlow(AudioDeviceRoute.SPEAKER)
    val activeDeviceRoute: StateFlow<AudioDeviceRoute> = _activeDeviceRoute.asStateFlow()

    private val _connectedOutputs = MutableStateFlow<List<ConnectedAudioOutput>>(emptyList())
    val connectedOutputs: StateFlow<List<ConnectedAudioOutput>> = _connectedOutputs.asStateFlow()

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
        val loudness = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()

        equalizer = eq
        bassBoost = bass
        virtualizer = virt
        presetReverb = reverb
        loudnessEnhancer = loudness

        if (eq != null) {
            val bandsCount = runCatching { eq.numberOfBands.toInt() }.getOrDefault(5).coerceIn(1, 10)
            val range = runCatching { eq.bandLevelRange }.getOrNull()
            val minMb = range?.getOrNull(0)?.toInt() ?: -1200
            val maxMb = range?.getOrNull(1)?.toInt() ?: 1200
            val centerFreqs = List(bandsCount) { idx ->
                val hz = runCatching { eq.getCenterFreq(idx.toShort()) / 1000 }.getOrDefault(0)
                if (hz > 0) hz else listOf(60, 230, 910, 3600, 14000).getOrElse(idx) { 1000 }
            }
            val labels = centerFreqs.map { formatFreqHz(it) }
            _hardwareInfo.value = EqHardwareInfo(
                isAttached = true,
                hardwareBandCount = bandsCount,
                bandLabels = labels,
                hardwareCenterFreqsHz = centerFreqs,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                virtualizerSupported = virt != null && runCatching { virt.strengthSupported }.getOrDefault(false),
                reverbSupported = reverb != null,
                loudnessSupported = loudness != null
            )
        } else {
            _hardwareInfo.value = EqHardwareInfo(
                isAttached = false,
                virtualizerSupported = virt != null && runCatching { virt.strengthSupported }.getOrDefault(false),
                reverbSupported = reverb != null,
                loudnessSupported = loudness != null
            )
        }

        applySettingsInternal(latestSettings)
    }

    @Synchronized
    fun applySettings(settings: EqSettings) {
        latestSettings = settings
        applySettingsInternal(settings)
    }

    fun refreshOutputDevices(context: Context): AudioDeviceRoute {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return AudioDeviceRoute.SPEAKER
        val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
        var detectedRoute = AudioDeviceRoute.SPEAKER
        val outputs = mutableListOf<ConnectedAudioOutput>()

        for (dev in devices) {
            val route = when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST -> AudioDeviceRoute.BLUETOOTH

                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_AUX_LINE -> AudioDeviceRoute.WIRED

                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioDeviceRoute.SPEAKER
                else -> null
            } ?: continue

            if (route == AudioDeviceRoute.BLUETOOTH) {
                detectedRoute = AudioDeviceRoute.BLUETOOTH
            } else if (route == AudioDeviceRoute.WIRED && detectedRoute != AudioDeviceRoute.BLUETOOTH) {
                detectedRoute = AudioDeviceRoute.WIRED
            }

            val label = when (route) {
                AudioDeviceRoute.BLUETOOTH -> "Bluetooth"
                AudioDeviceRoute.WIRED -> "Wired / USB"
                AudioDeviceRoute.SPEAKER -> "Phone Speaker"
            }
            val rawName = dev.productName?.toString()?.trim().orEmpty()
            val friendlyName = when {
                route == AudioDeviceRoute.SPEAKER -> "Device Speaker"
                rawName.isNotBlank() && !rawName.equals(android.os.Build.MODEL, ignoreCase = true) -> rawName
                route == AudioDeviceRoute.BLUETOOTH -> "Bluetooth Audio"
                else -> "Wired Headphones"
            }
            outputs += ConnectedAudioOutput(
                id = dev.id,
                name = friendlyName,
                route = route,
                typeLabel = label,
                isActive = false
            )
        }

        val deduped = outputs
            .distinctBy { "${it.route.id}:${it.name}" }
            .ifEmpty {
                listOf(
                    ConnectedAudioOutput(
                        id = 0,
                        name = "Device Speaker",
                        route = AudioDeviceRoute.SPEAKER,
                        typeLabel = "Speaker",
                        isActive = true
                    )
                )
            }
            .map { it.copy(isActive = it.route == detectedRoute) }

        _activeDeviceRoute.value = detectedRoute
        _connectedOutputs.value = deduped
        return detectedRoute
    }

    fun updateManualRouteOverride(route: AudioDeviceRoute) {
        _activeDeviceRoute.value = route
        _connectedOutputs.value = _connectedOutputs.value.map {
            it.copy(isActive = it.route == route)
        }
    }

    private fun applySettingsInternal(settings: EqSettings) {
        equalizer?.let { eq ->
            runCatching {
                eq.enabled = settings.enabled
                val hwBands = eq.numberOfBands.toInt().coerceAtLeast(1)
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val centerFreqs = _hardwareInfo.value.hardwareCenterFreqsHz
                val mappedGains = if (settings.tenBandLevelsMb.size == 10 &&
                    settings.tenBandLevelsMb.any { it != 0 }
                ) {
                    interpolateTenBandsToHardware(settings.tenBandLevelsMb, centerFreqs)
                } else {
                    val expanded = SettingsDataStore.expandFiveToTenBands(settings.bandLevelsMb)
                    interpolateTenBandsToHardware(expanded, centerFreqs)
                }
                for (i in 0 until hwBands) {
                    val target = (mappedGains.getOrNull(i) ?: settings.bandLevelsMb.getOrNull(i) ?: 0)
                        .coerceIn(minMb, maxMb)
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
        loudnessEnhancer?.let { enhancer ->
            runCatching {
                val active = settings.loudnessNormalizationEnabled
                enhancer.enabled = active
                enhancer.setTargetGain(if (active) settings.loudnessTargetGainMb.coerceIn(0, 900) else 0)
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
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        presetReverb = null
        loudnessEnhancer = null
    }

    /**
     * Smoothly maps a 10-band ISO studio EQ curve (31Hz..16kHz) onto arbitrary device hardware
     * center frequencies using Gaussian weights in log2-frequency space.
     */
    fun interpolateTenBandsToHardware(
        tenBandsMb: List<Int>,
        hardwareFreqsHz: List<Int>
    ): List<Int> {
        if (hardwareFreqsHz.isEmpty()) return emptyList()
        val safeTen = List(10) { idx -> (tenBandsMb.getOrNull(idx) ?: 0).coerceIn(-1200, 1200) }
        val logTenFreqs = TEN_BAND_FREQS_HZ.map { ln(it.toDouble()) / ln(2.0) }
        val sigmaSq = 0.85

        return hardwareFreqsHz.map { hwHz ->
            val safeHz = hwHz.coerceAtLeast(20)
            val hwLog = ln(safeHz.toDouble()) / ln(2.0)
            var weightedSum = 0.0
            var totalWeight = 0.0
            for (i in 0 until 10) {
                val diff = abs(hwLog - logTenFreqs[i])
                val weight = exp(-(diff * diff) / (2.0 * sigmaSq))
                weightedSum += safeTen[i] * weight
                totalWeight += weight
            }
            if (totalWeight > 0.0001) {
                (weightedSum / totalWeight).roundToInt().coerceIn(-1200, 1200)
            } else {
                0
            }
        }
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
