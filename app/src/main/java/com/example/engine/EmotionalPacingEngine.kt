package com.example.engine

import com.example.domain.model.EmotionalBeat
import com.example.domain.model.EmotionalBeatType
import com.example.domain.model.TextToVideoScene

/**
 * EmotionalPacingEngine:
 * Calculates narrative emotional intensity across all scenes.
 * Maps scenes onto a 9-state emotional pacing curve (Calm -> Curious -> Tension -> Excitement -> Fear -> Joy -> Sadness -> Climax -> Resolution).
 */
class EmotionalPacingEngine {

    fun calculateBeats(scenes: List<TextToVideoScene>): List<EmotionalBeat> {
        var elapsedSec = 0.0f
        val beats = mutableListOf<EmotionalBeat>()

        scenes.forEachIndexed { index, scene ->
            val total = scenes.size
            val progress = if (total > 1) index.toFloat() / (total - 1) else 0.5f

            val beatType = when {
                index == 0 -> EmotionalBeatType.CURIOUS
                index == total - 1 -> EmotionalBeatType.RESOLUTION
                progress in 0.65f..0.85f -> EmotionalBeatType.CLIMAX
                progress in 0.45f..0.65f -> EmotionalBeatType.EXCITEMENT
                progress in 0.25f..0.45f -> EmotionalBeatType.TENSION
                else -> EmotionalBeatType.CALM
            }

            val musicDynamics = when (beatType) {
                EmotionalBeatType.CLIMAX -> "Maximum orchestral swell with deep sub-bass drop"
                EmotionalBeatType.EXCITEMENT -> "Fast-driving tempo with prominent percussion"
                EmotionalBeatType.TENSION -> "High-register sustained strings and pulsating kick"
                EmotionalBeatType.CURIOUS -> "Light rhythmic arpeggio with subtle atmospheric pads"
                EmotionalBeatType.RESOLUTION -> "Warm resonant piano chord and soft vocal pad"
                else -> "Neutral ambient background layer"
            }

            beats.add(
                EmotionalBeat(
                    sceneNumber = scene.sceneNumber,
                    timeOffsetSeconds = elapsedSec,
                    beatType = beatType,
                    intensity = beatType.intensityLevel,
                    description = "${scene.title} - ${beatType.displayName}",
                    suggestedMusicDynamics = musicDynamics
                )
            )

            elapsedSec += scene.durationSeconds
        }

        return beats
    }

    /**
     * Suggests pacing adjustments based on emotional intensity.
     */
    fun suggestPacingOptimization(beats: List<EmotionalBeat>): List<String> {
        val suggestions = mutableListOf<String>()
        val hasClimax = beats.any { it.beatType == EmotionalBeatType.CLIMAX }
        if (!hasClimax && beats.size >= 4) {
            suggestions.add("Recommendation: Elevate Scene ${beats.size - 2} to a Peak Climax to maximize viewer retention.")
        }
        suggestions.add("Pacing Curve: Hook in Scene 1 (Curiosity: 35%) -> Gradual Build (60-85%) -> Climax (100%) -> Graceful Resolution (25%).")
        return suggestions
    }
}
