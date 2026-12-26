package com.example.engine

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class MaskToolMode(val label: String) {
    BRUSH("Brush"),
    ERASER("Eraser"),
    RECTANGLE("Rect"),
    FREEHAND("Freehand")
}

enum class InpaintingMethod(val label: String, val shortDesc: String) {
    HYBRID_TEMPORAL_SPATIAL("Hybrid", "Temporal neighbor background + exemplar/diffusion fill"),
    TEMPORAL_MEDIAN("Temporal", "Motion-compensated median from neighbor frames"),
    PATCH_EXEMPLAR("Patch Copy", "Best-match SSD texture patch cloning from surroundings"),
    SPATIAL_DIFFUSION("Spatial", "Distance-weighted boundary + harmonic gradient diffusion")
}

enum class RemovalQuality(val label: String, val patchSearchRadius: Int, val diffusionIterations: Int, val maxLongEdge: Int) {
    FAST("Fast", patchSearchRadius = 10, diffusionIterations = 6, maxLongEdge = 960),
    BALANCED("Balanced", patchSearchRadius = 16, diffusionIterations = 12, maxLongEdge = 1280),
    HIGH("High", patchSearchRadius = 24, diffusionIterations = 20, maxLongEdge = 1920)
}

enum class RemovalRunState(val label: String) {
    IDLE("Ready"),
    PREVIEWING("Previewing..."),
    PROCESSING("Inpainting..."),
    COMPLETED("Removed"),
    CANCELLED("Cancelled"),
    FAILED("Failed")
}

/**
 * Normalized [0..1] coordinate inside the source video frame so masks stay resolution-independent
 * between compact phone preview and full-resolution MP4 export.
 */
