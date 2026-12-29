package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import com.example.engine.AudioClipItem
import com.example.engine.AudioTrackItem
import com.example.engine.AudioTrackType
import com.example.engine.MultitrackTimelineEngine
import com.example.engine.MultitrackTimelineState
import com.example.engine.TimelineOverlayClip
import com.example.engine.TimelineTrackIds
import com.example.engine.WaveformSample
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Lightweight caption span view for the canonical CC track in [SerpMultitrackTimeline].
 */
data class TimelineCaptionSpan(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

/**
 * StoryForge's canonical CapCut-inspired SERP Pro Multitrack Timeline integrated into
 * `VideoEditorScreen`. All state is backed by real project data (`ProjectCutItem`,
 * `AudioStudioConfig`, `ProjectTextOverlay`, `TimelineOverlayClip`, `CaptionItem`, and
 * real decoded `WaveformSample` data when available).
 */
@Composable
fun SerpMultitrackTimeline(
    segments: List<ProjectCutItem>,
    activeSegmentId: String,
    playheadTimelineMs: Long,
    sourceVideoDurationMs: Long,
    timelineState: MultitrackTimelineState,
    audioTracks: List<AudioTrackItem>,
    musicTitle: String,
    musicDurationMs: Long,
    waveform: List<WaveformSample>,
    captions: List<TimelineCaptionSpan>,
    showCaptions: Boolean,
    selectedCapCutFx: String,
    hasActiveGlobalGrade: Boolean,
    onSeekTimelineMs: (Long) -> Unit,
    onSelectSegment: (ProjectCutItem) -> Unit,
    onTrimSegmentLeft: (segmentId: String, deltaMs: Long) -> Unit,
    onTrimSegmentRight: (segmentId: String, deltaMs: Long) -> Unit,
    onReorderSegment: (fromIndex: Int, toIndex: Int) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onRequestDeleteSelected: () -> Unit,
    onTimelineStateChange: (MultitrackTimelineState) -> Unit,
    onAddOverlayClick: () -> Unit,
    onAddTextClick: () -> Unit,
    onMoveTextClip: (clipId: String, newStartMs: Long) -> Unit,
    onTrimTextClip: (clipId: String, newStartMs: Long?, newEndMs: Long?) -> Unit,
    onSelectTextClip: (ProjectTextOverlay) -> Unit,
    onMoveOverlayClip: (clipId: String, newStartMs: Long) -> Unit,
    onTrimOverlayClip: (clipId: String, deltaStartMs: Long, deltaEndMs: Long) -> Unit,
    onSelectAudioClip: (trackId: String, clip: AudioClipItem) -> Unit,
    onTrimAudioClip: (trackId: String, clipId: String, deltaStartMs: Long, deltaEndMs: Long) -> Unit,
    onCaptionClick: (TimelineCaptionSpan) -> Unit,
    onOpenColorGradingForClip: (ProjectCutItem) -> Unit,
    modifier: Modifier = Modifier,
    onAddAudioClick: ((AudioTrackType) -> Unit)? = null,
    onMoveAudioClip: ((trackId: String, clipId: String, newTimelineStartMs: Long) -> Unit)? = null,
    onTransitionBadgeClick: ((junctionIndex: Int) -> Unit)? = null
) {
    val density = LocalDensity.current
    var isExpanded by remember { mutableStateOf(false) }

    val effectiveSegments = remember(segments, sourceVideoDurationMs) {
        if (segments.isNotEmpty()) segments
        else listOf(
            ProjectCutItem(
                id = "clip_0",
                startMs = 0L,
                endMs = sourceVideoDurationMs.coerceAtLeast(1000L),
                label = "Clip 1"
            )
        )
    }

    val totalDurationMs = remember(
        effectiveSegments,
        sourceVideoDurationMs,
        timelineState.overlayClips,
        timelineState.textClips,
        audioTracks
    ) {
        MultitrackTimelineEngine.computeTotalTimelineDurationMs(
            segments = effectiveSegments,
            sourceVideoDurationMs = sourceVideoDurationMs,
            overlayClips = timelineState.overlayClips,
            textClips = timelineState.textClips,
            audioTracks = audioTracks
        )
    }

    val snapTargets = remember(
        effectiveSegments,
        playheadTimelineMs,
        timelineState.overlayClips,
        timelineState.textClips,
        audioTracks
    ) {
        MultitrackTimelineEngine.collectSnapTargetsMs(
            segments = effectiveSegments,
            playheadMs = playheadTimelineMs,
            overlayClips = timelineState.overlayClips,
            textClips = timelineState.textClips,
            audioTracks = audioTracks
        )
    }

    val zoomPxPerSec = MultitrackTimelineEngine.clampZoom(timelineState.zoomPxPerSec)
    val contentWidthPx = (MultitrackTimelineEngine.msToPx(totalDurationMs, zoomPxPerSec) + with(density) { 80.dp.toPx() })
        .coerceAtLeast(with(density) { 300.dp.toPx() })
    val contentWidthDp = with(density) { contentWidthPx.toDp() }

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    val activeSegIndex = effectiveSegments.indexOfFirst { it.id == activeSegmentId }.coerceAtLeast(0)
    val transformState = rememberTransformableState { zoomChange, _, _ ->
        if (zoomChange != 1f) {
            val nextZoom = MultitrackTimelineEngine.applyPinchZoom(timelineState.zoomPxPerSec, zoomChange)
            onTimelineStateChange(timelineState.copy(zoomPxPerSec = nextZoom))
        }
    }

    // Track lane height constants
    val rulerHeight = 26.dp
    val videoLaneHeight = 46.dp
    val standardLaneHeight = 32.dp
    val headerWidth = 54.dp

    val a2Clips = remember(audioTracks) {
        audioTracks.filter { it.type == AudioTrackType.BACKGROUND_MUSIC }.flatMap { t -> t.clips.map { t.id to it } }
    }
    val a3Clips = remember(audioTracks) {
        audioTracks.filter { it.type == AudioTrackType.VOICEOVER }.flatMap { t -> t.clips.map { t.id to it } }
    }
    val a4Clips = remember(audioTracks) {
        audioTracks.filter { it.type == AudioTrackType.SOUND_EFFECT }.flatMap { t -> t.clips.map { t.id to it } }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("serp_multitrack_timeline"),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Timeline Action Toolbar (all controls >= 48dp touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = "${MultitrackTimelineEngine.formatRulerTime(playheadTimelineMs)} / ${MultitrackTimelineEngine.formatRulerTime(totalDurationMs)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                IconButton(
                    onClick = onSplitAtPlayhead,
                    modifier = Modifier.testTag("mt_split_btn")
                ) {
                    Icon(
                        Icons.Default.ContentCut,
                        contentDescription = "Split at playhead",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Reorder controls for V1 segments (direct & accessible alternative to drag)
                if (effectiveSegments.size > 1) {
                    IconButton(
                        onClick = { onReorderSegment(activeSegIndex, activeSegIndex - 1) },
                        enabled = activeSegIndex > 0,
                        modifier = Modifier.testTag("mt_move_left_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Move clip left",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onReorderSegment(activeSegIndex, activeSegIndex + 1) },
                        enabled = activeSegIndex < effectiveSegments.lastIndex,
                        modifier = Modifier.testTag("mt_move_right_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Move clip right",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onTimelineStateChange(timelineState.copy(isSnapEnabled = !timelineState.isSnapEnabled))
                    },
                    modifier = Modifier.testTag("mt_snap_toggle")
                ) {
                    Icon(
                        if (timelineState.isSnapEnabled) Icons.Default.Link else Icons.Default.LinkOff,
                        contentDescription = if (timelineState.isSnapEnabled) "Snap enabled" else "Snap disabled",
                        tint = if (timelineState.isSnapEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onTimelineStateChange(
                            timelineState.copy(zoomPxPerSec = MultitrackTimelineEngine.applyPinchZoom(zoomPxPerSec, 0.75f))
                        )
                    },
                    modifier = Modifier.testTag("mt_zoom_out_btn")
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out timeline", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${((zoomPxPerSec / MultitrackTimelineState.DEFAULT_ZOOM_PX_PER_SEC) * 100f).roundToInt()}%",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = {
                        onTimelineStateChange(
                            timelineState.copy(zoomPxPerSec = MultitrackTimelineEngine.applyPinchZoom(zoomPxPerSec, 1.33f))
                        )
                    },
                    modifier = Modifier.testTag("mt_zoom_in_btn")
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in timeline", modifier = Modifier.size(18.dp))
                }

                IconButton(
                    onClick = onAddOverlayClick,
                    modifier = Modifier.testTag("mt_add_v2_btn")
                ) {
                    Icon(Icons.Default.Layers, contentDescription = "Add V2 overlay", modifier = Modifier.size(18.dp))
                }

                IconButton(
                    onClick = onAddTextClick,
                    modifier = Modifier.testTag("mt_add_text_btn")
                ) {
                    Icon(Icons.Default.TextFields, contentDescription = "Add text clip", modifier = Modifier.size(18.dp))
                }

                IconButton(
                    onClick = onRequestDeleteSelected,
                    modifier = Modifier.testTag("mt_delete_selected_btn")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete selected clip",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.testTag("mt_expand_toggle")
                ) {
                    Icon(
                        if (isExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                        contentDescription = if (isExpanded) "Collapse timeline" else "Expand timeline",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 2. Scrollable Multitrack Lanes (Headers pinned on left, lanes scroll horizontally + pinch-zoom)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 128.dp, max = if (isExpanded) 340.dp else 178.dp)
                    .verticalScroll(verticalScrollState)
            ) {
                // Pinned Track Header Column
                Column(
                    modifier = Modifier
                        .width(headerWidth)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Spacer(modifier = Modifier.height(rulerHeight))
                    TrackHeaderCell(
                        label = "V1",
                        icon = Icons.Default.Videocam,
                        height = videoLaneHeight,
                        isActive = true,
                        onClick = null,
                        tag = "track_hdr_v1"
                    )
                    TrackHeaderCell(
                        label = "V2",
                        icon = if (timelineState.isTrackVisible(TimelineTrackIds.V2_OVERLAY)) Icons.Default.Layers else Icons.Default.VisibilityOff,
                        height = standardLaneHeight,
                        isActive = timelineState.isTrackVisible(TimelineTrackIds.V2_OVERLAY),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackVisible(
                                    TimelineTrackIds.V2_OVERLAY,
                                    !timelineState.isTrackVisible(TimelineTrackIds.V2_OVERLAY)
                                )
                            )
                        },
                        tag = "track_hdr_v2"
                    )
                    TrackHeaderCell(
                        label = "A1",
                        icon = if (timelineState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO)) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        height = standardLaneHeight,
                        isActive = !timelineState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackMuted(
                                    TimelineTrackIds.A1_VIDEO_AUDIO,
                                    !timelineState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO)
                                )
                            )
                        },
                        tag = "track_hdr_a1"
                    )
                    TrackHeaderCell(
                        label = "A2",
                        icon = if (timelineState.isTrackMuted(TimelineTrackIds.A2_MUSIC)) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.MusicNote,
                        height = standardLaneHeight,
                        isActive = !timelineState.isTrackMuted(TimelineTrackIds.A2_MUSIC),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackMuted(
                                    TimelineTrackIds.A2_MUSIC,
                                    !timelineState.isTrackMuted(TimelineTrackIds.A2_MUSIC)
                                )
                            )
                        },
                        tag = "track_hdr_a2"
                    )
                    TrackHeaderCell(
                        label = "A3",
                        icon = if (timelineState.isTrackMuted(TimelineTrackIds.A3_VOICEOVER)) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.RecordVoiceOver,
                        height = standardLaneHeight,
                        isActive = !timelineState.isTrackMuted(TimelineTrackIds.A3_VOICEOVER),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackMuted(
                                    TimelineTrackIds.A3_VOICEOVER,
                                    !timelineState.isTrackMuted(TimelineTrackIds.A3_VOICEOVER)
                                )
                            )
                        },
                        tag = "track_hdr_a3"
                    )
                    TrackHeaderCell(
                        label = "A4",
                        icon = if (timelineState.isTrackMuted(TimelineTrackIds.A4_SFX)) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.GraphicEq,
                        height = standardLaneHeight,
                        isActive = !timelineState.isTrackMuted(TimelineTrackIds.A4_SFX),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackMuted(
                                    TimelineTrackIds.A4_SFX,
                                    !timelineState.isTrackMuted(TimelineTrackIds.A4_SFX)
                                )
                            )
                        },
                        tag = "track_hdr_a4"
                    )
                    TrackHeaderCell(
                        label = "TXT",
                        icon = if (timelineState.isTrackVisible(TimelineTrackIds.TEXT)) Icons.Default.TextFields else Icons.Default.VisibilityOff,
                        height = standardLaneHeight,
                        isActive = timelineState.isTrackVisible(TimelineTrackIds.TEXT),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackVisible(
                                    TimelineTrackIds.TEXT,
                                    !timelineState.isTrackVisible(TimelineTrackIds.TEXT)
                                )
                            )
                        },
                        tag = "track_hdr_text"
                    )
                    TrackHeaderCell(
                        label = "CC",
                        icon = if (timelineState.isTrackVisible(TimelineTrackIds.CAPTIONS) && showCaptions) Icons.Default.ClosedCaption else Icons.Default.VisibilityOff,
                        height = standardLaneHeight,
                        isActive = timelineState.isTrackVisible(TimelineTrackIds.CAPTIONS) && showCaptions,
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackVisible(
                                    TimelineTrackIds.CAPTIONS,
                                    !timelineState.isTrackVisible(TimelineTrackIds.CAPTIONS)
                                )
                            )
                        },
                        tag = "track_hdr_captions"
                    )
                    TrackHeaderCell(
                        label = "FX",
                        icon = if (timelineState.isTrackVisible(TimelineTrackIds.EFFECTS)) Icons.Default.AutoAwesome else Icons.Default.Visibility,
                        height = standardLaneHeight,
                        isActive = timelineState.isTrackVisible(TimelineTrackIds.EFFECTS),
                        onClick = {
                            onTimelineStateChange(
                                timelineState.withTrackVisible(
                                    TimelineTrackIds.EFFECTS,
                                    !timelineState.isTrackVisible(TimelineTrackIds.EFFECTS)
                                )
                            )
                        },
                        tag = "track_hdr_effects"
                    )
                }

                // Horizontally scrollable & pinch-zoomable track body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .transformable(state = transformState)
                        .horizontalScroll(horizontalScrollState)
                ) {
                    Box(modifier = Modifier.width(contentWidthDp)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Time Ruler (tap or drag anywhere to seek playhead)
                            TimeRulerRow(
                                totalDurationMs = totalDurationMs,
                                zoomPxPerSec = zoomPxPerSec,
                                height = rulerHeight,
                                onScrubTimelineMs = { rawMs ->
                                    val snapped = MultitrackTimelineEngine.snapPositionMs(
                                        rawMs = rawMs,
                                        snapTargetsMs = snapTargets,
                                        enabled = timelineState.isSnapEnabled
                                    )
                                    onSeekTimelineMs(snapped)
                                }
                            )

                            // V1: Main Video Segments with drag-trim handles & inter-clip Transition badges
                            val v1Layout = remember(effectiveSegments) {
                                com.example.engine.Stage6TransitionEngine.computeV1TimelineLayout(effectiveSegments)
                            }
                            val segRanges = remember(v1Layout) {
                                v1Layout.items.map { it.timelineStartMs to it.timelineEndMs }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(videoLaneHeight)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .testTag("timeline_lane_v1")
                            ) {
                                effectiveSegments.forEachIndexed { idx, seg ->
                                    val (segStartTimelineMs, segEndTimelineMs) = segRanges[idx]
                                    val xDp = with(density) { MultitrackTimelineEngine.msToPx(segStartTimelineMs, zoomPxPerSec).toDp() }
                                    val wDp = with(density) {
                                        MultitrackTimelineEngine.msToPx(segEndTimelineMs - segStartTimelineMs, zoomPxPerSec).toDp()
                                    }.coerceAtLeast(36.dp)
                                    val isSelected = timelineState.selectedTrackId == TimelineTrackIds.V1_MAIN &&
                                        (seg.id == activeSegmentId || seg.id == timelineState.selectedItemId)
                                    val durSec = ((seg.endMs - seg.startMs).coerceAtLeast(0L) / 100f).roundToInt() / 10f
                                    var leftAccumPx by remember(seg.id) { mutableFloatStateOf(0f) }
                                    var rightAccumPx by remember(seg.id) { mutableFloatStateOf(0f) }

                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(with(density) { xDp.roundToPx() }, 0) }
                                            .width(wDp)
                                            .fillMaxHeight()
                                            .padding(vertical = 3.dp, horizontal = 1.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .clickable {
                                                onTimelineStateChange(
                                                    timelineState.copy(
                                                        selectedTrackId = TimelineTrackIds.V1_MAIN,
                                                        selectedItemId = seg.id
                                                    )
                                                )
                                                onSelectSegment(seg)
                                            }
                                            .testTag("v1_clip_${seg.id}")
                                    ) {
                                        // Clip info
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp, vertical = 2.dp),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "${seg.label} • ${String.format(Locale.US, "%.1fs", durSec)}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            val badge = buildString {
                                                if (seg.colorGrading?.hasActiveGrading() == true) append("GRADE ")
                                                if (seg.filterName.isNotBlank() && seg.filterName != "Normal") append(seg.filterName)
                                                if (seg.isReversed) append(" • REV")
                                            }.trim()
                                            if (badge.isNotEmpty()) {
                                                Text(
                                                    text = badge,
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        // Left trim handle
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxHeight()
                                                .width(12.dp)
                                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                .pointerInput(seg.id, zoomPxPerSec) {
                                                    detectHorizontalDragGestures(
                                                        onDragStart = { leftAccumPx = 0f },
                                                        onDragEnd = {
                                                            val deltaMs = ((leftAccumPx / zoomPxPerSec) * 1000f).toLong()
                                                            if (deltaMs != 0L) onTrimSegmentLeft(seg.id, deltaMs)
                                                            leftAccumPx = 0f
                                                        },
                                                        onHorizontalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            leftAccumPx += dragAmount
                                                        }
                                                    )
                                                }
                                                .testTag("v1_trim_left_${seg.id}")
                                        )

                                        // Right trim handle
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .fillMaxHeight()
                                                .width(12.dp)
                                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                .pointerInput(seg.id, zoomPxPerSec) {
                                                    detectHorizontalDragGestures(
                                                        onDragStart = { rightAccumPx = 0f },
                                                        onDragEnd = {
                                                            val deltaMs = ((rightAccumPx / zoomPxPerSec) * 1000f).toLong()
                                                            if (deltaMs != 0L) onTrimSegmentRight(seg.id, deltaMs)
                                                            rightAccumPx = 0f
                                                        },
                                                        onHorizontalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            rightAccumPx += dragAmount
                                                        }
                                                    )
                                                }
                                                .testTag("v1_trim_right_${seg.id}")
                                        )
                                    }
                                }

                                // Inter-clip Transition Junction Badges rendered ABOVE all V1 clips
                                if (onTransitionBadgeClick != null) {
                                    for (idx in 0 until effectiveSegments.lastIndex) {
                                        val seg = effectiveSegments[idx]
                                        val (_, segEndTimelineMs) = segRanges[idx]
                                        val activeTrans = seg.transitionToNext?.takeIf { it.isActive() }
                                        val junctionCenterMs = segEndTimelineMs - ((v1Layout.items.getOrNull(idx)?.outgoingOverlapMs ?: 0L) / 2L)
                                        val centerPx = MultitrackTimelineEngine.msToPx(junctionCenterMs, zoomPxPerSec)
                                        val halfBadgePx = with(density) { 24.dp.toPx() }
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset((centerPx - halfBadgePx).roundToInt(), 0) }
                                                .zIndex(10f)
                                                .size(48.dp)
                                                .minimumInteractiveComponentSize()
                                                .clickable { onTransitionBadgeClick(idx) }
                                                .testTag("transition_badge_$idx"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (activeTrans != null) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (activeTrans != null) Color.White else MaterialTheme.colorScheme.outline,
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (activeTrans != null) "T" else "+",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (activeTrans != null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // V2: Overlay Track (real persisted overlays only)
                            val v2Visible = timelineState.isTrackVisible(TimelineTrackIds.V2_OVERLAY)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_v2") {
                                if (timelineState.overlayClips.isEmpty()) {
                                    EmptyLaneHint(
                                        text = "Add overlay (+)",
                                        onClick = onAddOverlayClick
                                    )
                                } else {
                                    timelineState.overlayClips.forEach { clip ->
                                        val isSelected = timelineState.selectedTrackId == TimelineTrackIds.V2_OVERLAY &&
                                            timelineState.selectedItemId == clip.id
                                        DraggableTimelineBar(
                                            id = clip.id,
                                            label = clip.label,
                                            startMs = clip.timelineStartMs,
                                            durationMs = clip.durationMs,
                                            zoomPxPerSec = zoomPxPerSec,
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (v2Visible) 1f else 0.3f),
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            isSelected = isSelected,
                                            onSelect = {
                                                onTimelineStateChange(
                                                    timelineState.copy(
                                                        selectedTrackId = TimelineTrackIds.V2_OVERLAY,
                                                        selectedItemId = clip.id
                                                    )
                                                )
                                            },
                                            onMoveDeltaMs = { deltaMs ->
                                                val raw = clip.timelineStartMs + deltaMs
                                                val snapped = MultitrackTimelineEngine.snapPositionMs(raw, snapTargets, timelineState.isSnapEnabled)
                                                onMoveOverlayClip(clip.id, snapped)
                                            },
                                            onTrimLeftDeltaMs = { d -> onTrimOverlayClip(clip.id, d, 0L) },
                                            onTrimRightDeltaMs = { d -> onTrimOverlayClip(clip.id, 0L, d) },
                                            testTag = "v2_clip_${clip.id}"
                                        )
                                    }
                                }
                            }

                            // A1: Original Video Audio (displays real waveform ONLY when decoded)
                            val a1Muted = timelineState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO)
                            val v1Duration = MultitrackTimelineEngine.computeV1DurationMs(effectiveSegments).coerceAtLeast(sourceVideoDurationMs)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_a1") {
                                val barW = with(density) { MultitrackTimelineEngine.msToPx(v1Duration, zoomPxPerSec).toDp() }.coerceAtLeast(48.dp)
                                val barColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (a1Muted) 0.25f else 0.85f)
                                val waveColor = MaterialTheme.colorScheme.tertiary
                                Box(
                                    modifier = Modifier
                                        .width(barW)
                                        .fillMaxHeight()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(barColor)
                                ) {
                                    if (waveform.isNotEmpty()) {
                                        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 3.dp)) {
                                            val count = waveform.size
                                            val stepX = size.width / count.coerceAtLeast(1)
                                            val midY = size.height / 2f
                                            waveform.forEachIndexed { idx, sample ->
                                                val amp = sample.peakNorm.coerceIn(0.05f, 1f) * midY
                                                val x = idx * stepX + stepX * 0.5f
                                                drawLine(
                                                    color = waveColor,
                                                    start = Offset(x, midY - amp),
                                                    end = Offset(x, midY + amp),
                                                    strokeWidth = (stepX * 0.6f).coerceIn(1f, 3f)
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = if (a1Muted) "Video Audio (Muted)" else "Video Audio (No waveform)",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // A2: Music Track
                            val a2Muted = timelineState.isTrackMuted(TimelineTrackIds.A2_MUSIC)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_a2") {
                                if (a2Clips.isEmpty() && musicTitle.isBlank()) {
                                    EmptyLaneHint(
                                        text = if (onAddAudioClick != null) "Add music (+)" else "No music track",
                                        onClick = onAddAudioClick?.let { cb -> { cb(AudioTrackType.BACKGROUND_MUSIC) } }
                                    )
                                } else {
                                    if (a2Clips.isEmpty() && musicTitle.isNotBlank()) {
                                        val dur = if (musicDurationMs > 0L) musicDurationMs else totalDurationMs
                                        val wDp = with(density) { MultitrackTimelineEngine.msToPx(dur, zoomPxPerSec).toDp() }.coerceAtLeast(48.dp)
                                        Box(
                                            modifier = Modifier
                                                .width(wDp)
                                                .fillMaxHeight()
                                                .padding(vertical = 3.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (a2Muted) 0.18f else 0.35f))
                                        ) {
                                            Text(
                                                text = if (a2Muted) "$musicTitle (Muted)" else musicTitle,
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 6.dp)
                                            )
                                        }
                                    }
                                    a2Clips.forEach { (trackId, clip) ->
                                        AudioClipLaneBar(
                                            trackId = trackId,
                                            clip = clip,
                                            zoomPxPerSec = zoomPxPerSec,
                                            isMuted = a2Muted || clip.isMuted,
                                            isSelected = timelineState.selectedItemId == clip.id,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            onSelect = {
                                                onTimelineStateChange(timelineState.copy(selectedTrackId = TimelineTrackIds.A2_MUSIC, selectedItemId = clip.id))
                                                onSelectAudioClip(trackId, clip)
                                            },
                                            onMoveTimelineStart = onMoveAudioClip?.let { cb ->
                                                { newStartMs ->
                                                    val snapped = MultitrackTimelineEngine.snapPositionMs(newStartMs, snapTargets, timelineState.isSnapEnabled)
                                                    cb(trackId, clip.id, snapped)
                                                }
                                            },
                                            onTrimLeft = { d -> onTrimAudioClip(trackId, clip.id, d, 0L) },
                                            onTrimRight = { d -> onTrimAudioClip(trackId, clip.id, 0L, d) }
                                        )
                                    }
                                }
                            }

                            // A3: Voiceover Track
                            val a3Muted = timelineState.isTrackMuted(TimelineTrackIds.A3_VOICEOVER)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_a3") {
                                if (a3Clips.isEmpty()) {
                                    EmptyLaneHint(
                                        text = if (onAddAudioClick != null) "Add voiceover (+)" else "No voiceover clips",
                                        onClick = onAddAudioClick?.let { cb -> { cb(AudioTrackType.VOICEOVER) } }
                                    )
                                } else {
                                    a3Clips.forEach { (trackId, clip) ->
                                        AudioClipLaneBar(
                                            trackId = trackId,
                                            clip = clip,
                                            zoomPxPerSec = zoomPxPerSec,
                                            isMuted = a3Muted || clip.isMuted,
                                            isSelected = timelineState.selectedItemId == clip.id,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            onSelect = {
                                                onTimelineStateChange(timelineState.copy(selectedTrackId = TimelineTrackIds.A3_VOICEOVER, selectedItemId = clip.id))
                                                onSelectAudioClip(trackId, clip)
                                            },
                                            onMoveTimelineStart = onMoveAudioClip?.let { cb ->
                                                { newStartMs ->
                                                    val snapped = MultitrackTimelineEngine.snapPositionMs(newStartMs, snapTargets, timelineState.isSnapEnabled)
                                                    cb(trackId, clip.id, snapped)
                                                }
                                            },
                                            onTrimLeft = { d -> onTrimAudioClip(trackId, clip.id, d, 0L) },
                                            onTrimRight = { d -> onTrimAudioClip(trackId, clip.id, 0L, d) }
                                        )
                                    }
                                }
                            }

                            // A4: SFX Track
                            val a4Muted = timelineState.isTrackMuted(TimelineTrackIds.A4_SFX)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_a4") {
                                if (a4Clips.isEmpty()) {
                                    EmptyLaneHint(
                                        text = if (onAddAudioClick != null) "Add SFX (+)" else "No SFX clips",
                                        onClick = onAddAudioClick?.let { cb -> { cb(AudioTrackType.SOUND_EFFECT) } }
                                    )
                                } else {
                                    a4Clips.forEach { (trackId, clip) ->
                                        AudioClipLaneBar(
                                            trackId = trackId,
                                            clip = clip,
                                            zoomPxPerSec = zoomPxPerSec,
                                            isMuted = a4Muted || clip.isMuted,
                                            isSelected = timelineState.selectedItemId == clip.id,
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            onSelect = {
                                                onTimelineStateChange(timelineState.copy(selectedTrackId = TimelineTrackIds.A4_SFX, selectedItemId = clip.id))
                                                onSelectAudioClip(trackId, clip)
                                            },
                                            onMoveTimelineStart = onMoveAudioClip?.let { cb ->
                                                { newStartMs ->
                                                    val snapped = MultitrackTimelineEngine.snapPositionMs(newStartMs, snapTargets, timelineState.isSnapEnabled)
                                                    cb(trackId, clip.id, snapped)
                                                }
                                            },
                                            onTrimLeft = { d -> onTrimAudioClip(trackId, clip.id, d, 0L) },
                                            onTrimRight = { d -> onTrimAudioClip(trackId, clip.id, 0L, d) }
                                        )
                                    }
                                }
                            }

                            // TEXT: Multiple Independent Text Clips
                            val textVisible = timelineState.isTrackVisible(TimelineTrackIds.TEXT)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_text") {
                                if (timelineState.textClips.isEmpty()) {
                                    EmptyLaneHint(text = "Add text (+)", onClick = onAddTextClick)
                                } else {
                                    timelineState.textClips.forEach { tClip ->
                                        val isSelected = timelineState.selectedTrackId == TimelineTrackIds.TEXT &&
                                            timelineState.selectedItemId == tClip.id
                                        DraggableTimelineBar(
                                            id = tClip.id,
                                            label = tClip.text.ifBlank { "Text" },
                                            startMs = tClip.startMs,
                                            durationMs = (tClip.endMs - tClip.startMs).coerceAtLeast(300L),
                                            zoomPxPerSec = zoomPxPerSec,
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (textVisible) 0.9f else 0.25f),
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            isSelected = isSelected,
                                            onSelect = {
                                                onTimelineStateChange(
                                                    timelineState.copy(
                                                        selectedTrackId = TimelineTrackIds.TEXT,
                                                        selectedItemId = tClip.id
                                                    )
                                                )
                                                onSelectTextClip(tClip)
                                            },
                                            onMoveDeltaMs = { deltaMs ->
                                                val snapped = MultitrackTimelineEngine.snapPositionMs(
                                                    tClip.startMs + deltaMs,
                                                    snapTargets,
                                                    timelineState.isSnapEnabled
                                                )
                                                onMoveTextClip(tClip.id, snapped)
                                            },
                                            onTrimLeftDeltaMs = { d -> onTrimTextClip(tClip.id, tClip.startMs + d, null) },
                                            onTrimRightDeltaMs = { d -> onTrimTextClip(tClip.id, null, tClip.endMs + d) },
                                            testTag = "text_clip_${tClip.id}"
                                        )
                                    }
                                }
                            }

                            // CAPTIONS: Real Auto/Manual Caption Timing
                            val ccVisible = timelineState.isTrackVisible(TimelineTrackIds.CAPTIONS) && showCaptions
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_captions") {
                                if (captions.isEmpty()) {
                                    EmptyLaneHint(text = "No captions", onClick = null)
                                } else {
                                    captions.forEach { cap ->
                                        val xDp = with(density) { MultitrackTimelineEngine.msToPx(cap.startMs, zoomPxPerSec).toDp() }
                                        val wDp = with(density) { MultitrackTimelineEngine.msToPx(cap.endMs - cap.startMs, zoomPxPerSec).toDp() }.coerceAtLeast(24.dp)
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(with(density) { xDp.roundToPx() }, 0) }
                                                .width(wDp)
                                                .fillMaxHeight()
                                                .padding(vertical = 3.dp, horizontal = 1.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = if (ccVisible) 0.55f else 0.18f))
                                                .clickable { onCaptionClick(cap) }
                                                .testTag("cc_clip_${cap.id}")
                                        ) {
                                            Text(
                                                text = cap.text,
                                                fontSize = 9.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSecondary,
                                                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // EFFECTS: Per-clip Color Grading, Filters & FX spans (strictly clip-isolated)
                            val fxVisible = timelineState.isTrackVisible(TimelineTrackIds.EFFECTS)
                            TrackLaneBackground(height = standardLaneHeight, testTag = "timeline_lane_effects") {
                                effectiveSegments.forEachIndexed { idx, seg ->
                                    val (segStartMs, segEndMs) = segRanges[idx]
                                    val labelParts = com.example.engine.Stage6PerClipEffectsEngine.effectsSummaryParts(
                                        segment = seg,
                                        isActiveSegment = (idx == activeSegIndex),
                                        hasActiveGlobalGradeFallback = hasActiveGlobalGrade
                                    ).ifEmpty {
                                        if (idx == activeSegIndex && selectedCapCutFx.isNotBlank() && selectedCapCutFx != "None") {
                                            listOf(selectedCapCutFx)
                                        } else emptyList()
                                    }
                                    if (labelParts.isNotEmpty()) {
                                        val xDp = with(density) { MultitrackTimelineEngine.msToPx(segStartMs, zoomPxPerSec).toDp() }
                                        val wDp = with(density) { MultitrackTimelineEngine.msToPx(segEndMs - segStartMs, zoomPxPerSec).toDp() }.coerceAtLeast(36.dp)
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(with(density) { xDp.roundToPx() }, 0) }
                                                .width(wDp)
                                                .fillMaxHeight()
                                                .padding(vertical = 3.dp, horizontal = 1.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = if (fxVisible) 0.45f else 0.15f))
                                                .clickable { onOpenColorGradingForClip(seg) }
                                                .testTag("fx_clip_${seg.id}")
                                        ) {
                                            Text(
                                                text = labelParts.joinToString(" • "),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onTertiary,
                                                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Accurate vertical playhead spanning every track lane
                        val playheadX = MultitrackTimelineEngine.msToPx(playheadTimelineMs, zoomPxPerSec).roundToInt()
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(playheadX - 1, 0) }
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("timeline_playhead_line")
                        )
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(playheadX - 6, 2) }
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackHeaderCell(
    label: String,
    icon: ImageVector,
    height: Dp,
    isActive: Boolean,
    onClick: (() -> Unit)?,
    tag: String
) {
    val mod = Modifier
        .fillMaxWidth()
        .height(height)
        .let {
            if (onClick != null) {
                it.minimumInteractiveComponentSize().clickable(onClick = onClick)
            } else it
        }
        .testTag(tag)
    Row(
        modifier = mod.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "$label track control",
            modifier = Modifier.size(13.dp),
            tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun TimeRulerRow(
    totalDurationMs: Long,
    zoomPxPerSec: Float,
    height: Dp,
    onScrubTimelineMs: (Long) -> Unit
) {
    val tickColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val stepMs = MultitrackTimelineEngine.computeRulerStepMs(zoomPxPerSec)
    val density = LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pointerInput(totalDurationMs, zoomPxPerSec) {
                detectTapGestures { offset ->
                    val targetMs = MultitrackTimelineEngine.pxToMs(offset.x, zoomPxPerSec, totalDurationMs)
                    onScrubTimelineMs(targetMs)
                }
            }
            .pointerInput(totalDurationMs, zoomPxPerSec) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val targetMs = MultitrackTimelineEngine.pxToMs(change.position.x, zoomPxPerSec, totalDurationMs)
                    onScrubTimelineMs(targetMs)
                }
            }
            .testTag("timeline_ruler")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            var t = 0L
            while (t <= totalDurationMs) {
                val x = MultitrackTimelineEngine.msToPx(t, zoomPxPerSec)
                drawLine(tickColor, Offset(x, size.height * 0.55f), Offset(x, size.height), strokeWidth = 1.5f)
                t += stepMs
            }
        }
        var labelTime = 0L
        while (labelTime <= totalDurationMs) {
            val xDp = with(density) { MultitrackTimelineEngine.msToPx(labelTime, zoomPxPerSec).toDp() }
            Text(
                text = MultitrackTimelineEngine.formatRulerTime(labelTime),
                fontSize = 9.sp,
                color = labelColor,
                modifier = Modifier
                    .offset { IntOffset(with(density) { xDp.roundToPx() } + 4, 2) }
            )
            labelTime += stepMs
        }
    }
}

