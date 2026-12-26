package com.example.engine

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID
import kotlin.math.abs

enum class TrackingDirection(val label: String) {
    FORWARD("Forward"),
    BACKWARD("Backward")
}

enum class TrackingRunState(val label: String) {
    IDLE("Ready"),
    TRACKING("Tracking..."),
    PAUSED("Paused"),
    COMPLETED("Tracked"),
    LOST("Target Lost"),
    CANCELLED("Cancelled"),
    FAILED("Failed")
}

data class TrackingRegionRect(
    @SerializedName("centerX") val centerX: Float = 0.5f,
    @SerializedName("centerY") val centerY: Float = 0.5f,
    @SerializedName("width") val width: Float = 0.22f,
    @SerializedName("height") val height: Float = 0.22f
) {
    fun normalized(): TrackingRegionRect {
        val w = width.coerceIn(0.04f, 0.95f)
        val h = height.coerceIn(0.04f, 0.95f)
        val cx = centerX.coerceIn(w * 0.5f, 1f - w * 0.5f)
        val cy = centerY.coerceIn(h * 0.5f, 1f - h * 0.5f)
        return TrackingRegionRect(cx, cy, w, h)
    }
}

/**
 * Single frame-accurate tracking record produced by [RealMotionTrackingEngine] or manual user correction.
 */
data class TrackingKeyframe(
    @SerializedName("timeMs") val timeMs: Long,
    @SerializedName("sourceTimeMs") val sourceTimeMs: Long = timeMs,
    @SerializedName("centerX") val centerX: Float,
    @SerializedName("centerY") val centerY: Float,
    @SerializedName("width") val width: Float,
    @SerializedName("height") val height: Float,
    @SerializedName("confidence") val confidence: Float,
    @SerializedName("isOccluded") val isOccluded: Boolean = false,
    @SerializedName("isLost") val isLost: Boolean = false,
    @SerializedName("isManual") val isManual: Boolean = false,
    @SerializedName("isSceneCut") val isSceneCut: Boolean = false
)

enum class TrackedAttachmentKind(val label: String) {
    TEXT("Text"),
    STICKER("Sticker"),
    IMAGE_OVERLAY("Image"),
    BLUR_REGION("Blur"),
    PIXELATION_REGION("Pixelate"),
    SHAPE_OVERLAY("Shape"),
    PIP_OVERLAY("PiP")
}

enum class TrackedShapeKind(val label: String) {
    RECTANGLE("Rect"),
    CIRCLE("Circle"),
    ARROW("Arrow"),
    CALLOUT("Callout")
}

/**
 * User-configurable element attached to (or detached from) a clip's tracked motion path.
 */
data class TrackedAttachmentItem(
    @SerializedName("id") val id: String = "att_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("kind") val kind: TrackedAttachmentKind = TrackedAttachmentKind.TEXT,
    @SerializedName("label") val label: String = "Tracked Label",
    @SerializedName("textContent") val textContent: String = "TRACKED",
    @SerializedName("stickerEmoji") val stickerEmoji: String = "🎯",
    @SerializedName("imageUri") val imageUri: String = "",
    @SerializedName("shapeKind") val shapeKind: TrackedShapeKind = TrackedShapeKind.RECTANGLE,
    @SerializedName("colorHex") val colorHex: String = "#00E5FF",
    @SerializedName("blurStrength") val blurStrength: Int = 18,
    @SerializedName("pixelBlockSize") val pixelBlockSize: Int = 16,
    @SerializedName("offsetX") val offsetX: Float = 0f,
    @SerializedName("offsetY") val offsetY: Float = -0.10f,
    @SerializedName("widthNorm") val widthNorm: Float = 0.24f,
    @SerializedName("heightNorm") val heightNorm: Float = 0.14f,
    @SerializedName("rotationDeg") val rotationDeg: Float = 0f,
    @SerializedName("scale") val scale: Float = 1.0f,
    @SerializedName("opacity") val opacity: Float = 1.0f,
    @SerializedName("startMs") val startMs: Long = 0L,
    @SerializedName("endMs") val endMs: Long = 60_000L,
    @SerializedName("timeOffsetMs") val timeOffsetMs: Long = 0L,
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("isAttached") val isAttached: Boolean = true
)

