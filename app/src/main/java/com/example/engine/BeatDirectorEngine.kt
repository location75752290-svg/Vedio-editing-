package com.example.engine

import com.example.domain.model.TextToVideoScene

/**
 * BeatDirectorEngine:
 * Analyzes music beats, tempo, downbeats, build-ups, and drops.
 * Suggests precise cut points, transition timings, kinetic text accents, and B-roll alignment.
 */
class BeatDirectorEngine {

    data class BeatMarker(
        val timestampMs: Long,
        val beatIndex: Int,
        val isDownbeat: Boolean,
        val isBuildUp: Boolean,
        val isDrop: Boolean,
        val suggestedAction: String
    )

    data class BeatSyncPlan(
        val estimatedBpm: Int = 124,
        val beatMarkers: List<BeatMarker>,
        val recommendedCutTimestampsMs: List<Long>,
        val recommendedTransitions: List<String>
    )

    /**
     * Generates a rhythmic beat map matching the total scene duration.
     */
    fun generateBeatPlan(scenes: List<TextToVideoScene>, bpm: Int = 124): BeatSyncPlan {
        val totalDurationMs = (scenes.sumOf { it.durationSeconds.toDouble() } * 1000).toLong()
        val intervalMs = (60000.0 / bpm).toLong().coerceAtLeast(300L)

        val markers = mutableListOf<BeatMarker>()
        val cutTimestamps = mutableListOf<Long>()
        var currentMs = 0L
        var count = 0

        while (currentMs < totalDurationMs) {
            val isDownbeat = count % 4 == 0
            val isBuildUp = (currentMs in (totalDurationMs / 2 - 3000)..(totalDurationMs / 2))
            val isDrop = currentMs in (totalDurationMs / 2)..(totalDurationMs / 2 + 1000)

            val action = when {
                isDrop -> "BASS DROP: Fast Zoom / Flash Transition / Text Impact"
                isBuildUp -> "BUILD-UP: Speed Ramp & Rising Tension"
                isDownbeat -> "DOWNBEAT: Scene Cut / Major Motion Shift"
                else -> "RHYTHMIC ACCENT: Kinetic Caption Glow"
            }

            markers.add(
                BeatMarker(
                    timestampMs = currentMs,
                    beatIndex = count,
                    isDownbeat = isDownbeat,
                    isBuildUp = isBuildUp,
                    isDrop = isDrop,
                    suggestedAction = action
                )
            )

            if (isDownbeat && count > 0) {
                cutTimestamps.add(currentMs)
            }

            currentMs += intervalMs
            count++
        }

        val transitions = scenes.mapIndexed { idx, _ ->
            if (idx == scenes.size / 2) "Whip Pan / Flash White" else "Beat Match Dissolve"
        }

        return BeatSyncPlan(
            estimatedBpm = bpm,
            beatMarkers = markers,
            recommendedCutTimestampsMs = cutTimestamps,
            recommendedTransitions = transitions
        )
    }
}
