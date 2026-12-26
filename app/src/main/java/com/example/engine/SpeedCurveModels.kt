package com.example.engine

import com.google.gson.annotations.SerializedName
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Interpolation mode controlling how speed transitions from a point to the next point.
 * Supporting per-segment modes allows mixing constant holds, linear ramps, cosine ease,
 * and smooth tensioned curves inside the same clip.
 */
enum class SpeedInterpolationMode(val displayName: String) {
    LINEAR("Linear"),
    SMOOTH_CUBIC("Smooth"),
    EASE_IN_OUT("Ease"),
    CONSTANT_STEP("Step")
}

/**
 * Single user-editable control point on a clip's speed curve.
 * [normalizedPosition] is in [0f, 1f] relative to the clip's source timeline.
 * [speed] is clamped to [SpeedCurveMath.MIN_SPEED, SpeedCurveMath.MAX_SPEED] (0.1x..10.0x).
 */
data class SerpSpeedCurvePoint(
    @SerializedName("id") val id: String = UUID.randomUUID().toString().take(8),
    @SerializedName("normalizedPosition") val normalizedPosition: Float,
    @SerializedName("speed") val speed: Float,
    @SerializedName("inHandleOffset") val inHandleOffset: Float = 0f,
    @SerializedName("outHandleOffset") val outHandleOffset: Float = 0f,
    @SerializedName("interpolationAfter") val interpolationAfter: SpeedInterpolationMode = SpeedInterpolationMode.SMOOTH_CUBIC
)

/**
 * Serializable per-clip speed curve configuration stored inside VCP project files and autosaves.
 * Fully backward-compatible: legacy clips with null `speedCurve` migrate cleanly from `speed: Float`.
 */
data class SpeedCurveConfig(
    @SerializedName("presetName") val presetName: String = "Standard",
    @SerializedName("points") val points: List<SerpSpeedCurvePoint> = listOf(
        SerpSpeedCurvePoint(id = "p_start", normalizedPosition = 0f, speed = 1.0f),
        SerpSpeedCurvePoint(id = "p_end", normalizedPosition = 1f, speed = 1.0f)
    ),
    @SerializedName("defaultInterpolation") val defaultInterpolation: SpeedInterpolationMode = SpeedInterpolationMode.SMOOTH_CUBIC,
    @SerializedName("smoothness") val smoothness: Float = 0.65f,
    @SerializedName("preserveAudioPitch") val preserveAudioPitch: Boolean = true
) {
    fun constantSpeedValueOrNull(): Float? {
        val norm = SpeedCurveMath.normalizeCurve(this)
        val first = norm.points.firstOrNull()?.speed ?: 1.0f
        val allSame = norm.points.all { abs(it.speed - first) < 0.015f }
        return if (allSame) first else null
    }

    fun isIdentity(): Boolean {
        val c = constantSpeedValueOrNull()
        return c != null && abs(c - 1.0f) < 0.015f
    }

    fun isVariableCurve(): Boolean = constantSpeedValueOrNull() == null

    fun requiresRealSpeedEngine(): Boolean {
        val constant = constantSpeedValueOrNull()
        // Media3 SpeedChangeEffect supports constant speed up to 8.0x; variable curves and >8x use our real engine
        return constant == null || constant > 8.0f
    }
}

/**
 * Read-only view of one user-controlled speed region between two adjacent curve points.
 */
