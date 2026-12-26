package com.example.engine

import android.content.Context
import com.example.domain.model.ProjectCutItem
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Genuine analysis categories produced by SERP AI Smart Cut Pro.
 * StoryForge does NOT claim semantic/speech understanding unless a real ASR engine is present.
 */
enum class SmartCutCategory(val label: String, val isDefaultCutCandidate: Boolean) {
    LONG_SILENCE("Long Silence", true),
    SHORT_PAUSE("Short Pause", true),
    LOW_VOLUME("Low Volume", true),
    SCENE_TRANSITION("Scene Change", false),
    REPEATED_PAUSE_SUGGESTION("Repeated Pause", true),
    USER_CUSTOM("Custom Cut", true)
}

/**
 * Transparent provenance tag distinguishing measured signals from heuristics and manual edits.
 */
enum class SmartCutBasis(val label: String) {
    MEASURED_SILENCE("Measured Silence"),
    MEASURED_LOW_VOLUME("Measured Low-Vol"),
    DETECTED_SCENE_CHANGE("Detected Scene"),
    HEURISTIC_SUGGESTION("Heuristic"),
    USER_MANUAL("Manual")
}

enum class SmartCutRunState(val label: String) {
    IDLE("Ready"),
    ANALYZING_AUDIO("Analyzing audio..."),
    ANALYZING_VIDEO("Analyzing scenes..."),
    COMPLETED("Complete"),
    CANCELLED("Cancelled"),
    FAILED("Failed")
}

data class SilenceDetectionConfig(
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("thresholdDb") val thresholdDb: Float = -35f,
    @SerializedName("lowVolumeMarginDb") val lowVolumeMarginDb: Float = 8f,
    @SerializedName("minSilenceDurationMs") val minSilenceDurationMs: Long = 500L,
    @SerializedName("shortPauseMinMs") val shortPauseMinMs: Long = 220L,
    @SerializedName("longSilenceThresholdMs") val longSilenceThresholdMs: Long = 1200L,
    @SerializedName("sensitivity") val sensitivity: Float = 0.55f,
    @SerializedName("windowSizeMs") val windowSizeMs: Long = 30L,
    @SerializedName("prePaddingMs") val prePaddingMs: Long = 120L,
    @SerializedName("postPaddingMs") val postPaddingMs: Long = 120L,
    @SerializedName("detectShortPauses") val detectShortPauses: Boolean = true,
    @SerializedName("detectLowVolume") val detectLowVolume: Boolean = true
) {
    fun normalized(): SilenceDetectionConfig = copy(
        thresholdDb = thresholdDb.coerceIn(-70f, -10f),
        lowVolumeMarginDb = lowVolumeMarginDb.coerceIn(2f, 20f),
        minSilenceDurationMs = minSilenceDurationMs.coerceIn(100L, 10_000L),
        shortPauseMinMs = shortPauseMinMs.coerceIn(80L, 2_000L),
        longSilenceThresholdMs = max(longSilenceThresholdMs, minSilenceDurationMs).coerceIn(300L, 20_000L),
        sensitivity = sensitivity.coerceIn(0f, 1f),
        windowSizeMs = windowSizeMs.coerceIn(10L, 200L),
        prePaddingMs = prePaddingMs.coerceIn(0L, 500L),
        postPaddingMs = postPaddingMs.coerceIn(0L, 500L)
    )
}

data class SceneDetectionConfig(
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("sensitivity") val sensitivity: Float = 0.55f,
    @SerializedName("minSceneDurationMs") val minSceneDurationMs: Long = 750L,
    @SerializedName("sampleIntervalMs") val sampleIntervalMs: Long = 150L,
    @SerializedName("flashFrameMaxMs") val flashFrameMaxMs: Long = 250L,
    @SerializedName("detectGradualTransitions") val detectGradualTransitions: Boolean = true
) {
    fun normalized(): SceneDetectionConfig = copy(
        sensitivity = sensitivity.coerceIn(0f, 1f),
        minSceneDurationMs = minSceneDurationMs.coerceIn(200L, 10_000L),
        sampleIntervalMs = sampleIntervalMs.coerceIn(50L, 500L),
        flashFrameMaxMs = flashFrameMaxMs.coerceIn(0L, 600L)
    )
}

