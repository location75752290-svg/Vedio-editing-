package com.example.engine

import android.content.Context
import androidx.compose.ui.geometry.Offset
import java.util.UUID

enum class CameraMotionType(val displayName: String, val description: String) {
    PUSH_IN("Cinematic Push In", "Slow, dramatic forward dolly zoom into the subject"),
    PULL_OUT("Dramatic Pull Out", "Smooth camera pull back revealing the wider environment"),
    HANDHELD_ORGANIC("Organic Handheld Shake", "Natural subtle documentary camera micro-tremors"),
    ACTION_SHAKE("High-Impact Shake", "Intense kinetic vibrations for action peaks & beat drops"),
    SMOOTH_PAN_LEFT("Smooth Pan Left", "Fluid horizontal cinematic pan across the scene"),
    SMOOTH_PAN_RIGHT("Smooth Pan Right", "Fluid horizontal cinematic pan to the right"),
    TILT_UP("Hero Tilt Up", "Upward vertical camera movement establishing grandeur"),
    ORBIT_3D("3D Parallax Orbit", "Rotational camera arc giving 3D depth illusion"),
    KEN_BURNS_CLASSIC("Ken Burns Pan & Zoom", "Classic documentary style slow pan and zoom")
}

data class CameraTransform(
    val scale: Float = 1.0f,
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val rotationZ: Float = 0f
)

data class CinematicCameraPreset(
    val id: String = UUID.randomUUID().toString(),
    val type: CameraMotionType,
    val intensity: Float = 1.0f, // 0.1 to 2.0
    val durationMs: Long = 3000L,
    val easingType: String = "EaseInOut" // Linear, EaseInOut, Spring, Bounce
)

/**
 * CinematicCameraEngine:
 * Generates frame-by-frame 2D/3D affine camera transforms using NewtonMotionEngine interpolation.
 */
class CinematicCameraEngine(private val context: Context) {

    /**
     * Computes the real-time camera matrix transformation at progress (0.0 to 1.0)
     */
    fun computeTransform(
        preset: CinematicCameraPreset,
        progress: Float // 0.0f to 1.0f
    ): CameraTransform {
        val clampedProgress = progress.coerceIn(0f, 1f)
        val factor = preset.intensity.coerceIn(0.1f, 2.5f)

        // Interpolate progress using smooth cosine S-curve
        val smoothProgress = (1.0f - kotlin.math.cos(clampedProgress * Math.PI).toFloat()) / 2.0f

        return when (preset.type) {
            CameraMotionType.PUSH_IN -> {
                CameraTransform(
                    scale = 1.0f + (0.35f * smoothProgress * factor),
                    translationX = 0f,
                    translationY = 0f,
                    rotationZ = 0f
                )
            }
            CameraMotionType.PULL_OUT -> {
                CameraTransform(
                    scale = (1.35f * factor) - (0.35f * smoothProgress * factor),
                    translationX = 0f,
                    translationY = 0f,
                    rotationZ = 0f
                )
            }
            CameraMotionType.HANDHELD_ORGANIC -> {
                // High-frequency subtle noise oscillation
                val t = clampedProgress * 20f
                val noiseX = kotlin.math.sin(t * 1.7).toFloat() * 12f * factor
                val noiseY = kotlin.math.cos(t * 2.3).toFloat() * 10f * factor
                val rot = kotlin.math.sin(t * 1.1).toFloat() * 0.8f * factor
                CameraTransform(
                    scale = 1.04f,
                    translationX = noiseX,
                    translationY = noiseY,
                    rotationZ = rot
                )
            }
            CameraMotionType.ACTION_SHAKE -> {
                val t = clampedProgress * 45f
                val noiseX = (kotlin.math.sin(t * 3.7).toFloat() + kotlin.math.cos(t * 5.1).toFloat()) * 18f * factor
                val noiseY = (kotlin.math.cos(t * 4.3).toFloat() + kotlin.math.sin(t * 6.2).toFloat()) * 15f * factor
                val rot = kotlin.math.sin(t * 2.9).toFloat() * 2.2f * factor
                CameraTransform(
                    scale = 1.08f,
                    translationX = noiseX,
                    translationY = noiseY,
                    rotationZ = rot
                )
            }
            CameraMotionType.SMOOTH_PAN_LEFT -> {
                CameraTransform(
                    scale = 1.15f,
                    translationX = (0.5f - smoothProgress) * 120f * factor,
                    translationY = 0f,
                    rotationZ = 0f
                )
            }
            CameraMotionType.SMOOTH_PAN_RIGHT -> {
                CameraTransform(
                    scale = 1.15f,
                    translationX = (smoothProgress - 0.5f) * 120f * factor,
                    translationY = 0f,
                    rotationZ = 0f
                )
            }
            CameraMotionType.TILT_UP -> {
                CameraTransform(
                    scale = 1.12f,
                    translationX = 0f,
                    translationY = (0.5f - smoothProgress) * 90f * factor,
                    rotationZ = 0f
                )
            }
            CameraMotionType.ORBIT_3D -> {
                val angle = smoothProgress * Math.PI.toFloat() * 2f
                val ox = kotlin.math.sin(angle) * 35f * factor
                val oy = kotlin.math.cos(angle) * 15f * factor
                CameraTransform(
                    scale = 1.12f + (kotlin.math.sin(angle) * 0.06f * factor),
                    translationX = ox,
                    translationY = oy,
                    rotationZ = kotlin.math.sin(angle) * 2.5f * factor
                )
            }
            CameraMotionType.KEN_BURNS_CLASSIC -> {
                CameraTransform(
                    scale = 1.0f + (0.22f * smoothProgress * factor),
                    translationX = smoothProgress * 40f * factor,
                    translationY = -smoothProgress * 30f * factor,
                    rotationZ = 0f
                )
            }
        }
    }
}
