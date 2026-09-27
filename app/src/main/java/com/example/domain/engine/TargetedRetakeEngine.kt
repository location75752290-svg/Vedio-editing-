package com.example.domain.engine

import com.example.domain.model.*

/**
 * TargetedRetakeEngine generates precision corrective visual prompts when a shot
 * fails Director Review, avoiding unnecessary full-scene regenerations.
 */
class TargetedRetakeEngine {

    /**
     * Generates a revised visual prompt isolating and correcting the failed criterion.
     */
    fun generateRetakePrompt(
        originalShot: ProductionShot,
        reason: RetakeReason,
        directorNote: String = "",
        envProfile: EnvironmentContinuityProfile? = null,
        characterProfiles: List<CharacterProfile> = emptyList()
    ): Pair<String, String> {
        val basePrompt = originalShot.visualPrompt
        val negativePrompt = originalShot.negativePrompt

        val specificGuidance = when (reason) {
            RetakeReason.CHARACTER_MISMATCH -> {
                val charDesc = characterProfiles.firstOrNull()?.let {
                    "Exact character match: ${it.name}, ${it.appearance}, wearing ${it.clothing}, ${it.hair} hair"
                } ?: "Strict facial geometry consistency, locked character identity"
                "ENFORCE CHARACTER LOCK: $charDesc. $directorNote"
            }
            RetakeReason.ENVIRONMENT_MISMATCH -> {
                val envDesc = envProfile?.let {
                    "Exact location: ${it.locationName}, ${it.architecture}, ${it.weather}, ${it.timeOfDay}"
                } ?: "Strict architectural and atmospheric alignment"
                "ENFORCE ENVIRONMENT LOCK: $envDesc. $directorNote"
            }
            RetakeReason.LIGHTING_MISMATCH -> {
                val lightDesc = envProfile?.lightingDirection ?: "Cinematic high-contrast key lighting"
                "CORRECT LIGHTING: $lightDesc, balanced exposure, natural shadow roll-off, no blown highlights. $directorNote"
            }
            RetakeReason.CAMERA_MISMATCH -> {
                "CORRECT CAMERA FRAMING: Strict ${originalShot.shotType.displayName}, lens ${originalShot.lens}, camera trajectory: ${originalShot.cameraMovement.displayName}. $directorNote"
            }
            RetakeReason.COMPOSITION_MISMATCH -> {
                "CORRECT COMPOSITION: Clean rule-of-thirds framing, adequate headroom, balanced lead room, sharp focal plane. $directorNote"
            }
            RetakeReason.MOTION_MISMATCH -> {
                "CORRECT MOTION DYNAMICS: Smooth natural trajectory, realistic physics speed, cinematic frame rate cadence, no jitter. $directorNote"
            }
            RetakeReason.PACING_MISMATCH -> {
                "CALIBRATE TIMING: Action pacing calibrated for ${originalShot.durationSeconds}s duration with distinct entry and exit framing. $directorNote"
            }
            RetakeReason.STYLE_MISMATCH -> {
                "ENFORCE VISUAL STYLE: Authentic ${originalShot.styleProfileId} film science, 35mm grain profile, calibrated LUT palette. $directorNote"
            }
            RetakeReason.TECHNICAL_VALIDATION_FAILURE -> {
                "HIGH FIDELITY RECOVERY: 4K master rendering, zero compression artifacts, unclipped dynamic range, crisp edges. $directorNote"
            }
        }

        val revisedPositive = "$basePrompt | [TARGETED CORRECTION: $specificGuidance]"
        val revisedNegative = "$negativePrompt, mismatched lighting, wrong camera angle, inconsistent face, floating artifacts"

        return Pair(revisedPositive, revisedNegative)
    }

    /**
     * Creates a new Take object for the retake execution.
     */
    fun createRetakeTake(
        shotId: String,
        takeIndex: Int,
        provider: String = "VisionCut 2.5D Motion Engine",
        model: String = "motion-v2.5-cinema"
    ): ProductionTake {
        val takeLabel = when (takeIndex) {
            0 -> "Take A"
            1 -> "Take B"
            2 -> "Take C"
            3 -> "Take D"
            else -> "Take ${('A'.code + takeIndex).toChar()}"
        }

        return ProductionTake(
            shotId = shotId,
            takeLabel = takeLabel,
            provider = provider,
            model = model,
            mediaSourceType = if (provider.contains("Veo", ignoreCase = true)) "REAL_AI_VIDEO" else "AI_IMAGE_MOTION",
            generationStatus = "QUEUED",
            validationStatus = "PENDING",
            directorScore = 0,
            reviewStatus = ReviewStatus.WARNING,
            reviewNotes = "Retake queued for targeted correction."
        )
    }
}
