package com.example.engine

import com.example.domain.model.CinematicShotType
import com.example.domain.model.TextToVideoScene

/**
 * DialogueCameraDirector:
 * Analyzes dialogue and narration density and rhythm to recommend optimal camera coverage:
 * Speaker close-up, reaction shot, over-the-shoulder, cutaways, and establishing wide shots.
 */
class DialogueCameraDirector {

    data class CameraCoverageRecommendation(
        val sceneNumber: Int,
        val suggestedShot: CinematicShotType,
        val lensRecommendation: String,
        val rationale: String,
        val cutsRecommended: Int
    )

    /**
     * Analyzes narration & dialogue to output director recommendations.
     */
    fun analyzeSceneCoverage(scene: TextToVideoScene): CameraCoverageRecommendation {
        val dialogueLength = scene.dialogue.length
        val narrationWords = scene.narrationText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
        val hasDirectSpeech = scene.dialogue.isNotBlank()

        return when {
            hasDirectSpeech && dialogueLength > 40 -> {
                CameraCoverageRecommendation(
                    sceneNumber = scene.sceneNumber,
                    suggestedShot = CinematicShotType.OVER_SHOULDER,
                    lensRecommendation = "85mm f/2.0",
                    rationale = "Conversational dialogue benefits from over-the-shoulder framing to preserve spatial intimacy.",
                    cutsRecommended = 2
                )
            }
            hasDirectSpeech -> {
                CameraCoverageRecommendation(
                    sceneNumber = scene.sceneNumber,
                    suggestedShot = CinematicShotType.CLOSE_UP,
                    lensRecommendation = "85mm f/1.8",
                    rationale = "Short punchy line delivers highest emotional impact on a tight close-up.",
                    cutsRecommended = 1
                )
            }
            narrationWords > 15 -> {
                CameraCoverageRecommendation(
                    sceneNumber = scene.sceneNumber,
                    suggestedShot = CinematicShotType.TRACKING,
                    lensRecommendation = "35mm f/2.8",
                    rationale = "Longer expository narration requires sustained visual motion to maintain viewer engagement.",
                    cutsRecommended = 1
                )
            }
            else -> {
                CameraCoverageRecommendation(
                    sceneNumber = scene.sceneNumber,
                    suggestedShot = CinematicShotType.PUSH_IN,
                    lensRecommendation = "50mm f/2.0",
                    rationale = "Slow camera push-in establishes tone while respecting narration breathing room.",
                    cutsRecommended = 1
                )
            }
        }
    }
}