data class SpeedRegion(
    val index: Int,
    val startPointId: String,
    val endPointId: String,
    val startNorm: Float,
    val endNorm: Float,
    val startMs: Long,
    val endMs: Long,
    val startSpeed: Float,
    val endSpeed: Float,
    val interpolation: SpeedInterpolationMode
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/**
 * Numerically integrated bi-directional time mapping between source media time and
 * speed-ramped output timeline time. Strictly monotonically increasing.
 */
class SpeedTimeMap(
    val sourceDurationMs: Long,
    private val sourceSamplesUs: LongArray,
    private val outputSamplesUs: LongArray
) {
    val totalOutputDurationUs: Long get() = outputSamplesUs.lastOrNull() ?: 0L
    val totalOutputDurationMs: Long get() = totalOutputDurationUs / 1000L

    val effectiveAverageSpeed: Float
        get() {
            val outMs = totalOutputDurationMs.coerceAtLeast(1L)
            return (sourceDurationMs.toFloat() / outMs.toFloat()).coerceIn(
                SpeedCurveMath.MIN_SPEED,
                SpeedCurveMath.MAX_SPEED
            )
        }

    fun sourceToOutputUs(sourceUs: Long): Long {
        if (sourceSamplesUs.isEmpty()) return sourceUs.coerceAtLeast(0L)
        val clamped = sourceUs.coerceIn(0L, sourceSamplesUs.last())
        val idx = findSegmentIndex(sourceSamplesUs, clamped)
        val s0 = sourceSamplesUs[idx]
        val s1 = sourceSamplesUs[idx + 1]
        val o0 = outputSamplesUs[idx]
        val o1 = outputSamplesUs[idx + 1]
        val span = (s1 - s0).coerceAtLeast(1L)
        val frac = (clamped - s0).toDouble() / span.toDouble()
        return (o0 + (o1 - o0) * frac).toLong().coerceAtLeast(0L)
    }

    fun outputToSourceUs(outputUs: Long): Long {
        if (outputSamplesUs.isEmpty()) return outputUs.coerceAtLeast(0L)
        val clamped = outputUs.coerceIn(0L, outputSamplesUs.last())
        val idx = findSegmentIndex(outputSamplesUs, clamped)
        val o0 = outputSamplesUs[idx]
        val o1 = outputSamplesUs[idx + 1]
        val s0 = sourceSamplesUs[idx]
        val s1 = sourceSamplesUs[idx + 1]
        val span = (o1 - o0).coerceAtLeast(1L)
        val frac = (clamped - o0).toDouble() / span.toDouble()
        return (s0 + (s1 - s0) * frac).toLong().coerceAtLeast(0L)
    }

    private fun findSegmentIndex(sorted: LongArray, target: Long): Int {
        var lo = 0
        var hi = sorted.lastIndex - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (target < sorted[mid]) {
                hi = mid - 1
            } else if (target > sorted[mid + 1]) {
                lo = mid + 1
            } else {
                return mid
            }
        }
        return lo.coerceIn(0, (sorted.lastIndex - 1).coerceAtLeast(0))
    }
}

/**
 * Editable starting presets for the SERP Pro Speed Curve Studio.
 * Applying any preset never locks the curve; users can drag, add, delete, or reshape every point.
 */
object SerpSpeedPresets {
    const val PRESET_STANDARD = "Standard"
    const val PRESET_MONTAGE = "SERP Montage"
    const val PRESET_HERO = "SERP Hero"
    const val PRESET_BULLET = "SERP Bullet"
    const val PRESET_FLASH_IN = "SERP Flash In"
    const val PRESET_FLASH_OUT = "SERP Flash Out"
    const val PRESET_SMOOTH_SLOW = "SERP Smooth Slow"
    const val PRESET_FAST_ACTION = "SERP Fast Action"