data class WaveformSample(
    @SerializedName("timeMs") val timeMs: Long,
    @SerializedName("rmsDb") val rmsDb: Float,
    @SerializedName("rmsNorm") val rmsNorm: Float,
    @SerializedName("peakNorm") val peakNorm: Float
)

data class DetectedSceneBoundary(
    @SerializedName("timeMs") val timeMs: Long,
    @SerializedName("confidence") val confidence: Float,
    @SerializedName("histogramDiff") val histogramDiff: Float,
    @SerializedName("pixelDiff") val pixelDiff: Float,
    @SerializedName("isGradualTransition") val isGradualTransition: Boolean = false,
    @SerializedName("transitionStartMs") val transitionStartMs: Long = timeMs,
    @SerializedName("transitionEndMs") val transitionEndMs: Long = timeMs
)

/**
 * Editable Smart Cut proposal or user-authored cut section.
 * Always remains editable and non-destructive until the user taps Apply Selected.
 */
data class SmartCutSegment(
    @SerializedName("id") val id: String = "sc_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("startMs") val startMs: Long,
    @SerializedName("endMs") val endMs: Long,
    @SerializedName("rawStartMs") val rawStartMs: Long = startMs,
    @SerializedName("rawEndMs") val rawEndMs: Long = endMs,
    @SerializedName("category") val category: SmartCutCategory,
    @SerializedName("basis") val basis: SmartCutBasis,
    @SerializedName("label") val label: String,
    @SerializedName("detail") val detail: String = "",
    @SerializedName("confidence") val confidence: Float = 0f,
    @SerializedName("measuredRmsDb") val measuredRmsDb: Float? = null,
    @SerializedName("measuredPeakDb") val measuredPeakDb: Float? = null,
    @SerializedName("visualDiffScore") val visualDiffScore: Float? = null,
    @SerializedName("isSelectedForCut") val isSelectedForCut: Boolean = false,
    @SerializedName("isApplied") val isApplied: Boolean = false,
    @SerializedName("isManual") val isManual: Boolean = false
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class SmartCutAnalysisSummary(
    @SerializedName("hasAudioTrack") val hasAudioTrack: Boolean = false,
    @SerializedName("audioSampleRate") val audioSampleRate: Int = 0,
    @SerializedName("audioChannels") val audioChannels: Int = 0,
    @SerializedName("audioDurationMs") val audioDurationMs: Long = 0L,
    @SerializedName("videoDurationMs") val videoDurationMs: Long = 0L,
    @SerializedName("noiseFloorDb") val noiseFloorDb: Float = -60f,
    @SerializedName("framesAnalyzed") val framesAnalyzed: Int = 0,
    @SerializedName("flashFramesRejected") val flashFramesRejected: Int = 0,
    @SerializedName("audioChunksAnalyzed") val audioChunksAnalyzed: Int = 0,
    @SerializedName("analysisElapsedMs") val analysisElapsedMs: Long = 0L,
    @SerializedName("warnings") val warnings: List<String> = emptyList(),
    @SerializedName("waveform") val waveform: List<WaveformSample> = emptyList(),
    @SerializedName("sceneBoundaries") val sceneBoundaries: List<DetectedSceneBoundary> = emptyList()
)

data class SmartCutConfig(
    @SerializedName("id") val id: String = "scc_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("silenceConfig") val silenceConfig: SilenceDetectionConfig = SilenceDetectionConfig(),
    @SerializedName("sceneConfig") val sceneConfig: SceneDetectionConfig = SceneDetectionConfig(),
    @SerializedName("segments") val segments: List<SmartCutSegment> = emptyList(),
    @SerializedName("summary") val summary: SmartCutAnalysisSummary? = null,
    @SerializedName("sidecarFileName") val sidecarFileName: String = "",
    @SerializedName("lastStatus") val lastStatus: SmartCutRunState = SmartCutRunState.IDLE,
    @SerializedName("lastStatusMessage") val lastStatusMessage: String = ""
) {
    fun hasAnalysisData(): Boolean =
        segments.isNotEmpty() || (summary?.waveform?.isNotEmpty() == true) || (summary?.sceneBoundaries?.isNotEmpty() == true)

    fun selectedCutSegments(): List<SmartCutSegment> =
        segments.filter { it.isSelectedForCut && !it.isApplied && it.category != SmartCutCategory.SCENE_TRANSITION && it.endMs > it.startMs }
            .sortedBy { it.startMs }

    fun appliedCutSegments(): List<SmartCutSegment> =
        segments.filter { it.isApplied && it.endMs > it.startMs }.sortedBy { it.startMs }

    fun estimatedSavedMs(): Long =
        SmartCutTimelineMapper.normalizeRemovalRanges(
            selectedCutSegments().map { it.startMs to it.endMs },
            max(summary?.videoDurationMs ?: 0L, segments.maxOfOrNull { it.endMs } ?: 0L)
        ).sumOf { (it.second - it.first).coerceAtLeast(0L) }
}

/**
 * Pure deterministic segment editing helpers for full user control in SERP AI Smart Cut Pro.
 */
object SmartCutEditor {

    fun toggleSelectSegment(segments: List<SmartCutSegment>, id: String): List<SmartCutSegment> =
        segments.map { seg ->
            if (seg.id == id && !seg.isApplied && seg.category != SmartCutCategory.SCENE_TRANSITION) {
                seg.copy(isSelectedForCut = !seg.isSelectedForCut)
            } else seg
        }

    fun selectAllCutCandidates(
        segments: List<SmartCutSegment>,
        selected: Boolean,
        categoryFilter: SmartCutCategory? = null
    ): List<SmartCutSegment> =
        segments.map { seg ->
            val eligible = !seg.isApplied && seg.category != SmartCutCategory.SCENE_TRANSITION
            val matchesCat = categoryFilter == null || seg.category == categoryFilter
            if (eligible && matchesCat) seg.copy(isSelectedForCut = selected) else seg
        }

    fun addManualCutPoint(
        segments: List<SmartCutSegment>,
        timeMs: Long,
        totalDurationMs: Long,
        halfWidthMs: Long = 250L
    ): List<SmartCutSegment> {
        val safeTotal = totalDurationMs.coerceAtLeast(100L)
        val clampedCenter = timeMs.coerceIn(0L, safeTotal)
        val start = (clampedCenter - halfWidthMs).coerceIn(0L, (safeTotal - 50L).coerceAtLeast(0L))
        val end = (clampedCenter + halfWidthMs).coerceIn(start + 50L, safeTotal)
        val custom = SmartCutSegment(
            startMs = start,
            endMs = end,
            rawStartMs = start,
            rawEndMs = end,
            category = SmartCutCategory.USER_CUSTOM,
            basis = SmartCutBasis.USER_MANUAL,
            label = "Manual Cut",
            detail = "Added at ${formatSmartCutMs(clampedCenter)}",
            confidence = 1.0f,
            isSelectedForCut = true,
            isManual = true
        )
        return (segments + custom).sortedWith(compareBy<SmartCutSegment> { it.startMs }.thenBy { it.endMs })
    }

    fun addCustomRemovalRange(
        segments: List<SmartCutSegment>,
        startMs: Long,
        endMs: Long,
        totalDurationMs: Long,
        label: String = "Custom Cut"
    ): List<SmartCutSegment> {
        val safeTotal = totalDurationMs.coerceAtLeast(100L)
        val s = min(startMs, endMs).coerceIn(0L, (safeTotal - 50L).coerceAtLeast(0L))
        val e = max(startMs, endMs).coerceIn(s + 50L, safeTotal)
        val seg = SmartCutSegment(
            startMs = s,
            endMs = e,
            rawStartMs = s,
            rawEndMs = e,
            category = SmartCutCategory.USER_CUSTOM,
            basis = SmartCutBasis.USER_MANUAL,
            label = label,
            detail = "User-selected range ${formatSmartCutMs(s)}–${formatSmartCutMs(e)}",
            confidence = 1.0f,
            isSelectedForCut = true,
            isManual = true
        )
        return (segments + seg).sortedWith(compareBy<SmartCutSegment> { it.startMs }.thenBy { it.endMs })
    }

    fun updateSegmentBounds(
        segments: List<SmartCutSegment>,
        id: String,
        newStartMs: Long,
        newEndMs: Long,
        totalDurationMs: Long,
        minDurationMs: Long = 50L
    ): List<SmartCutSegment> {
        val safeTotal = totalDurationMs.coerceAtLeast(minDurationMs)
        return segments.map { seg ->
            if (seg.id != id || seg.isApplied) {
                seg
            } else if (seg.category == SmartCutCategory.SCENE_TRANSITION) {
                val moved = newStartMs.coerceIn(0L, safeTotal)
                seg.copy(startMs = moved, endMs = (moved + 1L).coerceAtMost(safeTotal))
            } else {
                val clampedStart = newStartMs.coerceIn(0L, (safeTotal - minDurationMs).coerceAtLeast(0L))
                val clampedEnd = newEndMs.coerceIn(clampedStart + minDurationMs, safeTotal)
                seg.copy(startMs = clampedStart, endMs = clampedEnd)
            }
        }.sortedWith(compareBy<SmartCutSegment> { it.startMs }.thenBy { it.endMs })
    }

    fun moveSegmentWindow(
        segments: List<SmartCutSegment>,
        id: String,
        deltaMs: Long,
        totalDurationMs: Long
    ): List<SmartCutSegment> {
        val safeTotal = totalDurationMs.coerceAtLeast(50L)
        return segments.map { seg ->
            if (seg.id != id || seg.isApplied) {
                seg
            } else {
                val dur = seg.durationMs.coerceAtLeast(1L)
                val maxStart = (safeTotal - dur).coerceAtLeast(0L)
                val nextStart = (seg.startMs + deltaMs).coerceIn(0L, maxStart)
                val nextEnd = if (seg.category == SmartCutCategory.SCENE_TRANSITION) {
                    (nextStart + 1L).coerceAtMost(safeTotal)
                } else {
                    (nextStart + dur).coerceAtMost(safeTotal)
                }
                seg.copy(startMs = nextStart, endMs = nextEnd)
            }
        }.sortedWith(compareBy<SmartCutSegment> { it.startMs }.thenBy { it.endMs })
    }

    fun mergeAdjacentSegments(
        segments: List<SmartCutSegment>,
        firstId: String,
        secondId: String,
        totalDurationMs: Long
    ): List<SmartCutSegment> {
        if (firstId == secondId) return segments
        val a = segments.firstOrNull { it.id == firstId } ?: return segments
        val b = segments.firstOrNull { it.id == secondId } ?: return segments
        if (a.isApplied || b.isApplied) return segments
        if (a.category == SmartCutCategory.SCENE_TRANSITION || b.category == SmartCutCategory.SCENE_TRANSITION) return segments

        val safeTotal = totalDurationMs.coerceAtLeast(100L)
        val start = min(a.startMs, b.startMs).coerceIn(0L, safeTotal)
        val end = max(a.endMs, b.endMs).coerceIn(start + 1L, safeTotal)
        val rawStart = min(a.rawStartMs, b.rawStartMs).coerceIn(0L, safeTotal)
        val rawEnd = max(a.rawEndMs, b.rawEndMs).coerceIn(rawStart + 1L, safeTotal)
        val avgConf = (a.confidence + b.confidence) * 0.5f
        val merged = a.copy(
            id = "sc_m_${UUID.randomUUID().toString().take(6)}",
            startMs = start,
            endMs = end,
            rawStartMs = rawStart,
            rawEndMs = rawEnd,
            label = "Merged Cut",
            detail = "Merged ${a.label} + ${b.label}",
            confidence = avgConf.coerceIn(0f, 1f),
            measuredRmsDb = listOfNotNull(a.measuredRmsDb, b.measuredRmsDb).takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            measuredPeakDb = listOfNotNull(a.measuredPeakDb, b.measuredPeakDb).maxOrNull(),
            isSelectedForCut = a.isSelectedForCut || b.isSelectedForCut,
            isManual = a.isManual || b.isManual
        )
        return (segments.filterNot { it.id == firstId || it.id == secondId } + merged)
            .sortedWith(compareBy<SmartCutSegment> { it.startMs }.thenBy { it.endMs })
    }

    fun restoreRemovedSegment(segments: List<SmartCutSegment>, id: String): List<SmartCutSegment> =
        segments.map { seg ->
            if (seg.id == id) seg.copy(isApplied = false, isSelectedForCut = false) else seg
        }

    fun restoreAllRemovedSegments(segments: List<SmartCutSegment>): List<SmartCutSegment> =
        segments.map { seg ->
            if (seg.isApplied) seg.copy(isApplied = false, isSelectedForCut = false) else seg
        }

    fun deleteSegment(segments: List<SmartCutSegment>, id: String): List<SmartCutSegment> =
        segments.filterNot { it.id == id }
}

/**
 * Verified 5-Stage Export Pipeline & Non-Destructive Time-Mapping Layer:
 *
 *  Stage 1 — Smart Cut Edit Decisions (EDL split in source-media coordinates):
 *      Removes ONLY user-approved source ranges BEFORE rendering so deleted frames are never
 *      decoded, reversed, speed-ramped, inpainted, or tracked. Keeps per-clip source coordinates
 *      accurate for Object Removal masks and Motion Tracking keyframes.
 *  Stage 2 — Reverse Video (`RealReverseVideoEngine`) on each kept sub-clip.
 *      (If original clip is reversed, kept sub-clip order is reversed so playback stays continuous.)
 *  Stage 3 — Speed Curve (`RealSpeedCurveEngine`) on each kept sub-clip.
 *  Stage 4 — Object Removal (`RealVideoInpaintingEngine`) on each kept sub-clip.
 *  Stage 5 — Motion Tracking Attachments (`RealMotionTrackingRenderer`) on each kept sub-clip.
 *  Stage 6 — Media3 Transformer final composition, filters, overlays, music sync, and validation.
 */
object SmartCutTimelineMapper {

    /**
     * Sorts, clamps, removes invalid (end <= start), and merges overlapping/duplicate removal ranges.
     */
    fun normalizeRemovalRanges(
        rawRanges: List<Pair<Long, Long>>,
        totalDurationMs: Long,
        clipStartMs: Long = 0L
    ): List<Pair<Long, Long>> {
        val safeEnd = max(clipStartMs, totalDurationMs)
        if (rawRanges.isEmpty() || safeEnd <= clipStartMs) return emptyList()

        val valid = rawRanges.mapNotNull { (s, e) ->
            val lo = min(s, e).coerceIn(clipStartMs, safeEnd)
            val hi = max(s, e).coerceIn(clipStartMs, safeEnd)
            if (hi > lo) lo to hi else null
        }.sortedWith(compareBy<Pair<Long, Long>> { it.first }.thenBy { it.second })

        if (valid.isEmpty()) return emptyList()
        val merged = mutableListOf<Pair<Long, Long>>()
        var curStart = valid.first().first
        var curEnd = valid.first().second
        for (i in 1 until valid.size) {
            val (ns, ne) = valid[i]
            if (ns <= curEnd) {
                curEnd = max(curEnd, ne)
            } else {
                merged.add(curStart to curEnd)
                curStart = ns
                curEnd = ne
            }
        }
        merged.add(curStart to curEnd)
        return merged
    }

    /**
     * Computes kept source-media intervals inside `[clipStartMs, clipEndMs]` after excluding `cutRanges`.
     */
    fun buildKeptRanges(
        clipStartMs: Long,
        clipEndMs: Long,
        cutRanges: List<Pair<Long, Long>>,
        minKeptMs: Long = 50L
    ): List<Pair<Long, Long>> {
        val safeStart = clipStartMs.coerceAtLeast(0L)
        val safeEnd = max(safeStart, clipEndMs)
        if (safeEnd - safeStart <= 0L) return emptyList()

        val normalizedCuts = normalizeRemovalRanges(cutRanges, safeEnd, safeStart)
        if (normalizedCuts.isEmpty()) return listOf(safeStart to safeEnd)

        val kept = mutableListOf<Pair<Long, Long>>()
        var cursor = safeStart
        for ((cutStart, cutEnd) in normalizedCuts) {
            if (cutStart - cursor >= minKeptMs) {
                kept.add(cursor to cutStart)
            }
            cursor = max(cursor, cutEnd)
        }
        if (safeEnd - cursor >= minKeptMs) {
            kept.add(cursor to safeEnd)
        }
        return kept
    }

    /**
     * Maps a source timestamp to the output timeline timestamp (relative to 0) after cut removals.
     * Returns `null` if [sourceMs] falls inside a removed cut region or outside the clip range.
     */
    fun sourceToOutputMs(
        sourceMs: Long,
        clipStartMs: Long,
        clipEndMs: Long,
        cutRanges: List<Pair<Long, Long>>
    ): Long? {
        if (sourceMs < clipStartMs || sourceMs > clipEndMs) return null
        val kept = buildKeptRanges(clipStartMs, clipEndMs, cutRanges, minKeptMs = 1L)
        var outCursor = 0L
        for ((ks, ke) in kept) {
            if (sourceMs in ks..ke) {
                return outCursor + (sourceMs - ks)
            }
            outCursor += (ke - ks)
        }
        return null
    }

    /**
     * Maps an output timeline timestamp (relative to 0) back to the exact source media timestamp.
     * Keeps audio/video sync deterministic across multiple cuts and VFR frames.
     */
    fun outputToSourceMs(
        outputMs: Long,
        clipStartMs: Long,
        clipEndMs: Long,
        cutRanges: List<Pair<Long, Long>>
    ): Long {
        val kept = buildKeptRanges(clipStartMs, clipEndMs, cutRanges, minKeptMs = 1L)
        if (kept.isEmpty()) return clipStartMs
        if (outputMs <= 0L) return kept.first().first

        var outCursor = 0L
        for ((ks, ke) in kept) {
            val dur = (ke - ks).coerceAtLeast(1L)
            if (outputMs < outCursor + dur) {
                return ks + (outputMs - outCursor)
            }
            outCursor += dur
        }
        return kept.last().second
    }

    fun totalOutputDurationMs(
        clipStartMs: Long,
        clipEndMs: Long,
        cutRanges: List<Pair<Long, Long>>
    ): Long = buildKeptRanges(clipStartMs, clipEndMs, cutRanges, minKeptMs = 1L)
        .sumOf { (it.second - it.first).coerceAtLeast(0L) }

    /**
     * Slices a normalized SpeedCurveConfig onto a kept sub-clip `[subStartMs, subEndMs]`
     * within an original parent clip `[parentStartMs, parentEndMs]`.
     */
    fun sliceSpeedCurveForRange(
        curve: SpeedCurveConfig?,
        parentStartMs: Long,
        parentEndMs: Long,
        subStartMs: Long,
        subEndMs: Long
    ): SpeedCurveConfig? {
        if (curve == null) return null
        val parentDur = (parentEndMs - parentStartMs).coerceAtLeast(1L).toFloat()
        val u0 = ((subStartMs - parentStartMs) / parentDur).coerceIn(0f, 1f)
        val u1 = ((subEndMs - parentStartMs) / parentDur).coerceIn(u0 + 0.001f, 1f)
        val span = (u1 - u0).coerceAtLeast(0.001f)

        val norm = SpeedCurveMath.normalizeCurve(curve)
        if (norm.constantSpeedValueOrNull() != null) return norm

        val startSpeed = SpeedCurveMath.sampleSpeedAt(norm, u0)
        val endSpeed = SpeedCurveMath.sampleSpeedAt(norm, u1)
        val interior = norm.points.filter { it.normalizedPosition in (u0 + 0.005f)..(u1 - 0.005f) }.map { pt ->
            pt.copy(
                id = "sp_${UUID.randomUUID().toString().take(6)}",
                normalizedPosition = ((pt.normalizedPosition - u0) / span).coerceIn(0.005f, 0.995f)
            )
        }
        val slicedPoints = buildList {
            add(SerpSpeedCurvePoint(normalizedPosition = 0f, speed = startSpeed, interpolationAfter = norm.points.firstOrNull()?.interpolationAfter ?: SpeedInterpolationMode.LINEAR))
            addAll(interior)
            add(SerpSpeedCurvePoint(normalizedPosition = 1f, speed = endSpeed, interpolationAfter = norm.points.lastOrNull()?.interpolationAfter ?: SpeedInterpolationMode.LINEAR))
        }
        return SpeedCurveMath.normalizeCurve(norm.copy(points = slicedPoints))
    }

    /**
     * Converts approved removal ranges into non-destructive split `ProjectCutItem` sub-clips
     * while preserving per-clip filter, reverse, speed curve, motion tracking, and object removal metadata.
     */
    fun applyCutsToProjectClip(
        clip: ProjectCutItem,
        cutRanges: List<Pair<Long, Long>>,
        minKeptMs: Long = 100L
    ): List<ProjectCutItem> {
        val kept = buildKeptRanges(clip.startMs, clip.endMs, cutRanges, minKeptMs = minKeptMs)
        if (kept.isEmpty()) return listOf(clip)

        val orderedKept = if (clip.isReversed) kept.asReversed() else kept
        return orderedKept.mapIndexed { idx, (ks, ke) ->
            val subCurve = sliceSpeedCurveForRange(clip.speedCurve, clip.startMs, clip.endMs, ks, ke)
            val subOrm = clip.objectRemoval?.let { orm ->
                val clampedStart = orm.rangeStartMs.coerceIn(ks, ke)
                val clampedEnd = if (orm.rangeEndMs > orm.rangeStartMs) orm.rangeEndMs.coerceIn(clampedStart, ke) else ke
                orm.copy(rangeStartMs = clampedStart, rangeEndMs = clampedEnd)
            }
            val subSmartCut = clip.smartCut?.copy(
                segments = clip.smartCut.segments.map { seg ->
                    val overlapsCut = cutRanges.any { (cs, ce) -> seg.startMs < ce && seg.endMs > cs }
                    if (seg.isSelectedForCut && overlapsCut) seg.copy(isApplied = true, isSelectedForCut = false) else seg
                }
            )
            clip.copy(
                id = if (orderedKept.size == 1) clip.id else "${clip.id}_sc${idx + 1}",
                startMs = ks,
                endMs = ke,
                label = if (orderedKept.size == 1) clip.label else "${clip.label.ifBlank { "Clip" }} #${idx + 1}",
                speedCurve = subCurve,
                objectRemoval = subOrm,
                smartCut = subSmartCut
            )
        }
    }
}

/**
 * Atomic project-local JSON sidecar persistence for Smart Cut analysis data (segments + waveform)
 * so Room DB v6 stays compact.
 */
object SmartCutSidecarStore {
    private const val DIR_NAME = "smart_cut_data"
    private val gson = Gson()
    private val SAFE_NAME_REGEX = Regex("[^a-zA-Z0-9_\\-]")

    fun sidecarDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun buildFileName(projectId: String, clipId: String): String {
        val safeProj = projectId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "proj" }
        val safeClip = clipId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "clip" }
        return "sc_${safeProj}_${safeClip}.json"
    }

    fun saveConfig(context: Context, fileName: String, config: SmartCutConfig): Result<File> = runCatching {
        val dir = sidecarDir(context)
        val cleanName = File(fileName).name.ifBlank { "sc_default.json" }
        val target = File(dir, cleanName)
        val tmp = File(dir, "$cleanName.tmp")
        tmp.writeText(gson.toJson(config))
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        target
    }

    fun loadConfig(context: Context, fileName: String): SmartCutConfig? {
        if (fileName.isBlank()) return null
        val target = File(sidecarDir(context), File(fileName).name)
        if (!target.exists() || target.length() <= 0L) return null
        return runCatching {
            gson.fromJson(target.readText(), SmartCutConfig::class.java)
        }.getOrNull()
    }

    fun deleteSidecar(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        runCatching {
            val target = File(sidecarDir(context), File(fileName).name)
            if (target.exists()) target.delete()
        }
    }
}

fun formatSmartCutMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (safe % 1000L) / 100L
    return String.format("%d:%02d.%d", mins, secs, tenths)
}
