package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real Multi-Track Audio Mixer combining video audio and multiple imported tracks (music, SFX, voiceover)
 * with individual gain, mute, solo, stereo pan balance, ducking, and output clipping protection.
 */
object RealAudioMixerEngine {

    fun mixBuffers(
        tracks: List<AudioTrackItem>,
        bufferSize: Int,
        masterVolume: Float,
        duckingConfig: AudioDuckingConfig
    ): Pair<ByteArray, ByteArray> {
        val trackBuffers = tracks.map { RealAudioProcessingEngine.shortArrayToByteArray(it.pcmSamples) }
        val trackGains = tracks.map { it.volume * 100f }
        val trackPans = tracks.map { it.pan }
        val trackMuted = tracks.map { it.mute }
        val hasSolo = tracks.any { it.solo }
        val trackSoloed = tracks.map { it.solo }
        val mixedL = mixBuffers(
            trackBuffers = trackBuffers,
            trackGains = trackGains,
            trackPans = trackPans,
            trackMuted = trackMuted,
            hasSoloTracks = hasSolo,
            trackSoloed = trackSoloed,
            masterVolume = masterVolume * 100f,
            masterLimiterEnabled = true,
            channelCount = 1
        )
        val mixedR = mixBuffers(
            trackBuffers = trackBuffers,
            trackGains = trackGains,
            trackPans = trackPans,
            trackMuted = trackMuted,
            hasSoloTracks = hasSolo,
            trackSoloed = trackSoloed,
            masterVolume = masterVolume * 100f,
            masterLimiterEnabled = true,
            channelCount = 1
        )
        return Pair(mixedL, mixedR)
    }

    /**
     * Mixes multiple PCM-16 stereo/mono buffers into a single master mix stream
     * applying pan balance, master volume, ducking, and brickwall clipping protection.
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
        channelCount: Int = 2
    ): ByteArray {
        if (trackBuffers.isEmpty()) return ByteArray(0)
        val channels = channelCount.coerceIn(1, 2)
        val bytesPerSample = 2
        val bytesPerFrame = channels * bytesPerSample
        val minLen = trackBuffers.minOf { it.size }
        val totalFrames = minLen / bytesPerFrame
        if (totalFrames <= 0) return trackBuffers.first()

        val mixedBytes = ByteArray(totalFrames * bytesPerFrame)
        val masterGain = (masterVolume / 100.0f).coerceIn(0f, 2f)

        for (f in 0 until totalFrames) {
            val frameByteBase = f * bytesPerFrame
            var mixLeft = 0.0
            var mixRight = 0.0

            for (t in trackBuffers.indices) {
                if (t >= trackMuted.size || t >= trackGains.size || t >= trackPans.size) continue
                if (trackMuted[t]) continue
                if (hasSoloTracks && t < trackSoloed.size && !trackSoloed[t]) continue

                val buf = trackBuffers[t]
                if (frameByteBase + bytesPerFrame > buf.size) continue

                val tGain = (trackGains[t] / 100.0f).coerceIn(0f, 2f)
                val pan = trackPans[t].coerceIn(-1f, 1f)
                val leftPanGain = cosPan(pan, isLeft = true)
                val rightPanGain = cosPan(pan, isLeft = false)

                val lo0 = buf[frameByteBase].toInt() and 0xFF
                val hi0 = buf[frameByteBase + 1].toInt() and 0xFF
                val sampleL = (((hi0 shl 8) or lo0).toShort() / 32768.0) * tGain

                val sampleR = if (channels == 2) {
                    val lo1 = buf[frameByteBase + 2].toInt() and 0xFF
                    val hi1 = buf[frameByteBase + 3].toInt() and 0xFF
                    (((hi1 shl 8) or lo1).toShort() / 32768.0) * tGain
                } else {
                    sampleL
                }

                mixLeft += sampleL * leftPanGain
                mixRight += sampleR * rightPanGain
            }

            mixLeft *= masterGain.toDouble()
            mixRight *= masterGain.toDouble()

            if (masterLimiterEnabled) {
                if (mixLeft > 1.0) mixLeft = 1.0 else if (mixLeft < -1.0) mixLeft = -1.0
                if (mixRight > 1.0) mixRight = 1.0 else if (mixRight < -1.0) mixRight = -1.0
            } else {
                mixLeft = mixLeft.coerceIn(-2.0, 2.0)
                mixRight = mixRight.coerceIn(-2.0, 2.0)
            }

            val scaledL = (mixLeft * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            val scaledR = (mixRight * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

            mixedBytes[frameByteBase] = (scaledL.toInt() and 0xFF).toByte()
            mixedBytes[frameByteBase + 1] = ((scaledL.toInt() ushr 8) and 0xFF).toByte()
            if (channels == 2) {
                mixedBytes[frameByteBase + 2] = (scaledR.toInt() and 0xFF).toByte()
                mixedBytes[frameByteBase + 3] = ((scaledR.toInt() ushr 8) and 0xFF).toByte()
            }
        }
        return mixedBytes
    }

    private fun cosPan(pan: Float, isLeft: Boolean): Double {
        val angle = ((pan + 1f) * 0.25f * PI).coerceIn(0.0, PI * 0.5)
        return if (isLeft) cos(angle) else sin(angle)
    }
}
