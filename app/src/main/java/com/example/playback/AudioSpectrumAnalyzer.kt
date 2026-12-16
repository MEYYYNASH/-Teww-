package com.example.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioSpectrumFrame(
    val bands: List<Float> = List(SpectrumFftMath.BAND_COUNT) { 0f },
    val bassEnergy: Float = 0f,
    val isActive: Boolean = false
)

/**
 * Pure Kotlin Cooley-Tukey Radix-2 FFT + 20-band logarithmic spectrum mapper.
 * Zero Android dependencies so it can be unit-tested cleanly on JVM.
 */
object SpectrumFftMath {
    const val FFT_SIZE = 1024
    const val BAND_COUNT = 20

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }

    /**
     * Computes 20 normalized `[0f..1f]` logarithmic frequency bands and `[0f..1f]` bass beat energy
     * from `FFT_SIZE` mono PCM samples normalized to `[-1f..1f]`.
     */
    fun computeBandsAndBass(
        monoSamples: FloatArray,
        sampleRateHz: Int = 44_100
    ): Pair<List<Float>, Float> {
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val copyLen = minOf(monoSamples.size, FFT_SIZE)
        for (i in 0 until copyLen) {
            real[i] = monoSamples[i] * hannWindow[i]
        }

        fftRadix2(real, imag)

        val safeRate = sampleRateHz.coerceIn(8_000, 192_000).toDouble()
        val maxFreq = minOf(safeRate * 0.45, 16_000.0)
        val minFreq = 42.0
        val halfBins = FFT_SIZE / 2

        val bands = FloatArray(BAND_COUNT)
        for (b in 0 until BAND_COUNT) {
            val fLow = minFreq * (maxFreq / minFreq).pow(b.toDouble() / BAND_COUNT)
            val fHigh = minFreq * (maxFreq / minFreq).pow((b + 1).toDouble() / BAND_COUNT)
            val binStart = ((fLow * FFT_SIZE) / safeRate).toInt().coerceIn(1, halfBins - 1)
            val binEnd = ((fHigh * FFT_SIZE) / safeRate).toInt().coerceIn(binStart, halfBins - 1)

            var magSum = 0f
            var count = 0
            for (k in binStart..binEnd) {
                val re = real[k]
                val im = imag[k]
                val mag = sqrt(re * re + im * im) / (FFT_SIZE * 0.25f)
                magSum += mag
                count++
            }
            val avgMag = if (count > 0) magSum / count else 0f
            // Gentle logarithmic perceptual compression + high-frequency tilt compensation
            val tilt = 1f + (b.toFloat() / BAND_COUNT) * 0.65f
            val dbScaled = (ln(1f + avgMag * 12f * tilt) / ln(13f)).coerceIn(0f, 1f)
            bands[b] = dbScaled
        }

        val bassEnergy = ((bands[0] + bands[1] + bands[2] + bands[3]) / 4f).coerceIn(0f, 1f)
        return bands.toList() to bassEnergy
    }

    /** In-place iterative Cooley-Tukey Radix-2 FFT. */
    fun fftRadix2(real: FloatArray, imag: FloatArray) {
        val n = real.size
        if (n <= 1 || (n and (n - 1)) != 0) return

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val half = len shr 1
            val angleStep = -2.0 * PI / len
            val wStepRe = cos(angleStep).toFloat()
            val wStepIm = sin(angleStep).toFloat()
            var start = 0
            while (start < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until half) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + half
                    val tRe = wRe * real[oddIdx] - wIm * imag[oddIdx]
                    val tIm = wRe * imag[oddIdx] + wIm * real[oddIdx]
                    real[oddIdx] = real[evenIdx] - tRe
                    imag[oddIdx] = imag[evenIdx] - tIm
                    real[evenIdx] += tRe
                    imag[evenIdx] += tIm

                    val nextRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextRe
                }
                start += len
            }
            len = len shl 1
        }
    }
}

/**
 * Zero-permission live PCM audio spectrum analyzer tapped directly inside ExoPlayer's AudioSink.
 * No RECORD_AUDIO permission is requested or required.
 */
@OptIn(UnstableApi::class)
object AudioSpectrumAnalyzer {

