package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.engine.AudioClipItem
import com.example.engine.AudioTrackItem
import com.example.engine.AudioTrackType
import com.example.engine.ColorGradingConfig
import com.example.engine.MultitrackTimelineEngine
import com.example.engine.MultitrackTimelineState
import com.example.engine.SmartCutConfig
import com.example.engine.TimelineOverlayClip
import com.example.engine.TimelineTrackIds
import com.example.engine.WaveformSample
import com.example.ui.components.SerpMultitrackTimeline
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
@Config(sdk = [33], qualifiers = "w360dp-h640dp-xhdpi")
class Stage4MultitrackTimelineTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testZoomPinchAndRulerMath() {
        assertEquals(
            MultitrackTimelineState.MIN_ZOOM_PX_PER_SEC,
            MultitrackTimelineEngine.clampZoom(5f),
            0.01f
        )
        assertEquals(
            MultitrackTimelineState.MAX_ZOOM_PX_PER_SEC,
            MultitrackTimelineEngine.clampZoom(999f),
            0.01f
        )
        assertEquals(144f, MultitrackTimelineEngine.applyPinchZoom(72f, 2f), 0.01f)
        assertEquals(72f, MultitrackTimelineEngine.applyPinchZoom(72f, Float.NaN), 0.01f)
        assertEquals(72f, MultitrackTimelineEngine.applyPinchZoom(72f, 0f), 0.01f)

        val px = MultitrackTimelineEngine.msToPx(2500L, 100f)
        assertEquals(250f, px, 0.01f)
        assertEquals(2500L, MultitrackTimelineEngine.pxToMs(px, 100f, 10_000L))
        assertEquals(10_000L, MultitrackTimelineEngine.pxToMs(99_999f, 100f, 10_000L))
        assertEquals(0L, MultitrackTimelineEngine.pxToMs(-50f, 100f, 10_000L))

        assertEquals(500L, MultitrackTimelineEngine.computeRulerStepMs(240f))
        assertEquals(1_000L, MultitrackTimelineEngine.computeRulerStepMs(120f))
        assertEquals(2_000L, MultitrackTimelineEngine.computeRulerStepMs(72f))
        assertEquals(5_000L, MultitrackTimelineEngine.computeRulerStepMs(40f))
        assertEquals(10_000L, MultitrackTimelineEngine.computeRulerStepMs(24f))

