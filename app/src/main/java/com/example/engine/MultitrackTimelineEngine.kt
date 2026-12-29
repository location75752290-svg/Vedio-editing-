package com.example.engine

import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import com.google.gson.annotations.SerializedName
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Canonical track identifiers for StoryForge's SERP Pro Multitrack Timeline.
 */
object TimelineTrackIds {
    const val V1_MAIN = "V1"
    const val V2_OVERLAY = "V2"
    const val A1_VIDEO_AUDIO = "A1"
    const val A2_MUSIC = "A2"
    const val A3_VOICEOVER = "A3"
    const val A4_SFX = "A4"
    const val TEXT = "TEXT"
    const val CAPTIONS = "CAPTIONS"
    const val EFFECTS = "EFFECTS"
}

/**
 * Per-track visibility, mute, lock, and volume persisted inside VCP without changing Room v6.
 */
data class TimelineTrackSettings(
    @SerializedName("isMuted") val isMuted: Boolean = false,
    @SerializedName("isVisible") val isVisible: Boolean = true,
    @SerializedName("volumePercent") val volumePercent: Float = 100f
)

/**
 * Independent overlay item placed on track V2 (image or additional video reference).
 * Always backed by a real persisted URI; never populated with mock placeholders.
 */
data class TimelineOverlayClip(
    @SerializedName("id") val id: String = "v2_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("label") val label: String = "Overlay",
    @SerializedName("uri") val uri: String,
    @SerializedName("isVideo") val isVideo: Boolean = false,
    @SerializedName("timelineStartMs") val timelineStartMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 3000L,
    @SerializedName("opacity") val opacity: Float = 1.0f,
    @SerializedName("scale") val scale: Float = 0.35f,
    @SerializedName("anchorX") val anchorX: Float = 0.78f,
    @SerializedName("anchorY") val anchorY: Float = 0.78f,
    @SerializedName("sourceStartMs") val sourceStartMs: Long = 0L,
    @SerializedName("sourceEndMs") val sourceEndMs: Long = 0L,
    @SerializedName("rotationDegrees") val rotationDegrees: Float = 0f,
    @SerializedName("cropMode") val cropMode: String = "Fit",
    @SerializedName("cornerPreset") val cornerPreset: String = "Bottom-Right",
    @SerializedName("zOrder") val zOrder: Int = 0,
    @SerializedName("isEnabled") val isEnabled: Boolean = true,
    @SerializedName("volumePercent") val volumePercent: Float = 100f,
    @SerializedName("isMuted") val isMuted: Boolean = false
) {
    val endMs: Long get() = timelineStartMs + durationMs.coerceAtLeast(MIN_CLIP_DURATION_MS)

    companion object {
        const val MIN_CLIP_DURATION_MS = 250L
    }
}

/**
 * Backward-compatible multitrack timeline state persisted on [com.example.domain.model.VisionCutProjectData]
 * and [com.example.domain.model.VideoEditorAutosaveState].
 */