data class MaskPoint(
    @SerializedName("x") val x: Float,
    @SerializedName("y") val y: Float
) {
    fun clamped(): MaskPoint = MaskPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

/**
 * One user-authored mask element (brush stroke, eraser stroke, rectangle, or freehand lasso).
 */
data class MaskStrokeElement(
    @SerializedName("id") val id: String = "ms_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("mode") val mode: MaskToolMode = MaskToolMode.BRUSH,
    @SerializedName("points") val points: List<MaskPoint> = emptyList(),
    @SerializedName("brushSizeNorm") val brushSizeNorm: Float = 0.06f,
    @SerializedName("edgeSoftness") val edgeSoftness: Float = 0.25f
)

/**
 * Per-frame mask layer. Can be hand-drawn, copied from an adjacent frame, or generated from
 * SERP Motion Tracking Pro coordinates (always requiring user inspection/approval before removal).
 */
data class FrameMaskLayer(
    @SerializedName("timeMs") val timeMs: Long,
    @SerializedName("elements") val elements: List<MaskStrokeElement> = emptyList(),
    @SerializedName("isManual") val isManual: Boolean = true,
    @SerializedName("generatedFromTracking") val generatedFromTracking: Boolean = false
)

/**
 * Full per-clip SERP Object Removal Pro configuration stored in VCP and autosaves.
 * Dense per-frame mask arrays can be offloaded into a project-local JSON sidecar to keep Room v6 compact.
 */
data class ObjectRemovalConfig(
    @SerializedName("id") val id: String = "orm_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("isEnabled") val isEnabled: Boolean = false,
    @SerializedName("method") val method: InpaintingMethod = InpaintingMethod.HYBRID_TEMPORAL_SPATIAL,
    @SerializedName("quality") val quality: RemovalQuality = RemovalQuality.BALANCED,
    @SerializedName("removalStrength") val removalStrength: Float = 1.0f,
    @SerializedName("edgeBlending") val edgeBlending: Float = 0.70f,
    @SerializedName("featherPx") val featherPx: Int = 5,
    @SerializedName("expandPx") val expandPx: Int = 2, // Positive expands, negative contracts
    @SerializedName("temporalRadiusFrames") val temporalRadiusFrames: Int = 3,
    @SerializedName("neighborStepMs") val neighborStepMs: Long = 120L,
    @SerializedName("temporalConsistency") val temporalConsistency: Float = 0.35f,
    @SerializedName("rangeStartMs") val rangeStartMs: Long = 0L,
    @SerializedName("rangeEndMs") val rangeEndMs: Long = 0L,
    @SerializedName("isLinkedToTracking") val isLinkedToTracking: Boolean = false,
    @SerializedName("isTrackingDetached") val isTrackingDetached: Boolean = false,
    @SerializedName("maskOpacity") val maskOpacity: Float = 0.50f,
    @SerializedName("showMaskOverlay") val showMaskOverlay: Boolean = true,
    @SerializedName("frameMasks") val frameMasks: List<FrameMaskLayer> = emptyList(),
    @SerializedName("sidecarFileName") val sidecarFileName: String = "",
    @SerializedName("lastStatus") val lastStatus: RemovalRunState = RemovalRunState.IDLE,
    @SerializedName("lastStatusMessage") val lastStatusMessage: String = ""
) {
    fun hasAnyMaskData(): Boolean =
        frameMasks.any { layer -> layer.elements.any { it.points.isNotEmpty() } }

    fun isRenderable(): Boolean =
        isEnabled && hasAnyMaskData()

    fun isTimeInRange(timeMs: Long): Boolean {
        if (rangeEndMs <= rangeStartMs) return true
        return timeMs in rangeStartMs..rangeEndMs
    }

    /**
     * Resolves the effective mask elements for a given source clip timestamp [sourceTimeMs].
     * Priority:
     * 1. Exact manual/generated frame mask (within ±40ms)
     * 2. If linked to motion tracking and not detached, uses the tracking keyframe rectangle
     * 3. Otherwise nearest authored frame mask inside the selected range
     */
    fun resolveMaskElementsAt(
        sourceTimeMs: Long,
        trackingConfig: MotionTrackingConfig? = null,
        exactToleranceMs: Long = 40L
    ): List<MaskStrokeElement> {
        if (!isTimeInRange(sourceTimeMs)) return emptyList()

        val validLayers = frameMasks.filter { it.elements.isNotEmpty() }
        validLayers.minByOrNull { abs(it.timeMs - sourceTimeMs) }?.let { nearest ->
            if (abs(nearest.timeMs - sourceTimeMs) <= exactToleranceMs) {
                return nearest.elements
            }
        }

        if (isLinkedToTracking && !isTrackingDetached && trackingConfig != null && trackingConfig.hasValidTrackingData()) {
            val kf = MotionTrackingMath.interpolateAt(trackingConfig.keyframes, sourceTimeMs)
            if (kf != null && !kf.isLost && !kf.isSceneCut) {
                return listOf(trackingRectToMaskElement(TrackingRegionRect(kf.centerX, kf.centerY, kf.width, kf.height)))
            }
        }

        // Fall back to nearest static/copied layer if user drew a mask on one frame
        return validLayers.minByOrNull { abs(it.timeMs - sourceTimeMs) }?.elements ?: emptyList()
    }

    companion object {
        fun trackingRectToMaskElement(
            rect: TrackingRegionRect,
            paddingNorm: Float = 0.015f,
            edgeSoftness: Float = 0.25f
        ): MaskStrokeElement {
            val r = rect.normalized()
            val x0 = (r.centerX - r.width * 0.5f - paddingNorm).coerceIn(0f, 1f)
            val y0 = (r.centerY - r.height * 0.5f - paddingNorm).coerceIn(0f, 1f)
            val x1 = (r.centerX + r.width * 0.5f + paddingNorm).coerceIn(0f, 1f)
            val y1 = (r.centerY + r.height * 0.5f + paddingNorm).coerceIn(0f, 1f)
            return MaskStrokeElement(
                id = "trk_${UUID.randomUUID().toString().take(6)}",
                mode = MaskToolMode.RECTANGLE,
                points = listOf(MaskPoint(x0, y0), MaskPoint(x1, y1)),
                brushSizeNorm = 0.04f,
                edgeSoftness = edgeSoftness
            )
        }
    }
}

/**
 * Pure deterministic mask editing helpers for frame-by-frame authoring, copying, and tracking sync.
 */
object ObjectRemovalMaskEditor {

    fun upsertFrameMask(
        existing: List<FrameMaskLayer>,
        layer: FrameMaskLayer,
        toleranceMs: Long = 20L
    ): List<FrameMaskLayer> {
        val filtered = existing.filterNot { abs(it.timeMs - layer.timeMs) <= toleranceMs }
        return if (layer.elements.isEmpty()) {
            filtered.sortedBy { it.timeMs }
        } else {
            (filtered + layer).sortedBy { it.timeMs }
        }
    }

    fun copyMaskToTimestamp(
        existing: List<FrameMaskLayer>,
        fromTimeMs: Long,
        toTimeMs: Long,
        toleranceMs: Long = 40L
    ): List<FrameMaskLayer> {
        val src = existing.filter { it.elements.isNotEmpty() }
            .minByOrNull { abs(it.timeMs - fromTimeMs) }
            ?: return existing
        if (abs(src.timeMs - fromTimeMs) > 2000L && existing.none { abs(it.timeMs - fromTimeMs) <= toleranceMs }) {
            return existing
        }
        val clonedElements = src.elements.map { it.copy(id = "ms_${UUID.randomUUID().toString().take(6)}", points = it.points.toList()) }
        return upsertFrameMask(
            existing,
            FrameMaskLayer(timeMs = toTimeMs, elements = clonedElements, isManual = true, generatedFromTracking = false)
        )
    }

    /**
     * Generates reviewable mask layers from SERP Motion Tracking Pro keyframes.
     * IMPORTANT: Does NOT set `isEnabled = true` automatically — user must inspect, optionally correct,
     * and explicitly approve/apply removal.
     */
    fun generateMasksFromTracking(
        trackingConfig: MotionTrackingConfig,
        rangeStartMs: Long,
        rangeEndMs: Long,
        paddingNorm: Float = 0.015f,
        preserveManualMasks: Boolean = true,
        existingMasks: List<FrameMaskLayer> = emptyList()
    ): List<FrameMaskLayer> {
        val minT = min(rangeStartMs, rangeEndMs)
        val maxT = max(rangeStartMs, rangeEndMs)
        val base = if (preserveManualMasks) {
            existingMasks.filter { it.isManual && it.elements.isNotEmpty() }
        } else {
            emptyList()
        }.toMutableList()

        val validKfs = trackingConfig.keyframes.filter {
            !it.isLost && !it.isSceneCut && (maxT <= minT || it.timeMs in minT..maxT)
        }
        for (kf in validKfs) {
            if (preserveManualMasks && base.any { it.isManual && abs(it.timeMs - kf.timeMs) <= 20L }) {
                continue
            }
            val el = ObjectRemovalConfig.trackingRectToMaskElement(
                TrackingRegionRect(kf.centerX, kf.centerY, kf.width, kf.height),
                paddingNorm = paddingNorm
            )
            base.removeAll { abs(it.timeMs - kf.timeMs) <= 20L }
            base.add(
                FrameMaskLayer(
                    timeMs = kf.timeMs,
                    elements = listOf(el),
                    isManual = false,
                    generatedFromTracking = true
                )
            )
        }
        return base.sortedBy { it.timeMs }
    }
}

/**
 * Pure JVM rasterizer converting normalized [MaskStrokeElement] lists into an 8-bit/float alpha mask
 * with genuine morphological expand/contract and separable feathering.
 */
object ObjectRemovalMaskRasterizer {

    /**
     * Produces a FloatArray of size [width] * [height] with values in `[0f..1f]` where `1f` means
     * fully selected for removal and `0f` means untouched original background.
     */
    fun rasterizeMask(
        width: Int,
        height: Int,
        elements: List<MaskStrokeElement>,
        expandPx: Int = 0,
        featherPx: Int = 0
    ): FloatArray {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val raw = ByteArray(safeW * safeH)
        if (elements.isEmpty()) return FloatArray(safeW * safeH)

        val minDim = min(safeW, safeH).toFloat()
        for (el in elements) {
            if (el.points.isEmpty()) continue
            val isErase = el.mode == MaskToolMode.ERASER
            val fillVal: Byte = if (isErase) 0 else 1

            when (el.mode) {
                MaskToolMode.BRUSH, MaskToolMode.ERASER -> {
                    val radiusPx = max(1f, el.brushSizeNorm.coerceIn(0.01f, 0.35f) * minDim * 0.5f)
                    if (el.points.size == 1) {
                        stampCircle(raw, safeW, safeH, el.points[0].x * safeW, el.points[0].y * safeH, radiusPx, fillVal)
                    } else {
                        for (i in 0 until el.points.size - 1) {
                            val a = el.points[i]
                            val b = el.points[i + 1]
                            drawCapsuleSegment(
                                raw, safeW, safeH,
                                a.x * safeW, a.y * safeH,
                                b.x * safeW, b.y * safeH,
                                radiusPx, fillVal
                            )
                        }
                    }
                }
                MaskToolMode.RECTANGLE -> {
                    val p0 = el.points.first()
                    val p1 = el.points.last()
                    val x0 = (min(p0.x, p1.x) * safeW).roundToInt().coerceIn(0, safeW - 1)
                    val x1 = (max(p0.x, p1.x) * safeW).roundToInt().coerceIn(0, safeW - 1)
                    val y0 = (min(p0.y, p1.y) * safeH).roundToInt().coerceIn(0, safeH - 1)
                    val y1 = (max(p0.y, p1.y) * safeH).roundToInt().coerceIn(0, safeH - 1)
                    for (y in y0..y1) {
                        val row = y * safeW
                        for (x in x0..x1) raw[row + x] = 1
                    }
                }
                MaskToolMode.FREEHAND -> {
                    if (el.points.size >= 3) {
                        fillPolygon(raw, safeW, safeH, el.points)
                    } else {
                        val radiusPx = max(2f, el.brushSizeNorm.coerceIn(0.01f, 0.35f) * minDim * 0.5f)
                        for (pt in el.points) {
                            stampCircle(raw, safeW, safeH, pt.x * safeW, pt.y * safeH, radiusPx, 1)
                        }
                    }
                }
            }
        }

        // Morphological expand (dilation) or contract (erosion)
        val morphed = when {
            expandPx > 0 -> dilateBinary(raw, safeW, safeH, expandPx.coerceAtMost(24))
            expandPx < 0 -> erodeBinary(raw, safeW, safeH, (-expandPx).coerceAtMost(24))
            else -> raw
        }

        val floatMask = FloatArray(safeW * safeH) { if (morphed[it].toInt() != 0) 1f else 0f }

        // Edge feathering (separable 2-pass box blur approximation to Gaussian)
        val effectiveFeather = featherPx.coerceIn(0, 24)
        return if (effectiveFeather > 0) {
            featherSeparable(floatMask, safeW, safeH, effectiveFeather)
        } else {
            floatMask
        }
    }

    fun dilateBinary(src: ByteArray, w: Int, h: Int, radius: Int): ByteArray {
        if (radius <= 0) return src
        val tmp = ByteArray(w * h)
        val out = ByteArray(w * h)
        // Horizontal dilation
        for (y in 0 until h) {
            val row = y * w
            var runEnd = -1
            for (x in 0 until w) {
                if (src[row + x].toInt() != 0) {
                    val s = max(0, x - radius)
                    val e = min(w - 1, x + radius)
                    for (kx in max(s, runEnd + 1)..e) tmp[row + kx] = 1
                    runEnd = max(runEnd, e)
                }
            }
        }
        // Vertical dilation
        for (x in 0 until w) {
            var runEnd = -1
            for (y in 0 until h) {
                if (tmp[y * w + x].toInt() != 0) {
                    val s = max(0, y - radius)
                    val e = min(h - 1, y + radius)
                    for (ky in max(s, runEnd + 1)..e) out[ky * w + x] = 1
                    runEnd = max(runEnd, e)
                }
            }
        }
        return out
    }

    fun erodeBinary(src: ByteArray, w: Int, h: Int, radius: Int): ByteArray {
        if (radius <= 0) return src
        val tmp = ByteArray(w * h)
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (src[row + x].toInt() == 0) continue
                var allSet = true
                val s = max(0, x - radius)
                val e = min(w - 1, x + radius)
                for (kx in s..e) {
                    if (src[row + kx].toInt() == 0) {
                        allSet = false
                        break
                    }
                }
                if (allSet) tmp[row + x] = 1
            }
        }
        for (x in 0 until w) {
            for (y in 0 until h) {
                if (tmp[y * w + x].toInt() == 0) continue
                var allSet = true
                val s = max(0, y - radius)
                val e = min(h - 1, y + radius)
                for (ky in s..e) {
                    if (tmp[ky * w + x].toInt() == 0) {
                        allSet = false
                        break
                    }
                }
                if (allSet) out[y * w + x] = 1
            }
        }
        return out
    }

    fun featherSeparable(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        var cur = src
        repeat(2) {
            val horiz = FloatArray(w * h)
            val out = FloatArray(w * h)
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var sum = 0f
                    var cnt = 0
                    val s = max(0, x - radius)
                    val e = min(w - 1, x + radius)
                    for (kx in s..e) {
                        sum += cur[row + kx]
                        cnt++
                    }
                    horiz[row + x] = sum / cnt
                }
            }
            for (y in 0 until h) {
                val row = y * w
                val s = max(0, y - radius)
                val e = min(h - 1, y + radius)
                for (x in 0 until w) {
                    var sum = 0f
                    var cnt = 0
                    for (ky in s..e) {
                        sum += horiz[ky * w + x]
                        cnt++
                    }
                    out[row + x] = (sum / cnt).coerceIn(0f, 1f)
                }
            }
            cur = out
        }
        return cur
    }

    private fun stampCircle(mask: ByteArray, w: Int, h: Int, cx: Float, cy: Float, radius: Float, value: Byte) {
        val rSq = radius * radius
        val x0 = max(0, (cx - radius).toInt())
        val x1 = min(w - 1, (cx + radius).toInt() + 1)
        val y0 = max(0, (cy - radius).toInt())
        val y1 = min(h - 1, (cy + radius).toInt() + 1)
        for (y in y0..y1) {
            val dy = y - cy
            val dySq = dy * dy
            val row = y * w
            for (x in x0..x1) {
                val dx = x - cx
                if (dx * dx + dySq <= rSq) {
                    mask[row + x] = value
                }
            }
        }
    }

    private fun drawCapsuleSegment(
        mask: ByteArray,
        w: Int,
        h: Int,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        radius: Float,
        value: Byte
    ) {
        val dx = bx - ax
        val dy = by - ay
        val dist = sqrt(dx * dx + dy * dy)
        val step = max(1f, radius * 0.45f)
        val steps = max(1, (dist / step).roundToInt())
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            stampCircle(mask, w, h, ax + dx * t, ay + dy * t, radius, value)
        }
    }

    private fun fillPolygon(mask: ByteArray, w: Int, h: Int, pts: List<MaskPoint>) {
        val px = pts.map { it.x * w }
        val py = pts.map { it.y * h }
        val minY = max(0, py.minOf { it }.toInt())
        val maxY = min(h - 1, py.maxOf { it }.toInt())
        val intersections = ArrayList<Float>(pts.size)
        for (y in minY..maxY) {
            intersections.clear()
            val scanY = y + 0.5f
            var j = pts.size - 1
            for (i in pts.indices) {
                val yi = py[i]
                val yj = py[j]
                if ((yi < scanY && yj >= scanY) || (yj < scanY && yi >= scanY)) {
                    val x = px[i] + (scanY - yi) / (yj - yi) * (px[j] - px[i])
                    intersections.add(x)
                }
                j = i
            }
            intersections.sort()
            var k = 0
            val row = y * w
            while (k + 1 < intersections.size) {
                val xStart = max(0, intersections[k].roundToInt())
                val xEnd = min(w - 1, intersections[k + 1].roundToInt())
                for (x in xStart..xEnd) mask[row + x] = 1
                k += 2
            }
        }
    }
}

