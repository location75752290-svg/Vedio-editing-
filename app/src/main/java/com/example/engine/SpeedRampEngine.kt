package com.example.engine

import android.content.Context
import androidx.compose.ui.geometry.Offset
import java.util.UUID

enum class SpeedRampPresetType(
    val displayName: String,
    val description: String,
    val curvePoints: List<SpeedCurvePoint>
) {
    CINEMATIC_FLOW(
        "Cinematic Flow",
        "Starts normal, smoothly slows down during the climax, then accelerates forward",
        listOf(
            SpeedCurvePoint(0.0f, 1.0f),
            SpeedCurvePoint(0.3f, 0.4f),
            SpeedCurvePoint(0.7f, 0.3f),
            SpeedCurvePoint(1.0f, 1.2f)
        )
    ),
    ACTION_HERO(
        "Action Impact",
        "Fast entrance, dramatic ultra slow-mo freeze on action, fast zoom out",
        listOf(
            SpeedCurvePoint(0.0f, 2.0f),
            SpeedCurvePoint(0.4f, 0.2f),
            SpeedCurvePoint(0.6f, 0.2f),
            SpeedCurvePoint(1.0f, 2.5f)
        )
    ),
    BEAT_DROP_SYNC(
        "Beat Drop Snappy",
        "Snappy acceleration into high velocity beat drops with sudden deceleration",
        listOf(
            SpeedCurvePoint(0.0f, 0.8f),
            SpeedCurvePoint(0.45f, 3.0f),
            SpeedCurvePoint(0.55f, 0.3f),
            SpeedCurvePoint(1.0f, 1.0f)
        )
    ),
    SMOOTH_SLOW_MO(
        "Smooth Slow-Mo (0.5x)",
        "Consistent buttery slow motion across the entire segment",
        listOf(
            SpeedCurvePoint(0.0f, 0.5f),
            SpeedCurvePoint(0.5f, 0.5f),
            SpeedCurvePoint(1.0f, 0.5f)
        )
    ),
    FAST_FORWARD(
        "Hyperlapse Fast (3.0x)",
        "High-velocity fast forward for timelapse and montages",
        listOf(
            SpeedCurvePoint(0.0f, 3.0f),
            SpeedCurvePoint(0.5f, 3.0f),
            SpeedCurvePoint(1.0f, 3.0f)
        )
    ),
    DRAMATIC_FREEZE(
        "Freeze Frame Climax",
        "Decelerates to a near standstill freeze frame for peak drama",
        listOf(
            SpeedCurvePoint(0.0f, 1.0f),
            SpeedCurvePoint(0.4f, 0.1f),
            SpeedCurvePoint(0.6f, 0.1f),
            SpeedCurvePoint(1.0f, 1.0f)
        )
    )
}

data class SpeedCurvePoint(
    val timeRatio: Float,  // 0.0 to 1.0 (relative position in clip)
    val speedMultiplier: Float // 0.1x to 8.0x (1.0 = normal speed)
)

data class SpeedRampConfig(
    val id: String = UUID.randomUUID().toString(),
    val preset: SpeedRampPresetType = SpeedRampPresetType.CINEMATIC_FLOW,
    val isCustom: Boolean = false,
    val points: List<SpeedCurvePoint> = SpeedRampPresetType.CINEMATIC_FLOW.curvePoints,
    val preserveAudioPitch: Boolean = true,
    val isReverse: Boolean = false,
    val frameInterpolation: Boolean = true // Optical flow AI frame blending
)

/**
 * SpeedRampEngine:
 * Calculates variable speed curves, bezier easing, time-stretching, and audio sync rates.
 */
class SpeedRampEngine(private val context: Context) {

    /**
     * Calculates the instantaneous speed multiplier at any clip progress (0.0 to 1.0)
     */
    fun getSpeedAtProgress(config: SpeedRampConfig, progress: Float): Float {
        val pts = config.points.sortedBy { it.timeRatio }
        if (pts.isEmpty()) return 1.0f
        if (pts.size == 1) return pts.first().speedMultiplier

        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= pts.first().timeRatio) return pts.first().speedMultiplier
        if (clamped >= pts.last().timeRatio) return pts.last().speedMultiplier

        for (i in 0 until pts.size - 1) {
            val p1 = pts[i]
            val p2 = pts[i + 1]
            if (clamped in p1.timeRatio..p2.timeRatio) {
                val span = (p2.timeRatio - p1.timeRatio).coerceAtLeast(0.001f)
                val t = (clamped - p1.timeRatio) / span
                // Smooth Hermite / S-Curve interpolation
                val smoothT = t * t * (3 - 2 * t)
                return p1.speedMultiplier + smoothT * (p2.speedMultiplier - p1.speedMultiplier)
            }
        }
        return pts.last().speedMultiplier
    }

    /**
     * Calculates the estimated output duration of a clip given original duration and speed curve
     */
    fun calculateOutputDurationMs(originalDurationMs: Long, config: SpeedRampConfig): Long {
        if (originalDurationMs <= 0) return 0L
        val steps = 20
        var totalScaledTime = 0f
        val stepDt = 1.0f / steps

        for (i in 0 until steps) {
            val progress = (i + 0.5f) * stepDt
            val speed = getSpeedAtProgress(config, progress).coerceAtLeast(0.1f)
            totalScaledTime += stepDt / speed
        }

        return (originalDurationMs * totalScaledTime).toLong()
    }
}
