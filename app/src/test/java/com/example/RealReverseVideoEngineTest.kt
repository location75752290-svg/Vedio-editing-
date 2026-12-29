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
import com.example.engine.BoundedReverseFrameStore
import com.example.engine.ExportRenderSession
import com.example.engine.ProjectFileManager
import com.example.engine.RealReverseVideoEngine
import com.example.engine.ReverseAudioMode
import com.example.engine.ReverseAudioOutcome
import com.example.engine.ReverseChunkPlanner
import com.example.engine.ReversePcmBuffer
import com.example.engine.ReverseTempStorageGuard
import com.example.engine.ReverseTimestampCalculator
import com.example.engine.ReverseVideoGeometry
import com.example.engine.ReverseVideoRequest
import com.example.engine.ReverseVideoResult
import com.example.engine.VcpLoadResult
import com.example.engine.VideoAssetValidator
import com.example.engine.VideoEditorExportCoordinator
import com.example.engine.VideoEditorExportOutcome
import com.example.engine.YuvFrameRecord
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.io.IOException

/**
 * JVM + Robolectric verification suite for the real StoryForge Reverse Video Engine:
 * frame ordering, bounded RAM + disk spilling, chunk planning, monotonic timestamps,
 * interleaved PCM-16 audio reversal, honest audio outcomes, portrait/landscape geometry,
 * temp storage limits, cooperative cancellation, export validation, VCP/autosave persistence,
 * Room v6 preservation, and Compose per-clip reverse + undo/redo flows.
 *
 * Note: Hardware MediaCodec H.264/AAC decode/encode execution and Gallery playback of the
 * generated reversed MP4 must still be validated on a physical Android device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RealReverseVideoEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var testTempDir: File
    private val gson = Gson()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        testTempDir = File(context.cacheDir, "reverse_unit_test_${System.nanoTime()}").apply { mkdirs() }
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        if (testTempDir.exists()) testTempDir.deleteRecursively()
        context.cacheDir.listFiles { f -> f.name.startsWith("reverse_tmp_") }?.forEach { it.deleteRecursively() }
    }

    // -------------------------------------------------------------------------
    // 1. BOUNDED FRAME STORE & LIFO REVERSE ORDER
    // -------------------------------------------------------------------------

    @Test
    fun `bounded frame store pops frames in exact reverse order and cleans spilled disk files`() {
        val guard = ReverseTempStorageGuard(File(testTempDir, "spill_guard"), maxTempBytes = 5L * 1024L * 1024L)
        val spillDir = File(guard.rootDir, "frames")
        val store = BoundedReverseFrameStore<YuvFrameRecord>(
            maxFramesInRam = 4,
            spillDir = spillDir,
            storageGuard = guard,
            serialize = { it.toBinary() },
            deserialize = { YuvFrameRecord.fromBinary(it) }
        )

        val totalFrames = 14
        for (i in 0 until totalFrames) {
            store.push(
                YuvFrameRecord(
                    sourcePtsUs = i * 33_333L,
                    width = 16,
                    height = 16,
                    yuvBytes = ByteArray(64) { i.toByte() }
                )
            )
        }

        assertEquals(totalFrames, store.size)
        assertEquals(totalFrames - 4, store.spilledCount)
        assertTrue("Expected disk peak bytes > 0 after spilling", guard.peakBytes > 0L)
        assertTrue("Expected spilled .bin files on disk", (spillDir.listFiles()?.size ?: 0) == totalFrames - 4)

        val poppedIndices = mutableListOf<Int>()
        while (true) {
            val frame = store.popReverse() ?: break
            poppedIndices.add(frame.yuvBytes[0].toInt())
        }

        assertEquals((totalFrames - 1 downTo 0).toList(), poppedIndices)
        assertEquals(0, store.size)
        assertEquals(0L, guard.currentUsedBytes())
        assertEquals("All spilled frame files must be deleted as popped", 0, spillDir.listFiles()?.size ?: 0)
        assertNull(store.popReverse())
    }

    // -------------------------------------------------------------------------
    // 2. CHUNK PLANNING (SHORT, LONG, INVALID)
    // -------------------------------------------------------------------------

    @Test
    fun `chunk planner handles short clips, long clips end-to-start, and invalid ranges`() {
        val shortChunks = ReverseChunkPlanner.planChunks(startMs = 0L, endMs = 1_500L, maxChunkDurationMs = 2_000L)
        assertEquals(1, shortChunks.size)
        assertEquals(0L, shortChunks[0].startMs)
        assertEquals(1_500L, shortChunks[0].endMs)

        val longChunks = ReverseChunkPlanner.planChunks(startMs = 1_000L, endMs = 11_500L, maxChunkDurationMs = 2_000L)
        assertEquals(6, longChunks.size)
        // Ordered strictly from end of clip back to start
        assertEquals(11_500L, longChunks.first().endMs)
        assertEquals(1_000L, longChunks.last().startMs)
        assertEquals(10_500L, longChunks.sumOf { it.durationMs })

        // Verify contiguous non-overlapping coverage in reverse order
        for (i in 0 until longChunks.lastIndex) {
            assertEquals(longChunks[i].startMs, longChunks[i + 1].endMs)
            assertTrue(longChunks[i].durationMs in 1L..2_000L)
        }

        assertTrue(ReverseChunkPlanner.planChunks(5_000L, 5_000L).isEmpty())
        assertTrue(ReverseChunkPlanner.planChunks(6_000L, 2_000L).isEmpty())
    }

    // -------------------------------------------------------------------------
    // 3. TIMESTAMP CORRECTNESS
    // -------------------------------------------------------------------------

    @Test
    fun `timestamp calculator emits strictly monotonic reversed PTS even with duplicate source timestamps`() {
        val sourcePts = listOf(0L, 33_333L, 33_333L, 66_666L, 120_000L, 160_000L)
        val reversedPts = ReverseTimestampCalculator.reverseTimestampSequence(
            ascendingSourcePtsUs = sourcePts,
            clipStartUs = 0L,
            clipEndUs = 160_000L,
            fallbackFrameStepUs = 33_333L
        )

        assertEquals(sourcePts.size, reversedPts.size)
        assertEquals(0L, reversedPts.first())
        for (i in 1 until reversedPts.size) {
            assertTrue(
                "Expected PTS[$i]=${reversedPts[i]} > PTS[${i - 1}]=${reversedPts[i - 1]}",
                reversedPts[i] > reversedPts[i - 1]
            )
        }

        // Incremental calculation clamps duplicates safely forward
        val first = ReverseTimestampCalculator.computeReversedPtsUs(100_000L, 0L, 100_000L, -1L)
        val duplicate = ReverseTimestampCalculator.computeReversedPtsUs(100_000L, 0L, 100_000L, first)
        assertEquals(0L, first)
        assertTrue(duplicate > first)
    }

    // -------------------------------------------------------------------------
    // 4. INTERLEAVED PCM-16 AUDIO REVERSAL & HONEST OUTCOMES
    // -------------------------------------------------------------------------

    @Test
    fun `pcm buffer reverses stereo frames while keeping L-R pairing intact`() {
        // 3 stereo 16-bit frames: (L0, R0), (L1, R1), (L2, R2) + 1 trailing stray byte
        val input = byteArrayOf(
            1, 2, 3, 4,       // frame 0
            11, 12, 13, 14,   // frame 1
            21, 22, 23, 24,   // frame 2
            99                // trailing unaligned byte
        )
        val reversed = ReversePcmBuffer.reverseInterleavedPcm16Frames(input, channelCount = 2)
        val expected = byteArrayOf(
            21, 22, 23, 24,   // frame 2 first, L/R intact
            11, 12, 13, 14,   // frame 1
            1, 2, 3, 4,       // frame 0 last, L/R intact
            99                // trailing preserved safely
        )
        assertArrayEquals(expected, reversed)

        // Mono 16-bit frames
        val monoIn = byteArrayOf(10, 20, 30, 40, 50, 60)
        val monoExpected = byteArrayOf(50, 60, 30, 40, 10, 20)
        assertArrayEquals(monoExpected, ReversePcmBuffer.reverseInterleavedPcm16Frames(monoIn, channelCount = 1))

        // Honest outcome summaries never falsely claim audio was reversed when muted/omitted
        assertTrue(ReverseAudioOutcome.ReversedPcmToAac(44100, 2, 1200L).userSummary().contains("Audio reversed"))
        assertTrue(ReverseAudioOutcome.MutedExplicitly.userSummary().contains("muted"))
        assertFalse(ReverseAudioOutcome.MutedExplicitly.userSummary().contains("reversed"))
        assertTrue(ReverseAudioOutcome.NoSourceAudio.userSummary().contains("No source audio"))
        assertTrue(ReverseAudioOutcome.UnsupportedDropped("Exotic codec").userSummary().contains("omitted"))
        assertFalse(ReverseAudioOutcome.UnsupportedDropped("Exotic codec").userSummary().contains("Audio reversed"))
    }

    // -------------------------------------------------------------------------
    // 5. PORTRAIT & LANDSCAPE GEOMETRY
    // -------------------------------------------------------------------------

    @Test
    fun `video geometry preserves aspect ratio, even dimensions, long-edge cap, and rotation snapping`() {
        val landscape4k = ReverseVideoGeometry.computeEncoderDimensions(3840, 2160, 0, maxLongEdge = 1920)
        assertEquals(1920, landscape4k.codedWidth)
        assertEquals(1080, landscape4k.codedHeight)
        assertEquals(0, landscape4k.rotationDegrees)

        val portrait = ReverseVideoGeometry.computeEncoderDimensions(1081, 1921, 90, maxLongEdge = 1920)
        assertEquals(0, portrait.codedWidth % 2)
        assertEquals(0, portrait.codedHeight % 2)
        assertEquals(90, portrait.rotationDegrees)
        assertTrue(portrait.codedHeight > portrait.codedWidth)

        val rotated270 = ReverseVideoGeometry.computeEncoderDimensions(1280, 720, -90, maxLongEdge = 1920)
        assertEquals(270, rotated270.rotationDegrees)

        val bitrate = ReverseVideoGeometry.estimateBitrateBps(1920, 1080, 30)
        assertTrue(bitrate in 1_500_000..20_000_000)
    }

    // -------------------------------------------------------------------------
    // 6. TEMP STORAGE LIMIT & CLEANUP
    // -------------------------------------------------------------------------

    @Test
    fun `temp storage guard enforces max bytes limit and cleans all files recursively`() {
        val guardDir = File(testTempDir, "limit_guard")
        val guard = ReverseTempStorageGuard(guardDir, maxTempBytes = 100L)

        guard.recordAdded(60L)
        assertEquals(60L, guard.currentUsedBytes())
        assertEquals(60L, guard.peakBytes)

        var threw = false
        try {
            guard.recordAdded(50L)
        } catch (_: IOException) {
            threw = true
        }
        assertTrue("Expected IOException when exceeding maxTempBytes", threw)
        assertEquals(60L, guard.currentUsedBytes())

        val tempFile = File(guardDir, "sample.bin").apply { writeBytes(ByteArray(40)) }
        guard.cleanupAll()
        assertFalse(tempFile.exists())
        assertFalse(guardDir.exists())
        assertEquals(0L, guard.currentUsedBytes())
    }

    // -------------------------------------------------------------------------
    // 7. COOPERATIVE CANCELLATION & HONEST VALIDATION FAILURE
    // -------------------------------------------------------------------------

    @Test
    fun `reverseClip cancels cooperatively and leaves zero temp files behind`() = runBlocking {
        val outputFile = File(testTempDir, "cancelled_out.mp4")
        val result = RealReverseVideoEngine.reverseClip(
            context = context,
            request = ReverseVideoRequest(
                sourceUri = Uri.fromFile(File(testTempDir, "missing.mp4")),
                outputFile = outputFile,
                audioMode = ReverseAudioMode.REVERSE_PCM
            ),
            isCancelled = { true }
        )

        assertTrue("Expected Cancelled result, got $result", result is ReverseVideoResult.Cancelled)
        assertFalse(outputFile.exists())
        val leftoverDirs = context.cacheDir.listFiles { f -> f.name.startsWith("reverse_tmp_") }
        assertTrue("Expected zero leftover reverse_tmp_ directories", leftoverDirs.isNullOrEmpty())
    }

    @Test
    fun `reverseClip fails honestly on unreadable source and coordinator rejects corrupt mp4`() = runBlocking {
        val corruptSource = File(testTempDir, "corrupt_source.mp4").apply { writeText("not a real mp4") }
        val outputFile = File(testTempDir, "failed_out.mp4")

        val reverseResult = RealReverseVideoEngine.reverseClip(
            context = context,
            request = ReverseVideoRequest(
                sourceUri = Uri.fromFile(corruptSource),
                outputFile = outputFile
            )
        )
        assertTrue("Expected Failed result on corrupt source, got $reverseResult", reverseResult is ReverseVideoResult.Failed)
        assertFalse(outputFile.exists())

        var gallerySaveCalled = false
        val coordTemp = File(testTempDir, "coord_reversed_bad.mp4")
        val outcome = VideoEditorExportCoordinator.runValidatedExport(
            tempOutputFile = coordTemp,
            displayName = "StoryForge_Rev_Test.mp4",
            startRender = { out, callback ->
                out.writeText("fake corrupt bytes")
                callback.onCompleted()
                object : ExportRenderSession {
                    override fun cancel() {}
                }
            },
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = false, errorMessage = "Invalid MP4 moov atom") },
            saveToGallery = {
                gallerySaveCalled = true
                Result.success(Uri.parse("content://media/external/video/media/999"))
            }
        )

        assertTrue("Expected Failed outcome for invalid reversed MP4, got $outcome", outcome is VideoEditorExportOutcome.Failed)
        assertFalse("Gallery save must NEVER be called for invalid output", gallerySaveCalled)
        assertFalse("Temporary corrupt output must be deleted", coordTemp.exists())
    }

    // -------------------------------------------------------------------------
    // 8. VCP SAVE/REOPEN, LEGACY COMPAT, AUTOSAVE, PER-CLIP INDEPENDENCE & ROOM V6
    // -------------------------------------------------------------------------

    @Test
    fun `vcp and autosave roundtrip preserve independent per-clip reverse state and legacy files default false`() = runBlocking {
        // Confirm Room database version is now 7 (additive Cricket Pro v6->v7 migration)
        assertEquals(7, db.openHelper.readableDatabase.version)

        val clip1 = ProjectCutItem(id = "seg_1", label = "Clip 1", startMs = 0L, endMs = 4_000L, isReversed = false)
        val clip2 = ProjectCutItem(id = "seg_2", label = "Clip 2", startMs = 4_000L, endMs = 9_000L, isReversed = true)
        val project = VisionCutProjectData(
            id = "proj_rev_001",
            name = "Reverse Test Project",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_000_000L,
            videoUri = "file:///fake/source.mp4",
            videoName = "source.mp4",
            videoDurationMs = 9_000L,
            projectDuration = 9f,
            reverseRequested = false,
            cuts = listOf(clip1, clip2)
        )

        val json = gson.toJson(project)
        val loaded = ProjectFileManager.parseAndValidateVcpJson(json)
        assertTrue("Expected VcpLoadResult.Success, got $loaded", loaded is VcpLoadResult.Success)
        val loadedProj = (loaded as VcpLoadResult.Success).project
        assertEquals(2, loadedProj.cuts.size)
        assertFalse(loadedProj.cuts[0].isReversed)
        assertTrue(loadedProj.cuts[1].isReversed)

        // Legacy JSON missing "isReversed" field must safely default to false
        val legacyJson = json.replace("\"isReversed\":true,", "").replace(",\"isReversed\":true", "")
            .replace("\"isReversed\":false,", "").replace(",\"isReversed\":false", "")
        val legacyLoaded = ProjectFileManager.parseAndValidateVcpJson(legacyJson)
        assertTrue(legacyLoaded is VcpLoadResult.Success)
        val legacyProj = (legacyLoaded as VcpLoadResult.Success).project
        assertFalse(legacyProj.cuts[0].isReversed)
        assertFalse(legacyProj.cuts[1].isReversed)

        // Autosave roundtrip in Room v6 preserves per-clip reverse flags
        val repo = VisionCutRepository(context)
        val saveRes = repo.saveVideoEditorAutoDraft(
            VideoEditorAutosaveState(projectData = project)
        )
        assertTrue(saveRes is RepositoryResult.Success)

        val recoverRes = repo.getRecoverableVideoEditorDraft(projectId = "proj_rev_001")
        assertTrue(recoverRes is RepositoryResult.Success)
        val draft = (recoverRes as RepositoryResult.Success).data
        assertNotNull(draft)
        val recoveredCuts = draft!!.state.projectData.cuts
        assertEquals(2, recoveredCuts.size)
        assertFalse(recoveredCuts[0].isReversed)
        assertTrue(recoveredCuts[1].isReversed)
    }

    // -------------------------------------------------------------------------
    // 9. COMPOSE UI: PER-CLIP REVERSE TOGGLE, UNDO/REDO & CLIP INDEPENDENCE
    // -------------------------------------------------------------------------

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
    fun `video editor cut panel toggles reverse per clip independently with undo and redo support`() {
        val clip1 = ProjectCutItem(id = "seg_a", label = "Clip 1", startMs = 0L, endMs = 5_000L, isReversed = false)
        val clip2 = ProjectCutItem(id = "seg_b", label = "Clip 2", startMs = 5_000L, endMs = 10_000L, isReversed = true)
        val initialProject = VisionCutProjectData(
            id = "ui_rev_proj",
            name = "Per-Clip Reverse UI Test",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_000_000L,
            videoUri = "",
            videoName = "MultiClip.mp4",
            videoDurationMs = 10_000L,
            projectDuration = 10f,
            cuts = listOf(clip1, clip2)
        )

        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "MultiClip.mp4",
                    initialProjectData = initialProject,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Navigate Edit -> Trim to open the Cut & Trim panel with per-clip segment chips
        composeTestRule.onNodeWithTag("capcut_main_tool_edit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_clip_trim_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cut_reverse_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reverse", substring = false)

        // Toggle Clip 1 Reverse ON
        composeTestRule.onNodeWithTag("cut_reverse_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reversed ✓")
        assertTrue(composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height >= 135f)

        // Undo restores Clip 1 to forward
        composeTestRule.onNodeWithTag("capcut_undo_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reverse", substring = false)

        // Redo restores Clip 1 to reversed
        composeTestRule.onNodeWithTag("capcut_redo_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reversed ✓")

        // Switch to Clip 2 (pre-reversed), toggle it OFF, verify Clip 1 stays reversed independently
        composeTestRule.onNodeWithTag("clip_segment_chip_seg_b").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reversed ✓")
        composeTestRule.onNodeWithTag("cut_reverse_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reverse", substring = false)

        // Switch back to Clip 1 -> still reversed!
        composeTestRule.onNodeWithTag("clip_segment_chip_seg_a").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cut_reverse_button").assertTextContains("Reversed ✓")
        composeTestRule.onNodeWithText("Clip 1", substring = true).assertIsDisplayed()
    }
}