data class MultitrackTimelineState(
    @SerializedName("zoomPxPerSec") val zoomPxPerSec: Float = DEFAULT_ZOOM_PX_PER_SEC,
    @SerializedName("isSnapEnabled") val isSnapEnabled: Boolean = true,
    @SerializedName("trackSettings") val trackSettings: Map<String, TimelineTrackSettings> = defaultTrackSettings(),
    @SerializedName("overlayClips") val overlayClips: List<TimelineOverlayClip> = emptyList(),
    @SerializedName("textClips") val textClips: List<ProjectTextOverlay> = emptyList(),
    @SerializedName("selectedTrackId") val selectedTrackId: String = TimelineTrackIds.V1_MAIN,
    @SerializedName("selectedItemId") val selectedItemId: String = ""
) {
    fun settingsFor(trackId: String): TimelineTrackSettings =
        trackSettings[trackId] ?: TimelineTrackSettings()

    fun isTrackMuted(trackId: String): Boolean = settingsFor(trackId).isMuted
    fun isTrackVisible(trackId: String): Boolean = settingsFor(trackId).isVisible

    fun withTrackMuted(trackId: String, muted: Boolean): MultitrackTimelineState {
        val updated = trackSettings.toMutableMap()
        updated[trackId] = settingsFor(trackId).copy(isMuted = muted)
        return copy(trackSettings = updated)
    }

    fun withTrackVisible(trackId: String, visible: Boolean): MultitrackTimelineState {
        val updated = trackSettings.toMutableMap()
        updated[trackId] = settingsFor(trackId).copy(isVisible = visible)
        return copy(trackSettings = updated)
    }

    fun withTrackVolume(trackId: String, volumePercent: Float): MultitrackTimelineState {
        val updated = trackSettings.toMutableMap()
        updated[trackId] = settingsFor(trackId).copy(volumePercent = volumePercent.coerceIn(0f, 200f))
        return copy(trackSettings = updated)
    }

    companion object {
        const val MIN_ZOOM_PX_PER_SEC = 24f
        const val DEFAULT_ZOOM_PX_PER_SEC = 72f
        const val MAX_ZOOM_PX_PER_SEC = 320f

        fun defaultTrackSettings(): Map<String, TimelineTrackSettings> = mapOf(
            TimelineTrackIds.V1_MAIN to TimelineTrackSettings(),
            TimelineTrackIds.V2_OVERLAY to TimelineTrackSettings(),
            TimelineTrackIds.A1_VIDEO_AUDIO to TimelineTrackSettings(),
            TimelineTrackIds.A2_MUSIC to TimelineTrackSettings(),
            TimelineTrackIds.A3_VOICEOVER to TimelineTrackSettings(),
            TimelineTrackIds.A4_SFX to TimelineTrackSettings(),
            TimelineTrackIds.TEXT to TimelineTrackSettings(),
            TimelineTrackIds.CAPTIONS to TimelineTrackSettings(),
            TimelineTrackIds.EFFECTS to TimelineTrackSettings()
        )
    }
}

/**
 * Result of resolving a sequence-timeline playhead position back to a V1 segment and source time.
 */
data class ResolvedTimelineSegment(
    val index: Int,
    val segment: ProjectCutItem,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val sourcePositionMs: Long
)

/**
 * Pure-Kotlin canonical mathematics for StoryForge's SERP Pro Multitrack Timeline.
 * All UI gestures, preview synchronization, undo/redo, persistence, and export composition
 * delegate to these deterministic functions.
 */
object MultitrackTimelineEngine {

    const val MIN_SEGMENT_DURATION_MS = 250L
    const val MIN_TEXT_DURATION_MS = 300L
    const val MIN_AUDIO_DURATION_MS = 250L

    fun clampZoom(zoomPxPerSec: Float): Float =
        zoomPxPerSec.coerceIn(
            MultitrackTimelineState.MIN_ZOOM_PX_PER_SEC,
            MultitrackTimelineState.MAX_ZOOM_PX_PER_SEC
        )

    fun applyPinchZoom(currentZoomPxPerSec: Float, zoomFactor: Float): Float {
        if (!zoomFactor.isFinite() || zoomFactor <= 0f) return clampZoom(currentZoomPxPerSec)
        return clampZoom(currentZoomPxPerSec * zoomFactor)
    }

    /**
     * Converts timeline milliseconds to horizontal pixels at [zoomPxPerSec].
     */
    fun msToPx(timeMs: Long, zoomPxPerSec: Float): Float =
        (timeMs.coerceAtLeast(0L) / 1000f) * clampZoom(zoomPxPerSec)

    /**
     * Converts horizontal pixel position to timeline milliseconds, clamped to [0, totalDurationMs].
     */
    fun pxToMs(px: Float, zoomPxPerSec: Float, totalDurationMs: Long): Long {
        val safeZoom = clampZoom(zoomPxPerSec)
        val rawMs = ((px / safeZoom) * 1000f).toLong()
        return rawMs.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
    }

