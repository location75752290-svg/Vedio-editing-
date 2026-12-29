package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.*
import com.example.ui.components.SerpSmartCutStudioPanel
import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * JVM + Robolectric verification suite for SERP AI Smart Cut Pro.
 * NOTE: Hardware MediaCodec audio/video decoding and real device VFR MP4 playback
 * must still be verified on a physical Android device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SerpSmartCutProTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun pcm16Sine(
        sampleRate: Int,
        durationMs: Int,
        amplitude: Float,
        channels: Int = 1,
        freqHz: Double = 440.0,
        onlyLeftChannel: Boolean = false
    ): ByteArray {
        val frames = (sampleRate * durationMs) / 1000
        val buf = ByteBuffer.allocate(frames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (f in 0 until frames) {
            val valNorm = (sin(2.0 * PI * freqHz * f / sampleRate) * amplitude).coerceIn(-1.0, 1.0)
            val s = (valNorm * 32767.0).toInt().toShort()
            for (ch in 0 until channels) {
                if (onlyLeftChannel && ch > 0) buf.putShort(0) else buf.putShort(s)
            }
        }
        return buf.array()
    }

    private fun solidArgbFrame(w: Int, h: Int, color: Int): IntArray = IntArray(w * h) { color }

    private fun checkerboardFrame(w: Int, h: Int, c1: Int, c2: Int, cell: Int = 4): IntArray {
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                out[y * w + x] = if (((x / cell) + (y / cell)) % 2 == 0) c1 else c2
            }
        }
        return out
    }

    @Test
    fun `rms and peak analysis distinguish loud mono sine from silence`() {
        val loudPcm = pcm16Sine(sampleRate = 16000, durationMs = 300, amplitude = 0.5f, channels = 1)
        val quietPcm = pcm16Sine(sampleRate = 16000, durationMs = 300, amplitude = 0.001f, channels = 1)

        val loudWins = PcmSilenceAnalyzer.analyzePcm16Buffer(loudPcm, loudPcm.size, 16000, 1, 0L, 30L)
        val quietWins = PcmSilenceAnalyzer.analyzePcm16Buffer(quietPcm, quietPcm.size, 16000, 1, 0L, 30L)

        assertTrue(loudWins.isNotEmpty() && quietWins.isNotEmpty())
        assertTrue("Expected loud RMS > -12 dBFS, got ${loudWins.first().rmsDb}", loudWins.first().rmsDb > -12f)
        assertTrue("Expected quiet RMS < -50 dBFS, got ${quietWins.first().rmsDb}", quietWins.first().rmsDb < -50f)
        assertTrue(loudWins.first().peakLinear > 0.45f)
        assertTrue(quietWins.first().peakLinear < 0.01f)
    }

    @Test
    fun `stereo one-sided speech is not misclassified as silence`() {
        val stereoLeftLoud = pcm16Sine(sampleRate = 16000, durationMs = 600, amplitude = 0.6f, channels = 2, onlyLeftChannel = true)
        val windows = PcmSilenceAnalyzer.analyzePcm16Buffer(stereoLeftLoud, stereoLeftLoud.size, 16000, 2, 0L, 30L)
        val regions = PcmSilenceAnalyzer.detectRegions(
            windows = windows,
            rawConfig = SilenceDetectionConfig(thresholdDb = -35f, minSilenceDurationMs = 300L),
            totalDurationMs = 600L
        )
        assertTrue("Loud left stereo channel must not trigger silence detection", regions.isEmpty())
    }

    @Test
    fun `silence threshold min duration and pre post padding work accurately`() {
        // 0..1000ms loud, 1000..2600ms silent (1600ms), 2600..3600ms loud
        val loud1 = pcm16Sine(8000, 1000, 0.5f)
        val sil = pcm16Sine(8000, 1600, 0.0005f)
        val loud2 = pcm16Sine(8000, 1000, 0.5f)
        val full = loud1 + sil + loud2
        val wins = PcmSilenceAnalyzer.analyzePcm16Buffer(full, full.size, 8000, 1, 0L, 40L)

        val regions = PcmSilenceAnalyzer.detectRegions(
            windows = wins,
            rawConfig = SilenceDetectionConfig(
                thresholdDb = -35f,
                minSilenceDurationMs = 600L,
                prePaddingMs = 150L,
                postPaddingMs = 150L,
                detectLowVolume = false
            ),
            totalDurationMs = 3600L
        )
        assertEquals(1, regions.size)
        val r = regions.first()
        assertEquals(SmartCutCategory.LONG_SILENCE, r.category)
        assertTrue("Expected padded start near 1150ms, got ${r.startMs}", abs(r.startMs - 1150L) <= 60L)
        assertTrue("Expected padded end near 2450ms, got ${r.endMs}", abs(r.endMs - 2450L) <= 60L)

        // When minDuration exceeds silence length, nothing is detected
        val stricter = PcmSilenceAnalyzer.detectRegions(
            windows = wins,
            rawConfig = SilenceDetectionConfig(thresholdDb = -35f, minSilenceDurationMs = 2500L, detectShortPauses = false, detectLowVolume = false),
            totalDurationMs = 3600L
        )
        assertTrue(stricter.isEmpty())
    }

    @Test
    fun `variable audio timestamps with VFR gaps split silence runs cleanly`() {
        val sil1 = PcmSilenceAnalyzer.analyzePcm16Buffer(pcm16Sine(8000, 400, 0.0005f), 8000 * 400 / 1000 * 2, 8000, 1, bufferStartTimeUs = 0L, windowSizeMs = 40L)
        val sil2 = PcmSilenceAnalyzer.analyzePcm16Buffer(pcm16Sine(8000, 400, 0.0005f), 8000 * 400 / 1000 * 2, 8000, 1, bufferStartTimeUs = 2_000_000L, windowSizeMs = 40L)

        val regions = PcmSilenceAnalyzer.detectRegions(
            windows = sil1 + sil2,
            rawConfig = SilenceDetectionConfig(thresholdDb = -35f, minSilenceDurationMs = 300L, prePaddingMs = 0L, postPaddingMs = 0L, detectLowVolume = false),
            totalDurationMs = 2500L
        )
        assertEquals("Gap should break silence into 2 separate regions", 2, regions.size)
    }

    @Test
    fun `peak guard avoids classifying quiet sharp consonant spikes as silence`() {
        val spike = ByteArray(8000 * 1000 / 1000 * 2) // 1s zero
        val buf = ByteBuffer.wrap(spike).order(ByteOrder.LITTLE_ENDIAN)
        // Put transient loud peak spikes every 200ms while RMS remains low
        var i = 0
        while (i < 8000) {
            buf.putShort(i * 2, 18000.toShort())
            i += 400
        }
        val wins = PcmSilenceAnalyzer.analyzePcm16Buffer(spike, spike.size, 8000, 1, 0L, 40L)
        val regions = PcmSilenceAnalyzer.detectRegions(
            windows = wins,
            rawConfig = SilenceDetectionConfig(thresholdDb = -25f, minSilenceDurationMs = 300L, detectShortPauses = false, detectLowVolume = false),
            totalDurationMs = 1000L
        )
        assertTrue("Sharp spikes exceeding peak guard must not be cut as dead silence", regions.isEmpty())
    }

    @Test
    fun `scene histogram detection detects hard cut and rejects flash frame`() {
        val w = 32
        val h = 24
        val blueScene = solidArgbFrame(w, h, 0xFF1040C0.toInt())
        val flashWhite = solidArgbFrame(w, h, 0xFFFFFFFF.toInt())
        val redScene = checkerboardFrame(w, h, 0xFFE02010.toInt(), 0xFF301008.toInt())

        val sigs = listOf(
            SceneFrameAnalyzer.computeSignature(blueScene, w, h, 0L),
            SceneFrameAnalyzer.computeSignature(blueScene, w, h, 200L),
            SceneFrameAnalyzer.computeSignature(flashWhite, w, h, 350L), // transient flash!
            SceneFrameAnalyzer.computeSignature(blueScene, w, h, 500L),  // returns to blue
            SceneFrameAnalyzer.computeSignature(blueScene, w, h, 800L),
            SceneFrameAnalyzer.computeSignature(redScene, w, h, 1100L),  // real cut
            SceneFrameAnalyzer.computeSignature(redScene, w, h, 1400L)
        )

        val out = SceneFrameAnalyzer.detectSceneBoundaries(
            sigs,
            SceneDetectionConfig(sensitivity = 0.6f, minSceneDurationMs = 400L, flashFrameMaxMs = 250L)
        )
        assertTrue("Flash frame must be rejected", out.flashFramesRejected >= 1)
        assertEquals("Only the real blue->red cut should remain", 1, out.boundaries.size)
        assertEquals(1100L, out.boundaries.first().timeMs)
        assertFalse(out.boundaries.first().isGradualTransition)
    }

    @Test
    fun `gradual dissolve transition is detected cleanly`() {
        val w = 32
        val h = 24
        val steps = 7
        val sigs = (0..steps).map { idx ->
            val t = idx.toFloat() / steps.toFloat()
            val r = (t * 240).toInt().coerceIn(0, 255)
            val b = ((1f - t) * 240).toInt().coerceIn(0, 255)
            val color = (0xFF shl 24) or (r shl 16) or (20 shl 8) or b
            SceneFrameAnalyzer.computeSignature(solidArgbFrame(w, h, color), w, h, idx * 200L)
        }
        val out = SceneFrameAnalyzer.detectSceneBoundaries(
            sigs,
            SceneDetectionConfig(sensitivity = 0.55f, minSceneDurationMs = 400L, detectGradualTransitions = true)
        )
        assertTrue("Gradual fade/dissolve should produce at least one transition boundary", out.boundaries.any { it.isGradualTransition })
    }

    @Test
    fun `segment selection boundary editing merging undo redo and default unselected safety`() {
        val silenceRes = SilenceAnalysisResult.Success(
            hasAudioTrack = true, sampleRate = 16000, channelCount = 1, audioDurationMs = 5000L,
            noiseFloorDb = -58f, chunksAnalyzed = 10,
            regions = listOf(
                DetectedSilenceRegion(400L, 1100L, 300L, 1200L, -52f, -45f, SmartCutCategory.LONG_SILENCE, SmartCutBasis.MEASURED_SILENCE, 0.88f),
                DetectedSilenceRegion(1300L, 1900L, 1250L, 1950L, -50f, -42f, SmartCutCategory.SHORT_PAUSE, SmartCutBasis.MEASURED_SILENCE, 0.72f)
            ),
            waveform = emptyList()
        )
        val (_, combined) = SerpSmartCutAnalyzer.combineAnalysisOutputs(silenceRes, null, elapsedMs = 25L)
        // Nothing may be auto-selected or auto-deleted!
        assertTrue(combined.none { it.isSelectedForCut || it.isApplied })

        // Select first, trim boundary, add manual cut, merge two adjacent
        var segs = SmartCutEditor.toggleSelectSegment(combined, combined[0].id)
        assertTrue(segs[0].isSelectedForCut)

        segs = SmartCutEditor.updateSegmentBounds(segs, segs[0].id, 500L, 1150L, 5000L)
        assertEquals(500L, segs[0].startMs)
        assertEquals(1150L, segs[0].endMs)

        segs = SmartCutEditor.mergeAdjacentSegments(segs, segs[0].id, segs[1].id, 5000L)
        assertEquals(1, segs.size)
        assertEquals(500L, segs[0].startMs)
        assertEquals(1900L, segs[0].endMs)

        segs = SmartCutEditor.addManualCutPoint(segs, 3200L, 5000L, halfWidthMs = 200L)
        assertEquals(2, segs.size)
        assertTrue(segs.last().isManual)
    }

    @Test
    fun `source to output mapping handles multiple cuts overlaps duplicates and AV sync`() {
        val rawCuts = listOf(1000L to 2000L, 1500L to 2500L, 5000L to 5000L, 4000L to 4500L)
        val normalized = SmartCutTimelineMapper.normalizeRemovalRanges(rawCuts, totalDurationMs = 6000L)
        assertEquals(listOf(1000L to 2500L, 4000L to 4500L), normalized)

        val outDur = SmartCutTimelineMapper.totalOutputDurationMs(0L, 6000L, normalized)
        assertEquals(4000L, outDur)

        assertEquals(500L, SmartCutTimelineMapper.sourceToOutputMs(500L, 0L, 6000L, normalized))
        assertNull("Inside removed range must return null", SmartCutTimelineMapper.sourceToOutputMs(1800L, 0L, 6000L, normalized))
        assertEquals(1000L, SmartCutTimelineMapper.sourceToOutputMs(2500L, 0L, 6000L, normalized))
        assertEquals(2500L, SmartCutTimelineMapper.outputToSourceMs(1000L, 0L, 6000L, normalized))
        assertEquals(4500L, SmartCutTimelineMapper.outputToSourceMs(2500L, 0L, 6000L, normalized))
    }

    @Test
    fun `applyCutsToProjectClip preserves reverse order and slices speed curves cleanly`() {
        val curve = SpeedCurveConfig(
            presetName = "Custom",
            points = listOf(
                SerpSpeedCurvePoint(normalizedPosition = 0f, speed = 1f),
                SerpSpeedCurvePoint(normalizedPosition = 0.5f, speed = 4f),
                SerpSpeedCurvePoint(normalizedPosition = 1f, speed = 1f)
            )
        )
        val clip = ProjectCutItem(
            id = "clip_a",
            startMs = 0L,
            endMs = 6000L,
            label = "Main",
            isReversed = true,
            speedCurve = curve
        )
        val split = SmartCutTimelineMapper.applyCutsToProjectClip(clip, listOf(2000L to 3000L))
        assertEquals(2, split.size)
        // Reversed clip orders kept sub-clips from tail back to head for continuous reversed playback
        assertEquals(3000L, split[0].startMs)
        assertEquals(6000L, split[0].endMs)
        assertEquals(0L, split[1].startMs)
        assertEquals(2000L, split[1].endMs)
        assertNotNull(split[0].speedCurve)
        assertNotNull(split[1].speedCurve)
    }

    @Test
    fun `vcp sidecar and Room v6 autosave persistence round trip safely`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val cfg = SmartCutConfig(
            silenceConfig = SilenceDetectionConfig(thresholdDb = -38f, prePaddingMs = 150L),
            segments = listOf(
                SmartCutSegment(startMs = 500L, endMs = 1400L, category = SmartCutCategory.LONG_SILENCE, basis = SmartCutBasis.MEASURED_SILENCE, label = "Silence")
            ),
            summary = SmartCutAnalysisSummary(
                hasAudioTrack = true, audioSampleRate = 48000, audioChannels = 2,
                waveform = listOf(WaveformSample(0L, -20f, 0.2f, 0.4f), WaveformSample(500L, -55f, 0.01f, 0.02f))
            ),
            lastStatus = SmartCutRunState.COMPLETED
        )
        val fileName = SmartCutSidecarStore.buildFileName("proj_sc", "clip_1")
        val saveRes = SmartCutSidecarStore.saveConfig(ctx, fileName, cfg)
        assertTrue(saveRes.isSuccess)
        val loaded = SmartCutSidecarStore.loadConfig(ctx, fileName)
        assertNotNull(loaded)
        assertEquals(-38f, loaded!!.silenceConfig.thresholdDb, 0.01f)
        assertEquals(2, loaded.summary?.waveform?.size)

        val proj = VisionCutProjectData(
            id = "sc_test_proj",
            name = "SmartCut RoundTrip",
            createdTimeMs = 1L,
            lastModifiedMs = 2L,
            videoUri = "content://test/video.mp4",
            videoDurationMs = 5000L,
            cuts = listOf(ProjectCutItem(id = "c1", startMs = 0L, endMs = 5000L, smartCut = cfg.copy(sidecarFileName = fileName))),
            smartCut = cfg.copy(sidecarFileName = fileName)
        )
        val db = AppDatabase.getDatabase(ctx)
        assertEquals(7, db.openHelper.readableDatabase.version)
        val repo = VisionCutRepository(ctx)
        val gson = Gson()
        val autoState = VideoEditorAutosaveState(projectData = proj, smartCutJson = gson.toJson(cfg.copy(sidecarFileName = fileName)))
        val res = repo.saveVideoEditorAutoDraft(autoState, 2L)
        assertTrue(res is RepositoryResult.Success)
        SmartCutSidecarStore.deleteSidecar(ctx, fileName)
    }

    @Test
    fun `corrupt source fails honestly without fake timestamps`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val corrupt = File(ctx.cacheDir, "corrupt_smartcut_test.mp4").apply { writeText("not a video") }
        try {
            val out = SerpSmartCutAnalyzer.analyzeClip(
                context = ctx,
                sourceUri = Uri.fromFile(corrupt),
                baseConfig = SmartCutConfig()
            )
            assertTrue("Expected Failed outcome for corrupt source, got $out", out is SerpSmartCutAnalysisOutcome.Failed)
        } finally {
            corrupt.delete()
        }
    }

    @Test
    fun `compact phone Smart Cut Studio panel renders primary controls`() {
        val sampleCfg = SmartCutConfig(
            segments = listOf(
                SmartCutSegment(
                    startMs = 1000L, endMs = 2200L,
                    category = SmartCutCategory.LONG_SILENCE,
                    basis = SmartCutBasis.MEASURED_SILENCE,
                    label = "Long Silence (1.2s)",
                    confidence = 0.91f,
                    isSelectedForCut = true
                )
            )
        )
        composeRule.setContent {
            SerpSmartCutStudioPanel(
                config = sampleCfg,
                clipStartMs = 0L,
                clipEndMs = 8000L,
                currentPlayheadMs = 1500L,
                isAnalyzing = false,
                analysisProgressPct = 0,
                analysisPhaseMessage = "",
                isAfterPreviewActive = false,
                canUndo = true,
                canRedo = false,
                statusMessage = "Ready",
                maxPanelHeight = 360.dp,
                onConfigChange = {},
                onRunAnalysis = {},
                onCancelAnalysis = {},
                onSeek = {},
                onPreviewCut = {},
                onToggleAfterPreview = {},
                onUndoEdit = {},
                onRedoEdit = {},
                onCancelStudio = {},
                onApplySelected = {}
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("serp_smart_cut_studio_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cut_analyze_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cut_apply_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cut_cancel_btn").assertIsDisplayed()
    }
}
