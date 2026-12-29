package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bi-quad digital filter coefficients for parametric peaking Equalizer bands.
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
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0
    private var currentSampleRate = sampleRate.coerceAtLeast(8000)

    init {
        updateCoefficients(band, currentSampleRate)
    }

    fun updateCoefficients(b: AudioEqBand, sampleRate: Int) {
        currentSampleRate = sampleRate.coerceAtLeast(8000)
        val nyquistSafe = (currentSampleRate / 2.0f) - 100f
        val f0 = b.frequencyHz.coerceIn(20f, max(20f, nyquistSafe))
        val aGain = 10.0.pow(b.gainDb.coerceIn(-24f, 24f) / 40.0)
        val w0 = 2.0 * PI * f0 / currentSampleRate.toDouble()
        val alpha = sin(w0) / (2.0 * b.qFactor.coerceIn(0.1f, 10f))
        val cosW0 = cos(w0)

        val b0 = 1.0 + alpha * aGain
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * aGain
        val a0 = 1.0 + alpha / aGain
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / aGain

        coeffs.b0 = b0 / a0
        coeffs.b1 = b1 / a0
        coeffs.b2 = b2 / a0
        coeffs.a0 = 1.0
        coeffs.a1 = a1 / a0
        coeffs.a2 = a2 / a0
    }

    fun processSample(input: Double, activeBand: AudioEqBand = band): Double {
        if (!activeBand.isEnabled || abs(activeBand.gainDb) < 0.05f) return input
        val out = coeffs.b0 * input + coeffs.b1 * x1 + coeffs.b2 * x2 - coeffs.a1 * y1 - coeffs.a2 * y2
        x2 = x1
        x1 = input
        y2 = y1
        y1 = out
        return out
    }

    fun resetState() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }
}

/**
 * Persistent streaming DSP state across consecutive audio chunks so EQ filters,
 * echo/delay feedback lines, noise gate envelope, and ducking attenuation NEVER
 * reset or click at chunk boundaries.
 */
class AudioDspState(
    initialSampleRate: Int = 48000,
    initialChannels: Int = 2
) {
    var sampleRate: Int = initialSampleRate.coerceAtLeast(8000)
        private set
    var channelCount: Int = initialChannels.coerceIn(1, 2)
        private set

    var eqFiltersPerChannel: Array<List<BiquadFilter>> = Array(channelCount) { emptyList() }
    var lastEqSnapshot: AudioEqConfig? = null

    var delayBufferLeft: DoubleArray = DoubleArray(sampleRate)
    var delayBufferRight: DoubleArray = DoubleArray(sampleRate)
    var delayWriteIdx: Int = 0

    var gateEnvelope: Double = 1.0
    var duckingGain: Double = 1.0

    fun ensureFormat(sampleRateHz: Int, channels: Int) {
        val safeRate = sampleRateHz.coerceAtLeast(8000)
        val safeCh = channels.coerceIn(1, 2)
        val maxDelay = safeRate // up to 1000ms feedback delay
        if (safeRate != sampleRate || delayBufferLeft.size != maxDelay) {
            sampleRate = safeRate
            delayBufferLeft = DoubleArray(maxDelay)
            delayBufferRight = DoubleArray(maxDelay)
            delayWriteIdx = 0
            lastEqSnapshot = null
        }
        if (safeCh != channelCount) {
            channelCount = safeCh
            eqFiltersPerChannel = Array(safeCh) { emptyList() }
            lastEqSnapshot = null
        }
    }

    fun syncEq(eqConfig: AudioEqConfig, sampleRateHz: Int, channels: Int) {
        ensureFormat(sampleRateHz, channels)
        if (lastEqSnapshot == eqConfig && eqFiltersPerChannel.size == channelCount &&
            eqFiltersPerChannel.all { it.size == eqConfig.bands.size }
        ) {
            return
        }
        if (eqFiltersPerChannel.size != channelCount ||
            eqFiltersPerChannel.any { it.size != eqConfig.bands.size }
        ) {
            eqFiltersPerChannel = Array(channelCount) {
                eqConfig.bands.map { band -> BiquadFilter(band, sampleRate) }
            }
        } else {
            // Update coefficients in-place so biquad delay registers stay continuous!
            for (ch in 0 until channelCount) {
                eqConfig.bands.forEachIndexed { idx, band ->
                    eqFiltersPerChannel[ch][idx].updateCoefficients(band, sampleRate)
                }
            }
        }
        lastEqSnapshot = eqConfig
    }

    fun reset() {
        eqFiltersPerChannel.forEach { chFilters -> chFilters.forEach { it.resetState() } }
        delayBufferLeft.fill(0.0)
        delayBufferRight.fill(0.0)
        delayWriteIdx = 0
        gateEnvelope = 1.0
        duckingGain = 1.0
    }
}