    /**
     * Chooses a readable time-ruler tick interval based on current zoom density.
     */
    fun computeRulerStepMs(zoomPxPerSec: Float): Long {
        val z = clampZoom(zoomPxPerSec)
        return when {
            z >= 200f -> 500L
            z >= 100f -> 1_000L
            z >= 55f -> 2_000L
            z >= 35f -> 5_000L
            else -> 10_000L
        }
    }

    /**
     * Collects all snap target timestamps from V1 clip boundaries, text, overlay, audio, and playhead.
     */
    fun collectSnapTargetsMs(
        segments: List<ProjectCutItem>,
        playheadMs: Long = -1L,
        overlayClips: List<TimelineOverlayClip> = emptyList(),
        textClips: List<ProjectTextOverlay> = emptyList(),
        audioTracks: List<AudioTrackItem> = emptyList()
    ): List<Long> {
        val targets = linkedSetOf<Long>()
        targets.add(0L)
        var cursor = 0L
        segments.forEach { seg ->
            targets.add(cursor)
            val dur = (seg.endMs - seg.startMs).coerceAtLeast(0L)
            cursor += dur
            targets.add(cursor)
        }
        if (playheadMs >= 0L) targets.add(playheadMs)
        overlayClips.forEach {
            targets.add(it.timelineStartMs.coerceAtLeast(0L))
            targets.add(it.endMs)
        }
        textClips.forEach {
            targets.add(it.startMs.coerceAtLeast(0L))
            targets.add(it.endMs.coerceAtLeast(it.startMs))
        }
        audioTracks.forEach { track ->
            track.clips.forEach { clip ->
                targets.add(clip.timelineStartMs.coerceAtLeast(0L))
                targets.add(clip.timelineStartMs.coerceAtLeast(0L) + clip.durationMs)
            }
        }
        return targets.toList().sorted()
    }

    /**
     * Snaps [rawMs] to the nearest target in [snapTargetsMs] within [thresholdMs].
     */
    fun snapPositionMs(
        rawMs: Long,
        snapTargetsMs: List<Long>,
        enabled: Boolean,
        thresholdMs: Long = 160L
    ): Long {
        if (!enabled || snapTargetsMs.isEmpty() || thresholdMs <= 0L) return rawMs.coerceAtLeast(0L)
        val clamped = rawMs.coerceAtLeast(0L)
        var best = clamped
        var bestDist = thresholdMs + 1L
        for (target in snapTargetsMs) {
            val dist = abs(target - clamped)
            if (dist < bestDist) {
                bestDist = dist
                best = target
            }
        }
        return best
    }

    /**
     * Computes cumulative start offset in the sequential V1 timeline for each segment.
     */
    fun computeSegmentTimelineRanges(segments: List<ProjectCutItem>): List<Pair<Long, Long>> {
        val ranges = ArrayList<Pair<Long, Long>>(segments.size)
        var cursor = 0L
        for (seg in segments) {
            val dur = (seg.endMs - seg.startMs).coerceAtLeast(0L)
            ranges.add(cursor to (cursor + dur))
            cursor += dur
        }
        return ranges
    }