    val all: List<SpeedCurveConfig> = listOf(
        SpeedCurveMath.constantCurve(1.0f, PRESET_STANDARD),
        SpeedCurveConfig(
            presetName = PRESET_MONTAGE,
            defaultInterpolation = SpeedInterpolationMode.SMOOTH_CUBIC,
            smoothness = 0.7f,
            points = listOf(
                SerpSpeedCurvePoint("m0", 0.00f, 1.0f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("m1", 0.22f, 0.5f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("m2", 0.50f, 3.5f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("m3", 0.78f, 0.4f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("m4", 1.00f, 1.0f)
            )
        ),
        SpeedCurveConfig(
            presetName = PRESET_HERO,
            defaultInterpolation = SpeedInterpolationMode.EASE_IN_OUT,
            smoothness = 0.75f,
            points = listOf(
                SerpSpeedCurvePoint("h0", 0.00f, 1.0f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("h1", 0.30f, 4.0f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("h2", 0.65f, 0.35f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("h3", 1.00f, 1.0f)
            )
        ),
        SpeedCurveConfig(
            presetName = PRESET_BULLET,
            defaultInterpolation = SpeedInterpolationMode.EASE_IN_OUT,
            smoothness = 0.8f,
            points = listOf(
                SerpSpeedCurvePoint("b0", 0.00f, 1.0f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("b1", 0.25f, 0.25f, interpolationAfter = SpeedInterpolationMode.CONSTANT_STEP),
                SerpSpeedCurvePoint("b2", 0.75f, 0.25f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("b3", 1.00f, 1.0f)
            )
        ),
        SpeedCurveConfig(
            presetName = PRESET_FLASH_IN,
            defaultInterpolation = SpeedInterpolationMode.SMOOTH_CUBIC,
            smoothness = 0.65f,
            points = listOf(
                SerpSpeedCurvePoint("fi0", 0.00f, 6.0f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("fi1", 0.32f, 1.0f, interpolationAfter = SpeedInterpolationMode.LINEAR),
                SerpSpeedCurvePoint("fi2", 1.00f, 1.0f)
            )
        ),
        SpeedCurveConfig(
            presetName = PRESET_FLASH_OUT,
            defaultInterpolation = SpeedInterpolationMode.SMOOTH_CUBIC,
            smoothness = 0.65f,
            points = listOf(
                SerpSpeedCurvePoint("fo0", 0.00f, 1.0f, interpolationAfter = SpeedInterpolationMode.LINEAR),
                SerpSpeedCurvePoint("fo1", 0.68f, 1.0f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("fo2", 1.00f, 6.0f)
            )
        ),
        SpeedCurveConfig(
            presetName = PRESET_SMOOTH_SLOW,
            defaultInterpolation = SpeedInterpolationMode.EASE_IN_OUT,
            smoothness = 0.85f,
            points = listOf(
                SerpSpeedCurvePoint("ss0", 0.00f, 1.0f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("ss1", 0.28f, 0.4f, interpolationAfter = SpeedInterpolationMode.LINEAR),
                SerpSpeedCurvePoint("ss2", 0.72f, 0.4f, interpolationAfter = SpeedInterpolationMode.EASE_IN_OUT),
                SerpSpeedCurvePoint("ss3", 1.00f, 1.0f)
            )
        ),
        SpeedCurveConfig(
            presetName = PRESET_FAST_ACTION,
            defaultInterpolation = SpeedInterpolationMode.SMOOTH_CUBIC,
            smoothness = 0.6f,
            points = listOf(
                SerpSpeedCurvePoint("fa0", 0.00f, 1.5f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("fa1", 0.25f, 5.0f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("fa2", 0.50f, 2.0f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("fa3", 0.78f, 6.5f, interpolationAfter = SpeedInterpolationMode.SMOOTH_CUBIC),
                SerpSpeedCurvePoint("fa4", 1.00f, 1.5f)
            )
        )
    )

    fun findByName(name: String): SpeedCurveConfig? =
        all.firstOrNull { it.presetName.equals(name, ignoreCase = true) }
}

/**
 * Pure deterministic math engine for SERP Pro Speed Curve Studio:
 * normalization, log-scale UI mapping, interpolation, time-map integration, and editing operations.
 */
object SpeedCurveMath {
    const val MIN_SPEED = 0.1f
    const val MAX_SPEED = 10.0f
    const val MIN_POINT_SPACING = 0.02f
    const val MAX_POINTS = 16

    fun constantCurve(speed: Float, presetName: String = SerpSpeedPresets.PRESET_STANDARD): SpeedCurveConfig {
        val clamped = clampSpeed(speed)
        return SpeedCurveConfig(
            presetName = presetName,
            points = listOf(
                SerpSpeedCurvePoint(id = "p_start", normalizedPosition = 0f, speed = clamped, interpolationAfter = SpeedInterpolationMode.LINEAR),
                SerpSpeedCurvePoint(id = "p_end", normalizedPosition = 1f, speed = clamped, interpolationAfter = SpeedInterpolationMode.LINEAR)
            ),
            defaultInterpolation = SpeedInterpolationMode.LINEAR,
            smoothness = 0.65f
        )
    }

    fun fromLegacy(speed: Float, legacyCurveName: String?): SpeedCurveConfig {
        val clamped = clampSpeed(speed)
        return constantCurve(clamped, if (legacyCurveName.isNullOrBlank()) SerpSpeedPresets.PRESET_STANDARD else legacyCurveName)
    }

    fun clampSpeed(speed: Float): Float {
        if (!speed.isFinite()) return 1.0f
        return ((speed.coerceIn(MIN_SPEED, MAX_SPEED)) * 100f).roundToInt() / 100f
    }

    /**
     * Converts speed in [0.1x, 10.0x] to normalized vertical graph coordinate [0f (bottom), 1f (top)]
     * using logarithmic spacing so 0.1x–1.0x and 1.0x–10.0x get balanced visual control.
     */
    fun speedToNormalizedY(speed: Float): Float {
        val s = speed.coerceIn(MIN_SPEED, MAX_SPEED).toDouble()
        val logMin = ln(MIN_SPEED.toDouble())
        val logMax = ln(MAX_SPEED.toDouble())
        return ((ln(s) - logMin) / (logMax - logMin)).toFloat().coerceIn(0f, 1f)
    }

    fun normalizedYToSpeed(normalizedY: Float): Float {
        val y = normalizedY.coerceIn(0f, 1f).toDouble()
        val logMin = ln(MIN_SPEED.toDouble())
        val logMax = ln(MAX_SPEED.toDouble())
        val raw = Math.E.pow(logMin + y * (logMax - logMin)).toFloat()
        return clampSpeed(raw)
    }

    fun normalizeCurve(config: SpeedCurveConfig): SpeedCurveConfig {
        val raw = if (config.points.size < 2) {
            listOf(
                SerpSpeedCurvePoint(id = "p_start", normalizedPosition = 0f, speed = 1.0f, interpolationAfter = config.defaultInterpolation),
                SerpSpeedCurvePoint(id = "p_end", normalizedPosition = 1f, speed = 1.0f, interpolationAfter = config.defaultInterpolation)
            )
        } else {
            config.points
        }

        val sorted = raw.map { pt ->
            pt.copy(
                id = pt.id.ifBlank { UUID.randomUUID().toString().take(8) },
                normalizedPosition = if (pt.normalizedPosition.isFinite()) pt.normalizedPosition.coerceIn(0f, 1f) else 0.5f,
                speed = clampSpeed(pt.speed),
                inHandleOffset = pt.inHandleOffset.coerceIn(-0.4f, 0.4f),
                outHandleOffset = pt.outHandleOffset.coerceIn(-0.4f, 0.4f)
            )
        }.sortedBy { it.normalizedPosition }.toMutableList()

        // Enforce exact clip start and end anchors
        sorted[0] = sorted.first().copy(normalizedPosition = 0f)
        sorted[sorted.lastIndex] = sorted.last().copy(normalizedPosition = 1f)

        // Prevent duplicate/collapsed positions for interior points
        for (i in 1 until sorted.lastIndex) {
            val prev = sorted[i - 1].normalizedPosition
            val maxAllowed = (1f - (sorted.lastIndex - i) * MIN_POINT_SPACING).coerceAtLeast(prev + 0.001f)
            val minAllowed = (prev + MIN_POINT_SPACING).coerceAtMost(maxAllowed)
            val fixed = sorted[i].normalizedPosition.coerceIn(minAllowed, maxAllowed)
            sorted[i] = sorted[i].copy(normalizedPosition = fixed)
        }

        return config.copy(
            points = sorted,
            smoothness = config.smoothness.coerceIn(0f, 1f)
        )
    }

    /**
     * Evaluates instantaneous playback speed at normalized source time [u] in [0f, 1f].
     */
    fun sampleSpeedAt(config: SpeedCurveConfig, u: Float): Float {
        val norm = normalizeCurve(config)
        val pts = norm.points
        val pos = u.coerceIn(0f, 1f)
        if (pos <= pts.first().normalizedPosition) return pts.first().speed
        if (pos >= pts.last().normalizedPosition) return pts.last().speed

        var segIdx = 0
        for (i in 0 until pts.lastIndex) {
            if (pos >= pts[i].normalizedPosition && pos <= pts[i + 1].normalizedPosition) {
                segIdx = i
                break
            }
        }

        val p0 = pts[segIdx]
        val p1 = pts[segIdx + 1]
        val span = (p1.normalizedPosition - p0.normalizedPosition).coerceAtLeast(0.0001f)
        val t = ((pos - p0.normalizedPosition) / span).coerceIn(0f, 1f)
        val mode = p0.interpolationAfter

        val logS0 = ln(p0.speed.toDouble())
        val logS1 = ln(p1.speed.toDouble())

        val resultLog = when (mode) {
            SpeedInterpolationMode.CONSTANT_STEP -> {
                logS0
            }
            SpeedInterpolationMode.LINEAR -> {
                logS0 + (logS1 - logS0) * t
            }
            SpeedInterpolationMode.EASE_IN_OUT -> {
                val eased = (1.0 - cos(t * PI)) * 0.5
                logS0 + (logS1 - logS0) * eased
            }
            SpeedInterpolationMode.SMOOTH_CUBIC -> {
                val tension = norm.smoothness.toDouble().coerceIn(0.0, 1.0)
                val pPrev = pts.getOrNull(segIdx - 1) ?: p0
                val pNext = pts.getOrNull(segIdx + 2) ?: p1

                val m0Base = if (segIdx == 0) {
                    (logS1 - logS0) * 0.5
                } else {
                    (logS1 - ln(pPrev.speed.toDouble())) * 0.5
                }
                val m1Base = if (segIdx + 1 == pts.lastIndex) {
                    (logS1 - logS0) * 0.5
                } else {
                    (ln(pNext.speed.toDouble()) - logS0) * 0.5
                }

                // User handle offsets directly shape segment tangents
                val m0 = m0Base * tension + p0.outHandleOffset.toDouble() * 2.5
                val m1 = m1Base * tension + p1.inHandleOffset.toDouble() * 2.5

                val t2 = t * t
                val t3 = t2 * t
                val h00 = 2.0 * t3 - 3.0 * t2 + 1.0
                val h10 = t3 - 2.0 * t2 + t
                val h01 = -2.0 * t3 + 3.0 * t2
                val h11 = t3 - t2
                h00 * logS0 + h10 * m0 + h01 * logS1 + h11 * m1
            }
        }

        val speed = Math.E.pow(resultLog).toFloat()
        return speed.coerceIn(MIN_SPEED, MAX_SPEED)
    }

    /**
     * Builds a strictly monotonically increasing [SpeedTimeMap] by integrating `dt_out = dt_src / speed(u)`.
     */
    fun buildTimeMap(
        config: SpeedCurveConfig,
        sourceDurationMs: Long,
        sampleCount: Int = 512
    ): SpeedTimeMap {
        val safeDurMs = sourceDurationMs.coerceAtLeast(100L)
        val n = sampleCount.coerceIn(32, 2048)
        val sourceSamplesUs = LongArray(n + 1)
        val outputSamplesUs = LongArray(n + 1)
        val durUs = safeDurMs * 1000.0
        val du = 1.0 / n

        var accumOutUs = 0.0
        var prevSpeed = sampleSpeedAt(config, 0f).toDouble().coerceAtLeast(MIN_SPEED.toDouble())
        sourceSamplesUs[0] = 0L
        outputSamplesUs[0] = 0L

        for (i in 1..n) {
            val u = i.toFloat() / n.toFloat()
            val curSpeed = sampleSpeedAt(config, u).toDouble().coerceAtLeast(MIN_SPEED.toDouble())
            val avgInvSpeed = 0.5 * ((1.0 / prevSpeed) + (1.0 / curSpeed))
            accumOutUs += (durUs * du) * avgInvSpeed
            sourceSamplesUs[i] = (durUs * u).toLong()
            val candidateOut = accumOutUs.toLong()
            outputSamplesUs[i] = maxOf(outputSamplesUs[i - 1] + 1L, candidateOut)
            prevSpeed = curSpeed
        }

        return SpeedTimeMap(safeDurMs, sourceSamplesUs, outputSamplesUs)
    }

    fun listSpeedRegions(config: SpeedCurveConfig, sourceDurationMs: Long): List<SpeedRegion> {
        val norm = normalizeCurve(config)
        val safeDur = sourceDurationMs.coerceAtLeast(100L)
        val regions = mutableListOf<SpeedRegion>()
        for (i in 0 until norm.points.lastIndex) {
            val a = norm.points[i]
            val b = norm.points[i + 1]
            regions.add(
                SpeedRegion(
                    index = i,
                    startPointId = a.id,
                    endPointId = b.id,
                    startNorm = a.normalizedPosition,
                    endNorm = b.normalizedPosition,
                    startMs = (a.normalizedPosition * safeDur).toLong(),
                    endMs = (b.normalizedPosition * safeDur).toLong(),
                    startSpeed = a.speed,
                    endSpeed = b.speed,
                    interpolation = a.interpolationAfter
                )
            )
        }
        return regions
    }

    fun addPoint(
        config: SpeedCurveConfig,
        normalizedPosition: Float,
        speed: Float = sampleSpeedAt(config, normalizedPosition),
        interpolation: SpeedInterpolationMode = config.defaultInterpolation
    ): Pair<SpeedCurveConfig, String> {
        val norm = normalizeCurve(config)
        if (norm.points.size >= MAX_POINTS) {
            return norm to norm.points[norm.points.size / 2].id
        }
        val clampedPos = normalizedPosition.coerceIn(MIN_POINT_SPACING, 1f - MIN_POINT_SPACING)
        val newPt = SerpSpeedCurvePoint(
            id = "pt_${UUID.randomUUID().toString().take(6)}",
            normalizedPosition = clampedPos,
            speed = clampSpeed(speed),
            interpolationAfter = interpolation
        )
        val updated = normalizeCurve(
            norm.copy(
                presetName = "Custom",
                points = norm.points + newPt
            )
        )
        return updated to newPt.id
    }

    fun removePoint(config: SpeedCurveConfig, pointId: String): SpeedCurveConfig {
        val norm = normalizeCurve(config)
        if (norm.points.size <= 2) return norm
        val idx = norm.points.indexOfFirst { it.id == pointId }
        // Endpoints cannot be deleted; only interior control points can be removed
        if (idx <= 0 || idx >= norm.points.lastIndex) return norm
        val remaining = norm.points.filterNot { it.id == pointId }
        return normalizeCurve(norm.copy(presetName = "Custom", points = remaining))
    }

    fun updatePoint(
        config: SpeedCurveConfig,
        pointId: String,
        newPosition: Float? = null,
        newSpeed: Float? = null,
        newInterpolation: SpeedInterpolationMode? = null,
        newInHandle: Float? = null,
        newOutHandle: Float? = null
    ): SpeedCurveConfig {
        val norm = normalizeCurve(config)
        val idx = norm.points.indexOfFirst { it.id == pointId }
        if (idx < 0) return norm
        val isEndpoint = idx == 0 || idx == norm.points.lastIndex
        val updatedList = norm.points.toMutableList()
        val old = updatedList[idx]

        val clampedPos = if (isEndpoint || newPosition == null) {
            old.normalizedPosition
        } else {
            val minPos = updatedList[idx - 1].normalizedPosition + MIN_POINT_SPACING
            val maxPos = updatedList[idx + 1].normalizedPosition - MIN_POINT_SPACING
            newPosition.coerceIn(minPos, maxPos.coerceAtLeast(minPos))
        }

        updatedList[idx] = old.copy(
            normalizedPosition = clampedPos,
            speed = newSpeed?.let { clampSpeed(it) } ?: old.speed,
            interpolationAfter = newInterpolation ?: old.interpolationAfter,
            inHandleOffset = newInHandle?.coerceIn(-0.4f, 0.4f) ?: old.inHandleOffset,
            outHandleOffset = newOutHandle?.coerceIn(-0.4f, 0.4f) ?: old.outHandleOffset
        )
        return normalizeCurve(norm.copy(presetName = "Custom", points = updatedList))
    }

    fun resetPoint(config: SpeedCurveConfig, pointId: String): SpeedCurveConfig =
        updatePoint(
            config = config,
            pointId = pointId,
            newSpeed = 1.0f,
            newInHandle = 0f,
            newOutHandle = 0f,
            newInterpolation = config.defaultInterpolation
        )

    fun resetCurve(preserveAudioPitch: Boolean = true): SpeedCurveConfig =
        constantCurve(1.0f, SerpSpeedPresets.PRESET_STANDARD).copy(preserveAudioPitch = preserveAudioPitch)
}
