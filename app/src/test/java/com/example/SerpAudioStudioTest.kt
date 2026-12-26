package com.example

import com.example.engine.*
import org.junit.Assert.*
import org.junit.Test

class SerpAudioStudioTest {

    @Test
    fun testBiquadFilterAndPcmProcessing() {
        val pcmData = ShortArray(1024) { (Math.sin(it * 0.1) * 16384).toInt().toShort() }
        val eqConfig = AudioEqConfig.getPreset("Bass Boost")
        val nrConfig = NoiseReductionConfig(enabled = true, noiseGateThresholdDb = -40f, strength = 0.5f)
        val effectsConfig = AudioEffectsConfig(fadeInSec = 0.1f, fadeOutSec = 0.1f, reverbAmount = 0.2f, echoDelayMs = 250L, echoFeedback = 0.3f)
        val keyframes = listOf(
            AudioVolumeKeyframe(timeMs = 0L, gainPercent = 100f),
            AudioVolumeKeyframe(timeMs = 2000L, gainPercent = 50f)
        )

        val processed = RealAudioProcessingEngine.processPcm16Buffer(
            inputBuffer = pcmData,
            sampleRateHz = 44100,
            eqConfig = eqConfig,
            noiseReduction = nrConfig,
            effects = effectsConfig,
            keyframes = keyframes,
            currentTimeSec = 1.0f,
            durationSec = 2.0f
        )

        assertNotNull(processed)
        assertEquals(pcmData.size, processed.size)
    }

    @Test
    fun testAudioMixerEngine() {
        val track1 = ShortArray(512) { 1000 }
        val track2 = ShortArray(512) { 2000 }

        val trackItem1 = AudioTrackItem(name = "Voice", type = AudioTrackType.VOICEOVER, trackGain = 100f, panBalance = 0f, isMuted = false, isSolo = false).apply {
            pcmSamples = track1
        }
        val trackItem2 = AudioTrackItem(name = "BGM", type = AudioTrackType.BACKGROUND_MUSIC, trackGain = 50f, panBalance = -1f, isMuted = false, isSolo = false).apply {
            pcmSamples = track2
        }

        val trackItems = listOf(trackItem1, trackItem2)

        val mixed = RealAudioMixerEngine.mixBuffers(
            tracks = trackItems,
            bufferSize = 512,
            masterVolume = 1.0f,
            duckingConfig = AudioDuckingConfig(enabled = true, thresholdDb = -28f, reductionDb = -12f)
        )

        assertNotNull(mixed)
        assertEquals(512, mixed.first.size / 2)
        assertEquals(512, mixed.second.size / 2)
    }

    @Test
    fun testAudioStudioSidecarPersistence() {
        val config = AudioStudioConfig(
            masterVolume = 90f,
            eq = AudioEqConfig.getPreset("Podcast"),
            noiseReduction = NoiseReductionConfig(enabled = true),
            effects = AudioEffectsConfig(reverbAmount = 0.3f),
            tracks = listOf(
                AudioTrackItem(name = "Test Track", trackGain = 80f)
            )
        )

        assertTrue(config.hasActiveAudioProcessing())
    }
}
