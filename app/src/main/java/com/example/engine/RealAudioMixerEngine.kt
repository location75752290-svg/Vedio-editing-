package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real Multi-Track Audio Mixer combining video audio and multiple imported tracks (music, SFX, voiceover)
 * with genuine constant-power stereo pan, independent track gain, mute/solo, sidechain ducking,
 * sample-rate resampling, mono/stereo normalization, unequal-duration mixing, timeline silence padding,
 * and output limiter clipping protection.
 */
object RealAudioMixerEngine {

    /**
     * Constant-power stereo pan law (-1.0 = full left, 0.0 = center ~0.707/0.707, +1.0 = full right).
     */
    fun computeConstantPowerPan(pan: Float): Pair<Double, Double> {
        val angle = ((pan.coerceIn(-1f, 1f) + 1f) * 0.25f * PI).coerceIn(0.0, PI * 0.5)
        return cos(angle) to sin(angle)
    }

    /**
     * Mixes [tracks] into **true stereo Left and Right** PCM-16 mono byte arrays (`Pair<left, right>`).
     * Previously returned identical mono buffers (`L == R`) and ignored [duckingConfig].
     */
    fun mixBuffers(
        tracks: List<AudioTrackItem>,
        bufferSize: Int,
        masterVolume: Float,
        duckingConfig: AudioDuckingConfig,
        outputSampleRate: Int = 48000,
        masterLimiterEnabled: Boolean = true
    ): Pair<ByteArray, ByteArray> {
        if (tracks.isEmpty()) return ByteArray(0) to ByteArray(0)

        val trackBuffers = tracks.map { RealAudioProcessingEngine.shortArrayToByteArray(it.pcmSamples) }
        val trackGains = tracks.map { it.trackGain }
        val trackPans = tracks.map { it.panBalance }
        val trackMuted = tracks.map { it.isMuted }
        val hasSolo = tracks.any { it.isSolo }
        val trackSoloed = tracks.map { it.isSolo }
        val trackOffsetsMs = tracks.map { track ->
            track.clips.minOfOrNull { it.timelineStartMs.coerceAtLeast(0L) } ?: 0L
        }
        val sidechainIndices = tracks.mapIndexedNotNull { idx, track ->
            if (track.type == AudioTrackType.ORIGINAL_VIDEO || track.type == AudioTrackType.VOICEOVER) idx else null
        }.toSet()

        val stereoInterleaved = mixBuffers(
            trackBuffers = trackBuffers,
            trackGains = trackGains,
            trackPans = trackPans,
            trackMuted = trackMuted,
            hasSoloTracks = hasSolo,
            trackSoloed = trackSoloed,
            masterVolume = masterVolume * 100f,
            masterLimiterEnabled = masterLimiterEnabled,
            channelCount = 2,
            trackChannelCounts = List(tracks.size) { 1 },
            trackSampleRates = List(tracks.size) { outputSampleRate },
            outputSampleRate = outputSampleRate,
            trackStartOffsetsMs = trackOffsetsMs,
            duckingConfig = duckingConfig,
            sidechainTrackIndices = sidechainIndices,
            duckedTrackIndices = tracks.mapIndexedNotNull { idx, track ->
                if (track.type == AudioTrackType.BACKGROUND_MUSIC) idx else null
            }.toSet()
        )

        val totalFrames = stereoInterleaved.size / 4
        val leftBytes = ByteArray(totalFrames * 2)
        val rightBytes = ByteArray(totalFrames * 2)
        for (f in 0 until totalFrames) {
            val s = f * 4
            val d = f * 2
            leftBytes[d] = stereoInterleaved[s]
            leftBytes[d + 1] = stereoInterleaved[s + 1]
            rightBytes[d] = stereoInterleaved[s + 2]
            rightBytes[d + 1] = stereoInterleaved[s + 3]
        }
        return leftBytes to rightBytes
    }