    private val _spectrumFlow = MutableStateFlow(AudioSpectrumFrame())
    val spectrumFlow: StateFlow<AudioSpectrumFrame> = _spectrumFlow.asStateFlow()

    @Volatile
    private var playingState: Boolean = false

    fun setPlaying(isPlaying: Boolean) {
        playingState = isPlaying
        if (!isPlaying) {
            emitIdle()
        }
    }

    fun emitIdle() {
        _spectrumFlow.value = AudioSpectrumFrame(
            bands = List(SpectrumFftMath.BAND_COUNT) { 0f },
            bassEnergy = 0f,
            isActive = false
        )
    }

    fun createRenderersFactory(context: Context): DefaultRenderersFactory {
        val teeProcessor = TeeAudioProcessor(SpectrumTeeSink())
        return object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(teeProcessor))
                    .build()
            }
        }
    }

    private class SpectrumTeeSink : TeeAudioProcessor.AudioBufferSink {
        private var sampleRateHz = 44_100
        private var channelCount = 2
        private var encoding = C.ENCODING_PCM_16BIT

        private val ringBuffer = FloatArray(SpectrumFftMath.FFT_SIZE)
        private var ringIndex = 0
        private var filledSamples = 0
        private var lastEmitNs = 0L

        private val smoothedBands = FloatArray(SpectrumFftMath.BAND_COUNT)
        private var smoothedBass = 0f

        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
            this.sampleRateHz = sampleRateHz.coerceAtLeast(8_000)
            this.channelCount = channelCount.coerceAtLeast(1)
            this.encoding = encoding
            ringIndex = 0
            filledSamples = 0
            smoothedBands.fill(0f)
            smoothedBass = 0f
            if (!playingState) {
                emitIdle()
            }
        }

        override fun handleBuffer(buffer: ByteBuffer) {
            val dup = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
            if (!dup.hasRemaining()) return

            when (encoding) {
                C.ENCODING_PCM_16BIT -> {
                    val ch = channelCount
                    val frameBytes = ch * 2
                    while (dup.remaining() >= frameBytes) {
                        var sum = 0f
                        for (c in 0 until ch) {
                            sum += dup.short.toFloat() / 32768f
                        }
                        pushSample(sum / ch)
                    }
                }
                C.ENCODING_PCM_FLOAT -> {
                    val ch = channelCount
                    val frameBytes = ch * 4
                    while (dup.remaining() >= frameBytes) {
                        var sum = 0f
                        for (c in 0 until ch) {
                            sum += dup.float
                        }
                        pushSample((sum / ch).coerceIn(-1f, 1f))
                    }
                }
                else -> return
            }

            if (filledSamples < SpectrumFftMath.FFT_SIZE) return

            val nowNs = System.nanoTime()
            if (nowNs - lastEmitNs < 38_000_000L) return // ~26 fps cap
            lastEmitNs = nowNs

            val window = FloatArray(SpectrumFftMath.FFT_SIZE)
            val start = ringIndex
            for (i in 0 until SpectrumFftMath.FFT_SIZE) {
                window[i] = ringBuffer[(start + i) % SpectrumFftMath.FFT_SIZE]
            }

            val (rawBands, rawBass) = SpectrumFftMath.computeBandsAndBass(window, sampleRateHz)
            for (i in 0 until SpectrumFftMath.BAND_COUNT) {
                val target = rawBands[i]
                val prev = smoothedBands[i]
                smoothedBands[i] = if (target > prev) {
                    prev * 0.35f + target * 0.65f
                } else {
                    prev * 0.68f + target * 0.32f
                }
            }
            smoothedBass = if (rawBass > smoothedBass) {
                smoothedBass * 0.30f + rawBass * 0.70f
            } else {
                smoothedBass * 0.76f + rawBass * 0.24f
            }

            _spectrumFlow.value = AudioSpectrumFrame(
                bands = smoothedBands.toList(),
                bassEnergy = smoothedBass,
                isActive = playingState
            )
        }

        private fun pushSample(sample: Float) {
            ringBuffer[ringIndex] = sample
            ringIndex = (ringIndex + 1) % SpectrumFftMath.FFT_SIZE
            if (filledSamples < SpectrumFftMath.FFT_SIZE) {
                filledSamples++
            }
        }
    }
}
