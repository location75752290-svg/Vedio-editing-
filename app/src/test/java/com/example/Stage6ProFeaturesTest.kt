package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.domain.db.AppDatabase
import com.example.domain.db.DatabaseMigrations
import com.example.domain.model.ClipEffectsConfig
import com.example.domain.model.ClipTransitionConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.engine.AutoCaptionEngine
import com.example.engine.CaptionItem
import com.example.engine.CaptionStyleConfig
import com.example.engine.ColorGradingConfig
import com.example.engine.GlSecondaryVideoFrameSource
import com.example.engine.MultitrackTimelineState
import com.example.engine.ProjectFileManager
import com.example.engine.Stage6ExportPlanBuilder
import com.example.engine.Stage6PerClipEffectsEngine
import com.example.engine.Stage6PipEngine
import com.example.engine.Stage6TextEngine
import com.example.engine.Stage6TransitionEngine
import com.example.engine.TimelineOverlayClip
import com.example.ui.components.AutoCaptionEditorPanel
import com.example.ui.components.SerpMultitrackTimeline
import com.example.ui.components.Stage6OverlayPipStudioPanel
import com.example.ui.components.Stage6TextStudioPanel
import com.example.ui.components.Stage6TransitionStudioPanel
import com.example.ui.components.TimelineCaptionSpan
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class Stage6ProFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. REAL VIDEO TRANSITIONS (ALL 10 TYPES, OVERLAP, EXPORT PLAN, A/V SYNC)
    // =========================================================================

    @Test
    fun testAll10RequiredTransitionTypesEvaluateDeterministically() {
        val expectedTypes = listOf(
            ClipTransitionConfig.TYPE_CROSS_DISSOLVE,
            ClipTransitionConfig.TYPE_FADE_IN,
            ClipTransitionConfig.TYPE_FADE_OUT,
            ClipTransitionConfig.TYPE_WIPE_LEFT,
            ClipTransitionConfig.TYPE_WIPE_RIGHT,
            ClipTransitionConfig.TYPE_WIPE_UP,
            ClipTransitionConfig.TYPE_WIPE_DOWN,
            ClipTransitionConfig.TYPE_SLIDE_LEFT,
            ClipTransitionConfig.TYPE_SLIDE_RIGHT,
            ClipTransitionConfig.TYPE_ZOOM
        )
        assertEquals(expectedTypes, Stage6TransitionEngine.REQUIRED_TRANSITION_TYPES)

        expectedTypes.forEach { tType ->
            val cfg = ClipTransitionConfig(type = tType, durationMs = 800L, enabled = true)
            val startEval = Stage6TransitionEngine.evaluateTransitionTransforms(cfg.type, cfg.direction, 0f)
            val midEval = Stage6TransitionEngine.evaluateTransitionTransforms(cfg.type, cfg.direction, 0.5f)
            val endEval = Stage6TransitionEngine.evaluateTransitionTransforms(cfg.type, cfg.direction, 1f)

            assertTrue("Expected finite alpha at start for $tType", startEval.outgoingAlpha in 0f..1f)
            assertTrue("Expected finite alpha at mid for $tType", midEval.incomingAlpha in 0f..1f)
            assertTrue("Expected incoming visible by end for $tType", endEval.incomingAlpha >= 0.99f || tType == ClipTransitionConfig.TYPE_FADE_OUT)
        }

        val wipeUp = Stage6TransitionEngine.evaluateTransitionTransforms(
            ClipTransitionConfig.TYPE_WIPE_UP, "Up", 0.5f
        )
        assertEquals("Up", wipeUp.wipeDirection)
        assertEquals(0.5f, wipeUp.wipeProgress, 0.001f)

        val slideRight = Stage6TransitionEngine.evaluateTransitionTransforms(
            ClipTransitionConfig.TYPE_SLIDE_RIGHT, "Right", 0.5f
        )
        assertTrue("Slide Right should shift outgoing +X and incoming -X", slideRight.outgoingOffsetXFraction > 0f && slideRight.incomingOffsetXFraction < 0f)

        val zoom = Stage6TransitionEngine.evaluateTransitionTransforms(
            ClipTransitionConfig.TYPE_ZOOM, "Left", 0.5f
        )
        assertTrue("Zoom transition should magnify outgoing > 1.0", zoom.outgoingScale > 1.05f)
    }

    @Test
    fun testAdjacentOverlapLayoutAndExportPlanPreserveAvSyncAndClipOrder() {
        val seg1 = ProjectCutItem(
            id = "c1",
            startMs = 0L,
            endMs = 4000L,
            label = "Clip 1",
            incomingTransition = ClipTransitionConfig(ClipTransitionConfig.TYPE_FADE_IN, durationMs = 400L, enabled = true),
            transitionToNext = ClipTransitionConfig(ClipTransitionConfig.TYPE_CROSS_DISSOLVE, durationMs = 1000L, enabled = true),
            colorGrading = ColorGradingConfig(exposure = 0.6f),
            clipEffects = ClipEffectsConfig(brightness = 18f, capCutFx = "VHS", enabled = true)
        )
        val seg2 = ProjectCutItem(
            id = "c2",
            startMs = 4000L,
            endMs = 8000L,
            label = "Clip 2",
            transitionToNext = ClipTransitionConfig(ClipTransitionConfig.TYPE_SLIDE_LEFT, durationMs = 1200L, enabled = true),
            colorGrading = ColorGradingConfig(saturation = 1.4f),
            clipEffects = ClipEffectsConfig(brightness = -12f, blurAmount = 25f, enabled = true)
        )
        val seg3 = ProjectCutItem(
            id = "c3",
            startMs = 8000L,
            endMs = 11000L,
            label = "Clip 3",
            transitionToNext = ClipTransitionConfig(ClipTransitionConfig.TYPE_FADE_OUT, durationMs = 500L, enabled = true)
        )

        val plan = Stage6ExportPlanBuilder.buildPlan(
            segments = listOf(seg1, seg2, seg3),
            sourceVideoUri = "content://media/video/101",
            a1Audible = true,
            a1GainPercent = 100f,
            a1PanBalance = 0f
        )

        // Total duration = 4000 + 4000 + 3000 - (1000 + 1200) = 8800ms
        assertEquals(8800L, plan.totalDurationMs)
        assertEquals(2, plan.v1Layout.junctions.size)

        // Junction 0 starts at 4000 - 1000 = 3000ms
        val j0 = plan.v1Layout.junctions[0]
        assertEquals(3000L, j0.timelineStartMs)
        assertEquals(1000L, j0.overlapMs)
        assertEquals(ClipTransitionConfig.TYPE_CROSS_DISSOLVE, j0.transition.type)

        // Incoming A1 crossfade placements must align identically with junction timelineStartMs
        assertEquals(2, plan.incomingTransitionAudioPlacements.size)
        assertEquals(3000L, plan.incomingTransitionAudioPlacements[0].clip.timelineStartMs)
        assertEquals(1.0f, plan.incomingTransitionAudioPlacements[0].clip.fadeInSec, 0.01f)
        assertEquals(4000L, plan.incomingTransitionAudioPlacements[0].clip.sourceStartMs)
        assertEquals(5000L, plan.incomingTransitionAudioPlacements[0].clip.sourceEndMs)

        // Verify outgoing fade-out duration map matches overlap
        assertEquals(1000L, plan.outgoingJunctionFadeOutMsBySegmentIndex[0])
        assertEquals(1200L, plan.outgoingJunctionFadeOutMsBySegmentIndex[1])

        // Reversing order (c3 then c1 with no transition) shifts timeline cleanly
        val reorderedPlan = Stage6ExportPlanBuilder.buildPlan(
            segments = listOf(seg3.copy(transitionToNext = null), seg1.copy(incomingTransition = null, transitionToNext = null)),
            sourceVideoUri = "content://media/video/101",
            a1Audible = true,
            a1GainPercent = 100f,
            a1PanBalance = 0f
        )
        assertEquals(7000L, reorderedPlan.totalDurationMs)
        assertEquals(0L, reorderedPlan.videoChunks[0].timelineOffsetMs)
        assertEquals(3000L, reorderedPlan.videoChunks[1].timelineOffsetMs)
    }

    @Test
    fun testOverlapClampingProtectsShortAdjacentClips() {
        val shortA = ProjectCutItem(id = "a", startMs = 0L, endMs = 1000L)
        val shortB = ProjectCutItem(id = "b", startMs = 1000L, endMs = 3000L)
        val clamped = Stage6TransitionEngine.clampOverlapForPair(shortA, shortB, 2000L)
        assertEquals(500L, clamped) // capped at min(durA/2, durB/2) = 500ms
    }

    // =========================================================================
    // 2. MULTIPLE INDEPENDENT TEXT LAYERS
    // =========================================================================

    @Test
    fun testMultipleIndependentTextLayersEditingAndBitmapRender() {
        val layer1 = ProjectTextOverlay(
            id = "t1",
            text = "Opening Title",
            startMs = 0L,
            endMs = 4000L,
            positionX = 0.5f,
            positionY = 0.25f,
            colorHex = "#FFD700",
            fontSizeSp = 34f,
            fontStyle = "Serif",
            alignment = "Left",
            strokeWidth = 3f,
            strokeColorHex = "#000000",
            backgroundColorHex = "#80111111",
            entryAnimation = "Fade In",
            textAnimation = "Pulse",
            zOrder = 0
        )
        val layer2 = ProjectTextOverlay(
            id = "t2",
            text = "Second Subtitle Layer",
            startMs = 1500L,
            endMs = 6000L,
            positionX = 0.5f,
            positionY = 0.78f,
            colorHex = "#00E5FF",
            fontSizeSp = 24f,
            fontStyle = "Mono",
            alignment = "Right",
            rotationDegrees = -8f,
            scale = 1.2f,
            entryAnimation = "Typewriter",
            zOrder = 1
        )

        // Modifying layer1 does NOT mutate layer2
        val editedLayer1 = layer1.copy(text = "Updated Header", rotationDegrees = 12f, colorHex = "#FF4081")
        val allLayers = listOf(editedLayer1, layer2)
        assertEquals("Second Subtitle Layer", allLayers[1].text)
        assertEquals("#00E5FF", allLayers[1].colorHex)
        assertEquals("Mono", allLayers[1].fontStyle)

        // Timing visibility
        val at500ms = Stage6TextEngine.activeLayersAtMs(allLayers, 500L)
        assertEquals(1, at500ms.size)
        assertEquals("t1", at500ms[0].layer.id)

        val at2000ms = Stage6TextEngine.activeLayersAtMs(allLayers, 2000L)
        assertEquals(2, at2000ms.size)
        assertTrue("Typewriter layer at 2000ms should have partial visibleText", at2000ms[1].visibleText.length <= layer2.text.length)

        // Duplicate & Z-order reorder
        val dup = Stage6TextEngine.duplicateLayer(editedLayer1, maxDurationMs = 8000L)
        assertTrue(dup.id != editedLayer1.id)
        assertEquals(editedLayer1.text, dup.text)

        val reordered = Stage6TextEngine.reorderLayerZ(allLayers, "t1", bringForward = true)
        assertEquals("t2", reordered.sortedBy { it.zOrder }[0].id)
        assertEquals("t1", reordered.sortedBy { it.zOrder }[1].id)

        // Multi-layer bitmap composition at 2000ms vs inactive 9000ms + deterministic cache key
        val keyAt2000 = Stage6TextEngine.multiTextCacheKey(allLayers, 2000L, 360, 640)
        val keyAt9000 = Stage6TextEngine.multiTextCacheKey(allLayers, 9000L, 360, 640)
        assertNotNull(keyAt2000)
        assertNull(keyAt9000)

        val activeBmp = Stage6TextEngine.renderMultiTextLayersBitmap(allLayers, 2000L, 360, 640)
        assertEquals(360, activeBmp.width)
        assertEquals(640, activeBmp.height)
        assertFalse(activeBmp.isRecycled)
        activeBmp.recycle()

        val inactiveBmp = Stage6TextEngine.renderMultiTextLayersBitmap(allLayers, 9000L, 360, 640)
        assertEquals(1, inactiveBmp.width) // Shared 1x1 empty bitmap reused
    }

    // =========================================================================
    // 3. PROFESSIONAL CAPTIONS (SPLIT, MERGE, STEPPERS, OUTLINE, SRT IMPORT)
    // =========================================================================

    @Test
    fun testCaptionSplitMergeTimingAndSrtImportRoundTrip() {
        val sampleSrt = """
            1
            00:00:00,500 --> 00:00:03,500
            Welcome to StoryForge editor

            2
            00:00:04,000 --> 00:00:07,200
            Create cinematic videos fast

            INVALID_BLOCK_WITHOUT_TIMECODE
            Should be ignored safely
        """.trimIndent()

        val parsed = AutoCaptionEngine.parseSrt(sampleSrt)
        assertEquals(2, parsed.size)
        assertEquals(500L, parsed[0].startMs)
        assertEquals(3500L, parsed[0].endMs)
        assertEquals("Welcome to StoryForge editor", parsed[0].text)
        assertEquals(4, parsed[0].words.size)

        // Export SRT and re-import round trip
        val exported = AutoCaptionEngine.formatToSrt(parsed)
        val reparsed = AutoCaptionEngine.parseSrt(exported)
        assertEquals(2, reparsed.size)
        assertEquals("Create cinematic videos fast", reparsed[1].text)

        // Split segment 0 -> becomes 3 segments total
        val afterSplit = AutoCaptionEngine.splitCaptionSegment(parsed, parsed[0].id)
        assertEquals(3, afterSplit.size)
        assertEquals("Welcome to", afterSplit[0].text)
        assertEquals("StoryForge editor", afterSplit[1].text)
        assertEquals(afterSplit[0].endMs, afterSplit[1].startMs)

        // Merge back -> 2 segments again
        val afterMerge = AutoCaptionEngine.mergeCaptionWithNext(afterSplit, afterSplit[0].id)
        assertEquals(2, afterMerge.size)
        assertEquals("Welcome to StoryForge editor", afterMerge[0].text)

        // Step timing -0.1s / +0.1s
        val stepped = AutoCaptionEngine.updateCaptionTiming(
            afterMerge,
            afterMerge[0].id,
            newStartMs = 400L,
            newEndMs = 3600L,
            maxDurationMs = 10_000L
        )
        assertEquals(400L, stepped[0].startMs)
        assertEquals(3600L, stepped[0].endMs)

        // Outline stroke updates caption cache key & renders clean export bitmap
        val styleNoOutline = CaptionStyleConfig(outlineEnabled = false, showBackground = false)
        val styleWithOutline = CaptionStyleConfig(outlineEnabled = true, outlineWidthPx = 6f, showBackground = false)
        val keyPlain = AutoCaptionEngine.captionCacheKey(stepped, 1500L, styleNoOutline, 480, 270)
        val keyOutline = AutoCaptionEngine.captionCacheKey(stepped, 1500L, styleWithOutline, 480, 270)
        assertNotNull(keyPlain)
        assertNotNull(keyOutline)
        assertFalse(keyPlain == keyOutline)

        val noOutlineBmp = AutoCaptionEngine.renderCaptionBitmap(
            captions = stepped,
            currentMs = 1500L,
            style = styleNoOutline,
            width = 480,
            height = 270
        )
        val withOutlineBmp = AutoCaptionEngine.renderCaptionBitmap(
            captions = stepped,
            currentMs = 1500L,
            style = styleWithOutline,
            width = 480,
            height = 270
        )
        assertEquals(480, noOutlineBmp.width)
        assertEquals(270, noOutlineBmp.height)
        assertEquals(480, withOutlineBmp.width)
        assertEquals(270, withOutlineBmp.height)
        noOutlineBmp.recycle()
        withOutlineBmp.recycle()
    }

    // =========================================================================
    // 4. REAL VIDEO PiP & V2 OVERLAYS + ORPHAN URI PROTECTION
    // =========================================================================

    @Test
    fun testVideoPipCropModesDecoderLimitZOrderAndOrphanProtection() {
        val pip1 = TimelineOverlayClip(
            id = "v2_1",
            label = "Facecam.mp4",
            uri = "file:///data/user/0/com.visioncutai.editor/files/media/video/facecam.mp4",
            isVideo = true,
            timelineStartMs = 1000L,
            durationMs = 4000L,
            anchorX = 0.78f,
            anchorY = 0.78f,
            scale = 0.35f,
            rotationDegrees = 15f,
            opacity = 0.9f,
            cropMode = "1:1",
            zOrder = 0
        )
        val pip2 = pip1.copy(id = "v2_2", label = "B-Roll.mp4", zOrder = 1)
        val pip3 = pip1.copy(id = "v2_3", label = "Reaction.mp4", zOrder = 2)
        val img4 = pip1.copy(id = "v2_4", label = "Logo.png", isVideo = false, uri = "file:///media/images/logo.png", zOrder = 3)

        // Decoder warning threshold (> 2 enabled video PiPs)
        assertFalse(Stage6PipEngine.exceedsRecommendedVideoPipDecoders(listOf(pip1, pip2, img4)))
        assertTrue(Stage6PipEngine.exceedsRecommendedVideoPipDecoders(listOf(pip1, pip2, pip3)))

        // Corner presets & NDC anchor transform
        val (tlx, tly) = Stage6PipEngine.applyCornerPreset("Top-Left")
        val (ndcX, ndcY) = Stage6PipEngine.computeMedia3NdcAnchor(tlx, tly)
        assertTrue("Top-Left should map to negative X NDC and positive Y NDC", ndcX < 0f && ndcY > 0f)

        // Visibility at timestamps
        val hiddenSpec = Stage6PipEngine.computeOverlaySettingsAtMs(pip1, 500L)
        assertFalse(hiddenSpec.isVisible)
        assertEquals(0f, hiddenSpec.alpha, 0.001f)

        val visibleSpec = Stage6PipEngine.computeOverlaySettingsAtMs(pip1, 2500L)
        assertTrue(visibleSpec.isVisible)
        assertEquals(0.9f, visibleSpec.alpha, 0.001f)
        assertEquals(15f, visibleSpec.rotationDegrees, 0.001f)

        // Crop modes
        assertEquals(1080 to 1080, GlSecondaryVideoFrameSource.computeCropDimensions(1920, 1080, "1:1"))
        assertEquals(1080 to 607, GlSecondaryVideoFrameSource.computeCropDimensions(1080, 1920, "16:9"))
        val circleBounds = GlSecondaryVideoFrameSource.computeNormalizedCropBounds(1920, 1080, "Circle")
        assertTrue("Circle crop on 16:9 video should crop horizontally (left > 0)", circleBounds[0] > 0.1f && circleBounds[2] < 0.9f)

        // Z-order reorder
        val reordered = Stage6PipEngine.reorderOverlayZ(listOf(pip1, pip2), "v2_1", bringForward = true)
        assertEquals("v2_2", reordered.sortedBy { it.zOrder }[0].id)
        assertEquals("v2_1", reordered.sortedBy { it.zOrder }[1].id)

        // Legacy PiP migration
        val migrated = Stage6PipEngine.migrateLegacyPipIfNeeded(
            legacyPipUri = "file:///legacy/pip.png",
            overlayClips = emptyList(),
            defaultDurationMs = 5000L
        )
        assertEquals(1, migrated.size)
        assertEquals("v2_legacy_pip", migrated[0].id)

        // Orphan cleanup protection preserves V2 video/image URIs
        val projectData = VisionCutProjectData(
            id = "p_stage6",
            name = "Stage 6 Project",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "file:///main.mp4",
            videoDurationMs = 10_000L,
            multitrackState = MultitrackTimelineState(overlayClips = listOf(pip1, img4))
        )
        val referenced = ProjectFileManager.collectReferencedMediaUris(projectData)
        assertTrue(referenced.contains(pip1.uri))
        assertTrue(referenced.contains(img4.uri))
    }

    // =========================================================================
    // 5. PER-CLIP EFFECTS ISOLATION, PERSISTENCE & ROOM V6 PRESERVATION
    // =========================================================================

    @Test
    fun testPerClipEffectsIsolationVcpPersistenceAndRoomVersion6() {
        val clip1Effects = ClipEffectsConfig(
            brightness = 22f,
            contrast = 15f,
            blurAmount = 35f,
            capCutFx = "Retro Film",
            clipAnimation = "Shake",
            effectStartOffsetMs = 500L,
            effectEndOffsetMs = 2500L,
            enabled = true
        )
        val clip2Effects = ClipEffectsConfig(
            brightness = -10f,
            blurAmount = 0f,
            capCutFx = "None",
            enabled = true
        )
        val clip1 = ProjectCutItem(id = "s1", startMs = 0L, endMs = 4000L, label = "Clip 1", clipEffects = clip1Effects)
        val clip2 = ProjectCutItem(id = "s2", startMs = 4000L, endMs = 8000L, label = "Clip 2", clipEffects = clip2Effects)

        // Effect duration window validation on clip1
        assertFalse(clip1Effects.isEffectActiveAtClipRelativeMs(200L, 4000L))
        assertTrue(clip1Effects.isEffectActiveAtClipRelativeMs(1200L, 4000L))
        assertFalse(clip1Effects.isEffectActiveAtClipRelativeMs(3000L, 4000L))

        // Summary labels stay isolated per clip
        val s1Parts = Stage6PerClipEffectsEngine.effectsSummaryParts(clip1)
        val s2Parts = Stage6PerClipEffectsEngine.effectsSummaryParts(clip2)
        assertTrue(s1Parts.contains("Retro Film") && s1Parts.contains("Blur 35") && s1Parts.contains("Shake"))
        assertFalse(s2Parts.contains("Retro Film"))

        // SerpProGrade conversion respects enabled flag
        val disabledGrade = Stage6PerClipEffectsEngine.toSerpProGrade(clip1Effects.copy(enabled = false))
        assertEquals(0f, disabledGrade.brightness, 0.001f)
        val enabledGrade = Stage6PerClipEffectsEngine.toSerpProGrade(clip1Effects)
        assertTrue(enabledGrade.brightness > 0f)

        // Full Stage 6 JSON persistence round-trip (VCP & Autosave)
        val textLayer = ProjectTextOverlay(
            id = "txt_1",
            text = "Title",
            startMs = 0L,
            endMs = 2000L,
            alignment = "Left",
            strokeWidth = 2f
        )
        val v2Clip = TimelineOverlayClip(
            id = "pip_1",
            label = "Pip.mp4",
            uri = "content://pip/1",
            isVideo = true,
            timelineStartMs = 200L,
            durationMs = 2000L
        )
        val project = VisionCutProjectData(
            id = "p1",
            name = "Stage 6",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "file:///main.mp4",
            videoDurationMs = 8000L,
            cuts = listOf(clip1, clip2),
            text = listOf(textLayer),
            multitrackState = MultitrackTimelineState(textClips = listOf(textLayer), overlayClips = listOf(v2Clip))
        )
        val gson = Gson()
        val restored = gson.fromJson(gson.toJson(project), VisionCutProjectData::class.java)
        assertEquals("Retro Film", restored.cuts[0].clipEffects?.capCutFx)
        assertEquals("None", restored.cuts[1].clipEffects?.capCutFx)
        assertEquals("Left", restored.text[0].alignment)
        assertEquals(true, restored.multitrackState?.overlayClips?.get(0)?.isVideo)

        val autosave = VideoEditorAutosaveState(projectData = project)
        val restoredAuto = gson.fromJson(gson.toJson(autosave), VideoEditorAutosaveState::class.java)
        assertEquals(2, restoredAuto.projectData.cuts.size)
        assertEquals(35f, restoredAuto.projectData.cuts[0].clipEffects?.blurAmount ?: 0f, 0.01f)

        // Room Database v7 + preserved v6->v7 migrations invariant check
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(appContext, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(7, db.openHelper.readableDatabase.version)
            assertTrue(DatabaseMigrations.ALL_MIGRATIONS.any { it.endVersion == 6 })
            assertTrue(DatabaseMigrations.ALL_MIGRATIONS.any { it.endVersion == 7 })
        } finally {
            db.close()
        }
    }

    // =========================================================================
    // 6. COMPOSE UI INTERACTION TESTS FOR STAGE 6 PANELS & TIMELINE
    // =========================================================================

    @Test
    fun testStage6TransitionStudioPanelUiAppliesTransitionToCut() {
        val segs = listOf(
            ProjectCutItem(id = "s1", startMs = 0L, endMs = 4000L, label = "Clip 1"),
            ProjectCutItem(id = "s2", startMs = 4000L, endMs = 8000L, label = "Clip 2")
        )
        var appliedCfg: ClipTransitionConfig? = null

        composeRule.setContent {
            VisionCutTheme {
                var draft by remember {
                    mutableStateOf(ClipTransitionConfig(ClipTransitionConfig.TYPE_CROSS_DISSOLVE, 800L, enabled = true))
                }
                Stage6TransitionStudioPanel(
                    segments = segs,
                    selectedJunctionIndex = 0,
                    onSelectJunctionIndex = {},
                    draftTransition = draft,
                    onDraftChange = { draft = it },
                    onPreviewTransition = {},
                    onApplyToJunction = { appliedCfg = it },
                    onApplyToAllJunctions = {},
                    onRemoveTransition = {},
                    onResetTransition = {},
                    canUndo = true,
                    canRedo = false,
                    onUndo = {},
                    onRedo = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stage6_transition_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("trans_type_wipe_left").performScrollTo().performClick()
        composeRule.onNodeWithTag("trans_apply_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertNotNull(appliedCfg)
        assertEquals(ClipTransitionConfig.TYPE_WIPE_LEFT, appliedCfg!!.type)
    }

    @Test
    fun testStage6TextStudioPanelSupportsAddDuplicateAndConfirmedDelete() {
        composeRule.setContent {
            VisionCutTheme {
                var layers by remember {
                    mutableStateOf(
                        listOf(
                            ProjectTextOverlay(id = "t1", text = "Layer One", startMs = 0L, endMs = 3000L)
                        )
                    )
                }
                var selectedId by remember { mutableStateOf("t1") }

                Stage6TextStudioPanel(
                    layers = layers,
                    selectedLayerId = selectedId,
                    currentTimelineMs = 500L,
                    maxTimelineDurationMs = 10_000L,
                    onSelectLayer = { selectedId = it },
                    onAddLayer = {
                        val added = ProjectTextOverlay(id = "t${layers.size + 1}", text = "New Layer", startMs = 500L, endMs = 3500L, zOrder = layers.size)
                        layers = layers + added
                        selectedId = added.id
                    },
                    onDuplicateLayer = { src ->
                        val dup = Stage6TextEngine.duplicateLayer(src, 10_000L)
                        layers = layers + dup
                        selectedId = dup.id
                    },
                    onUpdateLayer = { upd ->
                        layers = layers.map { if (it.id == upd.id) upd else it }
                    },
                    onDeleteLayer = { delId ->
                        layers = layers.filterNot { it.id == delId }
                        selectedId = layers.firstOrNull()?.id.orEmpty()
                    },
                    onReorderZ = { id, up -> layers = Stage6TextEngine.reorderLayerZ(layers, id, up) },
                    canUndo = false,
                    canRedo = false,
                    onUndo = {},
                    onRedo = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_text_layer_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_layer_chip_1").assertIsDisplayed()

        composeRule.onNodeWithTag("duplicate_text_layer_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_layer_chip_2").assertIsDisplayed()

        composeRule.onNodeWithTag("delete_text_layer_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_text_layer_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun testStage6OverlayPipPanelShowsDecoderWarningAndTriggersPickers() {
        var videoPickerLaunched = false
        var imagePickerLaunched = false
        val threeVideoPips = listOf(
            TimelineOverlayClip(id = "v1", label = "Cam 1", uri = "content://1", isVideo = true, durationMs = 3000L),
            TimelineOverlayClip(id = "v2", label = "Cam 2", uri = "content://2", isVideo = true, durationMs = 3000L),
            TimelineOverlayClip(id = "v3", label = "Cam 3", uri = "content://3", isVideo = true, durationMs = 3000L)
        )

        composeRule.setContent {
            VisionCutTheme {
                Stage6OverlayPipStudioPanel(
                    overlays = threeVideoPips,
                    selectedOverlayId = "v1",
                    maxTimelineDurationMs = 8000L,
                    onSelectOverlay = {},
                    onAddVideoPipClick = { videoPickerLaunched = true },
                    onAddImageOverlayClick = { imagePickerLaunched = true },
                    onUpdateOverlay = {},
                    onDeleteOverlay = {},
                    onReorderZ = { _, _ -> },
                    canUndo = false,
                    canRedo = false,
                    onUndo = {},
                    onRedo = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pip_decoder_warning_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("add_video_pip_btn").performClick()
        composeRule.onNodeWithTag("add_image_overlay_btn").performClick()
        assertTrue(videoPickerLaunched)
        assertTrue(imagePickerLaunched)
    }

    @Test
    fun testAutoCaptionEditorPanelExposesSplitMergeOutlineAndSrtImport() {
        composeRule.setContent {
            VisionCutTheme {
                val caps = remember {
                    mutableStateListOf(
                        CaptionItem(id = "c1", startMs = 0L, endMs = 3000L, text = "Hello world caption"),
                        CaptionItem(id = "c2", startMs = 3200L, endMs = 6000L, text = "Second line")
                    )
                }
                var style by remember { mutableStateOf(CaptionStyleConfig()) }
                AutoCaptionEditorPanel(
                    captions = caps,
                    captionStyle = style,
                    onStyleChange = { style = it },
                    showCaptions = true,
                    onToggleShowCaptions = {},
                    videoUri = Uri.EMPTY,
                    videoDurationMs = 10_000L,
                    currentPlayheadMs = 1000L,
                    onSeekTo = {},
                    onSnapshotRequest = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_srt_btn").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Edit")[0].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("caption_split_btn_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("caption_merge_btn_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Style & Font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("caption_outline_switch").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testSerpMultitrackTimelineShowsTransitionBadgeCaptionsAndEffectsTracks() {
        var clickedJunction = -1
        val segs = listOf(
            ProjectCutItem(
                id = "c1",
                startMs = 0L,
                endMs = 4000L,
                label = "Clip 1",
                transitionToNext = ClipTransitionConfig(ClipTransitionConfig.TYPE_CROSS_DISSOLVE, 800L, enabled = true),
                clipEffects = ClipEffectsConfig(capCutFx = "VHS", enabled = true)
            ),
            ProjectCutItem(id = "c2", startMs = 4000L, endMs = 8000L, label = "Clip 2")
        )
        composeRule.setContent {
            VisionCutTheme {
                SerpMultitrackTimeline(
                    segments = segs,
                    activeSegmentId = "c1",
                    playheadTimelineMs = 500L,
                    sourceVideoDurationMs = 8000L,
                    timelineState = MultitrackTimelineState(
                        textClips = listOf(ProjectTextOverlay("t1", "Text", 0L, 2000L)),
                        overlayClips = listOf(TimelineOverlayClip("ov1", "PiP", "content://1", isVideo = true, timelineStartMs = 0L, durationMs = 2000L))
                    ),
                    audioTracks = emptyList(),
                    musicTitle = "",
                    musicDurationMs = 0L,
                    waveform = emptyList(),
                    captions = listOf(TimelineCaptionSpan("cc1", "Cap 1", 0L, 2000L)),
                    showCaptions = true,
                    selectedCapCutFx = "VHS",
                    hasActiveGlobalGrade = false,
                    onSeekTimelineMs = {},
                    onSelectSegment = {},
                    onTrimSegmentLeft = { _, _ -> },
                    onTrimSegmentRight = { _, _ -> },
                    onReorderSegment = { _, _ -> },
                    onSplitAtPlayhead = {},
                    onRequestDeleteSelected = {},
                    onTimelineStateChange = {},
                    onAddOverlayClick = {},
                    onAddTextClick = {},
                    onMoveTextClip = { _, _ -> },
                    onTrimTextClip = { _, _, _ -> },
                    onSelectTextClip = {},
                    onMoveOverlayClip = { _, _ -> },
                    onTrimOverlayClip = { _, _, _ -> },
                    onSelectAudioClip = { _, _ -> },
                    onTrimAudioClip = { _, _, _, _ -> },
                    onCaptionClick = {},
                    onOpenColorGradingForClip = {},
                    onTransitionBadgeClick = { clickedJunction = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transition_badge_0").performClick()
        assertEquals(0, clickedJunction)
        composeRule.onNodeWithTag("mt_expand_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("track_hdr_captions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("track_hdr_effects").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cc_clip_cc1").assertIsDisplayed()
        composeRule.onNodeWithTag("fx_clip_c1").assertIsDisplayed()
    }
}
