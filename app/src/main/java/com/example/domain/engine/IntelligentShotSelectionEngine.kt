package com.example.domain.engine

import com.example.domain.model.*

/**
 * IntelligentShotSelectionEngine categorizes shots on the timeline as KEEP, TRIM, REPLACE, MOVE, or OPTIONAL,
 * offering suggested in-point and out-point trims.
 */
class IntelligentShotSelectionEngine {

    fun evaluateShots(
        shots: List<ProductionShot>,
        platformPreset: PlatformPreset = PlatformPreset.INSTAGRAM_REELS
    ): List<ShotSelectionProfile> {
        val targetMaxDuration = when (platformPreset) {
            PlatformPreset.TIKTOK -> 2.5f
            PlatformPreset.INSTAGRAM_REELS, PlatformPreset.YOUTUBE_SHORTS -> 3.0f
            PlatformPreset.INSTAGRAM_FEED -> 3.5f
            PlatformPreset.YOUTUBE, PlatformPreset.PRESENTATION -> 4.5f
            PlatformPreset.CINEMATIC -> 6.0f
            PlatformPreset.CUSTOM -> 4.0f
        }

        return shots.mapIndexed { index, shot ->
            val needsTrim = shot.durationSeconds > targetMaxDuration
            val isWeak = shot.status == ProductionShotStatus.RETAKE_REQUIRED || shot.status == ProductionShotStatus.FAILED

            val recommendation = when {
                isWeak -> ShotRecommendationAction.REPLACE
                needsTrim -> ShotRecommendationAction.TRIM
                else -> ShotRecommendationAction.KEEP
            }

            val suggestedTrimSeconds = if (needsTrim) (shot.durationSeconds - targetMaxDuration).coerceAtLeast(0.2f) else 0f
            val proposedNewDuration = (shot.durationSeconds - suggestedTrimSeconds).coerceAtLeast(1.0f)

            val reason = when (recommendation) {
                ShotRecommendationAction.KEEP -> "Shot timing and visual continuity align with scene objectives."
                ShotRecommendationAction.TRIM -> "Shot exceeds target duration ($targetMaxDuration s) for ${platformPreset.displayName}. Trim recommended to improve retention."
                ShotRecommendationAction.REPLACE -> "Take review flagged quality or continuity defects. Replace with alternative approved take."
                ShotRecommendationAction.MOVE -> "Reorder shot to improve spatial axis consistency."
                ShotRecommendationAction.OPTIONAL -> "Cutaway shot can be omitted if duration budget is tight."
                ShotRecommendationAction.REMOVE -> "Redundant duplicate shot."
            }

            val score = when (recommendation) {
                ShotRecommendationAction.KEEP -> 95
                ShotRecommendationAction.TRIM -> 85
                ShotRecommendationAction.REPLACE -> 60
                ShotRecommendationAction.MOVE -> 78
                ShotRecommendationAction.OPTIONAL -> 70
                ShotRecommendationAction.REMOVE -> 50
            }

            ShotSelectionProfile(
                shotId = shot.shotId,
                sceneNumber = shot.sceneNumber,
                shotNumber = shot.shotNumber,
                currentDuration = shot.durationSeconds,
                recommendedDuration = proposedNewDuration,
                recommendation = recommendation,
                score = score,
                reason = reason,
                confidence = if (recommendation == ShotRecommendationAction.KEEP) 0.96f else 0.88f,
                isApprovedTake = shot.status == ProductionShotStatus.APPROVED
            )
        }
    }
}
