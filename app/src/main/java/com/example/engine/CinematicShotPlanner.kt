package com.example.engine

import com.example.domain.model.CinematicShotType
import com.example.domain.model.ShotPlan
import com.example.domain.model.TextToVideoScene
import java.util.UUID

/**
 * CinematicShotPlanner:
 * Plans intelligent cinematic shot choices, lens focal lengths, apertures, and sequencing rhythm.
 * Follows classical cinema grammar:
 * Establishing Shot -> Subject Introduction -> Action -> Reaction -> Detail -> Transition -> Closing Shot.
 */
class CinematicShotPlanner {

    /**
     * Determines the optimal shot type based on scene position, character involvement, and emotional pace.
     */
    fun planShotForScene(scene: TextToVideoScene, sceneIndex: Int, totalScenes: Int): ShotPlan {
        val shotType = when {
            sceneIndex == 0 -> CinematicShotType.WIDE
            sceneIndex == 1 -> CinematicShotType.MEDIUM
            sceneIndex == totalScenes - 1 -> CinematicShotType.LOW_ANGLE
            sceneIndex % 3 == 0 -> CinematicShotType.CLOSE_UP
            sceneIndex % 2 == 0 -> CinematicShotType.PUSH_IN
            else -> CinematicShotType.TRACKING
        }

        val lens = shotType.recommendedLens
        val aperture = when (shotType) {
            CinematicShotType.CLOSE_UP, CinematicShotType.EXTREME_CLOSE_UP -> "f/1.8"
            CinematicShotType.MEDIUM, CinematicShotType.MEDIUM_CLOSE -> "f/2.8"
            CinematicShotType.WIDE, CinematicShotType.EXTREME_WIDE -> "f/5.6"
            CinematicShotType.LOW_ANGLE, CinematicShotType.HIGH_ANGLE -> "f/4.0"
            else -> "f/2.8"
        }

        val motion = when (shotType) {
            CinematicShotType.WIDE -> "Slow Cinematic Crane / Push-In"
            CinematicShotType.MEDIUM -> "Subtle Steady Dolly Left"
            CinematicShotType.CLOSE_UP -> "Gentle Breathing Push-In"
            CinematicShotType.TRACKING -> "Dynamic Lateral Tracking"
            CinematicShotType.PUSH_IN -> "Smooth Forward Dolly"
            CinematicShotType.LOW_ANGLE -> "Heroic Upward Tilt & Drift"
            else -> "Smooth Stabilized Float"
        }

        val depthOfField = when (shotType) {
            CinematicShotType.CLOSE_UP, CinematicShotType.EXTREME_CLOSE_UP -> "Creamy shallow bokeh, razor focus on eyes"
            CinematicShotType.MEDIUM -> "Pleasant subject separation with soft background blur"
            CinematicShotType.WIDE, CinematicShotType.EXTREME_WIDE -> "Deep focal plane capturing environment"
            else -> "Cinematic medium depth with clean roll-off"
        }

        return ShotPlan(
            id = UUID.randomUUID().toString(),
            sceneId = scene.id,
            sceneNumber = scene.sceneNumber,
            shotType = shotType,
            cameraLens = lens,
            aperture = aperture,
            cameraMotion = motion,
            framing = "Golden Ratio Cinematic Framing",
            depthOfField = depthOfField,
            lightingMood = scene.lighting,
            durationSeconds = scene.durationSeconds,
            cameraSpeed = if (shotType == CinematicShotType.TRACKING) "Dynamic Normal" else "Slow & Steady",
            visualObjective = scene.title
        )
    }

    /**
     * Re-orders shot sequencing to maintain visual grammar and eliminate jarring cuts.
     */
    fun optimizeShotSequence(shotPlans: List<ShotPlan>): List<ShotPlan> {
        return shotPlans.mapIndexed { index, plan ->
            if (index > 0 && plan.shotType == shotPlans[index - 1].shotType) {
                // Eliminate identical adjacent shot types (avoid jump cuts)
                val alternatingType = when (plan.shotType) {
                    CinematicShotType.WIDE -> CinematicShotType.MEDIUM_CLOSE
                    CinematicShotType.CLOSE_UP -> CinematicShotType.MEDIUM
                    CinematicShotType.MEDIUM -> CinematicShotType.PUSH_IN
                    else -> CinematicShotType.CLOSE_UP
                }
                plan.copy(
                    shotType = alternatingType,
                    cameraLens = alternatingType.recommendedLens
                )
            } else {
                plan
            }
        }
    }
}
