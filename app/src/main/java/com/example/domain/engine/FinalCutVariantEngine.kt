package com.example.domain.engine

import com.example.domain.model.*
import java.util.UUID

/**
 * FinalCutVariantEngine creates non-destructive timeline edit variants
 * (Director's Cut, Tight Cut, Fast Social Cut, Cinematic Cut, Dialogue Focus Cut)
 * allowing creators to explore multiple artistic expressions without losing original media.
 */
class FinalCutVariantEngine {

    fun generateVariants(
        projectId: String,
        originalShots: List<ProductionShot>,
        brief: DirectorBrief?
    ): List<FinalCutVariantModel> {
        val totalOriginalDuration = originalShots.sumOf { it.durationSeconds.toDouble() }.toFloat()

        // 1. Director's Cut: Full duration, deliberate pacing, rich atmosphere
        val directorCut = FinalCutVariantModel(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            variantType = FinalCutVariantType.DIRECTOR_CUT,
            name = "Director's Full Vision Cut",
            description = "Uncompressed narrative with complete scene atmosphere, establishing pauses, and rich score dynamics.",
            estimatedDurationSeconds = totalOriginalDuration,
            shotOrderIds = originalShots.map { it.shotId },
            trimDurations = emptyMap(),
            transitionsApplied = listOf("Cross Dissolve (0.4s)", "Dip to Black Outro"),
            targetPlatform = brief?.platform ?: PlatformPreset.CINEMATIC
        )

        // 2. Tight Cut: Trim dead time by 15-20%
        val tightTrimMap = originalShots.associate { it.shotId to (it.durationSeconds * 0.82f).coerceAtLeast(1.5f) }
        val tightCut = FinalCutVariantModel(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            variantType = FinalCutVariantType.TIGHT_CUT,
            name = "Tight Post-House Cut",
            description = "Trims intro/outro buffer frames by 18% for crisp cadence and maximum narrative momentum.",
            estimatedDurationSeconds = tightTrimMap.values.sum(),
            shotOrderIds = originalShots.map { it.shotId },
            trimDurations = tightTrimMap,
            transitionsApplied = listOf("Hard Cut", "J-Cut Audio Lead (0.2s)"),
            targetPlatform = PlatformPreset.YOUTUBE
        )

        // 3. Fast Social Cut (9:16 mobile)
        val socialTrimMap = originalShots.associate { it.shotId to (it.durationSeconds * 0.65f).coerceAtLeast(1.2f) }
        val socialCut = FinalCutVariantModel(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            variantType = FinalCutVariantType.FAST_SOCIAL_CUT,
            name = "Fast Social Reel (9:16)",
            description = "High-velocity retention cut with speed-ramped transitions and punchy beat synchronization.",
            estimatedDurationSeconds = socialTrimMap.values.sum(),
            shotOrderIds = originalShots.map { it.shotId },
            trimDurations = socialTrimMap,
            transitionsApplied = listOf("Whip Pan", "Zoom Blur", "Glitch Hit"),
            targetPlatform = PlatformPreset.INSTAGRAM_REELS
        )

        // 4. Cinematic Cut
        val cinematicTrimMap = originalShots.associate { it.shotId to (it.durationSeconds * 0.95f) }
        val cinematicCut = FinalCutVariantModel(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            variantType = FinalCutVariantType.CINEMATIC_CUT,
            name = "Cinematic 2.39:1 Scope Cut",
            description = "Letterboxed anamorphic cut with extended music fade-ins and filmic color separation.",
            estimatedDurationSeconds = cinematicTrimMap.values.sum(),
            shotOrderIds = originalShots.map { it.shotId },
            trimDurations = cinematicTrimMap,
            transitionsApplied = listOf("Film Dissolve (0.6s)", "Light Leak Flash"),
            targetPlatform = PlatformPreset.CINEMATIC
        )

        // 5. Dialogue Focus Cut
        val dialogueCut = FinalCutVariantModel(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            variantType = FinalCutVariantType.DIALOGUE_FOCUS_CUT,
            name = "Dialogue & Subtitle Focus Cut",
            description = "Locks audio ducking at -8dB with centered subtitles and lengthened dialogue reaction holds.",
            estimatedDurationSeconds = totalOriginalDuration * 0.9f,
            shotOrderIds = originalShots.map { it.shotId },
            trimDurations = originalShots.associate { it.shotId to (it.durationSeconds * 0.9f) },
            transitionsApplied = listOf("L-Cut Audio Spill", "Clean Cut"),
            targetPlatform = brief?.platform ?: PlatformPreset.INSTAGRAM_REELS
        )

        return listOf(directorCut, tightCut, socialCut, cinematicCut, dialogueCut)
    }
}
