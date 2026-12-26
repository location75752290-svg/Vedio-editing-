package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bi-quad digital filter coefficients for Equalizer and filter effects.
 */
data class BiquadCoeffs(
    var b0: Double = 1.0,
    var b1: Double = 0.0,
    var b2: Double = 0.0,
    var a0: Double = 1.0,
    var a1: Double = 0.0,
    var a2: Double = 0.0
) {
    fun reset() {
        b0 = 1.0; b1 = 0.0; b2 = 0.0
        a0 = 1.0; a1 = 0.0; a2 = 0.0
    }
}

class BiquadFilter(val band: AudioEqBand, sampleRate: Int = 44100) {
    val coeffs = BiquadCoeffs()
    private var x1 = 0.0; private var x2 = 0.0
    private var y1 = 0.0; private var y2 = 0.0

    init {
        updateCoefficients(band, sampleRate)
    }

    fun updateCoefficients(b: AudioEqBand, sampleRate: Int) {
        val f0 = b.frequencyHz.coerceIn(20f, (sampleRate / 2).toFloat() - 100f)
        val A = 10.0.pow(b.gainDb.coerceIn(-24f, 24f) / 40.0)
        val w0 = 2.0 * PI * f0 / sampleRate.toDouble()
        val alpha = sin(w0) / (2.0 * b.qFactor.coerceIn(0.1f, 10f))
        val cosW0 = cos(w0)

        val b0 = 1.0 + alpha * A
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * A
        val a0 = 1.0 + alpha / A
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / A

        coeffs.b0 = b0 / a0
        coeffs.b1 = b1 / a0
        coeffs.b2 = b2 / a0
        coeffs.a0 = 1.0
        coeffs.a1 = a1 / a0
        coeffs.a2 = a2 / a0
    }

    fun processSample(input: Double): Double {
        if (!band.isEnabled || abs(band.gainDb) < 0.05f) return input
        val out = coeffs.b0 * input + coeffs.b1 * x1 + coeffs.b2 * x2 - coeffs.a1 * y1 - coeffs.a2 * y2
        x2 = x1
        x1 = input
        y2 = y1
        y1 = out
        return out
    }

    fun resetState() {
        x1 = 0.0; x2 = 0.0; y1 = 0.0; y2 = 0.0
    }
}

/**
 * Pure DSP & PCM audio processing pipeline supporting EQ, noise reduction, reverb, echo, fade, keyframes, and ducking.
 */
object RealAudioProcessingEngine {

    fun shortArrayToByteArray(shorts: ShortArray): ByteArray {
        val bytes = ByteArray(shorts.size * 2)
        for (i in shorts.indices) {
            val s = shorts[i]
            bytes[i * 2] = (s.toInt() and 0xFF).toByte()
            bytes[i * 2 + 1] = ((s.toInt() ushr 8) and 0xFF).toByte()
        }
        return bytes
    }

    fun byteArrayToShortArray(bytes: ByteArray): ShortArray {
        val shorts = ShortArray(bytes.size / 2)
        for (i in shorts.indices) {
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt() and 0xFF
            shorts[i] = ((hi shl 8) or lo).toShort()
        }
        return shorts
    }

    fun processPcm16Buffer(
        inputBuffer: ShortArray,
        sampleRateHz: Int = 44100,
        eqConfig: AudioEqConfig = AudioEqConfig(),
        noiseReduction: NoiseReductionConfig = NoiseReductionConfig(),
        effects: AudioEffectsConfig = AudioEffectsConfig(),
        keyframes: List<AudioVolumeKeyframe> = emptyList(),
        currentTimeSec: Float = 0f,
        durationSec: Float = 1f
    ): ShortArray {
        val byteBuffer = shortArrayToByteArray(inputBuffer)
        val processedBytes = processPcm16Buffer(
            pcmBytes = byteBuffer,
            byteCount = byteBuffer.size,
            sampleRate = sampleRateHz,
            channelCount = 1,
            currentTimeMs = (currentTimeSec * 1000).toLong(),
            totalDurationMs = (durationSec * 1000).toLong(),
            eqConfig = eqConfig,
            nrConfig = noiseReduction,
            effectsConfig = effects,
            duckingConfig = AudioDuckingConfig(),
            keyframes = keyframes
        )
        return byteArrayToShortArray(processedBytes)
    }

    fun interpolateKeyframeGain(keyframes: List<AudioVolumeKeyframe>, timeMs: Long): Float {
        if (keyframes.isEmpty()) return 100f
        val sorted = keyframes.sortedBy { it.timeMs }
        if (timeMs <= sorted.first().timeMs) return sorted.first().gainPercent
        if (timeMs >= sorted.last().timeMs) return sorted.last().gainPercent

        for (i in 0 until sorted.size - 1) {
            val k0 = sorted[i]
            val k1 = sorted[i + 1]
            if (timeMs in k0.timeMs..k1.timeMs) {
                val span = (k1.timeMs - k0.timeMs).coerceAtLeast(1L).toFloat()
                val prog = (timeMs - k0.timeMs).toFloat() / span
                return k0.gainPercent + prog * (k1.gainPercent - k0.gainPercent)
            }
        }
        return 100f
    }

