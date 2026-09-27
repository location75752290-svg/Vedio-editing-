package com.example.engine

import com.example.domain.model.CameraDirectionType
import com.example.domain.model.CameraLensType
import com.example.domain.model.CameraMotionSpeed
import com.example.domain.model.TextToVideoScene

/**
 * CameraDirectorProfile:
 * Represents a complete camera setup for a scene.
 */
data class CameraDirectorProfile(
    val shotType: String,
    val lens: CameraLensType = CameraLensType.LENS_35MM,
    val motionSpeed: CameraMotionSpeed = CameraMotionSpeed.SLOW,
    val cameraMovement: String,
    val promptModifier: String
)

/**
 * AICameraDirectorEngine:
 * Intelligently analyzes scene narrative emotional beats, subject distance, and pacing
 * to recommend cinematic camera language, lens choice, and motion speed.
 */
class AICameraDirectorEngine {

    val allShotTypes = listOf(
        "Wide Shot",
        "Establishing Shot",
        "Medium Shot",
        "Close Up",
        "Extreme Close Up",
        "Over Shoulder",
        "Low Angle",
        "High Angle",
        "Top Down",
        "Drone Shot",
        "Dolly In",
        "Dolly Out",
        "Orbit 360",
        "Pan Left/Right",
        "Tilt Up/Down",
        "Tracking Shot",
        "Handheld",
        "Crane Shot",
        "Push In",
        "Pull Out"
    )

    /**
     * Recommends the ideal camera profile for a scene based on its narration and visual description.
     */
    fun recommendCameraProfile(scene: TextToVideoScene): CameraDirectorProfile {
        val text = "${scene.visualDescription} ${scene.narrationText} ${scene.dialogue}".lowercase()

        return when {
            text.contains("establish") || text.contains("skyline") || text.contains("landscape") || text.contains("city") -> {
                CameraDirectorProfile(
                    shotType = "Establishing Shot",
                    lens = CameraLensType.LENS_24MM,
                    motionSpeed = CameraMotionSpeed.SLOW,
                    cameraMovement = "Slow majestic aerial drone drift",
                    promptModifier = "wide establishing shot on 24mm cinema lens, expansive environmental scale, slow majestic drift"
                )
            }
            text.contains("eye") || text.contains("finger") || text.contains("detail") || text.contains("screen") && text.contains("alert") -> {
                CameraDirectorProfile(
                    shotType = "Extreme Close Up",
                    lens = CameraLensType.LENS_85MM,
                    motionSpeed = CameraMotionSpeed.SLOW,
                    cameraMovement = "Slow subtle micro push-in",
                    promptModifier = "extreme macro close-up on 85mm lens, intense shallow depth of field, dramatic cinematic focus"
                )
            }
            text.contains("face") || text.contains("emotion") || text.contains("whisper") || text.contains("realized") || text.contains("wonder") -> {
                CameraDirectorProfile(
                    shotType = "Close Up",
                    lens = CameraLensType.LENS_85MM,
                    motionSpeed = CameraMotionSpeed.SLOW,
                    cameraMovement = "Slow Dolly Push-In",
                    promptModifier = "cinematic close-up on 85mm lens, expressive facial lighting, soft background compression, slow push-in"
                )
            }
            text.contains("walk") || text.contains("run") || text.contains("move") || text.contains("chase") || text.contains("journey") -> {
                CameraDirectorProfile(
                    shotType = "Tracking Shot",
                    lens = CameraLensType.LENS_35MM,
                    motionSpeed = CameraMotionSpeed.MEDIUM,
                    cameraMovement = "Dynamic side tracking dolly",
                    promptModifier = "smooth tracking shot on 35mm lens, following subject motion at medium speed, realistic cinematic parallax"
                )
            }
            text.contains("triumph") || text.contains("hero") || text.contains("proud") || text.contains("stand") && text.contains("tall") -> {
                CameraDirectorProfile(
                    shotType = "Low Angle",
                    lens = CameraLensType.LENS_35MM,
                    motionSpeed = CameraMotionSpeed.SLOW,
                    cameraMovement = "Low angle rising crane",
                    promptModifier = "heroic low angle shot on 35mm lens looking up, commanding presence, cinematic lighting, rising crane movement"
                )
            }
            text.contains("celebrate") || text.contains("around") || text.contains("360") || text.contains("center") -> {
                CameraDirectorProfile(
                    shotType = "Orbit 360",
                    lens = CameraLensType.LENS_50MM,
                    motionSpeed = CameraMotionSpeed.SLOW,
                    cameraMovement = "Smooth 360 circular orbit",
                    promptModifier = "continuous 360 orbit camera on 50mm lens circling center subject, deep 3D dimensional parallax"
                )
            }
            text.contains("confront") || text.contains("conversation") || text.contains("talk") || scene.dialogue.isNotBlank() -> {
                CameraDirectorProfile(
                    shotType = "Over Shoulder",
                    lens = CameraLensType.LENS_50MM,
                    motionSpeed = CameraMotionSpeed.STATIC,
                    cameraMovement = "Locked-off conversational framing",
                    promptModifier = "over-the-shoulder conversational framing on 50mm lens, organic dialogue dynamic, subtle rack focus"
                )
            }
            else -> {
                CameraDirectorProfile(
                    shotType = "Medium Shot",
                    lens = CameraLensType.LENS_35MM,
                    motionSpeed = CameraMotionSpeed.SLOW,
                    cameraMovement = "Slow Dolly-In",
                    promptModifier = "cinematic medium shot on 35mm prime lens, slow subtle dolly push-in, natural framing"
                )
            }
        }
    }

    /**
     * Builds camera token for any customized configuration
     */
    fun buildCustomCameraToken(
        shotType: String,
        lens: CameraLensType,
        speed: CameraMotionSpeed,
        direction: CameraDirectionType
    ): String {
        return "CAMERA_SETUP: [Framing: $shotType; Lens: ${lens.focalLength} (${lens.aesthetic}); Speed: ${speed.displayName}; Movement: ${direction.displayName} (${direction.promptModifier})]"
    }
}
