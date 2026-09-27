package com.example.engine

import com.example.domain.model.TextToVideoScene
import kotlin.math.roundToInt

/**
 * AIPacingEngine:
 * Analyzes scene rhythm, narration cadence, dialogue gaps, music tempo,
 * and visual kinetic velocity to evaluate narrative pacing and recommend
 * cinematic duration adjustments.
 */
object AIPacingEngine {

    enum class PacingStyle(val label: String, val targetAvgDuration: Float, val description: String) {
        FAST("Fast / TikTok Viral", 2.5f, "Rapid cuts, high kinetic urgency, tight hooks, 120-140 BPM"),
        NORMAL("Normal / Balanced", 4.0f, "Standard documentary and narrative pacing, comfortable breathing room"),
        SLOW("Slow / Contemplative", 6.5f, "Lyrical ambient pacing, lingering emotional shots, art-house feel"),
        CINEMATIC("Cinematic Dynamic Arc", 4.5f, "Dynamic rhythm: deliberate establishing shots, brisk action scenes, lingering climax")
    }

    data class ScenePacingMetric(
        val sceneIndex: Int,
        val originalDuration: Float,
        val recommendedDuration: Float,
        val wordCount: Int,
        val wordsPerSecond: Float,
        val kineticScore: Float, // 0.0 to 1.0
        val pacingFeedback: String
    )

    data class PacingReport(
        val currentPacingStyle: PacingStyle,
        val totalOriginalDuration: Float,
        val totalOptimizedDuration: Float,
        val averageSceneDuration: Float,
        val sceneMetrics: List<ScenePacingMetric>,
        val overallRecommendation: String
    )

    /**
     * Evaluates a scene sequence and produces a comprehensive pacing diagnosis.
     */
    fun analyzePacing(scenes: List<TextToVideoScene>, desiredStyle: PacingStyle = PacingStyle.CINEMATIC): PacingReport {
        if (scenes.isEmpty()) {
            return PacingReport(
                currentPacingStyle = desiredStyle,
                totalOriginalDuration = 0f,
                totalOptimizedDuration = 0f,
                averageSceneDuration = 0f,
                sceneMetrics = emptyList(),
                overallRecommendation = "No scenes to analyze."
            )
        }

        val metrics = scenes.mapIndexed { index, scene ->
            val words = scene.narrationText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
            val duration = if (scene.durationSeconds > 0) scene.durationSeconds else 4.0f
            val wordsPerSec = if (duration > 0) words / duration else 0f

            // Calculate kinetic score based on camera movement and visual description
            val isAction = scene.visualDescription.contains("run", ignoreCase = true) ||
                    scene.visualDescription.contains("action", ignoreCase = true) ||
                    scene.visualDescription.contains("chase", ignoreCase = true) ||
                    scene.cameraShotType.contains("Tracking", ignoreCase = true)

            val kineticScore = if (isAction) 0.85f else 0.35f

            // Determine recommended duration based on desired pacing style and word count
            val minDurationForVoice = if (words > 0) (words / 2.5f) + 0.8f else 2.0f
            val recommendedDuration = when (desiredStyle) {
                PacingStyle.FAST -> maxOf(2.0f, minDurationForVoice)
                PacingStyle.NORMAL -> maxOf(3.5f, minDurationForVoice + 0.5f)
                PacingStyle.SLOW -> maxOf(5.5f, minDurationForVoice + 2.0f)
                PacingStyle.CINEMATIC -> {
                    if (index == 0) maxOf(5.0f, minDurationForVoice + 1.5f) // Establishing lingers
                    else if (isAction) maxOf(2.5f, minDurationForVoice)
                    else maxOf(4.0f, minDurationForVoice + 0.8f)
                }
            }

            val feedback = when {
                wordsPerSec > 3.2f -> "Rushed narration. Audio risk: words may clip."
                wordsPerSec < 0.8f && words > 0 -> "Long pause. Visual pacing feels leisurely."
                isAction && duration > 5.0f -> "Action scene lingers too long. Tighten cut for kinetic punch."
                else -> "Harmonious scene rhythm and speech breathing space."
            }

            ScenePacingMetric(
                sceneIndex = index,
                originalDuration = duration,
                recommendedDuration = (recommendedDuration * 10).roundToInt() / 10f,
                wordCount = words,
                wordsPerSecond = (wordsPerSec * 10).roundToInt() / 10f,
                kineticScore = kineticScore,
                pacingFeedback = feedback
            )
        }

        val totalOrig = scenes.sumOf { it.durationSeconds.toDouble() }.toFloat()
        val totalOpt = metrics.sumOf { it.recommendedDuration.toDouble() }.toFloat()
        val avgDuration = totalOrig / scenes.size

        val detectedCurrent = when {
            avgDuration < 3.0f -> PacingStyle.FAST
            avgDuration > 5.5f -> PacingStyle.SLOW
            else -> PacingStyle.NORMAL
        }

        val rec = "Pacing optimized for ${desiredStyle.label}. Total runtime adjusted from ${totalOrig}s to ${totalOpt}s to synchronize narration delivery with visual momentum."

        return PacingReport(
            currentPacingStyle = detectedCurrent,
            totalOriginalDuration = totalOrig,
            totalOptimizedDuration = totalOpt,
            averageSceneDuration = avgDuration,
            sceneMetrics = metrics,
            overallRecommendation = rec
        )
    }

    /**
     * Applies the optimized scene durations to the project scenes.
     */
    fun applyOptimizedPacing(scenes: List<TextToVideoScene>, report: PacingReport): List<TextToVideoScene> {
        return scenes.mapIndexed { index, scene ->
            val metric = report.sceneMetrics.getOrNull(index)
            if (metric != null) {
                scene.copy(durationSeconds = metric.recommendedDuration)
            } else {
                scene
            }
        }
    }
}