/**
 * Pure-Kotlin real DSP & PCM-16 audio processing engine supporting:
 * - 5-band parametric peaking Equalizer (persistent per-channel biquads)
 * - Threshold Noise Gate (NOT spectral/AI noise reduction)
 * - Echo / Delay feedback blend (room-style slapback/delay; NOT convolution/FDN reverb)
 * - Fade in / fade out envelopes
 * - Audio volume keyframe interpolation
 * - Sidechain / configurable Ducking with smooth attack & release
 * - Output brickwall limiter to prevent clipping
 * - Mono/stereo channel conversion & linear sample-rate resampling
 */
object RealAudioProcessingEngine {

    fun shortArrayToByteArray(shorts: ShortArray): ByteArray {
        val bytes = ByteArray(shorts.size * 2)
        for (i in shorts.indices) {
            val s = shorts[i].toInt()
            bytes[i * 2] = (s and 0xFF).toByte()
            bytes[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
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

    fun dbToLinear(db: Float): Double = 10.0.pow(db.toDouble() / 20.0)

    /**
     * Converts a PCM-16 little-endian byte buffer from [sourceChannels] to [targetChannels].
     */
    fun convertChannelCount(
        pcmBytes: ByteArray,
        sourceChannels: Int,
        targetChannels: Int
    ): ByteArray {
        val srcCh = sourceChannels.coerceIn(1, 2)
        val dstCh = targetChannels.coerceIn(1, 2)
        if (srcCh == dstCh || pcmBytes.isEmpty()) return pcmBytes

        val srcFrameBytes = srcCh * 2
        val frames = pcmBytes.size / srcFrameBytes
        if (frames <= 0) return ByteArray(0)

        val out = ByteArray(frames * dstCh * 2)
        for (f in 0 until frames) {
            val sBase = f * srcFrameBytes
            val dBase = f * dstCh * 2
            if (srcCh == 1 && dstCh == 2) {
                val lo = pcmBytes[sBase]
                val hi = pcmBytes[sBase + 1]
                out[dBase] = lo
                out[dBase + 1] = hi
                out[dBase + 2] = lo
                out[dBase + 3] = hi
            } else {
                val l = (((pcmBytes[sBase + 1].toInt() and 0xFF) shl 8) or (pcmBytes[sBase].toInt() and 0xFF)).toShort().toInt()
                val r = (((pcmBytes[sBase + 3].toInt() and 0xFF) shl 8) or (pcmBytes[sBase + 2].toInt() and 0xFF)).toShort().toInt()
                val mono = ((l + r) / 2).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                out[dBase] = (mono.toInt() and 0xFF).toByte()
                out[dBase + 1] = ((mono.toInt() ushr 8) and 0xFF).toByte()
            }
        }
        return out
    }

    /**
     * Resamples PCM-16 little-endian audio via linear interpolation when track sample rates differ.
     */
    fun resamplePcm16(
        pcmBytes: ByteArray,
        sourceSampleRate: Int,
        targetSampleRate: Int,
        channelCount: Int
    ): ByteArray {
        val srcRate = sourceSampleRate.coerceAtLeast(8000)
        val dstRate = targetSampleRate.coerceAtLeast(8000)
        val channels = channelCount.coerceIn(1, 2)
        if (srcRate == dstRate || pcmBytes.isEmpty()) return pcmBytes

        val bytesPerFrame = channels * 2
        val srcFrames = pcmBytes.size / bytesPerFrame
        if (srcFrames <= 1) return pcmBytes

        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val dstFrames = max(1, (srcFrames.toDouble() * dstRate.toDouble() / srcRate.toDouble()).roundToInt())
        val out = ByteArray(dstFrames * bytesPerFrame)

        for (df in 0 until dstFrames) {
            val srcPos = df * ratio
            val idx0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
            val idx1 = min(idx0 + 1, srcFrames - 1)
            val frac = srcPos - idx0

            val b0 = idx0 * bytesPerFrame
            val b1 = idx1 * bytesPerFrame
            val dBase = df * bytesPerFrame
            for (ch in 0 until channels) {
                val cOff = ch * 2
                val s0 = (((pcmBytes[b0 + cOff + 1].toInt() and 0xFF) shl 8) or (pcmBytes[b0 + cOff].toInt() and 0xFF)).toShort().toDouble()
                val s1 = (((pcmBytes[b1 + cOff + 1].toInt() and 0xFF) shl 8) or (pcmBytes[b1 + cOff].toInt() and 0xFF)).toShort().toDouble()
                val interp = (s0 + (s1 - s0) * frac)
                    .roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                out[dBase + cOff] = (interp.toInt() and 0xFF).toByte()
                out[dBase + cOff + 1] = ((interp.toInt() ushr 8) and 0xFF).toByte()
            }
        }
        return out
    }

    fun applyLimiter(sample: Double, enabled: Boolean): Double {
        return if (enabled) {
            // Soft-knee ceiling above 0.92 + hard brickwall at [-1.0, 1.0]
            val absS = abs(sample)
            if (absS <= 0.92) sample
            else {
                val sign = if (sample >= 0.0) 1.0 else -1.0
                val excess = absS - 0.92
                val compressed = 0.92 + (excess / (1.0 + excess * 12.5)) * 0.08
                (sign * compressed).coerceIn(-1.0, 1.0)
            }
        } else {
            sample.coerceIn(-1.0, 1.0)
        }
    }

    fun processPcm16Buffer(
        inputBuffer: ShortArray,
        sampleRateHz: Int = 44100,
        eqConfig: AudioEqConfig = AudioEqConfig(),
        noiseReduction: NoiseReductionConfig = NoiseReductionConfig(),
        effects: AudioEffectsConfig = AudioEffectsConfig(),
        keyframes: List<AudioVolumeKeyframe> = emptyList(),
        currentTimeSec: Float = 0f,
        durationSec: Float = 1f,
        dspState: AudioDspState? = null,
        duckingConfig: AudioDuckingConfig = AudioDuckingConfig(),
        sidechainLevelLinear: Double = 0.0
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
            duckingConfig = duckingConfig,
            keyframes = keyframes,
            dspState = dspState,
            sidechainLevelLinear = sidechainLevelLinear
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
        eqFilters: List<BiquadFilter>? = null,
        dspState: AudioDspState? = null,
        sidechainLevelLinear: Double = 0.0,
        limiterEnabled: Boolean = true,
        panBalance: Float = 0f,
        baseGain: Float = 1f,
        currentTimeUs: Long = -1L
    ): ByteArray {
        val usable = min(byteCount, pcmBytes.size)
        if (usable <= 0) return pcmBytes
        val safeRate = sampleRate.coerceAtLeast(8000)
        val channels = channelCount.coerceIn(1, 2)
        val bytesPerSample = 2
        val bytesPerFrame = channels * bytesPerSample
        val totalFrames = usable / bytesPerFrame
        if (totalFrames <= 0) return pcmBytes

        val out = pcmBytes.copyOf(usable)
        val state = dspState ?: AudioDspState(safeRate, channels)
        state.syncEq(eqConfig, safeRate, channels)

        val maxDelayFrames = state.delayBufferLeft.size
        val delaySamples = ((safeRate * effectsConfig.echoDelayMs.coerceIn(50L, 1000L)) / 1000L)
            .toInt()
            .coerceIn(1, max(1, maxDelayFrames - 1))

        val startMsDouble = if (currentTimeUs >= 0L) currentTimeUs.toDouble() / 1000.0 else currentTimeMs.toDouble()
        val fadeInMsDouble = (effectsConfig.fadeInSec * 1000f).toDouble().coerceAtLeast(0.0)
        val fadeOutMsDouble = (effectsConfig.fadeOutSec * 1000f).toDouble().coerceAtLeast(0.0)
        val gateThreshLinear = dbToLinear(nrConfig.noiseGateThresholdDb)
        val gateFloor = (1.0 - nrConfig.strength.coerceIn(0f, 1f) * 0.92).coerceIn(0.05, 1.0)
        val gateAttackCoeff = exp(-1.0 / (safeRate * 0.005)) // 5ms open
        val gateReleaseCoeff = exp(-1.0 / (safeRate * 0.060)) // 60ms close

        val duckThreshLinear = dbToLinear(duckingConfig.thresholdDb)
        val duckTargetLinear = dbToLinear(duckingConfig.reductionDb.coerceIn(-24f, -3f))
        val duckAttackCoeff = exp(-1.0 / (safeRate * (duckingConfig.attackMs.coerceIn(10L, 500L) / 1000.0)))
        val duckReleaseCoeff = exp(-1.0 / (safeRate * (duckingConfig.releaseMs.coerceIn(50L, 2000L) / 1000.0)))

        val (panL, panR) = if (channels == 2) {
            RealAudioMixerEngine.computeConstantPowerPan(panBalance)
        } else {
            1.0 to 1.0
        }

        val sortedKeyframes = if (keyframes.isEmpty()) emptyList() else keyframes.sortedBy { it.timeMs }
        val wetMix = (effectsConfig.reverbAmount.coerceIn(0f, 1f) * 0.45).coerceIn(0.0, 0.45)
        val echoFb = effectsConfig.echoFeedback.coerceIn(0f, 0.8f).toDouble()
        val hasDelayFx = wetMix > 0.001 || echoFb > 0.001 && effectsConfig.reverbAmount > 0.001f

        for (f in 0 until totalFrames) {
            val frameTimeMsDouble = startMsDouble + (f.toDouble() * 1000.0) / safeRate
            val frameTimeMs = frameTimeMsDouble.toLong()

            var fadeEnv = 1.0
            if (fadeInMsDouble > 0.0 && frameTimeMsDouble < fadeInMsDouble) {
                fadeEnv = (frameTimeMsDouble / fadeInMsDouble).coerceIn(0.0, 1.0)
            }
            if (fadeOutMsDouble > 0.0 && totalDurationMs > 0L) {
                val fadeOutStart = (totalDurationMs.toDouble() - fadeOutMsDouble).coerceAtLeast(0.0)
                if (frameTimeMsDouble >= fadeOutStart) {
                    val rem = (totalDurationMs.toDouble() - frameTimeMsDouble).coerceAtLeast(0.0)
                    fadeEnv = min(fadeEnv, (rem / fadeOutMsDouble).coerceIn(0.0, 1.0))
                }
            }

            val kfGain = if (sortedKeyframes.isEmpty()) 1f else (interpolateKeyframeGain(sortedKeyframes, frameTimeMs) / 100f)

            // Ducking envelope driven by optional external sidechain level (or skipped if 0)
            if (duckingConfig.enabled && sidechainLevelLinear > 0.0) {
                val targetDuck = if (sidechainLevelLinear >= duckThreshLinear) duckTargetLinear else 1.0
                val coeff = if (targetDuck < state.duckingGain) duckAttackCoeff else duckReleaseCoeff
                state.duckingGain = coeff * state.duckingGain + (1.0 - coeff) * targetDuck
            } else {
                state.duckingGain = 1.0
            }

            val frameGain = (baseGain.toDouble() * fadeEnv * kfGain.toDouble()).coerceIn(0.0, 4.0) * state.duckingGain

            val frameByteBase = f * bytesPerFrame

            // Read frame samples (mono or stereo)
            var sL = (((out[frameByteBase + 1].toInt() and 0xFF) shl 8) or (out[frameByteBase].toInt() and 0xFF)).toShort() / 32768.0
            var sR = if (channels == 2) {
                (((out[frameByteBase + 3].toInt() and 0xFF) shl 8) or (out[frameByteBase + 2].toInt() and 0xFF)).toShort() / 32768.0
            } else {
                sL
            }

            // Threshold Noise Gate (smooth envelope across chunks — NOT spectral AI denoise)
            if (nrConfig.enabled) {
                val peakFrame = max(abs(sL), abs(sR))
                val targetGate = if (peakFrame < gateThreshLinear) gateFloor else 1.0
                val coeff = if (targetGate > state.gateEnvelope) gateAttackCoeff else gateReleaseCoeff
                state.gateEnvelope = coeff * state.gateEnvelope + (1.0 - coeff) * targetGate
                sL *= state.gateEnvelope
                if (channels == 2) sR *= state.gateEnvelope
            }

            // Persistent per-channel biquad EQ
            val ch0Filters = eqFilters ?: state.eqFiltersPerChannel[0]
            for (i in ch0Filters.indices) {
                val band = eqConfig.bands.getOrNull(i) ?: ch0Filters[i].band
                sL = ch0Filters[i].processSample(sL, band)
            }
            if (channels == 2) {
                val ch1Filters = eqFilters ?: state.eqFiltersPerChannel[1]
                for (i in ch1Filters.indices) {
                    val band = eqConfig.bands.getOrNull(i) ?: ch1Filters[i].band
                    sR = ch1Filters[i].processSample(sR, band)
                }
            }

            // Persistent circular feedback delay line (echo/delay room blend)
            if (hasDelayFx) {
                val readIdx = (state.delayWriteIdx - delaySamples + maxDelayFrames) % maxDelayFrames
                val delayedL = state.delayBufferLeft[readIdx]
                val wetL = sL + delayedL * echoFb
                state.delayBufferLeft[state.delayWriteIdx] = wetL.coerceIn(-2.0, 2.0)
                sL = sL * (1.0 - wetMix) + wetL * wetMix

                if (channels == 2) {
                    val delayedR = state.delayBufferRight[readIdx]
                    val wetR = sR + delayedR * echoFb
                    state.delayBufferRight[state.delayWriteIdx] = wetR.coerceIn(-2.0, 2.0)
                    sR = sR * (1.0 - wetMix) + wetR * wetMix
                }
                state.delayWriteIdx = (state.delayWriteIdx + 1) % maxDelayFrames
            }

            // Apply frame gain, stereo constant-power pan, and limiter
            val outL = applyLimiter(sL * frameGain * panL, limiterEnabled)
            val scaledL = (outL * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[frameByteBase] = (scaledL.toInt() and 0xFF).toByte()
            out[frameByteBase + 1] = ((scaledL.toInt() ushr 8) and 0xFF).toByte()

            if (channels == 2) {
                val outR = applyLimiter(sR * frameGain * panR, limiterEnabled)
                val scaledR = (outR * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                out[frameByteBase + 2] = (scaledR.toInt() and 0xFF).toByte()
                out[frameByteBase + 3] = ((scaledR.toInt() ushr 8) and 0xFF).toByte()
            }
        }
        return out
    }
}