/**
 * Combined 4-stage processing order mapping for export:
 * 1. Reverse (`RealReverseVideoEngine`)
 * 2. Speed Curve (`RealSpeedCurveEngine`)
 * 3. Object Removal / Inpainting (`RealVideoInpaintingEngine`) — cleans background plate BEFORE overlays
 * 4. Motion Tracking Attachments (`RealMotionTrackingRenderer`) — keeps overlays razor-sharp on top
 */
object ObjectRemovalTimelineMapper {
    fun mapStageTimeToSourceMaskMs(
        stageLocalTimeMs: Long,
        clipStartMs: Long,
        clipDurationMs: Long,
        isReversed: Boolean,
        speedTimeMap: SpeedTimeMap?
    ): Long = TrackingTimelineMapper.mapOutputTimeToSourceTrackMs(
        outputTimeMs = stageLocalTimeMs,
        clipStartMs = clipStartMs,
        clipDurationMs = clipDurationMs,
        isReversed = isReversed,
        speedTimeMap = speedTimeMap
    )
}

/**
 * Atomic project-local JSON sidecar persistence for per-frame object removal masks so Room DB v6 stays small.
 */
object ObjectRemovalMaskSidecarStore {
    private const val DIR_NAME = "object_removal_masks"
    private val gson = Gson()
    private val SAFE_NAME_REGEX = Regex("[^a-zA-Z0-9_\\-]")

    fun sidecarDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun buildFileName(projectId: String, clipId: String): String {
        val safeProj = projectId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "proj" }
        val safeClip = clipId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "clip" }
        return "orm_${safeProj}_${safeClip}.json"
    }

    fun saveMasks(context: Context, fileName: String, layers: List<FrameMaskLayer>): Result<File> = runCatching {
        val dir = sidecarDir(context)
        val cleanName = File(fileName).name.ifBlank { "orm_default.json" }
        val target = File(dir, cleanName)
        val tmp = File(dir, "$cleanName.tmp")
        tmp.writeText(gson.toJson(layers))
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        target
    }

    fun loadMasks(context: Context, fileName: String): List<FrameMaskLayer>? {
        if (fileName.isBlank()) return null
        val target = File(sidecarDir(context), File(fileName).name)
        if (!target.exists() || target.length() <= 0L) return null
        return runCatching {
            val type = object : TypeToken<List<FrameMaskLayer>>() {}.type
            gson.fromJson<List<FrameMaskLayer>>(target.readText(), type)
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