        assertEquals("0:05", MultitrackTimelineEngine.formatRulerTime(5_000L))
        assertEquals("0:05.5", MultitrackTimelineEngine.formatRulerTime(5_500L))
        assertEquals("1:05", MultitrackTimelineEngine.formatRulerTime(65_300L))
    }

    @Test
    fun testSnapTargetsAndThreshold() {
        val segs = listOf(
            ProjectCutItem(id = "a", startMs = 0L, endMs = 3_000L),
            ProjectCutItem(id = "b", startMs = 3_000L, endMs = 8_000L)
        )
        val overlays = listOf(TimelineOverlayClip(id = "v2", uri = "content://img/1", timelineStartMs = 1_500L, durationMs = 2_000L))
        val texts = listOf(ProjectTextOverlay(id = "t1", text = "Hi", startMs = 4_200L, endMs = 6_000L))
        val audio = listOf(
            AudioTrackItem(
                id = "a2",
                name = "Music",
                type = AudioTrackType.BACKGROUND_MUSIC,
                clips = listOf(AudioClipItem(id = "ac1", title = "Beat", sourceStartMs = 0L, sourceEndMs = 2_500L, timelineStartMs = 500L))
            )
        )

        val targets = MultitrackTimelineEngine.collectSnapTargetsMs(segs, playheadMs = 2_250L, overlays, texts, audio)
        assertTrue(targets.containsAll(listOf(0L, 500L, 1_500L, 2_250L, 3_000L, 3_500L, 4_200L, 6_000L, 8_000L)))

        assertEquals(3_000L, MultitrackTimelineEngine.snapPositionMs(2_910L, targets, enabled = true, thresholdMs = 160L))
        assertEquals(2_910L, MultitrackTimelineEngine.snapPositionMs(2_910L, targets, enabled = false, thresholdMs = 160L))
        assertEquals(2_700L, MultitrackTimelineEngine.snapPositionMs(2_700L, targets, enabled = true, thresholdMs = 160L))
    }

    @Test
    fun testPlayheadSyncAcrossReorderedSegments() {
        val segs = listOf(
            ProjectCutItem(id = "second", startMs = 5_000L, endMs = 9_000L, label = "Clip 1"),
            ProjectCutItem(id = "first", startMs = 0L, endMs = 4_000L, label = "Clip 2")
        )
        assertEquals(8_000L, MultitrackTimelineEngine.computeV1DurationMs(segs))

        val r0 = MultitrackTimelineEngine.resolveSegmentAtTimelineMs(segs, 1_500L)
        assertNotNull(r0)
        assertEquals("second", r0!!.segment.id)
        assertEquals(6_500L, r0.sourcePositionMs)

        val r1 = MultitrackTimelineEngine.resolveSegmentAtTimelineMs(segs, 5_200L)
        assertNotNull(r1)
        assertEquals("first", r1!!.segment.id)
        assertEquals(1_200L, r1.sourcePositionMs)

        assertEquals(5_200L, MultitrackTimelineEngine.sourceToTimelineMs(segs, "first", 1_200L))
        assertEquals(1_500L, MultitrackTimelineEngine.sourceToTimelineMs(segs, "second", 6_500L))
    }

    @Test
    fun testSplitPreservesColorGradingAndClearsRightSidecar() {
        val grade = ColorGradingConfig(exposure = 0.8f, contrast = 25f, sidecarFileName = "grade_clip1.json")
        val smart = SmartCutConfig()
        val segs = listOf(
            ProjectCutItem(
                id = "c1",
                startMs = 0L,
                endMs = 6_000L,
                label = "Clip 1",
                filterName = "Cinema",
                filterIntensity = 0.7f,
                speed = 1.5f,
                isReversed = true,
                smartCut = smart,
                colorGrading = grade
            )
        )

        // Too close to edge -> rejected
        assertNull(MultitrackTimelineEngine.splitSegmentAtSourceMs(segs, 100L))
        assertNull(MultitrackTimelineEngine.splitSegmentAtSourceMs(segs, 5_900L))

        val split = MultitrackTimelineEngine.splitSegmentAtSourceMs(segs, 2_500L, newSegmentId = "c2")
        assertNotNull(split)
        val (parts, newId) = split!!
        assertEquals("c2", newId)
        assertEquals(2, parts.size)

        val left = parts[0]
        val right = parts[1]
        assertEquals(0L, left.startMs)
        assertEquals(2_500L, left.endMs)
        assertEquals("grade_clip1.json", left.colorGrading?.sidecarFileName)

        assertEquals(2_500L, right.startMs)
        assertEquals(6_000L, right.endMs)
        assertEquals("", right.colorGrading?.sidecarFileName)
        assertEquals(0.8f, right.colorGrading?.exposure ?: 0f, 0.001f)
        assertEquals(25f, right.colorGrading?.contrast ?: 0f, 0.001f)
        assertEquals("Cinema", right.filterName)
        assertEquals(0.7f, right.filterIntensity, 0.001f)
        assertEquals(1.5f, right.speed, 0.001f)
        assertTrue(right.isReversed)
        assertNotNull(right.smartCut)
    }

    @Test
    fun testTrimReorderAndSafeDelete() {
        val initial = listOf(
            ProjectCutItem(id = "c1", startMs = 1_000L, endMs = 4_000L, label = "Clip 1"),
            ProjectCutItem(id = "c2", startMs = 4_000L, endMs = 9_000L, label = "Clip 2")
        )

        val trimmedL = MultitrackTimelineEngine.trimSegmentLeft(initial, "c1", 500L)
        assertEquals(1_500L, trimmedL[0].startMs)
        val trimmedLClamped = MultitrackTimelineEngine.trimSegmentLeft(initial, "c1", 10_000L)
        assertEquals(4_000L - MultitrackTimelineEngine.MIN_SEGMENT_DURATION_MS, trimmedLClamped[0].startMs)

        val trimmedR = MultitrackTimelineEngine.trimSegmentRight(initial, "c2", 5_000L, maxSourceDurationMs = 10_000L)
        assertEquals(10_000L, trimmedR[1].endMs)

        val reordered = MultitrackTimelineEngine.reorderSegments(initial, 0, 1)
        assertEquals(listOf("c2", "c1"), reordered.map { it.id })
        assertEquals(listOf("Clip 1", "Clip 2"), reordered.map { it.label })

        val afterDelete = MultitrackTimelineEngine.deleteSegmentSafe(initial, "c1")
        assertNotNull(afterDelete)
        assertEquals(1, afterDelete!!.size)
        // Deleting the last remaining V1 segment must be blocked
        assertNull(MultitrackTimelineEngine.deleteSegmentSafe(afterDelete, "c2"))
    }

    @Test
    fun testOverlayTextAndAudioClipOperations() {
        val overlays = listOf(TimelineOverlayClip(id = "v2", uri = "content://img/a", timelineStartMs = 1_000L, durationMs = 2_000L))
        val movedO = MultitrackTimelineEngine.moveOverlayClip(overlays, "v2", 9_000L, maxDurationMs = 6_000L)
        assertEquals(4_000L, movedO[0].timelineStartMs)
        val trimmedO = MultitrackTimelineEngine.trimOverlayClip(overlays, "v2", deltaStartMs = 500L, deltaEndMs = 1_000L, maxDurationMs = 6_000L)
        assertEquals(1_500L, trimmedO[0].timelineStartMs)
        assertEquals(2_500L, trimmedO[0].durationMs)

        val texts = listOf(ProjectTextOverlay(id = "t1", text = "Title", startMs = 1_000L, endMs = 3_000L))
        val movedT = MultitrackTimelineEngine.moveTextClip(texts, "t1", 5_000L, maxDurationMs = 6_000L)
        assertEquals(4_000L, movedT[0].startMs)
        assertEquals(6_000L, movedT[0].endMs)
        val trimmedT = MultitrackTimelineEngine.trimTextClip(texts, "t1", newStartMs = 500L, newEndMs = 4_500L, maxDurationMs = 6_000L)
        assertEquals(500L, trimmedT[0].startMs)
        assertEquals(4_500L, trimmedT[0].endMs)

        val audio = AudioClipItem(id = "a1", title = "VO", uri = "content://aud/1", sourceStartMs = 1_000L, sourceEndMs = 6_000L, timelineStartMs = 500L)
        val splitA = MultitrackTimelineEngine.splitAudioClipAtMs(audio, 2_500L, newClipId = "a2")
        assertNotNull(splitA)
        assertEquals(3_000L, splitA!!.first.sourceEndMs)
        assertEquals(3_000L, splitA.second.sourceStartMs)
        assertEquals(2_500L, splitA.second.timelineStartMs)

        val trimmedA = MultitrackTimelineEngine.trimAudioClip(audio, deltaStartMs = 500L, deltaEndMs = -1_000L)
        assertEquals(1_500L, trimmedA.sourceStartMs)
        assertEquals(1_000L, trimmedA.timelineStartMs)
        assertEquals(5_000L, trimmedA.sourceEndMs)
    }

    @Test
    fun testVcpAndAutosavePersistenceAndBackwardCompatibility() {
        val gson = Gson()
        val state = MultitrackTimelineState(
            zoomPxPerSec = 140f,
            isSnapEnabled = false,
            overlayClips = listOf(TimelineOverlayClip(id = "ov1", label = "Logo", uri = "content://media/1", timelineStartMs = 500L, durationMs = 2_000L)),
            textClips = listOf(ProjectTextOverlay(id = "tx1", text = "Intro", startMs = 0L, endMs = 2_500L)),
            selectedTrackId = TimelineTrackIds.TEXT,
            selectedItemId = "tx1"
        ).withTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO, true)
            .withTrackVisible(TimelineTrackIds.EFFECTS, false)
            .withTrackVolume(TimelineTrackIds.A2_MUSIC, 250f)

        assertTrue(state.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO))
        assertFalse(state.isTrackVisible(TimelineTrackIds.EFFECTS))
        assertEquals(200f, state.settingsFor(TimelineTrackIds.A2_MUSIC).volumePercent, 0.01f)

        val project = VisionCutProjectData(
            id = "proj_1",
            name = "Test",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "content://media/video/1",
            videoDurationMs = 10_000L,
            multitrackState = state
        )
        val restoredProject = gson.fromJson(gson.toJson(project), VisionCutProjectData::class.java)
        assertNotNull(restoredProject.multitrackState)
        assertEquals(140f, restoredProject.multitrackState!!.zoomPxPerSec, 0.01f)
        assertFalse(restoredProject.multitrackState!!.isSnapEnabled)
        assertTrue(restoredProject.multitrackState!!.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO))
        assertFalse(restoredProject.multitrackState!!.isTrackVisible(TimelineTrackIds.EFFECTS))
        assertEquals(1, restoredProject.multitrackState!!.overlayClips.size)
        assertEquals(1, restoredProject.multitrackState!!.textClips.size)

        // Legacy VCP without multitrackState deserializes safely to null
        val legacyProject = gson.fromJson(
            """{"id":"leg_1","name":"Legacy","createdTimeMs":1,"lastModifiedMs":2,"videoUri":"","videoDurationMs":0}""",
            VisionCutProjectData::class.java
        )
        assertNull(legacyProject.multitrackState)

        // Autosave JSON round-trip
        val autosave = VideoEditorAutosaveState(projectData = project, multitrackStateJson = gson.toJson(state))
        val restoredAutosave = gson.fromJson(gson.toJson(autosave), VideoEditorAutosaveState::class.java)
        val decodedState = gson.fromJson(restoredAutosave.multitrackStateJson, MultitrackTimelineState::class.java)
        assertEquals("tx1", decodedState.selectedItemId)
        assertTrue(decodedState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO))
    }

    @Test
    fun testMultitrackTimelineRendersAndHandlesControls() {
        var latestState = MultitrackTimelineState()
        var splitCalls = 0
        var deleteRequests = 0
        var clickedCaptionId: String? = null

        val segs = listOf(
            ProjectCutItem(
                id = "c1",
                startMs = 0L,
                endMs = 4_000L,
                label = "Clip 1",
                colorGrading = ColorGradingConfig(exposure = 0.5f)
            )
        )
        val caps = listOf(TimelineCaptionSpan(id = "cap1", text = "Hello world", startMs = 500L, endMs = 2_000L))

        composeRule.setContent {
            VisionCutTheme {
                SerpMultitrackTimeline(
                    segments = segs,
                    activeSegmentId = "c1",
                    playheadTimelineMs = 1_500L,
                    sourceVideoDurationMs = 4_000L,
                    timelineState = latestState,
                    audioTracks = emptyList(),
                    musicTitle = "",
                    musicDurationMs = 0L,
                    waveform = emptyList(),
                    captions = caps,
                    showCaptions = true,
                    selectedCapCutFx = "None",
                    hasActiveGlobalGrade = false,
                    onSeekTimelineMs = {},
                    onSelectSegment = {},
                    onTrimSegmentLeft = { _, _ -> },
                    onTrimSegmentRight = { _, _ -> },
                    onReorderSegment = { _, _ -> },
                    onSplitAtPlayhead = { splitCalls++ },
                    onRequestDeleteSelected = { deleteRequests++ },
                    onTimelineStateChange = { latestState = it },
                    onAddOverlayClick = {},
                    onAddTextClick = {},
                    onMoveTextClip = { _, _ -> },
                    onTrimTextClip = { _, _, _ -> },
                    onSelectTextClip = {},
                    onMoveOverlayClip = { _, _ -> },
                    onTrimOverlayClip = { _, _, _ -> },
                    onSelectAudioClip = { _, _ -> },
                    onTrimAudioClip = { _, _, _, _ -> },
                    onCaptionClick = { clickedCaptionId = it.id },
                    onOpenColorGradingForClip = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Toolbar actions & honest empty waveform label
        composeRule.onNodeWithTag("serp_multitrack_timeline").assertIsDisplayed()
        composeRule.onNodeWithText("Video Audio (No waveform)").assertIsDisplayed()

        composeRule.onNodeWithTag("mt_split_btn").performClick()
        assertEquals(1, splitCalls)

        composeRule.onNodeWithTag("mt_snap_toggle").performClick()
        assertFalse(latestState.isSnapEnabled)

        val zoomBefore = latestState.zoomPxPerSec
        composeRule.onNodeWithTag("mt_zoom_in_btn").performScrollTo().performClick()
        assertTrue(latestState.zoomPxPerSec > zoomBefore)

        composeRule.onNodeWithTag("mt_delete_selected_btn").performScrollTo().performClick()
        assertEquals(1, deleteRequests)

        // Track headers present and interactive
        composeRule.onNodeWithTag("track_hdr_v1").assertIsDisplayed()
        composeRule.onNodeWithTag("track_hdr_v2").performScrollTo().performClick()
        assertFalse(latestState.isTrackVisible(TimelineTrackIds.V2_OVERLAY))

        composeRule.onNodeWithTag("track_hdr_a1").performScrollTo().performClick()
        assertTrue(latestState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO))

        composeRule.onNodeWithTag("mt_expand_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("cc_clip_cap1").performScrollTo().performClick()
        assertEquals("cap1", clickedCaptionId)
    }

    @Test
    fun testRealWaveformHidesNoWaveformFallback() {
        val realSamples = listOf(
            WaveformSample(timeMs = 0L, rmsDb = -12f, rmsNorm = 0.5f, peakNorm = 0.7f),
            WaveformSample(timeMs = 100L, rmsDb = -6f, rmsNorm = 0.8f, peakNorm = 0.95f)
        )
        composeRule.setContent {
            VisionCutTheme {
                SerpMultitrackTimeline(
                    segments = listOf(ProjectCutItem(id = "c1", startMs = 0L, endMs = 3_000L, label = "Clip 1")),
                    activeSegmentId = "c1",
                    playheadTimelineMs = 0L,
                    sourceVideoDurationMs = 3_000L,
                    timelineState = MultitrackTimelineState(),
                    audioTracks = emptyList(),
                    musicTitle = "",
                    musicDurationMs = 0L,
                    waveform = realSamples,
                    captions = emptyList(),
                    showCaptions = false,
                    selectedCapCutFx = "None",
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
                    onOpenColorGradingForClip = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Video Audio (No waveform)").assertDoesNotExist()
        composeRule.onNodeWithTag("timeline_lane_a1").assertIsDisplayed()
    }
}
