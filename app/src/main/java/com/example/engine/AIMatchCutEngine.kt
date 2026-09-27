package com.example.engine

import com.example.domain.model.TextToVideoScene
import java.util.Locale
import java.util.UUID

/**
 * AIMatchCutEngine:
 * Analyzes adjacent scenes in a storyboard sequence and detects potential
 * cinematic match cut opportunities:
 * - Movement matching (e.g. running subject to speeding train)
 * - Composition / framing matching (e.g. center framed face to clock face)
 * - Object matching (e.g. coffee mug to moon)
 * - Color / lighting matching (e.g. neon magenta room to sunset horizon)
 * - Shape matching (e.g. circular wheel to iris)
 * - Camera motion matching (e.g. continuous whip pan or forward dolly)
 *
 * MANDATE: Never automatically replaces transitions without user approval.
 */
object AIMatchCutEngine {

    enum class MatchCutType(val title: String, val description: String, val transitionRecommendation: String) {
        MOVEMENT_MATCH("Kinetic Movement Match", "Velocity and subject vector align continuously across the cut", "Whip Pan / Motion Blur Cut"),
        COMPOSITION_MATCH("Graphic Composition Match", "Subject geometry and framing match identically on the grid", "Hard Match Cut (0s)"),
        OBJECT_MATCH("Symbolic Object Match", "Focal subject transitions seamlessly into a parallel object", "Match Dissolve (0.3s)"),
        COLOR_MATCH("Chromatic Hue Match", "Dominant chromatic palette transitions fluidly between scenes", "Color Wash Dissolve"),
        CAMERA_DIRECTION_MATCH("Continuous Vector Match", "Camera trajectory maintains unbroken spatial velocity", "Seamless Push-Through"),
        SHAPE_MATCH("Morphological Shape Match", "Geometric silhouettes align to create an artistic seamless bridge", "Geometric Zoom Cut")
    }

    data class MatchCutOpportunity(
        val id: String = UUID.randomUUID().toString(),
        val fromSceneIndex: Int,
        val toSceneIndex: Int,
        val matchCutType: MatchCutType,
        val reason: String,
        val recommendedTransition: String,
        val confidenceScore: Float,
        val isApplied: Boolean = false
    )

    /**
     * Inspects a pair of adjacent scenes and determines if a match cut is viable.
     */
    fun analyzeAdjacentScenes(
        fromScene: TextToVideoScene,
        toScene: TextToVideoScene,
        fromIndex: Int,
        toIndex: Int
    ): MatchCutOpportunity? {
        val fromText = (fromScene.visualDescription + " " + fromScene.narrationText).lowercase(Locale.ROOT)
        val toText = (toScene.visualDescription + " " + toScene.narrationText).lowercase(Locale.ROOT)

        // 1. Camera Direction Match
        if (fromScene.cameraDirection == toScene.cameraDirection && fromScene.cameraDirection.displayName.contains("Pan")) {
            return MatchCutOpportunity(
                fromSceneIndex = fromIndex,
                toSceneIndex = toIndex,
                matchCutType = MatchCutType.CAMERA_DIRECTION_MATCH,
                reason = "Both scenes utilize continuous ${fromScene.cameraDirection.displayName}. A whip-pan match transition preserves fluid momentum.",
                recommendedTransition = "Continuous Whip Pan",
                confidenceScore = 0.94f
            )
        }

        // 2. Kinetic Movement Match
        val movementKeywords = listOf("run", "chase", "drive", "fly", "speed", "walk", "rush")
        if (movementKeywords.any { fromText.contains(it) } && movementKeywords.any { toText.contains(it) }) {
            return MatchCutOpportunity(
                fromSceneIndex = fromIndex,
                toSceneIndex = toIndex,
                matchCutType = MatchCutType.MOVEMENT_MATCH,
                reason = "Dynamic forward kinetic momentum detected in both scenes. A motion cut maintains visual pacing.",
                recommendedTransition = "Kinetic Motion Cut",
                confidenceScore = 0.88f
            )
        }

        // 3. Shape & Object Match
        val circularKeywords = listOf("eye", "wheel", "clock", "sun", "moon", "coin", "lens", "circle")
        if (circularKeywords.any { fromText.contains(it) } && circularKeywords.any { toText.contains(it) }) {
            return MatchCutOpportunity(
                fromSceneIndex = fromIndex,
                toSceneIndex = toIndex,
                matchCutType = MatchCutType.SHAPE_MATCH,
                reason = "Harmonic circular silhouette detected across the cut. A graphic match cut creates an iconic transition.",
                recommendedTransition = "Center Graphic Match Cut",
                confidenceScore = 0.91f
            )
        }

        // 4. Color / Atmospheric Match
        val neonKeywords = listOf("neon", "cyber", "magenta", "cyan", "purple")
        if (neonKeywords.any { fromText.contains(it) } && neonKeywords.any { toText.contains(it) }) {
            return MatchCutOpportunity(
                fromSceneIndex = fromIndex,
                toSceneIndex = toIndex,
                matchCutType = MatchCutType.COLOR_MATCH,
                reason = "Matching chromatic neon lighting palettes. An optical color wash transition blends the scenes invisibly.",
                recommendedTransition = "Chromatic Wash Dissolve",
                confidenceScore = 0.85f
            )
        }

        // 5. Compositional Match
        if (fromScene.cameraShotType == toScene.cameraShotType && fromScene.cameraShotType.contains("Close")) {
            return MatchCutOpportunity(
                fromSceneIndex = fromIndex,
                toSceneIndex = toIndex,
                matchCutType = MatchCutType.COMPOSITION_MATCH,
                reason = "Matching intimate Close-Up framing. An instantaneous hard cut directs emotional attention across the subject eye-line.",
                recommendedTransition = "Eye-Line Match Cut",
                confidenceScore = 0.87f
            )
        }

        return null
    }

    /**
     * Scans an entire list of scenes and returns all detected match cut opportunities.
     */
    fun scanSequence(scenes: List<TextToVideoScene>): List<MatchCutOpportunity> {
        val opportunities = mutableListOf<MatchCutOpportunity>()
        for (i in 0 until scenes.size - 1) {
            val opp = analyzeAdjacentScenes(scenes[i], scenes[i + 1], i, i + 1)
            if (opp != null) {
                opportunities.add(opp)
            }
        }
        return opportunities
    }
}
