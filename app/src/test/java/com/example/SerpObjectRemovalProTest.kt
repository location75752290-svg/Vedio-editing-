package com.example

import android.content.Context
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.*
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SerpObjectRemovalProTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private val gson = Gson()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        ObjectRemovalMaskSidecarStore.sidecarDir(context).deleteRecursively()
        context.cacheDir.listFiles()?.filter { it.name.startsWith("inpaint_render_") }?.forEach { it.deleteRecursively() }
    }

    private fun avgChannelDiff(c1: Int, c2: Int): Float {
        val dr = abs(((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF))
        val dg = abs(((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF))
        val db = abs((c1 and 0xFF) - (c2 and 0xFF))
        return (dr + dg + db) / 3f
    }

    // -------------------------------------------------------------------------
    // 1. MASK DRAWING, ERASER, RECTANGLE & FREEHAND POLYGON
    // -------------------------------------------------------------------------

    @Test
    fun `mask rasterizer supports brush, eraser, rectangle, and freehand polygon accurately`() {
        val w = 100
        val h = 100

        // Rectangle + Eraser hole in the middle
        val rectEl = MaskStrokeElement(
            mode = MaskToolMode.RECTANGLE,
            points = listOf(MaskPoint(0.2f, 0.2f), MaskPoint(0.8f, 0.8f))
        )
        val eraseEl = MaskStrokeElement(
            mode = MaskToolMode.ERASER,
            points = listOf(MaskPoint(0.5f, 0.5f)),
            brushSizeNorm = 0.25f
        )
        val maskRect = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, listOf(rectEl, eraseEl))
        assertEquals("Inside rectangle corner must be masked", 1f, maskRect[25 * w + 25], 0.001f)
        assertEquals("Erased center must be unmasked", 0f, maskRect[50 * w + 50], 0.001f)
        assertEquals("Outside rectangle must be unmasked", 0f, maskRect[5 * w + 5], 0.001f)

        // Brush stroke
        val brushEl = MaskStrokeElement(
            mode = MaskToolMode.BRUSH,
            points = listOf(MaskPoint(0.2f, 0.5f), MaskPoint(0.8f, 0.5f)),
            brushSizeNorm = 0.14f
        )
        val maskBrush = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, listOf(brushEl))
        assertEquals(1f, maskBrush[50 * w + 50], 0.001f)
        assertEquals(0f, maskBrush[10 * w + 50], 0.001f)

        // Freehand triangle polygon
        val polyEl = MaskStrokeElement(
            mode = MaskToolMode.FREEHAND,
            points = listOf(MaskPoint(0.5f, 0.15f), MaskPoint(0.85f, 0.85f), MaskPoint(0.15f, 0.85f))
        )
        val maskPoly = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, listOf(polyEl))
        assertEquals("Inside polygon must be masked", 1f, maskPoly[65 * w + 50], 0.001f)
        assertEquals("Outside polygon corner must be unmasked", 0f, maskPoly[20 * w + 20], 0.001f)
    }

    // -------------------------------------------------------------------------
    // 2. MASK EXPANSION, CONTRACTION & FEATHERING
    // -------------------------------------------------------------------------

    @Test
    fun `mask expansion, contraction, and feathering alter mask area and edge ramp accurately`() {
        val w = 80
        val h = 80
        val el = listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(0.35f, 0.35f), MaskPoint(0.65f, 0.65f))))

        val base = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, el, expandPx = 0, featherPx = 0)
        val expanded = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, el, expandPx = 4, featherPx = 0)
        val contracted = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, el, expandPx = -4, featherPx = 0)
        val feathered = ObjectRemovalMaskRasterizer.rasterizeMask(w, h, el, expandPx = 0, featherPx = 4)

        val baseSum = base.count { it > 0.5f }
        val expSum = expanded.count { it > 0.5f }
        val conSum = contracted.count { it > 0.5f }
        val softEdgeCount = feathered.count { it in 0.05f..0.95f }

        assertTrue("Expanded area ($expSum) must exceed base ($baseSum)", expSum > baseSum)
        assertTrue("Contracted area ($conSum) must be smaller than base ($baseSum)", conSum < baseSum)
        assertTrue("Feathered mask must contain smooth edge transition pixels, got $softEdgeCount", softEdgeCount > 40)
    }

    // -------------------------------------------------------------------------
    // 3. SPATIAL DIFFUSION RECONSTRUCTION (NOT GRAY / NOT BLUR / NOT RED)
    // -------------------------------------------------------------------------

    @Test
    fun `spatial diffusion genuinely reconstructs smooth sky gradient removing bright intruder object`() {
        val w = 80
        val h = 60
        val clean = IntArray(w * h)
        val dirty = IntArray(w * h)
        for (y in 0 until h) {
            val r = 60 + y
            val g = 130 + y
            val b = (210 + y / 2).coerceAtMost(255)
            val bg = Color.rgb(r, g, b)
            for (x in 0 until w) {
                clean[y * w + x] = bg
                dirty[y * w + x] = if (x in 34..46 && y in 24..36) Color.RED else bg
            }
        }
        val mask = ObjectRemovalMaskRasterizer.rasterizeMask(
            w, h,
            listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(33f / w, 23f / h), MaskPoint(47f / w, 37f / h))))
        )
        val cfg = ObjectRemovalConfig(
            isEnabled = true,
            method = InpaintingMethod.SPATIAL_DIFFUSION,
            quality = RemovalQuality.HIGH,
            removalStrength = 1.0f,
            edgeBlending = 0.5f
        )

        val (out, stats) = InpaintingAlgorithms.reconstructFrame(
            target = ArgbFrame(w, h, 0L, dirty),
            maskAlpha = mask,
            neighborFrames = emptyList(),
            neighborMasks = emptyList(),
            config = cfg
        )

        assertTrue(stats.spatialFallbackPixels > 0)
        // Center pixel where bright RED object sat must closely match clean sky gradient!
        val centerIdx = 30 * w + 40
        val err = avgChannelDiff(out[centerIdx], clean[centerIdx])
        assertTrue("Expected spatial reconstruction close to sky gradient (err < 6), got $err", err < 6f)
        assertTrue("Must NOT leave red intruder behind", avgChannelDiff(out[centerIdx], Color.RED) > 80f)
        // Outside pixel stays strictly untouched
        assertEquals(clean[5 * w + 5], out[5 * w + 5])
    }

    // -------------------------------------------------------------------------
    // 4. PATCH-BASED EXEMPLAR TEXTURE RECONSTRUCTION
    // -------------------------------------------------------------------------

    @Test
    fun `patch exemplar reconstruction clones real surrounding texture into masked region`() {
        val w = 72
        val h = 72
        val clean = IntArray(w * h)
        val dirty = IntArray(w * h)
        // Horizontal striped wood/wall texture (periodic every 6px)
        for (y in 0 until h) {
            val stripe = if ((y / 3) % 2 == 0) Color.rgb(180, 140, 100) else Color.rgb(120, 90, 60)
            for (x in 0 until w) {
                clean[y * w + x] = stripe
                dirty[y * w + x] = if (x in 30..40 && y in 30..40) Color.rgb(0, 255, 0) else stripe
            }
        }
        val mask = ObjectRemovalMaskRasterizer.rasterizeMask(
            w, h,
            listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(29f / w, 29f / h), MaskPoint(41f / w, 41f / h))))
        )
        val cfg = ObjectRemovalConfig(
            isEnabled = true,
            method = InpaintingMethod.PATCH_EXEMPLAR,
            quality = RemovalQuality.HIGH,
            removalStrength = 1.0f
        )

        val (out, stats) = InpaintingAlgorithms.reconstructFrame(
            target = ArgbFrame(w, h, 0L, dirty),
            maskAlpha = mask,
            neighborFrames = emptyList(),
            neighborMasks = emptyList(),
            config = cfg
        )
        assertTrue(stats.spatialFallbackPixels > 0)
        // No green intruder pixels should remain inside the masked region
        var greenLeft = 0
        for (y in 31..39) {
            for (x in 31..39) {
                if (avgChannelDiff(out[y * w + x], Color.rgb(0, 255, 0)) < 35f) greenLeft++
            }
        }
        assertEquals("Expected zero green intruder pixels left after patch copy", 0, greenLeft)
    }

    // -------------------------------------------------------------------------
    // 5. MOTION-COMPENSATED TEMPORAL NEIGHBOR RECONSTRUCTION
    // -------------------------------------------------------------------------

    @Test
    fun `temporal median reconstruction recovers true hidden shifted background from neighbor frames`() {
        val w = 80
        val h = 60
        fun makeBg(shiftX: Int, shiftY: Int): IntArray = IntArray(w * h) { idx ->
            val x = (idx % w) + shiftX
            val y = (idx / w) + shiftY
            // Distinct unique non-constant color field representing real hidden scene detail
            val r = (40 + (x * 3) % 180).coerceIn(0, 255)
            val g = (60 + (y * 4) % 160).coerceIn(0, 255)
            val b = (90 + ((x + y) * 2) % 140).coerceIn(0, 255)
            Color.rgb(r, g, b)
        }

        val cleanTarget = makeBg(0, 0)
        val dirtyTarget = cleanTarget.clone()
        // Place opaque white intruder right over (32..46, 22..36)
        for (y in 22..36) for (x in 32..46) dirtyTarget[y * w + x] = Color.WHITE

        // Two neighbor frames shifted by camera pan (+4,+2) and (-3,-1) where object is NOT present
        val n1 = ArgbFrame(w, h, 100L, makeBg(4, 2))
        val n2 = ArgbFrame(w, h, 200L, makeBg(-3, -1))
        val zeroMask = FloatArray(w * h)

        val mask = ObjectRemovalMaskRasterizer.rasterizeMask(
            w, h,
            listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(32f / w, 22f / h), MaskPoint(46f / w, 36f / h))))
        )
        val cfg = ObjectRemovalConfig(
            isEnabled = true,
            method = InpaintingMethod.TEMPORAL_MEDIAN,
            quality = RemovalQuality.BALANCED,
            removalStrength = 1.0f
        )

        val (out, stats) = InpaintingAlgorithms.reconstructFrame(
            target = ArgbFrame(w, h, 150L, dirtyTarget),
            maskAlpha = mask,
            neighborFrames = listOf(n1, n2),
            neighborMasks = listOf(zeroMask, zeroMask),
            config = cfg
        )

        assertTrue("Expected both shifted neighbor frames accepted, got ${stats.neighborsAccepted}", stats.neighborsAccepted == 2)
        assertTrue("Expected full temporal pixel recovery", stats.temporalCoveragePct >= 95)

        var sumErr = 0f
        var cnt = 0
        for (y in 24..34) {
            for (x in 34..44) {
                sumErr += avgChannelDiff(out[y * w + x], cleanTarget[y * w + x])
                cnt++
            }
        }
        val meanErr = sumErr / cnt
        assertTrue("Expected accurate motion-compensated recovery (meanErr < 8), got $meanErr", meanErr < 8f)
    }

    @Test
    fun `temporal reconstruction rejects scene-cut neighbor frames honestly and falls back spatially`() {
        val w = 64
        val h = 48
        val bg = IntArray(w * h) { Color.rgb(50, 100, 180) }
        val dirty = bg.clone()
        for (y in 18..30) for (x in 24..38) dirty[y * w + x] = Color.YELLOW

        val sceneCutNeighbor = ArgbFrame(w, h, 100L, IntArray(w * h) { Color.rgb(240, 20, 20) })
        val mask = ObjectRemovalMaskRasterizer.rasterizeMask(
            w, h,
            listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(24f / w, 18f / h), MaskPoint(38f / w, 30f / h))))
        )
        val cfg = ObjectRemovalConfig(isEnabled = true, method = InpaintingMethod.HYBRID_TEMPORAL_SPATIAL, removalStrength = 1.0f)

        val (out, stats) = InpaintingAlgorithms.reconstructFrame(
            target = ArgbFrame(w, h, 0L, dirty),
            maskAlpha = mask,
            neighborFrames = listOf(sceneCutNeighbor),
            neighborMasks = listOf(FloatArray(w * h)),
            config = cfg
        )
        assertEquals("Scene-cut neighbor must be rejected", 0, stats.neighborsAccepted)
        assertTrue("Must fall back cleanly to spatial fill", stats.spatialFallbackPixels > 0)
        // Result must resemble surrounding blue bg, NOT red scene cut or yellow intruder
        assertTrue(avgChannelDiff(out[24 * w + 31], Color.rgb(50, 100, 180)) < 15f)
    }

    // -------------------------------------------------------------------------
    // 6. MOTION TRACKING INTEGRATION & MANUAL MASK COPY/CORRECTION
    // -------------------------------------------------------------------------

    @Test
    fun `tracking generates reviewable masks preserving manual edits without auto-approving removal`() {
        val tracking = MotionTrackingConfig(
            isEnabled = true,
            keyframes = listOf(
                TrackingKeyframe(0L, 0L, 0.25f, 0.5f, 0.16f, 0.16f, 0.95f),
                TrackingKeyframe(200L, 200L, 0.50f, 0.5f, 0.16f, 0.16f, 0.95f),
                TrackingKeyframe(400L, 400L, 0.75f, 0.5f, 0.16f, 0.16f, 0.0f, isLost = true)
            )
        )
        val manualMask = FrameMaskLayer(
            timeMs = 200L,
            elements = listOf(MaskStrokeElement(mode = MaskToolMode.BRUSH, points = listOf(MaskPoint(0.45f, 0.45f)))),
            isManual = true
        )
        val generated = ObjectRemovalMaskEditor.generateMasksFromTracking(
            trackingConfig = tracking,
            rangeStartMs = 0L,
            rangeEndMs = 500L,
            preserveManualMasks = true,
            existingMasks = listOf(manualMask)
        )
        assertEquals("Should skip lost keyframe at 400ms and keep 0ms + manual 200ms", 2, generated.size)
        assertTrue("Manual mask at 200ms must be preserved", generated.first { it.timeMs == 200L }.isManual)
        assertTrue("Generated mask at 0ms must record origin", generated.first { it.timeMs == 0L }.generatedFromTracking)

        // Detach overrides tracking lookup outside exact manual layers
        val cfg = ObjectRemovalConfig(
            isEnabled = false, // NEVER auto-approved!
            isLinkedToTracking = true,
            isTrackingDetached = true,
            rangeStartMs = 0L,
            rangeEndMs = 500L,
            frameMasks = emptyList()
        )
        assertTrue("Detached config must not invent masks from tracking", cfg.resolveMaskElementsAt(100L, tracking).isEmpty())
        assertFalse("Config stays disabled until explicit user approval", cfg.isRenderable())

        // Copy mask to adjacent frame
        val copied = ObjectRemovalMaskEditor.copyMaskToTimestamp(generated, fromTimeMs = 200L, toTimeMs = 300L)
        assertEquals(3, copied.size)
        assertTrue(copied.any { it.timeMs == 300L && it.isManual })
    }

    // -------------------------------------------------------------------------
    // 7. 4-STAGE TIMELINE MAPPER (REVERSE -> SPEED -> REMOVAL -> TRACKING)
    // -------------------------------------------------------------------------

    @Test
    fun `ObjectRemovalTimelineMapper aligns masks accurately across reverse and variable speed`() {
        val clipStartMs = 1000L
        val clipDurMs = 4000L
        val speedMap = SpeedCurveMath.buildTimeMap(SpeedCurveMath.constantCurve(2.0f), clipDurMs)

        // Forward 1x
        assertEquals(2000L, ObjectRemovalTimelineMapper.mapStageTimeToSourceMaskMs(1000L, clipStartMs, clipDurMs, false, null))
        // Reverse only
        assertEquals(4000L, ObjectRemovalTimelineMapper.mapStageTimeToSourceMaskMs(1000L, clipStartMs, clipDurMs, true, null))
        // Reverse + 2x Speed combined: stage 500ms -> postRev 1000ms -> orig local 3000ms -> 4000ms
        assertEquals(4000f, ObjectRemovalTimelineMapper.mapStageTimeToSourceMaskMs(500L, clipStartMs, clipDurMs, true, speedMap).toFloat(), 80f)
    }

    // -------------------------------------------------------------------------
    // 8. SIDECAR, VCP ROUNDTRIP, LEGACY COMPAT, AUTOSAVE & ROOM V6
    // -------------------------------------------------------------------------

    @Test
    fun `sidecar persistence, VCP roundtrip, legacy compat, autosave, and Room v6 stay intact`() = runBlocking {
        assertEquals(6, db.openHelper.readableDatabase.version)

        val layer = FrameMaskLayer(
            timeMs = 250L,
            elements = listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(0.2f, 0.2f), MaskPoint(0.4f, 0.4f))))
        )
        val sidecar = ObjectRemovalMaskSidecarStore.buildFileName("proj_orm", "clip_1")
        val savedFile = ObjectRemovalMaskSidecarStore.saveMasks(context, sidecar, listOf(layer)).getOrThrow()
        assertTrue(savedFile.exists())
        val loaded = ObjectRemovalMaskSidecarStore.loadMasks(context, sidecar)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.size)

        // Missing file safe fallback returns null instead of throwing
        assertNull(ObjectRemovalMaskSidecarStore.loadMasks(context, "missing_does_not_exist.json"))

        val cfg = ObjectRemovalConfig(
            id = "orm_1",
            isEnabled = true,
            method = InpaintingMethod.PATCH_EXEMPLAR,
            featherPx = 8,
            expandPx = 3,
            sidecarFileName = sidecar
        )
        val proj = VisionCutProjectData(
            id = "proj_orm",
            name = "Object Removal Test",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "",
            videoName = "orm.mp4",
            videoDurationMs = 5000L,
            projectDuration = 5f,
            objectRemoval = cfg
        )
        val roundtrip = gson.fromJson(gson.toJson(proj), VisionCutProjectData::class.java)
        assertNotNull(roundtrip.objectRemoval)
        assertEquals(InpaintingMethod.PATCH_EXEMPLAR, roundtrip.objectRemoval!!.method)
        assertEquals(8, roundtrip.objectRemoval!!.featherPx)

        // Legacy VCP JSON missing objectRemoval deserializes safely to null
        val legacyJson = """{"id":"leg_1","name":"Legacy","cuts":[{"id":"c1","startMs":0,"endMs":1500}]}"""
        val legacy = gson.fromJson(legacyJson, VisionCutProjectData::class.java)
        assertNull(legacy.objectRemoval)
        assertNull(legacy.cuts.first().objectRemoval)

        // Autosave roundtrip in Room v6
        val repo = VisionCutRepository(context)
        val saveRes = repo.saveVideoEditorAutoDraft(
            VideoEditorAutosaveState(projectData = proj, objectRemovalJson = gson.toJson(cfg))
        )
        assertTrue(saveRes is RepositoryResult.Success)
        val draft = (repo.getRecoverableVideoEditorDraft(projectId = "proj_orm") as RepositoryResult.Success).data!!
        val restored = gson.fromJson(draft.state.objectRemovalJson, ObjectRemovalConfig::class.java)
        assertEquals(sidecar, restored.sidecarFileName)

        ObjectRemovalMaskSidecarStore.deleteSidecar(context, sidecar)
        assertFalse(savedFile.exists())
    }

    // -------------------------------------------------------------------------
    // 9. CANCELLATION, CORRUPT VIDEO HANDLING & TEMP CLEANUP
    // -------------------------------------------------------------------------

    @Test
    fun `removeObjectFromVideo rejects corrupt input and honors cancellation without leaking temp files`() = runBlocking {
        val corrupt = File(context.cacheDir, "corrupt_orm_in.mp4").apply { writeText("corrupt-bytes") }
        val output = File(context.cacheDir, "corrupt_orm_out.mp4")
        val cfg = ObjectRemovalConfig(
            isEnabled = true,
            frameMasks = listOf(FrameMaskLayer(0L, listOf(MaskStrokeElement(mode = MaskToolMode.RECTANGLE, points = listOf(MaskPoint(0.2f, 0.2f), MaskPoint(0.4f, 0.4f))))))
        )
        try {
            val cancelRes = RealVideoInpaintingEngine.removeObjectFromVideo(
                context = context,
                request = ObjectRemovalRenderRequest(Uri.fromFile(corrupt), output, cfg),
                isCancelled = { true }
            )
            assertTrue(cancelRes is ObjectRemovalRenderResult.Cancelled)

            val failRes = RealVideoInpaintingEngine.removeObjectFromVideo(
                context = context,
                request = ObjectRemovalRenderRequest(Uri.fromFile(corrupt), output, cfg)
            )
            assertTrue("Expected honest failure on corrupt input, got $failRes", failRes is ObjectRemovalRenderResult.Failed)
            assertFalse("Corrupt render must not leave fake output MP4", output.exists())

            val leaked = context.cacheDir.listFiles()?.filter { it.name.startsWith("inpaint_render_") }.orEmpty()
            assertTrue("Expected zero leaked temp dirs, got $leaked", leaked.isEmpty())
        } finally {
            corrupt.delete()
            output.delete()
        }
    }

    // -------------------------------------------------------------------------
    // 10. COMPACT-PHONE ROBOLECTRIC UI TEST
    // -------------------------------------------------------------------------

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
    fun `compact phone object removal studio keeps preview healthy, switches tools-methods-tabs, cancels and applies`() {
        val proj = VisionCutProjectData(
            id = "ui_orm_proj",
            name = "ORM UI Test",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_000_000L,
            videoUri = "",
            videoName = "OrmDemo.mp4",
            videoDurationMs = 6_000L,
            projectDuration = 6f,
            cuts = listOf(ProjectCutItem(id = "seg_1", label = "Clip 1", startMs = 0L, endMs = 6_000L))
        )

        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "OrmDemo.mp4",
                    initialProjectData = proj,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open Edit -> Remove
        composeTestRule.onNodeWithTag("capcut_main_tool_edit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_clip_remove_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("object_removal_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("object_removal_status_badge").assertIsDisplayed()
        val previewHeightPx = composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height
        val previewHeightDp = previewHeightPx / composeTestRule.density.density
        assertTrue("Expected compact preview >= 135dp with Object Removal open, got ${previewHeightDp}dp", previewHeightDp >= 135f)

        // Switch mask tools & toggle mask visibility
        composeTestRule.onNodeWithTag("orm_tool_eraser").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("orm_tool_rect").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("orm_tool_freehand").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("orm_mask_visibility_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Switch to Engine tab & cycle methods
        composeTestRule.onNodeWithTag("object_removal_tab_engine").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("orm_method_temporal_median").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("orm_method_patch_exemplar").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("orm_method_spatial_diffusion").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Switch to Preview tab
        composeTestRule.onNodeWithTag("object_removal_tab_preview").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("orm_preview_frame_btn").assertIsDisplayed()

        // Apply commits, Undo & Redo work cleanly
        composeTestRule.onNodeWithTag("apply_object_removal_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_undo_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_redo_btn").performClick()
        composeTestRule.waitForIdle()

        // Re-open, switch to Hybrid, Cancel -> discards uncommitted change
        composeTestRule.onNodeWithTag("capcut_clip_remove_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("object_removal_tab_engine").performClick()
        composeTestRule.onNodeWithTag("orm_method_hybrid_temporal_spatial").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("object_removal_cancel_btn").performClick()
        composeTestRule.waitForIdle()
    }
}