    fun computeV1DurationMs(segments: List<ProjectCutItem>): Long =
        segments.sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }

    fun computeTotalTimelineDurationMs(
        segments: List<ProjectCutItem>,
        sourceVideoDurationMs: Long,
        overlayClips: List<TimelineOverlayClip> = emptyList(),
        textClips: List<ProjectTextOverlay> = emptyList(),
        audioTracks: List<AudioTrackItem> = emptyList()
    ): Long {
        var maxMs = computeV1DurationMs(segments)
        if (maxMs <= 0L) maxMs = sourceVideoDurationMs.coerceAtLeast(1000L)
        overlayClips.forEach { maxMs = max(maxMs, it.endMs) }
        textClips.forEach { maxMs = max(maxMs, it.endMs) }
        audioTracks.forEach { track ->
            track.clips.forEach { clip ->
                maxMs = max(maxMs, clip.timelineStartMs + clip.durationMs)
            }
        }
        return maxMs.coerceAtLeast(1000L)
    }

    /**
     * Maps a V1 timeline playhead position (sequential across reordered clips) back to the
     * active segment and corresponding source timestamp inside the underlying media file.
     */
    fun resolveSegmentAtTimelineMs(
        segments: List<ProjectCutItem>,
        timelineMs: Long
    ): ResolvedTimelineSegment? {
        if (segments.isEmpty()) return null
        val clamped = timelineMs.coerceAtLeast(0L)
        var cursor = 0L
        for (i in segments.indices) {
            val seg = segments[i]
            val dur = (seg.endMs - seg.startMs).coerceAtLeast(0L)
            val end = cursor + dur
            if (clamped < end || i == segments.lastIndex) {
                val offset = (clamped - cursor).coerceIn(0L, dur)
                return ResolvedTimelineSegment(
                    index = i,
                    segment = seg,
                    timelineStartMs = cursor,
                    timelineEndMs = end,
                    sourcePositionMs = seg.startMs + offset
                )
            }
            cursor = end
        }
        return null
    }

    /**
     * Converts a source timestamp inside [activeSegmentId] back into sequential V1 timeline position.
     */
    fun sourceToTimelineMs(
        segments: List<ProjectCutItem>,
        activeSegmentId: String,
        sourceMs: Long
    ): Long {
        if (segments.isEmpty()) return sourceMs.coerceAtLeast(0L)
        var cursor = 0L
        for (seg in segments) {
            val dur = (seg.endMs - seg.startMs).coerceAtLeast(0L)
            if (seg.id == activeSegmentId) {
                val offset = (sourceMs - seg.startMs).coerceIn(0L, dur)
                return cursor + offset
            }
            cursor += dur
        }
        return sourceMs.coerceAtLeast(0L)
    }

    /**
     * Splits a V1 segment at [splitSourceMs], preserving **all** per-clip metadata
     * including Color Grading, filter, speed curve, reverse, motion tracking, object removal,
     * Smart Cut, and Audio Studio config!
     */
    fun splitSegmentAtSourceMs(
        segments: List<ProjectCutItem>,
        splitSourceMs: Long,
        newSegmentId: String = "clip_${UUID.randomUUID().toString().take(6)}"
    ): Pair<List<ProjectCutItem>, String>? {
        val targetIndex = segments.indexOfFirst {
            splitSourceMs > it.startMs + MIN_SEGMENT_DURATION_MS &&
                splitSourceMs < it.endMs - MIN_SEGMENT_DURATION_MS
        }
        if (targetIndex < 0) return null
        val target = segments[targetIndex]
        val left = target.copy(endMs = splitSourceMs)
        val right = target.copy(
            id = newSegmentId,
            startMs = splitSourceMs,
            endMs = target.endMs,
            // Clear sidecar filename on the right clone so future independent edits write separate files.
            colorGrading = target.colorGrading?.copy(sidecarFileName = "")
        )
        val updated = segments.toMutableList()
        updated[targetIndex] = left
        updated.add(targetIndex + 1, right)
        val relabeled = updated.mapIndexed { idx, item -> item.copy(label = "Clip ${idx + 1}") }
        return relabeled to newSegmentId
    }

    /**
     * Trims the left (in-point) edge of [segmentId] while respecting [0, endMs - MIN_SEGMENT_DURATION_MS].
     */
    fun trimSegmentLeft(
        segments: List<ProjectCutItem>,
        segmentId: String,
        deltaMs: Long
    ): List<ProjectCutItem> {
        return segments.map { seg ->
            if (seg.id != segmentId) seg
            else {
                val maxStart = (seg.endMs - MIN_SEGMENT_DURATION_MS).coerceAtLeast(0L)
                val newStart = (seg.startMs + deltaMs).coerceIn(0L, maxStart)
                seg.copy(startMs = newStart)
            }
        }
    }

    /**
     * Trims the right (out-point) edge of [segmentId] while respecting [startMs + MIN_SEGMENT_DURATION_MS, maxSourceDurationMs].
     */
    fun trimSegmentRight(
        segments: List<ProjectCutItem>,
        segmentId: String,
        deltaMs: Long,
        maxSourceDurationMs: Long
    ): List<ProjectCutItem> {
        return segments.map { seg ->
            if (seg.id != segmentId) seg
            else {
                val safeMax = max(maxSourceDurationMs, seg.endMs)
                val minEnd = (seg.startMs + MIN_SEGMENT_DURATION_MS).coerceAtMost(safeMax)
                val newEnd = (seg.endMs + deltaMs).coerceIn(minEnd, safeMax)
                seg.copy(endMs = newEnd)
            }
        }
    }

    /**
     * Reorders V1 segment from [fromIndex] to [toIndex] and relabels clips sequentially.
     */
    fun reorderSegments(
        segments: List<ProjectCutItem>,
        fromIndex: Int,
        toIndex: Int
    ): List<ProjectCutItem> {
        if (segments.size <= 1) return segments
        if (fromIndex !in segments.indices || toIndex !in segments.indices || fromIndex == toIndex) {
            return segments
        }
        val list = segments.toMutableList()
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        return list.mapIndexed { idx, item -> item.copy(label = "Clip ${idx + 1}") }
    }

    /**
     * Removes a segment only if at least one clip remains (prevents empty/corrupt timeline).
     */
    fun deleteSegmentSafe(
        segments: List<ProjectCutItem>,
        segmentId: String
    ): List<ProjectCutItem>? {
        if (segments.size <= 1) return null
        val filtered = segments.filterNot { it.id == segmentId }
        if (filtered.size == segments.size) return null
        return filtered.mapIndexed { idx, item -> item.copy(label = "Clip ${idx + 1}") }
    }

    fun moveTextClip(
        clips: List<ProjectTextOverlay>,
        clipId: String,
        newStartMs: Long,
        maxDurationMs: Long
    ): List<ProjectTextOverlay> = clips.map { clip ->
        if (clip.id != clipId) clip
        else {
            val dur = (clip.endMs - clip.startMs).coerceAtLeast(MIN_TEXT_DURATION_MS)
            val safeMaxStart = (maxDurationMs - dur).coerceAtLeast(0L)
            val clampedStart = newStartMs.coerceIn(0L, safeMaxStart)
            clip.copy(startMs = clampedStart, endMs = clampedStart + dur)
        }
    }

    fun trimTextClip(
        clips: List<ProjectTextOverlay>,
        clipId: String,
        newStartMs: Long? = null,
        newEndMs: Long? = null,
        maxDurationMs: Long
    ): List<ProjectTextOverlay> = clips.map { clip ->
        if (clip.id != clipId) clip
        else {
            val start = (newStartMs ?: clip.startMs).coerceIn(0L, (clip.endMs - MIN_TEXT_DURATION_MS).coerceAtLeast(0L))
            val end = (newEndMs ?: clip.endMs).coerceIn(
                min(start + MIN_TEXT_DURATION_MS, max(maxDurationMs, start + MIN_TEXT_DURATION_MS)),
                max(maxDurationMs, clip.endMs)
            )
            clip.copy(startMs = start, endMs = end)
        }
    }

    fun splitAudioClipAtMs(
        clip: AudioClipItem,
        timelineMs: Long,
        newClipId: String = "ac_${UUID.randomUUID().toString().take(6)}"
    ): Pair<AudioClipItem, AudioClipItem>? {
        val clipEndTimelineMs = clip.timelineStartMs + clip.durationMs
        if (timelineMs <= clip.timelineStartMs + MIN_AUDIO_DURATION_MS ||
            timelineMs >= clipEndTimelineMs - MIN_AUDIO_DURATION_MS
        ) {
            return null
        }
        val offsetMs = timelineMs - clip.timelineStartMs
        val splitSourceMs = clip.sourceStartMs + offsetMs
        val left = clip.copy(sourceEndMs = splitSourceMs)
        val right = clip.copy(
            id = newClipId,
            sourceStartMs = splitSourceMs,
            sourceEndMs = clip.sourceEndMs,
            timelineStartMs = timelineMs
        )
        return left to right
    }

    fun trimAudioClip(
        clip: AudioClipItem,
        deltaStartMs: Long = 0L,
        deltaEndMs: Long = 0L
    ): AudioClipItem {
        var nextSourceStart = clip.sourceStartMs
        var nextTimelineStart = clip.timelineStartMs
        var nextSourceEnd = clip.sourceEndMs

        if (deltaStartMs != 0L) {
            val maxShift = (clip.sourceEndMs - clip.sourceStartMs - MIN_AUDIO_DURATION_MS).coerceAtLeast(0L)
            val minShift = -min(clip.sourceStartMs, clip.timelineStartMs)
            val clampedDelta = deltaStartMs.coerceIn(minShift, maxShift)
            nextSourceStart += clampedDelta
            nextTimelineStart += clampedDelta
        }
        if (deltaEndMs != 0L) {
            val minEnd = nextSourceStart + MIN_AUDIO_DURATION_MS
            nextSourceEnd = (nextSourceEnd + deltaEndMs).coerceAtLeast(minEnd)
        }
        return clip.copy(
            sourceStartMs = nextSourceStart,
            sourceEndMs = nextSourceEnd,
            timelineStartMs = nextTimelineStart.coerceAtLeast(0L)
        )
    }

    fun moveOverlayClip(
        clips: List<TimelineOverlayClip>,
        clipId: String,
        newStartMs: Long,
        maxDurationMs: Long
    ): List<TimelineOverlayClip> = clips.map { clip ->
        if (clip.id != clipId) clip
        else {
            val safeMaxStart = (maxDurationMs - clip.durationMs).coerceAtLeast(0L)
            clip.copy(timelineStartMs = newStartMs.coerceIn(0L, safeMaxStart))
        }
    }

    fun trimOverlayClip(
        clips: List<TimelineOverlayClip>,
        clipId: String,
        deltaStartMs: Long = 0L,
        deltaEndMs: Long = 0L,
        maxDurationMs: Long
    ): List<TimelineOverlayClip> = clips.map { clip ->
        if (clip.id != clipId) clip
        else {
            var start = clip.timelineStartMs
            var dur = clip.durationMs
            if (deltaStartMs != 0L) {
                val maxShift = (dur - TimelineOverlayClip.MIN_CLIP_DURATION_MS).coerceAtLeast(0L)
                val shift = deltaStartMs.coerceIn(-start, maxShift)
                start += shift
                dur -= shift
            }
            if (deltaEndMs != 0L) {
                val maxDur = (maxDurationMs - start).coerceAtLeast(TimelineOverlayClip.MIN_CLIP_DURATION_MS)
                dur = (dur + deltaEndMs).coerceIn(TimelineOverlayClip.MIN_CLIP_DURATION_MS, maxDur)
            }
            clip.copy(timelineStartMs = start.coerceAtLeast(0L), durationMs = dur.coerceAtLeast(TimelineOverlayClip.MIN_CLIP_DURATION_MS))
        }
    }

    fun formatRulerTime(timeMs: Long): String {
        val totalSec = (timeMs.coerceAtLeast(0L) / 1000L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val tenths = (timeMs.coerceAtLeast(0L) % 1000L) / 100L
        return if (tenths > 0L && timeMs < 60_000L) {
            String.format(java.util.Locale.US, "%d:%02d.%d", mins, secs, tenths)
        } else {
            String.format(java.util.Locale.US, "%d:%02d", mins, secs)
        }
    }
}