/**
 * Per-clip SERP Motion Tracking Pro configuration persisted inside VCP and autosaves.
 * Dense keyframes can be stored in a project-local JSON sidecar file to avoid bloating Room rows.
 */
data class MotionTrackingConfig(
    @SerializedName("id") val id: String = "trk_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("targetRect") val targetRect: TrackingRegionRect = TrackingRegionRect(),
    @SerializedName("trackStartMs") val trackStartMs: Long = 0L,
    @SerializedName("trackEndMs") val trackEndMs: Long = 0L,
    @SerializedName("direction") val direction: TrackingDirection = TrackingDirection.FORWARD,
    @SerializedName("sensitivity") val sensitivity: Float = 0.6f,
    @SerializedName("confidenceThreshold") val confidenceThreshold: Float = 0.45f,
    @SerializedName("sampleIntervalMs") val sampleIntervalMs: Long = 100L,
    @SerializedName("isEnabled") val isEnabled: Boolean = false,
    @SerializedName("lastStatus") val lastStatus: TrackingRunState = TrackingRunState.IDLE,
    @SerializedName("lastStatusMessage") val lastStatusMessage: String = "",
    @SerializedName("keyframes") val keyframes: List<TrackingKeyframe> = emptyList(),
    @SerializedName("sidecarFileName") val sidecarFileName: String = "",
    @SerializedName("attachments") val attachments: List<TrackedAttachmentItem> = emptyList()
) {
    fun hasValidTrackingData(): Boolean =
        keyframes.any { !it.isLost && !it.isSceneCut }

    fun hasRenderableAttachments(): Boolean =
        isEnabled && attachments.any { it.enabled } && (hasValidTrackingData() || attachments.any { !it.isAttached })

    fun averageConfidence(): Float {
        val valid = keyframes.filter { !it.isLost && !it.isSceneCut }
        if (valid.isEmpty()) return 0f
        return valid.map { it.confidence }.average().toFloat()
    }
}

/**
 * Resolved frame transform for rendering a [TrackedAttachmentItem] on a preview or export frame.
 */
data class ResolvedAttachmentTransform(
    val visible: Boolean,
    val centerX: Float,
    val centerY: Float,
    val widthNorm: Float,
    val heightNorm: Float,
    val rotationDeg: Float,
    val scale: Float,
    val opacity: Float,
    val confidence: Float,
    val isOccluded: Boolean,
    val isLost: Boolean
)

/**
 * Pure deterministic math helpers for keyframe interpolation, manual editing,
 * attachment coordinate resolution, and combined Reverse + Speed Curve timestamp mapping.
 */
object MotionTrackingMath {