    fun processPcm16Buffer(
        pcmBytes: ByteArray,
        byteCount: Int,
        sampleRate: Int,
        channelCount: Int,
        currentTimeMs: Long,
        totalDurationMs: Long,
        eqConfig: AudioEqConfig,
        nrConfig: NoiseReductionConfig,
        effectsConfig: AudioEffectsConfig,
        duckingConfig: AudioDuckingConfig,
        keyframes: List<AudioVolumeKeyframe> = emptyList(),
        eqFilters: List<BiquadFilter>? = null
    ): ByteArray {
        val usable = kotlin.math.min(byteCount, pcmBytes.size)
        if (usable <= 0) return pcmBytes
        val channels = channelCount.coerceAtLeast(1)
        val bytesPerSample = 2
        val bytesPerFrame = channels * bytesPerSample
        val totalFrames = usable / bytesPerFrame
        if (totalFrames <= 0) return pcmBytes

        val out = pcmBytes.clone()
        val filters = eqFilters ?: eqConfig.bands.map { BiquadFilter(it, sampleRate) }

        val maxDelayFrames = sampleRate
        val delayBufferLeft = DoubleArray(maxDelayFrames)
        val delayBufferRight = DoubleArray(maxDelayFrames)
        var delayWriteIdx = 0
        val delaySamples = ((sampleRate * effectsConfig.echoDelayMs.coerceIn(50L, 1000L)) / 1000L).toInt().coerceIn(1, maxDelayFrames - 1)

        val fadeInMs = (effectsConfig.fadeInSec * 1000f).roundToInt().toLong()
        val fadeOutMs = (effectsConfig.fadeOutSec * 1000f).roundToInt().toLong()
        val gateThreshLinear = 10.0.pow(nrConfig.noiseGateThresholdDb / 20.0)

        for (f in 0 until totalFrames) {
            val frameTimeMs = currentTimeMs + (f.toLong() * 1000L) / sampleRate

            var fadeEnv = 1f
            if (fadeInMs > 0L && frameTimeMs < fadeInMs) {
                fadeEnv = (frameTimeMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            }
            if (fadeOutMs > 0L && totalDurationMs > 0L) {
                val fadeOutStart = (totalDurationMs - fadeOutMs).coerceAtLeast(0L)
                if (frameTimeMs >= fadeOutStart) {
                    val rem = (totalDurationMs - frameTimeMs).coerceAtLeast(0L)
                    fadeEnv = minOf(fadeEnv, (rem.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f))
                }
            }

            val kfGainPercent = interpolateKeyframeGain(keyframes, frameTimeMs)
            val masterSampleGain = (fadeEnv * (kfGainPercent / 100f)).coerceIn(0f, 2f)

            val frameByteBase = f * bytesPerFrame
            for (ch in 0 until channels) {
                val idx = frameByteBase + ch * bytesPerSample
                val lo = out[idx].toInt() and 0xFF
                val hi = out[idx + 1].toInt() and 0xFF
                val rawShort = ((hi shl 8) or lo).toShort()
                var sampleDouble = rawShort / 32768.0

                if (nrConfig.enabled) {
                    val absVal = abs(sampleDouble)
                    if (absVal < gateThreshLinear) {
                        sampleDouble *= (1.0 - nrConfig.strength * 0.85)
                    }
                }

                for (filt in filters) {
                    sampleDouble = filt.processSample(sampleDouble)
                }

                if (effectsConfig.echoFeedback > 0f || effectsConfig.reverbAmount > 0f) {
                    val readIdx = (delayWriteIdx - delaySamples + maxDelayFrames) % maxDelayFrames
                    val delayed = if (ch == 0) delayBufferLeft[readIdx] else delayBufferRight[readIdx]
                    val wet = sampleDouble + delayed * effectsConfig.echoFeedback.coerceIn(0f, 0.8f)
                    if (ch == 0) delayBufferLeft[delayWriteIdx] = wet else delayBufferRight[delayWriteIdx]
                    sampleDouble = sampleDouble * (1.0 - effectsConfig.reverbAmount * 0.4) + wet * (effectsConfig.reverbAmount * 0.4)
                }

                sampleDouble *= masterSampleGain.toDouble()

                val scaled = (sampleDouble * 32767.0).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()

                out[idx] = (scaled.toInt() and 0xFF).toByte()
                out[idx + 1] = ((scaled.toInt() ushr 8) and 0xFF).toByte()
            }
            delayWriteIdx = (delayWriteIdx + 1) % maxDelayFrames
        }
        return out
    }
}
