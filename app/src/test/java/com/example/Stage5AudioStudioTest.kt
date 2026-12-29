package com.example

import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.engine.AudioClipItem
import com.example.engine.AudioDspState
import com.example.engine.AudioDuckingConfig
import com.example.engine.AudioEffectsConfig
import com.example.engine.AudioEqBand
import com.example.engine.AudioEqConfig
import com.example.engine.AudioStudioConfig
import com.example.engine.AudioTimelineCoordinator
import com.example.engine.AudioTrackItem
import com.example.engine.AudioTrackType
import com.example.engine.AudioVolumeKeyframe
import com.example.engine.ExportAudioPlacement
import com.example.engine.MultitrackTimelineState
import com.example.engine.NoiseReductionConfig
import com.example.engine.RealAudioMixerEngine
import com.example.engine.RealAudioProcessingEngine
import com.example.engine.SerpDspAudioProcessor
import com.example.engine.SerpDspRuntimeConfig
import com.example.engine.TimelineAudioLaneEntry
import com.example.engine.TimelineTrackIds
import com.example.engine.WaveformSample
import com.example.ui.components.SerpAudioStudioPanel
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], qualifiers = "w360dp-h640dp-xhdpi")
class Stage5AudioStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sinePcmBytesMono(freqHz: Double, sampleRate: Int, frames: Int, amplitude: Double = 0.5): ByteArray {
        val shorts = ShortArray(frames) { i ->
            val v = sin(2.0 * PI * freqHz * i / sampleRate) * amplitude * 32767.0
            v.roundToInt().toShort()
        }
        return RealAudioProcessingEngine.shortArrayToByteArray(shorts)
    }

    private fun peakChannelAbs(stereoInterleavedBytes: ByteArray, channel: Int): Int {
        val frames = stereoInterleavedBytes.size / 4
        var peak = 0
        for (f in 0 until frames) {
            val base = f * 4 + channel * 2
            val s = (((stereoInterleavedBytes[base + 1].toInt() and 0xFF) shl 8) or (stereoInterleavedBytes[base].toInt() and 0xFF)).toShort().toInt()
            peak = maxOf(peak, abs(s))
        }
        return peak
    }

    private fun peakMonoAbs(monoBytes: ByteArray): Int {
        val shorts = RealAudioProcessingEngine.byteArrayToShortArray(monoBytes)
        return shorts.maxOfOrNull { abs(it.toInt()) } ?: 0
    }

    @Test
    fun testStereoPanProducesRealLeftRightSeparation() {
        val monoBuf = sinePcmBytesMono(440.0, 48000, frames = 4800, amplitude = 0.6)
        val hardLeft = AudioTrackItem(
            name = "VO Left",
            type = AudioTrackType.VOICEOVER,
            trackGain = 100f,
            panBalance = -1.0f,
            pcmSamples = RealAudioProcessingEngine.byteArrayToShortArray(monoBuf)
        )
        val (leftL, leftR) = RealAudioMixerEngine.mixBuffers(
            tracks = listOf(hardLeft),
            bufferSize = monoBuf.size,
            masterVolume = 1.0f,
            duckingConfig = AudioDuckingConfig()
        )
        val peakLL = peakMonoAbs(leftL)
        val peakLR = peakMonoAbs(leftR)
        assertTrue("Expected strong left signal, got $peakLL", peakLL > 15_000)
        assertTrue("Expected silent right signal on hard-left pan, got $peakLR", peakLR < 10)

        val hardRight = hardLeft.copy(panBalance = 1.0f)
        val (rightL, rightR) = RealAudioMixerEngine.mixBuffers(
            tracks = listOf(hardRight),
            bufferSize = monoBuf.size,
            masterVolume = 1.0f,
            duckingConfig = AudioDuckingConfig()
        )
        assertTrue("Expected silent left signal on hard-right pan", peakMonoAbs(rightL) < 10)
        assertTrue("Expected strong right signal, got ${peakMonoAbs(rightR)}", peakMonoAbs(rightR) > 15_000)

        // Constant-power center check (~0.707 per side)
        val (pL, pR) = RealAudioMixerEngine.computeConstantPowerPan(0f)
        assertEquals(pL, pR, 0.001)
        assertEquals(0.7071, pL, 0.005)
    }

    @Test
    fun testMuteSoloAndMasterLimiterGainControl() {
        val trk1 = AudioTrackItem(id = "t1", name = "A1", type = AudioTrackType.ORIGINAL_VIDEO, trackGain = 100f, isMuted = false, isSolo = false)
        val trk2 = AudioTrackItem(id = "t2", name = "A2", type = AudioTrackType.BACKGROUND_MUSIC, trackGain = 100f, isMuted = false, isSolo = true)
        val trk3 = AudioTrackItem(id = "t3", name = "A3", type = AudioTrackType.VOICEOVER, trackGain = 100f, isMuted = true, isSolo = false)
        val cfg = AudioStudioConfig(tracks = listOf(trk1, trk2, trk3))
        val mt = MultitrackTimelineState()

        assertTrue(AudioTimelineCoordinator.isAnySoloActive(cfg))
        assertFalse(AudioTimelineCoordinator.isA1VideoAudioAudible(cfg, mt))
        assertTrue(AudioTimelineCoordinator.isTrackAudible(trk2, mt, anySoloActive = true))
        assertFalse(AudioTimelineCoordinator.isTrackAudible(trk3, mt, anySoloActive = true))

        // Limiter prevents clipping/wraparound when summing two 0.9 amplitude tracks with 200% gain
        val loudMono = sinePcmBytesMono(300.0, 48000, frames = 2400, amplitude = 0.9)
        val mixed = RealAudioMixerEngine.mixBuffers(
            trackBuffers = listOf(loudMono, loudMono),
            trackGains = listOf(200f, 200f),
            trackPans = listOf(0f, 0f),
            trackMuted = listOf(false, false),
            hasSoloTracks = false,
            trackSoloed = listOf(false, false),
            masterVolume = 150f,
            masterLimiterEnabled = true,
            channelCount = 2,
            trackChannelCounts = listOf(1, 1)
        )
        val peakL = peakChannelAbs(mixed, 0)
        assertTrue("Expected positive bounded limited amplitude, got $peakL", peakL in 25_000..Short.MAX_VALUE.toInt())
    }

    @Test
    fun testDuckingUnequalDurationsSampleRateAndSilencePadding() {
        val sr = 48000
        // Loud VO starts at +100ms for 100ms
        val voMono = sinePcmBytesMono(250.0, 24000, frames = 2400, amplitude = 0.8) // 100ms @ 24kHz!
        val musicMono = sinePcmBytesMono(600.0, sr, frames = 14400, amplitude = 0.5) // 300ms @ 48kHz

        val mixed = RealAudioMixerEngine.mixBuffers(
            trackBuffers = listOf(musicMono, voMono),
            trackGains = listOf(100f, 100f),
            trackPans = listOf(0f, 0f),
            trackMuted = listOf(false, false),
            hasSoloTracks = false,
            trackSoloed = listOf(false, false),
            masterVolume = 100f,
            masterLimiterEnabled = true,
            channelCount = 2,
            trackChannelCounts = listOf(1, 1),
            trackSampleRates = listOf(sr, 24000),
            outputSampleRate = sr,
            trackStartOffsetsMs = listOf(50L, 100L), // track0 padded 50ms -> total 350ms
            duckingConfig = AudioDuckingConfig(enabled = true, thresholdDb = -20f, reductionDb = -18f, attackMs = 10L, releaseMs = 50L),
            sidechainTrackIndices = setOf(1),
            duckedTrackIndices = setOf(0)
        )
        // Total output length should be max end = 50ms + 300ms = 350ms = 16800 frames * 4 bytes = 67200 bytes
        assertEquals(16800 * 4, mixed.size)

        // First 50ms (2400 frames) must be pure silence due to trackStartOffsetsMs padding!
        val first40msSlice = mixed.copyOfRange(0, 1920 * 4)
        assertEquals(0, peakChannelAbs(first40msSlice, 0))
        assertEquals(0, peakChannelAbs(first40msSlice, 1))

        // Ducking keyframes & live multiplier test for AudioTimelineCoordinator
        val voClip = AudioClipItem(id = "vo1", title = "VO", uri = "file:///vo.m4a", sourceStartMs = 0L, sourceEndMs = 2000L, timelineStartMs = 3000L)
        val musicClip = AudioClipItem(id = "m1", title = "BGM", uri = "file:///bgm.mp3", sourceStartMs = 0L, sourceEndMs = 8000L, timelineStartMs = 0L)
        val cfg = AudioStudioConfig(
            ducking = AudioDuckingConfig(enabled = true, reductionDb = -12f, attackMs = 50L, releaseMs = 200L),
            tracks = listOf(
                AudioTrackItem(name = "A2", type = AudioTrackType.BACKGROUND_MUSIC, clips = listOf(musicClip)),
                AudioTrackItem(name = "A3", type = AudioTrackType.VOICEOVER, clips = listOf(voClip))
            )
        )
        val kfs = AudioTimelineCoordinator.computeDuckingKeyframesForClip(musicClip, cfg)
        assertTrue(kfs.any { it.gainPercent < 50f })
        assertEquals(1f, AudioTimelineCoordinator.liveDuckingMultiplierAtMs(500L, cfg), 0.01f)
        assertTrue(AudioTimelineCoordinator.liveDuckingMultiplierAtMs(3500L, cfg) < 0.35f)
    }

    @Test
    fun testFadeEqNoiseGateEchoAndDspChunkContinuity() {
        val sr = 48000
        val totalFrames = 4000
        val monoFull = sinePcmBytesMono(1000.0, sr, frames = totalFrames, amplitude = 0.4)

        val eq = AudioEqConfig.getPreset("Bass Boost")
        val nr = NoiseReductionConfig(enabled = false)
        val fx = AudioEffectsConfig(fadeInSec = 0.05f, reverbAmount = 0.35f, echoFeedback = 0.4f, echoDelayMs = 80L)
        val duck = AudioDuckingConfig()

        // Single pass
        val stateSingle = AudioDspState(sr, 1)
        val singleOut = RealAudioProcessingEngine.processPcm16Buffer(
            pcmBytes = monoFull,
            byteCount = monoFull.size,
            sampleRate = sr,
            channelCount = 1,
            currentTimeMs = 0L,
            totalDurationMs = (totalFrames * 1000L) / sr,
            eqConfig = eq,
            nrConfig = nr,
            effectsConfig = fx,
            duckingConfig = duck,
            dspState = stateSingle
        )

        // Two-chunk streaming pass reusing persistent AudioDspState
        val stateChunked = AudioDspState(sr, 1)
        val splitByte = (totalFrames / 2) * 2
        val chunk1 = RealAudioProcessingEngine.processPcm16Buffer(
            pcmBytes = monoFull.copyOfRange(0, splitByte),
            byteCount = splitByte,
            sampleRate = sr,
            channelCount = 1,
            currentTimeMs = 0L,
            totalDurationMs = (totalFrames * 1000L) / sr,
            eqConfig = eq,
            nrConfig = nr,
            effectsConfig = fx,
            duckingConfig = duck,
            dspState = stateChunked
        )
        val midFrames = (totalFrames / 2).toLong()
        val midTimeMs = (midFrames * 1000L) / sr
        val midTimeUs = (midFrames * 1_000_000L) / sr
        val chunk2 = RealAudioProcessingEngine.processPcm16Buffer(
            pcmBytes = monoFull.copyOfRange(splitByte, monoFull.size),
            byteCount = monoFull.size - splitByte,
            sampleRate = sr,
            channelCount = 1,
            currentTimeMs = midTimeMs,
            totalDurationMs = (totalFrames * 1000L) / sr,
            eqConfig = eq,
            nrConfig = nr,
            effectsConfig = fx,
            duckingConfig = duck,
            dspState = stateChunked,
            currentTimeUs = midTimeUs
        )

        val recombined = chunk1 + chunk2
        assertEquals(singleOut.size, recombined.size)
        val sA = RealAudioProcessingEngine.byteArrayToShortArray(singleOut)
        val sB = RealAudioProcessingEngine.byteArrayToShortArray(recombined)
        for (i in sA.indices) {
            assertTrue(
                "Chunk boundary mismatch at sample $i: single=${sA[i]} chunked=${sB[i]}",
                abs(sA[i].toInt() - sB[i].toInt()) <= 1
            )
        }

        // Verify Noise Gate attenuates quiet signal below threshold
        val quiet = sinePcmBytesMono(440.0, sr, frames = 2400, amplitude = 0.002) // ~ -54 dBFS
        val gated = RealAudioProcessingEngine.processPcm16Buffer(
            pcmBytes = quiet,
            byteCount = quiet.size,
            sampleRate = sr,
            channelCount = 1,
            currentTimeMs = 0L,
            totalDurationMs = 50L,
            eqConfig = AudioEqConfig(),
            nrConfig = NoiseReductionConfig(enabled = true, strength = 1.0f, noiseGateThresholdDb = -30f),
            effectsConfig = AudioEffectsConfig(),
            duckingConfig = AudioDuckingConfig()
        )
        assertTrue(peakMonoAbs(gated) < peakMonoAbs(quiet))

        // Verify EQ cut reduces 1kHz tone amplitude
        val tone1k = sinePcmBytesMono(1000.0, sr, frames = 4800, amplitude = 0.4)
        val cutEq = AudioEqConfig("Cut", listOf(AudioEqBand(2, "Mid", 1000f, gainDb = -18f, qFactor = 1.4f, isEnabled = true)))
        val cutOut = RealAudioProcessingEngine.processPcm16Buffer(
            pcmBytes = tone1k,
            byteCount = tone1k.size,
            sampleRate = sr,
            channelCount = 1,
            currentTimeMs = 0L,
            totalDurationMs = 100L,
            eqConfig = cutEq,
            nrConfig = NoiseReductionConfig(),
            effectsConfig = AudioEffectsConfig(),
            duckingConfig = AudioDuckingConfig()
        )
        assertTrue(peakMonoAbs(cutOut.copyOfRange(2400, cutOut.size)) < peakMonoAbs(tone1k) / 2)
    }

    @Test
    fun testA2A3A4TimelineOffsetsAndParallelLanePacking() {
        val c1 = AudioClipItem(id = "vo1", title = "VO 1", uri = "content://a/1", sourceStartMs = 0L, sourceEndMs = 2_000L, timelineStartMs = 3_000L)
        val c2 = AudioClipItem(id = "sfx1", title = "SFX", uri = "content://a/2", sourceStartMs = 500L, sourceEndMs = 1_500L, timelineStartMs = 3_500L) // overlaps c1
        val c3 = AudioClipItem(id = "vo2", title = "VO 2", uri = "content://a/3", sourceStartMs = 0L, sourceEndMs = 1_000L, timelineStartMs = 7_000L) // fits after c1

        val lanes = AudioTimelineCoordinator.buildTimelineAudioLanes(
            listOf(
                ExportAudioPlacement(AudioTrackType.VOICEOVER, c3, 100f, 0f, emptyList()),
                ExportAudioPlacement(AudioTrackType.VOICEOVER, c1, 100f, 0f, emptyList()),
                ExportAudioPlacement(AudioTrackType.SOUND_EFFECT, c2, 80f, -0.5f, emptyList())
            )
        )
        assertEquals(2, lanes.size)
        // Lane 0: Gap(3000) -> vo1 (3000..5000) -> Gap(2000) -> vo2 (7000..8000)
        val lane0 = lanes[0].segments
        assertEquals(4, lane0.size)
        assertEquals(3_000L, (lane0[0] as TimelineAudioLaneEntry.SilenceGap).durationMs)
        assertEquals("vo1", (lane0[1] as TimelineAudioLaneEntry.ClipItem).placement.clip.id)
        assertEquals(2_000L, (lane0[2] as TimelineAudioLaneEntry.SilenceGap).durationMs)
        assertEquals("vo2", (lane0[3] as TimelineAudioLaneEntry.ClipItem).placement.clip.id)

        // Lane 1 (overlapping sfx1): Gap(3500) -> sfx1
        val lane1 = lanes[1].segments
        assertEquals(2, lane1.size)
        assertEquals(3_500L, (lane1[0] as TimelineAudioLaneEntry.SilenceGap).durationMs)
        assertEquals("sfx1", (lane1[1] as TimelineAudioLaneEntry.ClipItem).placement.clip.id)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun testSerpDspAudioProcessorStreamsStereoPannedPcmAcrossMultipleQueues() {
        val proc = SerpDspAudioProcessor(
            initialConfig = SerpDspRuntimeConfig(
                gainPercent = 100f,
                panBalance = 1.0f, // Hard Right
                forceStereoOutput = true
            )
        )
        val configured = proc.configure(
            androidx.media3.common.audio.AudioProcessor.AudioFormat(
                48000,
                1,
                androidx.media3.common.C.ENCODING_PCM_16BIT
            )
        )
        assertEquals(2, configured.channelCount)
        proc.flush()

        val mono = sinePcmBytesMono(440.0, 48000, frames = 1024, amplitude = 0.6)
        val inBuf = ByteBuffer.wrap(mono).order(ByteOrder.LITTLE_ENDIAN)
        proc.queueInput(inBuf)
        val outBuf = proc.output
        val outBytes = ByteArray(outBuf.remaining())
        outBuf.get(outBytes)

        assertTrue("Left should be silent on +1.0 pan", peakChannelAbs(outBytes, 0) < 10)
        assertTrue("Right should be strong on +1.0 pan", peakChannelAbs(outBytes, 1) > 10_000)
    }

    @Test
    fun testVcpAndAutosaveAudioClipPersistenceRoundTrip() {
        val gson = Gson()
        val clip = AudioClipItem(
            id = "ac_99",
            title = "Voice Track.m4a",
            uri = "content://media/external/audio/99",
            sourceStartMs = 1_200L,
            sourceEndMs = 4_800L,
            timelineStartMs = 2_500L,
            volumePercent = 135f,
            panBalance = -0.65f,
            isMuted = false,
            keyframes = listOf(AudioVolumeKeyframe(id = "k1", timeMs = 500L, gainPercent = 80f)),
            fadeInSec = 0.4f,
            fadeOutSec = 0.8f
        )
        val audioCfg = AudioStudioConfig(
            masterVolume = 115f,
            masterLimiterEnabled = true,
            tracks = listOf(
                AudioTrackItem(
                    id = "at_vo",
                    name = "A3 Voiceover",
                    type = AudioTrackType.VOICEOVER,
                    trackGain = 120f,
                    panBalance = 0.1f,
                    isSolo = true,
                    clips = listOf(clip)
                )
            ),
            eq = AudioEqConfig.getPreset("Voice Clarity"),
            noiseReduction = NoiseReductionConfig(enabled = true, strength = 0.7f, noiseGateThresholdDb = -38f),
            effects = AudioEffectsConfig(fadeInSec = 0.3f, reverbAmount = 0.2f, echoFeedback = 0.25f, echoDelayMs = 180L),
            ducking = AudioDuckingConfig(enabled = true, thresholdDb = -25f, reductionDb = -14f)
        )
        val proj = VisionCutProjectData(
            id = "p_aud",
            name = "AudioTest",
            createdTimeMs = 1L,
            lastModifiedMs = 2L,
            videoUri = "content://vid/1",
            videoDurationMs = 10_000L,
            audioStudio = audioCfg
        )
        val restored = gson.fromJson(gson.toJson(proj), VisionCutProjectData::class.java)
        val rClip = restored.audioStudio!!.tracks.first().clips.first()
        assertEquals(2_500L, rClip.timelineStartMs)
        assertEquals(1_200L, rClip.sourceStartMs)
        assertEquals(4_800L, rClip.sourceEndMs)
        assertEquals(-0.65f, rClip.panBalance, 0.001f)
        assertEquals(0.4f, rClip.fadeInSec, 0.001f)
        assertEquals(0.8f, rClip.fadeOutSec, 0.001f)
        assertTrue(restored.audioStudio!!.tracks.first().isSolo)
        assertTrue(restored.audioStudio!!.ducking.enabled)

        // Legacy AudioClipItem without fadeInSec/fadeOutSec deserializes safely with 0f
        val legacyClip = gson.fromJson("""{"id":"old","title":"BGM","sourceStartMs":0,"sourceEndMs":1000}""", AudioClipItem::class.java)
        assertEquals(0f, legacyClip.fadeInSec, 0.001f)
        assertEquals(0f, legacyClip.fadeOutSec, 0.001f)

        val autosave = VideoEditorAutosaveState(projectData = proj, audioStudioJson = gson.toJson(audioCfg))
        val restoredAuto = gson.fromJson(gson.toJson(autosave), VideoEditorAutosaveState::class.java)
        assertTrue(restoredAuto.audioStudioJson.contains("Voice Track.m4a"))
    }

    @Test
    fun testSerpAudioStudioPanelRendersTruthfulLabelsClipInspectorAndCallbacks() {
        val voClip = AudioClipItem(
            id = "vo_sel",
            title = "Narration_Take2.m4a",
            uri = "content://media/audio/55",
            sourceStartMs = 0L,
            sourceEndMs = 4_000L,
            timelineStartMs = 1_500L
        )
        val cfgState = mutableStateOf(
            AudioStudioConfig(
                tracks = listOf(
                    AudioTrackItem(id = "t_a1", name = "A1 Video Audio", type = AudioTrackType.ORIGINAL_VIDEO),
                    AudioTrackItem(id = "t_vo", name = "A3 Voiceover", type = AudioTrackType.VOICEOVER, clips = listOf(voClip))
                )
            )
        )
        var requestedTrackType: AudioTrackType? = null

        composeRule.setContent {
            val currentCfg by remember { cfgState }
            VisionCutTheme {
                SerpAudioStudioPanel(
                    config = currentCfg,
                    currentPlayheadMs = 2_000L,
                    totalDurationMs = 8_000L,
                    waveform = listOf(WaveformSample(0L, -10f, 0.6f, 0.8f)),
                    maxPanelHeight = 520.dp,
                    selectedClipId = "vo_sel",
                    onConfigChange = { cfgState.value = it },
                    onSeek = {},
                    onAddTrack = { requestedTrackType = it },
                    onCancel = {},
                    onApply = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("serp_audio_studio_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("audio_studio_waveform_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("selected_audio_clip_inspector").assertIsDisplayed()
        composeRule.onNodeWithText("Selected Clip: Narration_Take2.m4a").assertIsDisplayed()

        // Mute clip toggle
        composeRule.onNodeWithTag("clip_mute_toggle").performClick()
        assertTrue(cfgState.value.tracks[1].clips[0].isMuted)

        // Add Keyframe @ playhead
        composeRule.onNodeWithTag("clip_add_kf_btn").performScrollTo().performClick()
        assertEquals(1, cfgState.value.tracks[1].clips[0].keyframes.size)
        assertEquals(500L, cfgState.value.tracks[1].clips[0].keyframes[0].timeMs)

        // Add SFX launches track callback
        composeRule.onNodeWithTag("add_sfx_btn").performScrollTo().performClick()
        assertEquals(AudioTrackType.SOUND_EFFECT, requestedTrackType)

        // Truthful Threshold Noise Gate label (no fake AI denoising claim)
        composeRule.onNodeWithTag("audio_tab_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("noise_gate_switch").performScrollTo()
        composeRule.onNodeWithText("Threshold Noise Gate").assertIsDisplayed()

        // Truthful Delay Room Blend + Ducking controls
        composeRule.onNodeWithTag("audio_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ducking_switch").performScrollTo()
        composeRule.onNodeWithText("Auto Music Ducking").assertIsDisplayed()
        composeRule.onNodeWithTag("ducking_switch").performClick()
        assertTrue(cfgState.value.ducking.enabled)
    }
}