    fun interpolateAt(
        keyframes: List<TrackingKeyframe>,
        timeMs: Long,
        maxLostGapMs: Long = 450L
    ): TrackingKeyframe? {
        if (keyframes.isEmpty()) return null
        val sorted = keyframes.sortedBy { it.timeMs }

        // Exact hit check
        sorted.firstOrNull { abs(it.timeMs - timeMs) <= 2L }?.let { return it }

        val prev = sorted.lastOrNull { it.timeMs <= timeMs }
        val next = sorted.firstOrNull { it.timeMs >= timeMs }

        if (prev == null) return next?.takeIf { !it.isLost && abs(it.timeMs - timeMs) <= maxLostGapMs }
        if (next == null) return prev.takeIf { !it.isLost && abs(timeMs - it.timeMs) <= maxLostGapMs }

        // Never invent coordinates across an explicit loss or scene cut
        if (prev.isLost || prev.isSceneCut) return prev
        if (next.isLost || next.isSceneCut) {
            return if (abs(timeMs - prev.timeMs) <= maxLostGapMs) prev else next
        }

        val span = (next.timeMs - prev.timeMs).coerceAtLeast(1L)
        val t = ((timeMs - prev.timeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        return TrackingKeyframe(
            timeMs = timeMs,
            sourceTimeMs = (prev.sourceTimeMs + ((next.sourceTimeMs - prev.sourceTimeMs) * t).toLong()),
            centerX = (prev.centerX + (next.centerX - prev.centerX) * t).coerceIn(0f, 1f),
            centerY = (prev.centerY + (next.centerY - prev.centerY) * t).coerceIn(0f, 1f),
            width = (prev.width + (next.width - prev.width) * t).coerceIn(0.02f, 1f),
            height = (prev.height + (next.height - prev.height) * t).coerceIn(0.02f, 1f),
            confidence = (prev.confidence + (next.confidence - prev.confidence) * t).coerceIn(0f, 1f),
            isOccluded = prev.isOccluded && next.isOccluded,
            isLost = false,
            isManual = prev.isManual && next.isManual,
            isSceneCut = false
        )
    }

    fun resolveAttachmentTransform(
        attachment: TrackedAttachmentItem,
        config: MotionTrackingConfig,
        clipTimeMs: Long
    ): ResolvedAttachmentTransform {
        if (!attachment.enabled || clipTimeMs < attachment.startMs || clipTimeMs > attachment.endMs) {
            return ResolvedAttachmentTransform(
                visible = false,
                centerX = 0.5f,
                centerY = 0.5f,
                widthNorm = attachment.widthNorm,
                heightNorm = attachment.heightNorm,
                rotationDeg = attachment.rotationDeg,
                scale = attachment.scale,
                opacity = 0f,
                confidence = 0f,
                isOccluded = false,
                isLost = false
            )
        }

        val effectiveW = (attachment.widthNorm * attachment.scale).coerceIn(0.02f, 1f)
        val effectiveH = (attachment.heightNorm * attachment.scale).coerceIn(0.02f, 1f)

        if (!attachment.isAttached) {
            val baseX = (config.targetRect.centerX + attachment.offsetX).coerceIn(0f, 1f)
            val baseY = (config.targetRect.centerY + attachment.offsetY).coerceIn(0f, 1f)
            return ResolvedAttachmentTransform(
                visible = true,
                centerX = baseX,
                centerY = baseY,
                widthNorm = effectiveW,
                heightNorm = effectiveH,
                rotationDeg = attachment.rotationDeg,
                scale = attachment.scale,
                opacity = attachment.opacity.coerceIn(0f, 1f),
                confidence = 1f,
                isOccluded = false,
                isLost = false
            )
        }

        val sampled = interpolateAt(config.keyframes, clipTimeMs + attachment.timeOffsetMs)
        if (sampled == null || sampled.isLost || sampled.isSceneCut) {
            return ResolvedAttachmentTransform(
                visible = false,
                centerX = config.targetRect.centerX,
                centerY = config.targetRect.centerY,
                widthNorm = effectiveW,
                heightNorm = effectiveH,
                rotationDeg = attachment.rotationDeg,
                scale = attachment.scale,
                opacity = 0f,
                confidence = sampled?.confidence ?: 0f,
                isOccluded = sampled?.isOccluded ?: false,
                isLost = true
            )
        }

        val useTargetSize = attachment.kind == TrackedAttachmentKind.BLUR_REGION ||
            attachment.kind == TrackedAttachmentKind.PIXELATION_REGION
        val finalW = if (useTargetSize) (sampled.width * attachment.scale).coerceIn(0.03f, 1f) else effectiveW
        val finalH = if (useTargetSize) (sampled.height * attachment.scale).coerceIn(0.03f, 1f) else effectiveH

        return ResolvedAttachmentTransform(
            visible = true,
            centerX = (sampled.centerX + attachment.offsetX).coerceIn(0f, 1f),
            centerY = (sampled.centerY + attachment.offsetY).coerceIn(0f, 1f),
            widthNorm = finalW,
            heightNorm = finalH,
            rotationDeg = attachment.rotationDeg,
            scale = attachment.scale,
            opacity = attachment.opacity.coerceIn(0f, 1f),
            confidence = sampled.confidence,
            isOccluded = sampled.isOccluded,
            isLost = false
        )
    }

    fun upsertKeyframe(existing: List<TrackingKeyframe>, keyframe: TrackingKeyframe, mergeToleranceMs: Long = 15L): List<TrackingKeyframe> {
        val filtered = existing.filterNot { abs(it.timeMs - keyframe.timeMs) <= mergeToleranceMs }
        return (filtered + keyframe).sortedBy { it.timeMs }
    }

    fun deleteKeyframe(existing: List<TrackingKeyframe>, timeMs: Long, toleranceMs: Long = 15L): List<TrackingKeyframe> =
        existing.filterNot { abs(it.timeMs - timeMs) <= toleranceMs }.sortedBy { it.timeMs }

    fun manualCorrectAt(
        existing: List<TrackingKeyframe>,
        timeMs: Long,
        rect: TrackingRegionRect
    ): List<TrackingKeyframe> {
        val safe = rect.normalized()
        val corrected = TrackingKeyframe(
            timeMs = timeMs,
            sourceTimeMs = timeMs,
            centerX = safe.centerX,
            centerY = safe.centerY,
            width = safe.width,
            height = safe.height,
            confidence = 1.0f,
            isOccluded = false,
            isLost = false,
            isManual = true,
            isSceneCut = false
        )
        return upsertKeyframe(existing, corrected)
    }

    fun mergeRetrackedSection(
        existing: List<TrackingKeyframe>,
        sectionStartMs: Long,
        sectionEndMs: Long,
        newSection: List<TrackingKeyframe>,
        preserveManualKeyframes: Boolean = false
    ): List<TrackingKeyframe> {
        val minT = minOf(sectionStartMs, sectionEndMs)
        val maxT = maxOf(sectionStartMs, sectionEndMs)
        val kept = existing.filter { kf ->
            kf.timeMs < minT || kf.timeMs > maxT || (preserveManualKeyframes && kf.isManual)
        }
        val merged = kept.toMutableList()
        newSection.forEach { nk ->
            if (!preserveManualKeyframes || kept.none { it.isManual && abs(it.timeMs - nk.timeMs) <= 15L }) {
                merged.removeAll { abs(it.timeMs - nk.timeMs) <= 15L }
                merged.add(nk)
            }
        }
        return merged.sortedBy { it.timeMs }
    }
}

/**
 * Maps timestamps between the final exported video timeline and the original clip's tracking path
 * when combined with Reverse and/or Variable Speed Curve processing.
 *
 * Processing order:
 * 1. Reverse (`RealReverseVideoEngine`)
 * 2. Speed Curve (`RealSpeedCurveEngine`)
 * 3. Motion Tracking Attachments (`RealMotionTrackingRenderer`)
 *
 * This order keeps text, stickers, blur, and pixelation crisp and locked onto the object at its
 * exact remapped timestamp.
 */
object TrackingTimelineMapper {
    fun mapOutputTimeToSourceTrackMs(
        outputTimeMs: Long,
        clipStartMs: Long,
        clipDurationMs: Long,
        isReversed: Boolean,
        speedTimeMap: SpeedTimeMap?
    ): Long {
        val safeDur = clipDurationMs.coerceAtLeast(1L)
        val postReverseLocalMs = if (speedTimeMap != null) {
            (speedTimeMap.outputToSourceUs(outputTimeMs.coerceAtLeast(0L) * 1000L) / 1000L).coerceIn(0L, safeDur)
        } else {
            outputTimeMs.coerceIn(0L, safeDur)
        }
        val originalLocalMs = if (isReversed) {
            (safeDur - postReverseLocalMs).coerceIn(0L, safeDur)
        } else {
            postReverseLocalMs
        }
        return clipStartMs + originalLocalMs
    }
}

/**
 * Project-local JSON sidecar storage for dense tracking keyframe arrays so Room DB v6 rows stay small.
 */
object MotionTrackingSidecarStore {
    private const val DIR_NAME = "motion_tracks"
    private val gson = Gson()
    private val SAFE_NAME_REGEX = Regex("[^a-zA-Z0-9_\\-]")

    fun sidecarDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun buildFileName(projectId: String, clipId: String): String {
        val safeProj = projectId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "proj" }
        val safeClip = clipId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "clip" }
        return "trk_${safeProj}_${safeClip}.json"
    }

    fun saveKeyframes(context: Context, fileName: String, keyframes: List<TrackingKeyframe>): Result<File> = runCatching {
        val dir = sidecarDir(context)
        val cleanName = File(fileName).name.ifBlank { "trk_default.json" }
        val target = File(dir, cleanName)
        val tmp = File(dir, "$cleanName.tmp")
        tmp.writeText(gson.toJson(keyframes))
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        target
    }

    fun loadKeyframes(context: Context, fileName: String): List<TrackingKeyframe>? {
        if (fileName.isBlank()) return null
        val target = File(sidecarDir(context), File(fileName).name)
        if (!target.exists() || target.length() <= 0L) return null
        return runCatching {
            val type = object : TypeToken<List<TrackingKeyframe>>() {}.type
            gson.fromJson<List<TrackingKeyframe>>(target.readText(), type)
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
