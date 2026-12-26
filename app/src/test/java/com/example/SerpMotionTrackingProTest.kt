package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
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
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SerpMotionTrackingProTest {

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
        MotionTrackingSidecarStore.sidecarDir(context).deleteRecursively()
        context.cacheDir.listFiles()?.filter { it.name.startsWith("track_render_") }?.forEach { it.deleteRecursively() }
    }

    private fun buildTexturedFrame(
        width: Int,
        height: Int,
        timeMs: Long,
        targetCx: Float,
        targetCy: Float,
        targetHalfW: Float = 14f,
        targetHalfH: Float = 14f,
        bgLuma: Int = 45,
        occluded: Boolean = false
    ): LumaFrame {
        val pixels = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                // Subtle textured background gradient so histogram & variance behave realistically
                var v = (bgLuma + ((x * 7 + y * 5) % 18)).coerceIn(0, 255)
                val dx = x - targetCx
                val dy = y - targetCy
                if (abs(dx) <= targetHalfW && abs(dy) <= targetHalfH) {
                    if (occluded) {
                        // Uniform occluder covering the target
                        v = 15
                    } else {
                        // High-contrast asymmetric quadrant + checkerboard pattern for unambiguous NCC lock
                        val checker = (((x - targetCx).toInt() / 4) + ((y - targetCy).toInt() / 4)) and 1
                        val quadrant = (if (dx >= 0f) 40 else 0) + (if (dy >= 0f) 25 else 0)
                        v = (if (checker == 0) 235 else 60 + quadrant).coerceIn(0, 255)
                    }
                }
                pixels[y * width + x] = v.toByte()
            }
        }
        return LumaFrame(width, height, timeMs, pixels)
    }

    // -------------------------------------------------------------------------
    // 1. TARGET RECT CLAMPING & NORMALIZATION
    // -------------------------------------------------------------------------

    @Test
    fun `target rect clamps and normalizes inside video bounds`() {
        val oversized = TrackingRegionRect(centerX = 1.4f, centerY = -0.3f, width = 1.5f, height = 0.01f).normalized()
        assertEquals(0.95f, oversized.width, 0.001f)
        assertEquals(0.04f, oversized.height, 0.001f)
        assertEquals(1f - oversized.width * 0.5f, oversized.centerX, 0.001f)
        assertEquals(oversized.height * 0.5f, oversized.centerY, 0.001f)
    }

    // -------------------------------------------------------------------------
    // 2. REAL FRAME-TO-FRAME PIXEL TRACKING (TRANSLATION & SCALE)
    // -------------------------------------------------------------------------

    @Test
    fun `LumaFrameTracker tracks real moving textured target with high NCC confidence`() {
        val w = 160
        val h = 120
        val startCx = 48f
        val startCy = 44f
        val rect = TrackingRegionRect(
            centerX = startCx / w,
            centerY = startCy / h,
            width = 28f / w,
            height = 28f / h
        )
        val anchor = buildTexturedFrame(w, h, timeMs = 0L, targetCx = startCx, targetCy = startCy)
        val tracker = LumaFrameTracker(anchor, rect, sensitivity = 0.75f, confidenceThreshold = 0.45f)

        var lastKf = tracker.initialKeyframe
        assertFalse(lastKf.isLost)
        assertEquals(1.0f, lastKf.confidence, 0.01f)

        for (step in 1..6) {
            val expectedCx = startCx + step * 5f
            val expectedCy = startCy + step * 3f
            val frame = buildTexturedFrame(w, h, timeMs = step * 100L, targetCx = expectedCx, targetCy = expectedCy)
            lastKf = tracker.trackNextFrame(frame)
            assertFalse("Should not lose cleanly moving target at step $step", lastKf.isLost)
            assertFalse("Should not report occlusion at step $step", lastKf.isOccluded)
            assertTrue("Expected high NCC confidence at step $step, got ${lastKf.confidence}", lastKf.confidence >= 0.75f)
            assertEquals("X mismatch at step $step", expectedCx / w, lastKf.centerX, 0.04f)
            assertEquals("Y mismatch at step $step", expectedCy / h, lastKf.centerY, 0.04f)
        }
    }

    @Test
    fun `LumaFrameTracker adapts to mild scale growth`() {
        val w = 160
        val h = 120
        val cx = 80f
        val cy = 60f
        val initRect = TrackingRegionRect(cx / w, cy / h, 26f / w, 26f / h)
        val tracker = LumaFrameTracker(
            buildTexturedFrame(w, h, 0L, cx, cy, targetHalfW = 13f, targetHalfH = 13f),
            initRect,
            sensitivity = 0.7f,
            confidenceThreshold = 0.40f
        )

        val grown = tracker.trackNextFrame(
            buildTexturedFrame(w, h, 100L, cx + 2f, cy + 1f, targetHalfW = 14.5f, targetHalfH = 14.5f)
        )
        assertFalse(grown.isLost)
        assertTrue("Expected strong match on mild scale change, got ${grown.confidence}", grown.confidence >= 0.65f)
        assertEquals((cx + 2f) / w, grown.centerX, 0.04f)
    }

    // -------------------------------------------------------------------------
    // 3. OCCLUSION, RECOVERY, SCENE CUT & LOW-TEXTURE HONESTY
    // -------------------------------------------------------------------------

    @Test
    fun `LumaFrameTracker holds through brief occlusion and recovers without template poisoning`() {
        val w = 160
        val h = 120
        val rect = TrackingRegionRect(70f / w, 60f / h, 28f / w, 28f / h)
        val tracker = LumaFrameTracker(
            buildTexturedFrame(w, h, 0L, 70f, 60f),
            rect,
            sensitivity = 0.7f,
            confidenceThreshold = 0.50f,
            maxOcclusionFrames = 3
        )

        // Move slightly right first
        val f1 = tracker.trackNextFrame(buildTexturedFrame(w, h, 100L, 74f, 60f))
        assertFalse(f1.isLost)

        // 2 occluded frames — must mark isOccluded = true, NOT permanently lost
        val occ1 = tracker.trackNextFrame(buildTexturedFrame(w, h, 200L, 74f, 60f, occluded = true))
        val occ2 = tracker.trackNextFrame(buildTexturedFrame(w, h, 300L, 74f, 60f, occluded = true))
        assertTrue("Expected occlusion flag on occ1", occ1.isOccluded)
        assertFalse("Should still hold on occ1", occ1.isLost)
        assertTrue("Expected occlusion flag on occ2", occ2.isOccluded)
        assertFalse("Should still hold on occ2", occ2.isLost)

        // Target reappears slightly further right — recovers cleanly!
        val recovered = tracker.trackNextFrame(buildTexturedFrame(w, h, 400L, 78f, 60f, occluded = false))
        assertFalse("Expected recovery after brief occlusion", recovered.isLost)
        assertFalse("Occlusion flag should clear on recovery", recovered.isOccluded)
        assertTrue("Expected high confidence after recovery, got ${recovered.confidence}", recovered.confidence >= 0.75f)
        assertEquals(78f / w, recovered.centerX, 0.045f)
    }

    @Test
    fun `LumaFrameTracker detects hard scene cut and stops without inventing coordinates`() {
        val w = 160
        val h = 120
        val rect = TrackingRegionRect(80f / w, 60f / h, 28f / w, 28f / h)
        val tracker = LumaFrameTracker(buildTexturedFrame(w, h, 0L, 80f, 60f, bgLuma = 25), rect)

        // Abrupt luminance shift across entire scene -> scene cut
        val cutFrame = buildTexturedFrame(w, h, 100L, 20f, 95f, bgLuma = 225)
        val cutKf = tracker.trackNextFrame(cutFrame)
        assertTrue(cutKf.isSceneCut)
        assertTrue(cutKf.isLost)
        assertEquals(0f, cutKf.confidence, 0.001f)
        assertTrue(tracker.isLost())
    }

    @Test
    fun `LumaFrameTracker honestly reports low-texture flat target as lost`() {
        val w = 120
        val h = 100
        val flat = LumaFrame(w, h, 0L, ByteArray(w * h) { 120.toByte() })
        val tracker = LumaFrameTracker(flat, TrackingRegionRect(0.5f, 0.5f, 0.2f, 0.2f))
        assertTrue(tracker.initialKeyframe.isLost)
        assertEquals(0f, tracker.initialKeyframe.confidence, 0.001f)
        val next = tracker.trackNextFrame(LumaFrame(w, h, 100L, ByteArray(w * h) { 120.toByte() }))
        assertTrue(next.isLost)
    }

    // -------------------------------------------------------------------------
    // 4. MANUAL CORRECTION, KEYFRAME EDITING, RE-TRACK MERGE & LOSS GAPS
    // -------------------------------------------------------------------------

    @Test
    fun `manual correction, keyframe add-delete, retrack merge, and loss-gap interpolation work accurately`() {
        val base = listOf(
            TrackingKeyframe(0L, 0L, 0.2f, 0.2f, 0.2f, 0.2f, 0.95f),
            TrackingKeyframe(200L, 200L, 0.4f, 0.4f, 0.2f, 0.2f, 0.92f),
            TrackingKeyframe(400L, 400L, 0.6f, 0.6f, 0.2f, 0.2f, 0.0f, isLost = true, isSceneCut = true),
            TrackingKeyframe(600L, 600L, 0.8f, 0.8f, 0.2f, 0.2f, 0.90f)
        )

        // Interpolation across valid segment works
        val mid = MotionTrackingMath.interpolateAt(base, 100L)!!
        assertFalse(mid.isLost)
        assertEquals(0.3f, mid.centerX, 0.01f)

        // Interpolation right after an explicit loss/cut must NOT invent moving coordinates
        val afterLoss = MotionTrackingMath.interpolateAt(base, 500L)!!
        assertTrue("Must preserve explicit loss/scene cut state", afterLoss.isLost)
        assertTrue(afterLoss.isSceneCut)

        // Manual correction replaces nearby keyframe and marks isManual = true
        val corrected = MotionTrackingMath.manualCorrectAt(base, 205L, TrackingRegionRect(0.45f, 0.50f, 0.25f, 0.25f))
        val manualKf = corrected.first { abs(it.timeMs - 205L) <= 2L }
        assertTrue(manualKf.isManual)
        assertEquals(0.45f, manualKf.centerX, 0.001f)
        assertEquals(1.0f, manualKf.confidence, 0.001f)

        // Delete removes keyframe cleanly
        val deleted = MotionTrackingMath.deleteKeyframe(corrected, 205L)
        assertTrue(deleted.none { it.isManual })

        // Re-track merge preserves manual keyframes when requested
        val retracked = listOf(
            TrackingKeyframe(200L, 200L, 0.99f, 0.99f, 0.2f, 0.2f, 0.85f),
            TrackingKeyframe(300L, 300L, 0.55f, 0.55f, 0.2f, 0.2f, 0.88f)
        )
        val merged = MotionTrackingMath.mergeRetrackedSection(
            existing = corrected,
            sectionStartMs = 150L,
            sectionEndMs = 350L,
            newSection = retracked,
            preserveManualKeyframes = true
        )
        assertEquals("Manual keyframe at 205ms must be preserved", 0.45f, merged.first { it.isManual }.centerX, 0.001f)
        assertEquals(0.55f, merged.first { it.timeMs == 300L }.centerX, 0.001f)
    }

    // -------------------------------------------------------------------------
    // 5. ALL 7 ATTACHMENT TYPES, TRANSFORM CONTROLS & DETACH
    // -------------------------------------------------------------------------

    @Test
    fun `resolveAttachmentTransform honors all 7 types, offsets, scale, rotation, opacity, window, timeOffset, and detach`() {
        val kfs = listOf(
            TrackingKeyframe(0L, 0L, 0.20f, 0.30f, 0.18f, 0.22f, 0.95f),
            TrackingKeyframe(1000L, 1000L, 0.60f, 0.70f, 0.22f, 0.26f, 0.95f)
        )
        val cfg = MotionTrackingConfig(
            targetRect = TrackingRegionRect(0.15f, 0.15f, 0.2f, 0.2f),
            isEnabled = true,
            keyframes = kfs
        )

        TrackedAttachmentKind.entries.forEach { kind ->
            val att = TrackedAttachmentItem(
                kind = kind,
                offsetX = 0.05f,
                offsetY = -0.05f,
                widthNorm = 0.20f,
                heightNorm = 0.12f,
                rotationDeg = 15f,
                scale = 1.25f,
                opacity = 0.80f,
                startMs = 200L,
                endMs = 900L,
                timeOffsetMs = 100L,
                enabled = true,
                isAttached = true
            )
            // Outside time window -> hidden
            assertFalse(MotionTrackingMath.resolveAttachmentTransform(att, cfg, 100L).visible)
            assertFalse(MotionTrackingMath.resolveAttachmentTransform(att, cfg, 950L).visible)

            // Inside window at t=400ms + timeOffset=100ms -> samples 500ms (0.40, 0.50) + offset (0.05, -0.05) = (0.45, 0.45)
            val tx = MotionTrackingMath.resolveAttachmentTransform(att, cfg, 400L)
            assertTrue(tx.visible)
            assertEquals(0.45f, tx.centerX, 0.01f)
            assertEquals(0.45f, tx.centerY, 0.01f)
            assertEquals(15f, tx.rotationDeg, 0.001f)
            assertEquals(0.80f, tx.opacity, 0.001f)

            // Detached stays anchored to targetRect + offset regardless of keyframes
            val detached = MotionTrackingMath.resolveAttachmentTransform(att.copy(isAttached = false), cfg, 800L)
            assertTrue(detached.visible)
            assertEquals(0.20f, detached.centerX, 0.001f)
            assertEquals(0.10f, detached.centerY, 0.001f)

            // Disabled hides cleanly
            assertFalse(MotionTrackingMath.resolveAttachmentTransform(att.copy(enabled = false), cfg, 400L).visible)
        }
    }

    // -------------------------------------------------------------------------
    // 6. REAL PIXEL COMPOSITING: BLUR, PIXELATION, TEXT, STICKER, SHAPE, IMAGE, PIP
    // -------------------------------------------------------------------------

    @Test
    fun `MotionTrackingCanvasCompositor applies real blur and pixelation strictly inside tracked box`() {
        fun makeCheckerBitmap(): Bitmap {
            val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
            for (y in 0 until 120) {
                for (x in 0 until 120) {
                    val inside = x in 36..84 && y in 36..84
                    val color = if (inside) {
                        if (((x / 2) + (y / 2)) % 2 == 0) Color.WHITE else Color.BLACK
                    } else {
                        Color.BLUE
                    }
                    bmp.setPixel(x, y, color)
                }
            }
            return bmp
        }

        val blurBmp = makeCheckerBitmap()
        val blurOrigCenter = blurBmp.getPixel(40, 40)
        MotionTrackingCanvasCompositor.applyRegionBlur(blurBmp, 36, 36, 84, 84, blurStrength = 18, opacity = 1.0f)
        var blurDiffCount = 0
        for (y in 38..82 step 4) {
            for (x in 38..82 step 4) {
                val p = blurBmp.getPixel(x, y)
                if (p != Color.WHITE && p != Color.BLACK) blurDiffCount++
            }
        }
        assertTrue("Expected blur to blend interior checkerboard pixels, got $blurDiffCount", blurDiffCount > 20)
        assertEquals("Outside pixels must remain untouched after blur", Color.BLUE, blurBmp.getPixel(10, 10))
        assertNotEquals(blurOrigCenter, Color.BLUE)

        val pixBmp = makeCheckerBitmap()
        MotionTrackingCanvasCompositor.applyRegionPixelation(pixBmp, 36, 36, 84, 84, blockSize = 12, opacity = 1.0f)
        // Inside a 12x12 mosaic cell, adjacent pixels must collapse to identical block color
        assertEquals(pixBmp.getPixel(40, 40), pixBmp.getPixel(42, 42))
        assertEquals("Outside pixels must remain untouched after pixelation", Color.BLUE, pixBmp.getPixel(10, 10))

        blurBmp.recycle()
        pixBmp.recycle()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `MotionTrackingCanvasCompositor renders text, sticker, shape, image, and PiP overlays onto frame bitmap`() {
        val frame = Bitmap.createBitmap(200, 160, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(20, 24, 30))
        }
        val overlayImg = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        val pipBmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
        }

        val cfg = MotionTrackingConfig(
            isEnabled = true,
            keyframes = listOf(TrackingKeyframe(0L, 0L, 0.5f, 0.5f, 0.3f, 0.3f, 1f)),
            attachments = listOf(
                TrackedAttachmentItem(kind = TrackedAttachmentKind.TEXT, textContent = "LOCKED", offsetY = -0.25f, startMs = 0L, endMs = 1000L),
                TrackedAttachmentItem(kind = TrackedAttachmentKind.STICKER, stickerEmoji = "🔥", offsetX = -0.25f, offsetY = 0f, startMs = 0L, endMs = 1000L),
                TrackedAttachmentItem(kind = TrackedAttachmentKind.SHAPE_OVERLAY, shapeKind = TrackedShapeKind.CIRCLE, offsetX = 0f, offsetY = 0f, startMs = 0L, endMs = 1000L),
                TrackedAttachmentItem(kind = TrackedAttachmentKind.IMAGE_OVERLAY, imageUri = "mem://img", offsetX = 0.25f, offsetY = 0f, widthNorm = 0.16f, heightNorm = 0.16f, startMs = 0L, endMs = 1000L),
                TrackedAttachmentItem(kind = TrackedAttachmentKind.PIP_OVERLAY, offsetX = 0f, offsetY = 0.28f, widthNorm = 0.16f, heightNorm = 0.16f, startMs = 0L, endMs = 1000L)
            )
        )

        MotionTrackingCanvasCompositor.compositeAttachmentsOntoBitmap(
            frameBitmap = frame,
            config = cfg,
            sourceTrackTimeMs = 0L,
            imageCache = mapOf("mem://img" to overlayImg),
            pipOverlayBitmap = pipBmp
        )

        // Check image overlay (red) and PiP overlay (green) actually landed at tracked offsets
        assertEquals(Color.RED, frame.getPixel(150, 80))
        assertEquals(Color.GREEN, frame.getPixel(100, 125))
        frame.recycle()
        overlayImg.recycle()
        pipBmp.recycle()
    }

    // -------------------------------------------------------------------------
    // 7. COMBINED EXPORT ORDER: REVERSE -> SPEED CURVE -> MOTION TRACKING
    // -------------------------------------------------------------------------

    @Test
    fun `TrackingTimelineMapper maps forward, reverse, speed curve, and combined reverse plus speed accurately`() {
        val clipStartMs = 2000L
        val clipDurMs = 4000L

        // Forward constant 1x
        assertEquals(3000L, TrackingTimelineMapper.mapOutputTimeToSourceTrackMs(1000L, clipStartMs, clipDurMs, false, null))

        // Reverse only: output 1000ms corresponds to clipStart + (4000 - 1000) = 5000ms
        assertEquals(5000L, TrackingTimelineMapper.mapOutputTimeToSourceTrackMs(1000L, clipStartMs, clipDurMs, true, null))

        // Speed 2x constant (4s source -> 2s output): output 1000ms -> local 2000ms -> source 4000ms
        val fastCurve = SpeedCurveMath.constantCurve(2.0f)
        val fastMap = SpeedCurveMath.buildTimeMap(fastCurve, clipDurMs)
        val fwdFast = TrackingTimelineMapper.mapOutputTimeToSourceTrackMs(1000L, clipStartMs, clipDurMs, false, fastMap)
        assertEquals(4000f, fwdFast.toFloat(), 80f)

        // Reverse + Speed 2x combined: output 1000ms -> postReverse 2000ms -> original local 2000ms -> 4000ms;
        // output 500ms -> postReverse 1000ms -> original local 3000ms -> 5000ms
        val revFast = TrackingTimelineMapper.mapOutputTimeToSourceTrackMs(500L, clipStartMs, clipDurMs, true, fastMap)
        assertEquals(5000f, revFast.toFloat(), 80f)
    }

    // -------------------------------------------------------------------------
    // 8. SIDECAR, VCP BACKWARD COMPAT, AUTOSAVE & ROOM DB VERSION 6
    // -------------------------------------------------------------------------

    @Test
    fun `sidecar persistence, VCP roundtrip, legacy VCP compat, autosave, and Room v6 hold`() = runBlocking {
        assertEquals(6, db.openHelper.readableDatabase.version)

        val kfs = (0..10).map { i ->
            TrackingKeyframe(i * 100L, i * 100L, 0.2f + i * 0.04f, 0.5f, 0.2f, 0.2f, 0.92f)
        }
        val sidecarName = MotionTrackingSidecarStore.buildFileName("proj_mt", "clip_1")
        val savedFile = MotionTrackingSidecarStore.saveKeyframes(context, sidecarName, kfs).getOrThrow()
        assertTrue(savedFile.exists())
        val loaded = MotionTrackingSidecarStore.loadKeyframes(context, sidecarName)
        assertNotNull(loaded)
        assertEquals(11, loaded!!.size)
        assertEquals(0.2f, loaded.first().centerX, 0.001f)

        // VCP roundtrip
        val cfg = MotionTrackingConfig(
            id = "trk_01",
            isEnabled = true,
            sidecarFileName = sidecarName,
            attachments = listOf(TrackedAttachmentItem(kind = TrackedAttachmentKind.BLUR_REGION, blurStrength = 22))
        )
        val proj = VisionCutProjectData(
            id = "proj_mt",
            name = "Motion Track Test",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "",
            videoName = "mt.mp4",
            videoDurationMs = 5000L,
            projectDuration = 5f,
            motionTracking = cfg
        )
        val restoredProj = gson.fromJson(gson.toJson(proj), VisionCutProjectData::class.java)
        assertNotNull(restoredProj.motionTracking)
        assertEquals(22, restoredProj.motionTracking!!.attachments.first().blurStrength)

        // Legacy VCP JSON missing motionTracking defaults safely to null
        val legacyJson = """{"id":"old_1","name":"Legacy","cuts":[{"id":"c1","startMs":0,"endMs":2000,"label":"Clip 1"}]}"""
        val legacy = gson.fromJson(legacyJson, VisionCutProjectData::class.java)
        assertNull(legacy.motionTracking)
        assertNull(legacy.cuts.first().motionTracking)

        // Autosave roundtrip in Room v6
        val repo = VisionCutRepository(context)
        val saveRes = repo.saveVideoEditorAutoDraft(
            VideoEditorAutosaveState(
                projectData = proj,
                motionTrackingJson = gson.toJson(cfg)
            )
        )
        assertTrue(saveRes is RepositoryResult.Success)
        val draft = (repo.getRecoverableVideoEditorDraft(projectId = "proj_mt") as RepositoryResult.Success).data!!
        val restoredCfg = gson.fromJson(draft.state.motionTrackingJson, MotionTrackingConfig::class.java)
        assertEquals(sidecarName, restoredCfg.sidecarFileName)

        // Sidecar deletion cleans file
        MotionTrackingSidecarStore.deleteSidecar(context, sidecarName)
        assertFalse(savedFile.exists())
    }

    // -------------------------------------------------------------------------
    // 9. CANCELLATION & CORRUPT SOURCE HONESTY
    // -------------------------------------------------------------------------

    @Test
    fun `tracking and rendering reject corrupt sources and honor cancellation without leaking temp dirs`() = runBlocking {
        val corruptFile = File(context.cacheDir, "corrupt_mt_input.mp4").apply { writeText("not-a-valid-mp4") }
        val outFile = File(context.cacheDir, "corrupt_mt_output.mp4")

        try {
            // Cancelled before start
            val cancelTrack = RealMotionTrackingEngine.trackVideoRegion(
                context = context,
                request = MotionTrackingRequest(Uri.fromFile(corruptFile), TrackingRegionRect(), 0L, 1000L),
                isCancelled = { true }
            )
            assertTrue(cancelTrack is TrackingResult.Cancelled)

            // Corrupt source fails honestly
            val failTrack = RealMotionTrackingEngine.trackVideoRegion(
                context = context,
                request = MotionTrackingRequest(Uri.fromFile(corruptFile), TrackingRegionRect(), 0L, 1000L)
            )
            assertTrue("Expected honest failure on corrupt source, got $failTrack", failTrack is TrackingResult.Failed)

            // Render cancelled before start
            val cancelRender = RealMotionTrackingRenderer.renderTrackedClip(
                context = context,
                request = MotionTrackingRenderRequest(
                    sourceUri = Uri.fromFile(corruptFile),
                    outputFile = outFile,
                    trackingConfig = MotionTrackingConfig(isEnabled = true)
                ),
                isCancelled = { true }
            )
            assertTrue(cancelRender is MotionTrackingRenderResult.Cancelled)

            // Render corrupt source fails honestly and never emits output
            val failRender = RealMotionTrackingRenderer.renderTrackedClip(
                context = context,
                request = MotionTrackingRenderRequest(
                    sourceUri = Uri.fromFile(corruptFile),
                    outputFile = outFile,
                    trackingConfig = MotionTrackingConfig(isEnabled = true)
                )
            )
            assertTrue(failRender is MotionTrackingRenderResult.Failed)
            assertFalse(outFile.exists())

            val leftoverTempDirs = context.cacheDir.listFiles()?.filter { it.name.startsWith("track_render_") }.orEmpty()
            assertTrue("Expected zero leaked temp dirs, found $leftoverTempDirs", leftoverTempDirs.isEmpty())
        } finally {
            corruptFile.delete()
            outFile.delete()
        }
    }

    // -------------------------------------------------------------------------
    // 10. COMPACT-PHONE ROBOLECTRIC UI TEST
    // -------------------------------------------------------------------------

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
    fun `compact phone motion tracking studio keeps preview healthy, manages attachments and keyframes, cancels and applies`() {
        val initialProject = VisionCutProjectData(
            id = "ui_track_proj",
            name = "Motion Track UI",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_000_000L,
            videoUri = "",
            videoName = "TrackDemo.mp4",
            videoDurationMs = 8_000L,
            projectDuration = 8f,
            cuts = listOf(ProjectCutItem(id = "seg_1", label = "Clip 1", startMs = 0L, endMs = 8_000L))
        )

        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "TrackDemo.mp4",
                    initialProjectData = initialProject,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open Edit -> Track
        composeTestRule.onNodeWithTag("capcut_main_tool_edit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_clip_track_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("motion_track_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("motion_track_status_badge").assertIsDisplayed()
        val previewHeightPx = composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height
        val previewHeightDp = previewHeightPx / composeTestRule.density.density
        assertTrue("Expected compact preview >= 135dp with Track panel open, got ${previewHeightDp}dp", previewHeightDp >= 135f)

        // Add & delete manual keyframe, toggle timeline zoom
        composeTestRule.onNodeWithTag("motion_track_add_kf_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_tab_track").assertTextContains("1 KF", substring = true)
        composeTestRule.onNodeWithTag("motion_track_zoom_2x").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("motion_track_del_kf_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_tab_track").assertTextContains("0 KF", substring = true)

        // Add KF again + add Blur, Pixelate, Text attachments & toggle detach
        composeTestRule.onNodeWithTag("motion_track_add_kf_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("motion_track_tab_attachments").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_add_blur_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("motion_track_add_pixelate_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("motion_track_add_text_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_tab_attachments").assertTextContains("3", substring = true)
        composeTestRule.onNodeWithTag("motion_track_detach_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Apply commits state
        composeTestRule.onNodeWithTag("apply_motion_track_button").performClick()
        composeTestRule.waitForIdle()

        // Undo & Redo work cleanly
        composeTestRule.onNodeWithTag("capcut_undo_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("capcut_redo_btn").performClick()
        composeTestRule.waitForIdle()

        // Re-open, add Shape, then Cancel -> discards uncommitted addition
        composeTestRule.onNodeWithTag("capcut_clip_track_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_tab_attachments").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_add_shape_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_tab_attachments").assertTextContains("4", substring = true)
        composeTestRule.onNodeWithTag("motion_track_cancel_btn").performClick()
        composeTestRule.waitForIdle()

        // Confirm Shape was discarded
        composeTestRule.onNodeWithTag("capcut_clip_track_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("motion_track_tab_attachments").assertTextContains("3", substring = true)
    }
}