    /**
     * Mixes multiple PCM-16 stereo/mono buffers up to the **maximum** end time across all tracks
     * (silence-padding shorter or offset tracks so nothing is truncated).
     * Applies sample-rate normalization, mono->stereo upmixing, true constant-power stereo pan,
     * track mute/solo, sidechain ducking, master gain, and limiter protection.
     */
    fun mixBuffers(
        trackBuffers: List<ByteArray>,
        trackGains: List<Float>,
        trackPans: List<Float>,
        trackMuted: List<Boolean>,
        hasSoloTracks: Boolean,
        trackSoloed: List<Boolean>,
        masterVolume: Float,
        masterLimiterEnabled: Boolean,
        channelCount: Int = 2,
        trackChannelCounts: List<Int> = emptyList(),
        trackSampleRates: List<Int> = emptyList(),
        outputSampleRate: Int = 48000,
        trackStartOffsetsMs: List<Long> = emptyList(),
        duckingConfig: AudioDuckingConfig = AudioDuckingConfig(),
        sidechainTrackIndices: Set<Int> = emptySet(),
        duckedTrackIndices: Set<Int> = emptySet()
    ): ByteArray {
        if (trackBuffers.isEmpty()) return ByteArray(0)
        val outChannels = channelCount.coerceIn(1, 2)
        val outRate = outputSampleRate.coerceAtLeast(8000)
        val bytesPerSample = 2
        val outBytesPerFrame = outChannels * bytesPerSample

        // Normalize sample rates & channel counts safely, compute per-track start frame offsets
        val normalized = ArrayList<ByteArray>(trackBuffers.size)
        val startFrames = IntArray(trackBuffers.size)
        var maxEndFrames = 0

        for (i in trackBuffers.indices) {
            val srcCh = trackChannelCounts.getOrNull(i)?.coerceIn(1, 2) ?: outChannels
            val srcRate = trackSampleRates.getOrNull(i)?.coerceAtLeast(8000) ?: outRate
            val resampled = if (srcRate != outRate && trackBuffers[i].isNotEmpty()) {
                RealAudioProcessingEngine.resamplePcm16(trackBuffers[i], srcRate, outRate, srcCh)
            } else {
                trackBuffers[i]
            }
            val channelAligned = if (srcCh != outChannels && resampled.isNotEmpty()) {
                RealAudioProcessingEngine.convertChannelCount(resampled, srcCh, outChannels)
            } else {
                resampled
            }
            normalized.add(channelAligned)

            val offsetMs = trackStartOffsetsMs.getOrNull(i)?.coerceAtLeast(0L) ?: 0L
            val offsetFrames = ((offsetMs * outRate) / 1000L).toInt()
            startFrames[i] = offsetFrames

            val trackFrames = channelAligned.size / outBytesPerFrame
            if (trackFrames > 0) {
                maxEndFrames = max(maxEndFrames, offsetFrames + trackFrames)
            }
        }

        if (maxEndFrames <= 0) return ByteArray(0)

        val mixedBytes = ByteArray(maxEndFrames * outBytesPerFrame)
        val masterGain = (masterVolume / 100.0).coerceIn(0.0, 2.0)

        // Precompute track gains & constant-power pan coefficients (zero per-frame trig allocations)
        val activeFlags = BooleanArray(normalized.size)
        val gains = DoubleArray(normalized.size)
        val panLeftGains = DoubleArray(normalized.size)
        val panRightGains = DoubleArray(normalized.size)

        for (t in normalized.indices) {
            val isMuted = trackMuted.getOrNull(t) ?: false
            val isSolo = trackSoloed.getOrNull(t) ?: false
            val audible = !isMuted && (!hasSoloTracks || isSolo) &&
                t < trackGains.size && t < trackPans.size && normalized[t].isNotEmpty()
            activeFlags[t] = audible
            if (audible) {
                gains[t] = (trackGains[t] / 100.0).coerceIn(0.0, 2.0)
                val (pL, pR) = computeConstantPowerPan(trackPans[t])
                panLeftGains[t] = pL
                panRightGains[t] = pR
            }
        }

        // Ducking envelope state
        val useDucking = duckingConfig.enabled && sidechainTrackIndices.isNotEmpty()
        val duckThreshLinear = RealAudioProcessingEngine.dbToLinear(duckingConfig.thresholdDb)
        val duckAttenLinear = RealAudioProcessingEngine.dbToLinear(duckingConfig.reductionDb.coerceIn(-24f, -3f))
        val duckAttackCoeff = exp(-1.0 / (outRate * (duckingConfig.attackMs.coerceIn(10L, 500L) / 1000.0)))
        val duckReleaseCoeff = exp(-1.0 / (outRate * (duckingConfig.releaseMs.coerceIn(50L, 2000L) / 1000.0)))
        var duckGainState = 1.0

        for (f in 0 until maxEndFrames) {
            // 1. Measure sidechain peak for ducking (if enabled)
            if (useDucking) {
                var sidechainPeak = 0.0
                for (t in sidechainTrackIndices) {
                    if (t !in normalized.indices || !activeFlags[t]) continue
                    val localFrame = f - startFrames[t]
                    if (localFrame < 0) continue
                    val byteIdx = localFrame * outBytesPerFrame
                    val buf = normalized[t]
                    if (byteIdx + outBytesPerFrame > buf.size) continue
                    val sL = (((buf[byteIdx + 1].toInt() and 0xFF) shl 8) or (buf[byteIdx].toInt() and 0xFF)).toShort() / 32768.0
                    val peak = if (outChannels == 2) {
                        val sR = (((buf[byteIdx + 3].toInt() and 0xFF) shl 8) or (buf[byteIdx + 2].toInt() and 0xFF)).toShort() / 32768.0
                        max(abs(sL), abs(sR))
                    } else {
                        abs(sL)
                    } * gains[t]
                    if (peak > sidechainPeak) sidechainPeak = peak
                }
                val targetDuck = if (sidechainPeak >= duckThreshLinear) duckAttenLinear else 1.0
                val coeff = if (targetDuck < duckGainState) duckAttackCoeff else duckReleaseCoeff
                duckGainState = coeff * duckGainState + (1.0 - coeff) * targetDuck
            }

            // 2. Mix all audible tracks at frame `f`
            var mixLeft = 0.0
            var mixRight = 0.0
            for (t in normalized.indices) {
                if (!activeFlags[t]) continue
                val localFrame = f - startFrames[t]
                if (localFrame < 0) continue
                val byteIdx = localFrame * outBytesPerFrame
                val buf = normalized[t]
                if (byteIdx + outBytesPerFrame > buf.size) continue

                val g = gains[t] * if (useDucking && (duckedTrackIndices.isEmpty() || t in duckedTrackIndices) && t !in sidechainTrackIndices) {
                    duckGainState
                } else {
                    1.0
                }

                val sampleL = ((((buf[byteIdx + 1].toInt() and 0xFF) shl 8) or (buf[byteIdx].toInt() and 0xFF)).toShort() / 32768.0) * g
                val sampleR = if (outChannels == 2) {
                    ((((buf[byteIdx + 3].toInt() and 0xFF) shl 8) or (buf[byteIdx + 2].toInt() and 0xFF)).toShort() / 32768.0) * g
                } else {
                    sampleL
                }

                if (outChannels == 2) {
                    mixLeft += sampleL * panLeftGains[t]
                    mixRight += sampleR * panRightGains[t]
                } else {
                    mixLeft += sampleL
                }
            }

            mixLeft = RealAudioProcessingEngine.applyLimiter(mixLeft * masterGain, masterLimiterEnabled)
            val outIdx = f * outBytesPerFrame
            val scaledL = (mixLeft * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            mixedBytes[outIdx] = (scaledL.toInt() and 0xFF).toByte()
            mixedBytes[outIdx + 1] = ((scaledL.toInt() ushr 8) and 0xFF).toByte()

            if (outChannels == 2) {
                mixRight = RealAudioProcessingEngine.applyLimiter(mixRight * masterGain, masterLimiterEnabled)
                val scaledR = (mixRight * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                mixedBytes[outIdx + 2] = (scaledR.toInt() and 0xFF).toByte()
                mixedBytes[outIdx + 3] = ((scaledR.toInt() ushr 8) and 0xFF).toByte()
            }
        }
        return mixedBytes
    }
}
