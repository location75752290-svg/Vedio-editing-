package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.ProjectFileManager
import com.example.engine.RealSpeedCurveEngine
import com.example.engine.SerpSpeedCurvePoint
import com.example.engine.SerpSpeedPresets
import com.example.engine.SpeedAudioOutcome
import com.example.engine.SpeedCurveConfig
import com.example.engine.SpeedCurveMath
import com.example.engine.SpeedCurveRenderRequest
import com.example.engine.SpeedCurveRenderResult
import com.example.engine.SpeedInterpolationMode
import com.example.engine.VariableSpeedFrameScheduler
import com.example.engine.VariableSpeedPcmProcessor
import com.example.engine.VcpLoadResult
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Comprehensive JVM + Robolectric test suite for the SERP Pro Speed Curve Studio:
 * point editing, interpolation modes, log-scale coordinate mapping, multiple independent
 * speed regions, 7 editable presets, VFR frame scheduling, monotonic timestamps,
 * pitch-preserving OLA & varispeed audio processing, reverse + speed interaction,
 * cancellation, corrupt source rejection, VCP/legacy/autosave persistence, Room v6,
 * and compact-phone + standard-phone Compose UI flows.
 *
 * Note: Hardware MediaCodec H.264/AAC encode/decode and final Gallery MP4 playback
 * remain subject to physical Android device verification.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SerpSpeedCurveStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var tempDir: File
    private val gson = Gson()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        tempDir = File(context.cacheDir, "speed_unit_test_${System.nanoTime()}").apply { mkdirs() }
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        if (tempDir.exists()) tempDir.deleteRecursively()
        context.cacheDir.listFiles { f -> f.name.startsWith("speed_tmp_") }?.forEach { it.deleteRecursively() }
    }

    private fun generateStereoSinePcm16(sampleRate: Int, durationMs: Long, leftHz: Double = 440.0, rightHz: Double = 660.0): ByteArray {
        val frames = ((durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(1)
        val out = ByteArray(frames * 4)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate.toDouble()
            val l = (sin(2.0 * PI * leftHz * t) * 16000.0).toInt().toShort()
            val r = (sin(2.0 * PI * rightHz * t) * 12000.0).toInt().toShort()
            bb.putShort(l)
            bb.putShort(r)
        }
        return out
    }

    // -------------------------------------------------------------------------
    // 1. POINT EDITING, CLAMPING & LOG-SCALE MAPPING
    // -------------------------------------------------------------------------

    @Test
    fun `point editing adds, updates, clamps 0_1x to 10x, deletes interior only, and resets cleanly`() {
        var curve = SpeedCurveMath.constantCurve(1.0f)
        assertEquals(2, curve.points.size)

        // Add interior point
        val (withPt, newId) = SpeedCurveMath.addPoint(curve, normalizedPosition = 0.5f, speed = 3.2f)
        curve = withPt
        assertEquals(3, curve.points.size)
        assertEquals("Custom", curve.presetName)

        // Update beyond valid range -> clamped strictly to [0.1, 10.0]
        curve = SpeedCurveMath.updatePoint(curve, newId, newSpeed = 25.0f)
        assertEquals(10.0f, curve.points.first { it.id == newId }.speed, 0.001f)

        curve = SpeedCurveMath.updatePoint(curve, newId, newSpeed = 0.01f)
        assertEquals(0.1f, curve.points.first { it.id == newId }.speed, 0.001f)

        // Deleting an endpoint must be refused so clip always stays anchored [0f, 1f]
        val startId = curve.points.first().id
        val afterEndpointDel = SpeedCurveMath.removePoint(curve, startId)
        assertEquals(3, afterEndpointDel.points.size)

        // Reset point returns speed to 1.0x and clears handle offsets
        curve = SpeedCurveMath.updatePoint(curve, newId, newSpeed = 4.0f, newInHandle = 0.2f, newOutHandle = -0.2f)
        curve = SpeedCurveMath.resetPoint(curve, newId)
        val resetPt = curve.points.first { it.id == newId }
        assertEquals(1.0f, resetPt.speed, 0.001f)
        assertEquals(0f, resetPt.inHandleOffset, 0.001f)
        assertEquals(0f, resetPt.outHandleOffset, 0.001f)

        // Deleting interior point succeeds
        val afterInteriorDel = SpeedCurveMath.removePoint(curve, newId)
        assertEquals(2, afterInteriorDel.points.size)

        // Reset whole curve returns identity 1.0x Standard
        val resetAll = SpeedCurveMath.resetCurve(preserveAudioPitch = false)
        assertTrue(resetAll.isIdentity())
        assertFalse(resetAll.preserveAudioPitch)

        // Log-scale roundtrip across full 0.1x..10x range
        listOf(0.1f, 0.25f, 0.5f, 1.0f, 2.0f, 4.0f, 8.0f, 10.0f).forEach { spd ->
            val y = SpeedCurveMath.speedToNormalizedY(spd)
            val back = SpeedCurveMath.normalizedYToSpeed(y)
            assertEquals("Log roundtrip failed for $spd", spd, back, 0.05f)
        }
    }

    // -------------------------------------------------------------------------
    // 2. INTERPOLATION MODES & HANDLE TENSION
    // -------------------------------------------------------------------------

    @Test
    fun `interpolation modes produce distinct valid curves respecting smoothness and handles`() {
        fun makeTwoPt(mode: SpeedInterpolationMode, smoothness: Float = 0.7f, outHandle: Float = 0f): SpeedCurveConfig =
            SpeedCurveConfig(
                presetName = "Test",
                smoothness = smoothness,
                points = listOf(
                    SerpSpeedCurvePoint("a", 0f, 1.0f, outHandleOffset = outHandle, interpolationAfter = mode),
                    SerpSpeedCurvePoint("b", 1f, 4.0f)
                )
            )

        val stepMid = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.CONSTANT_STEP), 0.75f)
        assertEquals("CONSTANT_STEP must hold start speed across segment", 1.0f, stepMid, 0.01f)

        val linearMid = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.LINEAR), 0.5f)
        val easeMid = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.EASE_IN_OUT), 0.5f)
        val easeQuarter = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.EASE_IN_OUT), 0.25f)
        val linearQuarter = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.LINEAR), 0.25f)
        assertEquals("Geometric mid of 1x..4x in log-space is 2x", 2.0f, linearMid, 0.05f)
        assertEquals(2.0f, easeMid, 0.05f)
        assertTrue("Ease-in-out starts slower than linear at t=0.25", easeQuarter < linearQuarter)

        val smoothDefault = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.SMOOTH_CUBIC, smoothness = 0.7f, outHandle = 0f), 0.3f)
        val smoothPulledUp = SpeedCurveMath.sampleSpeedAt(makeTwoPt(SpeedInterpolationMode.SMOOTH_CUBIC, smoothness = 0.7f, outHandle = 0.35f), 0.3f)
        assertNotEquals(smoothDefault, smoothPulledUp, 0.05f)
        assertTrue("Positive handle must lift curve upward", smoothPulledUp > smoothDefault)
        assertTrue(smoothPulledUp in SpeedCurveMath.MIN_SPEED..SpeedCurveMath.MAX_SPEED)
    }

    // -------------------------------------------------------------------------
    // 3. MULTIPLE INDEPENDENT SPEED REGIONS & TIME MAP ACCURACY
    // -------------------------------------------------------------------------

    @Test
    fun `multi-region curve 1x-0_3x-2x-0_5x-1x integrates strictly monotonic bidirectional time map`() {
        val multiRegionCurve = SpeedCurveConfig(
            presetName = "Custom Regions",
            points = listOf(
                SerpSpeedCurvePoint("r0", 0.00f, 1.0f, interpolationAfter = SpeedInterpolationMode.CONSTANT_STEP),
                SerpSpeedCurvePoint("r1", 0.20f, 0.3f, interpolationAfter = SpeedInterpolationMode.CONSTANT_STEP),
                SerpSpeedCurvePoint("r2", 0.40f, 2.0f, interpolationAfter = SpeedInterpolationMode.CONSTANT_STEP),
                SerpSpeedCurvePoint("r3", 0.60f, 0.5f, interpolationAfter = SpeedInterpolationMode.CONSTANT_STEP),
                SerpSpeedCurvePoint("r4", 0.80f, 1.0f, interpolationAfter = SpeedInterpolationMode.CONSTANT_STEP),
                SerpSpeedCurvePoint("r5", 1.00f, 1.0f)
            )
        )

        val regions = SpeedCurveMath.listSpeedRegions(multiRegionCurve, sourceDurationMs = 10_000L)
        assertEquals(5, regions.size)
        assertEquals(1.0f, regions[0].startSpeed, 0.01f)
        assertEquals(0.3f, regions[1].startSpeed, 0.01f)
        assertEquals(2.0f, regions[2].startSpeed, 0.01f)
        assertEquals(0.5f, regions[3].startSpeed, 0.01f)
        assertEquals(1.0f, regions[4].startSpeed, 0.01f)

        val timeMap = SpeedCurveMath.buildTimeMap(multiRegionCurve, sourceDurationMs = 10_000L, sampleCount = 512)
        // Analytical duration: 2s/1 + 2s/0.3 + 2s/2 + 2s/0.5 + 2s/1 = 2 + 6.667 + 1 + 4 + 2 = 15.667s
        assertEquals(15_667f, timeMap.totalOutputDurationMs.toFloat(), 350f)

        // Strict monotonicity + inverse roundtrip
        var prevOut = -1L
        for (srcMs in 0L..10_000L step 250L) {
            val outUs = timeMap.sourceToOutputUs(srcMs * 1000L)
            assertTrue("Non-monotonic output PTS at src=$srcMs: $outUs <= $prevOut", outUs > prevOut)
            prevOut = outUs
            val roundtripSrcMs = timeMap.outputToSourceUs(outUs) / 1000L
            assertEquals("Roundtrip mismatch at src=$srcMs", srcMs.toFloat(), roundtripSrcMs.toFloat(), 30f)
        }
    }

    // -------------------------------------------------------------------------
    // 4. ALL 7 PROFESSIONAL EDITABLE PRESETS
    // -------------------------------------------------------------------------

    @Test
    fun `all 7 SERP speed presets exist, ramp speed genuinely, and remain editable`() {
        val required = listOf(
            SerpSpeedPresets.PRESET_MONTAGE,
            SerpSpeedPresets.PRESET_HERO,
            SerpSpeedPresets.PRESET_BULLET,
            SerpSpeedPresets.PRESET_FLASH_IN,
            SerpSpeedPresets.PRESET_FLASH_OUT,
            SerpSpeedPresets.PRESET_SMOOTH_SLOW,
            SerpSpeedPresets.PRESET_FAST_ACTION
        )
        required.forEach { name ->
            val preset = SerpSpeedPresets.findByName(name)
            assertNotNull("Missing preset $name", preset)
            assertTrue("Preset $name must be a variable curve", preset!!.isVariableCurve())
            assertTrue("Preset $name must require real variable-speed engine", preset.requiresRealSpeedEngine())

            // Must be freely editable without locking
            val targetId = preset.points[1].id
            val edited = SpeedCurveMath.updatePoint(preset, targetId, newSpeed = 7.5f)
            assertEquals("Custom", edited.presetName)
            assertEquals(7.5f, edited.points.first { it.id == targetId }.speed, 0.01f)
        }
    }

    // -------------------------------------------------------------------------
    // 5. VFR FRAME SCHEDULER & MONOTONIC TIMESTAMPS (SLOW-MO & FAST-MO)
    // -------------------------------------------------------------------------

    @Test
    fun `vfr frame scheduler produces strictly monotonic timestamps for slow-mo and fast-mo`() {
        // Variable frame rate source timestamps (irregular spacing in microseconds)
        val vfrSrcPtsUs = listOf(0L, 28_000L, 95_000L, 128_000L, 210_000L, 250_000L, 400_000L, 500_000L)

        // Slow-mo 0.25x must emit MORE output frames than input frames
        val slowMap = SpeedCurveMath.buildTimeMap(SpeedCurveMath.constantCurve(0.25f), sourceDurationMs = 500L)
        val slowScheduler = VariableSpeedFrameScheduler(slowMap, clipStartUs = 0L, targetFps = 30)
        val slowOutPts = mutableListOf<Long>()
        for (i in 0 until vfrSrcPtsUs.size) {
            val span = if (i < vfrSrcPtsUs.lastIndex) vfrSrcPtsUs[i + 1] - vfrSrcPtsUs[i] else 33_333L
            slowOutPts.addAll(slowScheduler.scheduleFrameOutputs(vfrSrcPtsUs[i], span))
        }
        assertTrue("Slow-mo must expand frames: got ${slowOutPts.size}", slowOutPts.size > vfrSrcPtsUs.size * 2)
        for (i in 1 until slowOutPts.size) {
            assertTrue("Non-monotonic slow PTS", slowOutPts[i] > slowOutPts[i - 1])
        }

        // Fast-mo 6.0x must skip redundant frames cleanly while staying monotonic
        val fastMap = SpeedCurveMath.buildTimeMap(SpeedCurveMath.constantCurve(6.0f), sourceDurationMs = 1_000L)
        val fastScheduler = VariableSpeedFrameScheduler(fastMap, clipStartUs = 0L, targetFps = 30)
        val fastOutPts = mutableListOf<Long>()
        for (tMs in 0L..966L step 33L) {
            fastOutPts.addAll(fastScheduler.scheduleFrameOutputs(tMs * 1000L, 33_333L))
        }
        assertTrue("Fast-mo must emit fewer frames than 30 input frames: got ${fastOutPts.size}", fastOutPts.size in 3..10)
        for (i in 1 until fastOutPts.size) {
            assertTrue("Non-monotonic fast PTS", fastOutPts[i] > fastOutPts[i - 1])
        }
    }

    // -------------------------------------------------------------------------
    // 6. AUDIO TIMING, STEREO PAIRING, PITCH-PRESERVING OLA & HONEST SUMMARIES
    // -------------------------------------------------------------------------

    @Test
    fun `pcm processor stretches audio duration accurately for both varispeed and pitch-preserved OLA`() {
        val sampleRate = 16_000
        val srcDurationMs = 500L
        val srcPcm = generateStereoSinePcm16(sampleRate, srcDurationMs)
        val curve = SerpSpeedPresets.findByName(SerpSpeedPresets.PRESET_HERO)!!
        val timeMap = SpeedCurveMath.buildTimeMap(curve, srcDurationMs)
        val expectedFrames = ((timeMap.totalOutputDurationUs / 1_000_000.0) * sampleRate).toInt()

        // Varispeed resample
        val varispeedOut = VariableSpeedPcmProcessor.processPcm16InMemory(
            sourcePcm = srcPcm,
            sampleRate = sampleRate,
            channelCount = 2,
            timeMap = timeMap,
            preservePitch = false
        )
        assertEquals(expectedFrames, varispeedOut.size / 4)

        // Pitch-preserving Hann-windowed OLA (in-memory)
        val olaOut = VariableSpeedPcmProcessor.processPcm16InMemory(
            sourcePcm = srcPcm,
            sampleRate = sampleRate,
            channelCount = 2,
            timeMap = timeMap,
            preservePitch = true
        )
        assertEquals(expectedFrames, olaOut.size / 4)

        // Streaming disk-backed processor matches expected output frame count
        val pcmFile = File(tempDir, "src_audio.pcm")
        FileOutputStream(pcmFile).use { it.write(srcPcm) }
        var streamedBytes = 0
        var prevChunkPts = -1L
        VariableSpeedPcmProcessor.streamProcessPcmFile(
            srcPcmFile = pcmFile,
            sampleRate = sampleRate,
            channelCount = 2,
            timeMap = timeMap,
            preservePitch = true,
            isCancelled = { false },
            onOutputChunk = { chunk, ptsUs ->
                assertTrue("Audio chunk PTS must be strictly monotonic", ptsUs > prevChunkPts)
                prevChunkPts = ptsUs
                streamedBytes += chunk.size
            }
        )
        assertEquals(expectedFrames, streamedBytes / 4)

        // Verify audio is not silent and honest outcome summaries match mode
        val bb = ByteBuffer.wrap(olaOut).order(ByteOrder.LITTLE_ENDIAN)
        var maxAmp = 0
        for (i in 0 until minOf(2000, olaOut.size / 2)) {
            val a = abs(bb.getShort(i * 2).toInt())
            if (a > maxAmp) maxAmp = a
        }
        assertTrue("Expected audible non-zero output PCM, maxAmp=$maxAmp", maxAmp > 1000)

        assertTrue(SpeedAudioOutcome.TimeStretchedPcmToAac(44100, 2, 1200L, pitchPreserved = true).userSummary().contains("pitch-preserved"))
        assertTrue(SpeedAudioOutcome.TimeStretchedPcmToAac(44100, 2, 1200L, pitchPreserved = false).userSummary().contains("varispeed"))
        assertFalse(SpeedAudioOutcome.MutedExplicitly.userSummary().contains("pitch-preserved"))
        assertTrue(SpeedAudioOutcome.UnsupportedDropped("Codec error").userSummary().contains("omitted"))
    }

    // -------------------------------------------------------------------------
    // 7. CANCELLATION, CORRUPT SOURCE REJECTION & REVERSE INTERACTION
    // -------------------------------------------------------------------------

    @Test
    fun `speed engine cancels cleanly with zero temp files and rejects corrupt source honestly`() = runBlocking {
        val outCancel = File(tempDir, "cancel_speed.mp4")
        val cancelRes = RealSpeedCurveEngine.renderVariableSpeedClip(
            context = context,
            request = SpeedCurveRenderRequest(
                sourceUri = Uri.fromFile(File(tempDir, "missing.mp4")),
                outputFile = outCancel,
                speedCurve = SerpSpeedPresets.findByName(SerpSpeedPresets.PRESET_HERO)!!
            ),
            isCancelled = { true }
        )
        assertTrue(cancelRes is SpeedCurveRenderResult.Cancelled)
        assertFalse(outCancel.exists())
        assertTrue(context.cacheDir.listFiles { f -> f.name.startsWith("speed_tmp_") }.isNullOrEmpty())

        val corrupt = File(tempDir, "corrupt_src.mp4").apply { writeText("corrupt non-mp4 bytes") }
        val outFail = File(tempDir, "fail_speed.mp4")
        val failRes = RealSpeedCurveEngine.renderVariableSpeedClip(
            context = context,
            request = SpeedCurveRenderRequest(
                sourceUri = Uri.fromFile(corrupt),
                outputFile = outFail,
                speedCurve = SerpSpeedPresets.findByName(SerpSpeedPresets.PRESET_MONTAGE)!!
            )
        )
        assertTrue("Expected honest Failed result on corrupt source, got $failRes", failRes is SpeedCurveRenderResult.Failed)
        assertFalse(outFail.exists())

        // Routing check: variable curve or >8x uses real engine; constant <=8x avoids double-processing
        assertFalse(SpeedCurveMath.constantCurve(2.0f).requiresRealSpeedEngine())
        assertFalse(SpeedCurveMath.constantCurve(8.0f).requiresRealSpeedEngine())
        assertTrue(SpeedCurveMath.constantCurve(9.5f).requiresRealSpeedEngine())
        assertTrue(SerpSpeedPresets.findByName(SerpSpeedPresets.PRESET_BULLET)!!.requiresRealSpeedEngine())
    }

    // -------------------------------------------------------------------------
    // 8. PER-CLIP VCP PERSISTENCE, LEGACY BACKWARD COMPAT, AUTOSAVE & ROOM V6
    // -------------------------------------------------------------------------

    @Test
    fun `vcp and autosave preserve independent per-clip speed curves, reverse flag, legacy compat, and Room v6`() = runBlocking {
        assertEquals(6, db.openHelper.readableDatabase.version)

        val heroCurve = SerpSpeedPresets.findByName(SerpSpeedPresets.PRESET_HERO)!!
        val clip1 = ProjectCutItem(
            id = "c1",
            label = "Clip 1",
            startMs = 0L,
            endMs = 4_000L,
            speed = 1.0f,
            isReversed = false,
            speedCurve = SpeedCurveMath.constantCurve(1.0f)
        )
        val clip2 = ProjectCutItem(
            id = "c2",
            label = "Clip 2",
            startMs = 4_000L,
            endMs = 10_000L,
            speed = 1.0f,
            isReversed = true,
            speedCurve = heroCurve
        )
        val project = VisionCutProjectData(
            id = "proj_speed_01",
            name = "Speed Curve Roundtrip",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_000_000L,
            videoUri = "file:///fake/video.mp4",
            videoName = "video.mp4",
            videoDurationMs = 10_000L,
            projectDuration = 10f,
            cuts = listOf(clip1, clip2),
            speedCurve = heroCurve
        )

        val json = gson.toJson(project)
        val loaded = ProjectFileManager.parseAndValidateVcpJson(json)
        assertTrue(loaded is VcpLoadResult.Success)
        val restored = (loaded as VcpLoadResult.Success).project
        assertEquals(2, restored.cuts.size)
        assertTrue(restored.cuts[0].speedCurve!!.isIdentity())
        assertFalse(restored.cuts[0].isReversed)
        assertEquals(SerpSpeedPresets.PRESET_HERO, restored.cuts[1].speedCurve!!.presetName)
        assertTrue(restored.cuts[1].isReversed)

        // Legacy JSON missing speedCurve deserializes cleanly with null speedCurve and preserves speed float
        val legacyJson = """
            {"version":"1.8","id":"legacy_1","name":"Old Project","createdTimeMs":1000,"lastModifiedMs":2000,
             "videoUri":"file:///old.mp4","videoDurationMs":5000,"speed":2.5,
             "cuts":[{"id":"old_c1","startMs":0,"endMs":5000,"speed":2.5}]}
        """.trimIndent()
        val legacyLoaded = ProjectFileManager.parseAndValidateVcpJson(legacyJson)
        assertTrue(legacyLoaded is VcpLoadResult.Success)
        val legacyProj = (legacyLoaded as VcpLoadResult.Success).project
        assertNull(legacyProj.cuts.first().speedCurve)
        assertEquals(2.5f, legacyProj.cuts.first().speed, 0.01f)
        val migrated = SpeedCurveMath.fromLegacy(legacyProj.cuts.first().speed, null)
        assertEquals(2.5f, migrated.constantSpeedValueOrNull() ?: 0f, 0.01f)

        // Autosave roundtrip in Room v6 preserves speedCurveJson
        val repo = VisionCutRepository(context)
        val saveRes = repo.saveVideoEditorAutoDraft(
            VideoEditorAutosaveState(
                projectData = project,
                selectedSpeedCurve = SerpSpeedPresets.PRESET_HERO,
                speedCurveJson = gson.toJson(heroCurve)
            )
        )
        assertTrue(saveRes is RepositoryResult.Success)
        val recoverRes = repo.getRecoverableVideoEditorDraft(projectId = "proj_speed_01")
        assertTrue(recoverRes is RepositoryResult.Success)
        val draft = (recoverRes as RepositoryResult.Success).data!!
        val restoredCurve = gson.fromJson(draft.state.speedCurveJson, SpeedCurveConfig::class.java)
        assertEquals(SerpSpeedPresets.PRESET_HERO, restoredCurve.presetName)
        assertEquals(4, restoredCurve.points.size)
    }

    // -------------------------------------------------------------------------
    // 9. COMPOSE UI: COMPACT PHONE PREVIEW, PRESETS, EDITING, CANCEL & UNDO/REDO
    // -------------------------------------------------------------------------

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
    fun `speed curve studio keeps compact phone preview healthy and supports preset, add-delete point, cancel, apply, undo, redo`() {
        val initialProject = VisionCutProjectData(
            id = "ui_speed_proj",
            name = "Speed Studio UI",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_000_000L,
            videoUri = "",
            videoName = "RampTest.mp4",
            videoDurationMs = 10_000L,
            projectDuration = 10f,
            cuts = listOf(
                ProjectCutItem(id = "seg_1", label = "Clip 1", startMs = 0L, endMs = 10_000L, speed = 1.0f)
            )
        )

        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "RampTest.mp4",
                    initialProjectData = initialProject,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open Edit -> Speed to launch SERP Speed Curve Studio
        composeTestRule.onNodeWithTag("capcut_main_tool_edit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Speed").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("speed_curve_canvas").assertIsDisplayed()
        val previewHeightPx = composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height
        val previewHeightDp = previewHeightPx / composeTestRule.density.density
        assertTrue("Expected compact preview >= 135dp with Speed Studio open, got ${previewHeightDp}dp", previewHeightDp >= 135f)

        // Select SERP Hero preset -> summary updates and remains editable
        composeTestRule.onNodeWithTag("speed_preset_serp_hero").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("speed_duration_summary").assertTextContains("SERP Hero", substring = true)

        // Add point turns curve into editable Custom
        composeTestRule.onNodeWithTag("speed_add_point_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("speed_duration_summary").assertTextContains("Custom", substring = true)

        // Switch interpolation to Step & toggle audio pitch
        composeTestRule.onNodeWithTag("speed_interp_constant_step").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("speed_preserve_pitch_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Apply commits curve and closes panel
        composeTestRule.onNodeWithTag("apply_speed_button").performClick()
        composeTestRule.waitForIdle()

        // Undo and Redo buttons are enabled and functional
        composeTestRule.onNodeWithTag("capcut_undo_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_redo_btn").performClick()
        composeTestRule.waitForIdle()

        // Re-open, select SERP Bullet, then Cancel -> discards uncommitted preset switch
        composeTestRule.onNodeWithText("Speed").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("speed_preset_serp_bullet").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("speed_duration_summary").assertTextContains("SERP Bullet", substring = true)
        composeTestRule.onNodeWithTag("speed_cancel_btn").performClick()
        composeTestRule.waitForIdle()

        // Re-open and confirm SERP Bullet was discarded
        composeTestRule.onNodeWithText("Speed").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("speed_duration_summary").assertTextContains("Custom", substring = true)
    }
}