@Composable
private fun TrackLaneBackground(
    height: Dp,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
            .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            .testTag(testTag)
    ) {
        content()
    }
}

@Composable
private fun EmptyLaneHint(
    text: String,
    onClick: (() -> Unit)?
) {
    val mod = if (onClick != null) {
        Modifier.minimumInteractiveComponentSize().clickable(onClick = onClick)
    } else Modifier
    Box(modifier = mod.fillMaxHeight().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
        Text(
            text = text,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun DraggableTimelineBar(
    id: String,
    label: String,
    startMs: Long,
    durationMs: Long,
    zoomPxPerSec: Float,
    color: Color,
    contentColor: Color,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMoveDeltaMs: (Long) -> Unit,
    onTrimLeftDeltaMs: (Long) -> Unit,
    onTrimRightDeltaMs: (Long) -> Unit,
    testTag: String
) {
    val density = LocalDensity.current
    val xDp = with(density) { MultitrackTimelineEngine.msToPx(startMs, zoomPxPerSec).toDp() }
    val wDp = with(density) { MultitrackTimelineEngine.msToPx(durationMs, zoomPxPerSec).toDp() }.coerceAtLeast(36.dp)
    var moveAccumPx by remember(id) { mutableFloatStateOf(0f) }
    var leftAccumPx by remember(id) { mutableFloatStateOf(0f) }
    var rightAccumPx by remember(id) { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .offset { IntOffset(with(density) { xDp.roundToPx() }, 0) }
            .width(wDp)
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(color)
            .border(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(5.dp)
            )
            .clickable(onClick = onSelect)
            .pointerInput(id, zoomPxPerSec) {
                detectHorizontalDragGestures(
                    onDragStart = { moveAccumPx = 0f },
                    onDragEnd = {
                        val dMs = ((moveAccumPx / zoomPxPerSec) * 1000f).toLong()
                        if (dMs != 0L) onMoveDeltaMs(dMs)
                        moveAccumPx = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        moveAccumPx += dragAmount
                    }
                )
            }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 10.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(10.dp)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .pointerInput(id, zoomPxPerSec) {
                    detectHorizontalDragGestures(
                        onDragStart = { leftAccumPx = 0f },
                        onDragEnd = {
                            val dMs = ((leftAccumPx / zoomPxPerSec) * 1000f).toLong()
                            if (dMs != 0L) onTrimLeftDeltaMs(dMs)
                            leftAccumPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            leftAccumPx += dragAmount
                        }
                    )
                }
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(10.dp)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .pointerInput(id, zoomPxPerSec) {
                    detectHorizontalDragGestures(
                        onDragStart = { rightAccumPx = 0f },
                        onDragEnd = {
                            val dMs = ((rightAccumPx / zoomPxPerSec) * 1000f).toLong()
                            if (dMs != 0L) onTrimRightDeltaMs(dMs)
                            rightAccumPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            rightAccumPx += dragAmount
                        }
                    )
                }
        )
    }
}

@Composable
private fun AudioClipLaneBar(
    trackId: String,
    clip: AudioClipItem,
    zoomPxPerSec: Float,
    isMuted: Boolean,
    isSelected: Boolean,
    color: Color,
    contentColor: Color,
    onSelect: () -> Unit,
    onMoveTimelineStart: ((Long) -> Unit)? = null,
    onTrimLeft: (Long) -> Unit,
    onTrimRight: (Long) -> Unit
) {
    val density = LocalDensity.current
    val xDp = with(density) { MultitrackTimelineEngine.msToPx(clip.timelineStartMs, zoomPxPerSec).toDp() }
    val wDp = with(density) { MultitrackTimelineEngine.msToPx(clip.durationMs, zoomPxPerSec).toDp() }.coerceAtLeast(36.dp)
    var moveAccumPx by remember(clip.id) { mutableFloatStateOf(0f) }
    var leftAccumPx by remember(clip.id) { mutableFloatStateOf(0f) }
    var rightAccumPx by remember(clip.id) { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .offset { IntOffset(with(density) { xDp.roundToPx() }, 0) }
            .width(wDp)
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = if (isMuted) 0.22f else 0.9f))
            .border(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(5.dp)
            )
            .pointerInput(clip.id, clip.timelineStartMs, zoomPxPerSec, onMoveTimelineStart) {
                if (onMoveTimelineStart != null) {
                    detectHorizontalDragGestures(
                        onDragStart = { moveAccumPx = 0f },
                        onDragEnd = {
                            val dMs = ((moveAccumPx / zoomPxPerSec) * 1000f).toLong()
                            if (dMs != 0L) onMoveTimelineStart((clip.timelineStartMs + dMs).coerceAtLeast(0L))
                            moveAccumPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            moveAccumPx += dragAmount
                        }
                    )
                }
            }
            .clickable(onClick = onSelect)
            .testTag("audio_clip_${trackId}_${clip.id}")
    ) {
        Text(
            text = if (isMuted) "${clip.title} (M)" else clip.title,
            fontSize = 9.sp,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 10.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(10.dp)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .pointerInput(clip.id, zoomPxPerSec) {
                    detectHorizontalDragGestures(
                        onDragStart = { leftAccumPx = 0f },
                        onDragEnd = {
                            val dMs = ((leftAccumPx / zoomPxPerSec) * 1000f).toLong()
                            if (dMs != 0L) onTrimLeft(dMs)
                            leftAccumPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            leftAccumPx += dragAmount
                        }
                    )
                }
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(10.dp)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .pointerInput(clip.id, zoomPxPerSec) {
                    detectHorizontalDragGestures(
                        onDragStart = { rightAccumPx = 0f },
                        onDragEnd = {
                            val dMs = ((rightAccumPx / zoomPxPerSec) * 1000f).toLong()
                            if (dMs != 0L) onTrimRight(dMs)
                            rightAccumPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            rightAccumPx += dragAmount
                        }
                    )
                }
        )
    }
}
