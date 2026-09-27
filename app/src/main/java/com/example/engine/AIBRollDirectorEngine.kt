package com.example.engine

import com.example.domain.model.BRollSuggestion
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.TextToVideoScene
import java.util.UUID

/**
 * AIBRollDirectorEngine:
 * Analyzes voiceover scripts and narration lines to identify opportunities for cinematic B-roll inserts
 * (e.g. cutaway details, environmental textures, data visualizers, atmospheric plates).
 */
class AIBRollDirectorEngine {

    /**
     * Scans scenes for narration triggers and suggests relevant B-roll insert clips.
     */
    fun analyzeAndSuggestBRoll(scenes: List<TextToVideoScene>): List<BRollSuggestion> {
        val suggestions = mutableListOf<BRollSuggestion>()

        scenes.forEachIndexed { index, scene ->
            val text = "${scene.narrationText} ${scene.visualDescription}".lowercase()

            when {
                text.contains("grow") || text.contains("rapid") || text.contains("scale") || text.contains("company") || text.contains("download") -> {
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "The company grew rapidly / scaling metrics",
                            title = "High-Rise Glass Office Exterior",
                            visualPrompt = "Cinematic low-angle establishing shot of a modern glass skyscraper reflecting moving clouds at dawn, 24mm lens",
                            shotType = "Establishing Cutaway",
                            durationSeconds = 2.5f
                        )
                    )
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "The company grew rapidly / metric surge",
                            title = "Analytics Dashboard & Growth Curve",
                            visualPrompt = "Extreme macro close-up of high-tech analytics dashboard graph exponentially curving upwards with glowing green data points, 85mm lens",
                            shotType = "Macro Insert",
                            durationSeconds = 2.0f
                        )
                    )
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "Collaborative momentum",
                            title = "Collaborative Tech Team Working",
                            visualPrompt = "Over-the-shoulder medium tracking shot of agile engineering team collaborating around glowing displays, natural daylight",
                            shotType = "Medium B-Roll",
                            durationSeconds = 3.0f
                        )
                    )
                }
                text.contains("code") || text.contains("build") || text.contains("develop") || text.contains("app") || text.contains("software") -> {
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "Late-night engineering focus",
                            title = "Laptop Coding Footage",
                            visualPrompt = "Close-up cinematic macro of fingers moving rhythmically over mechanical keycaps with soft amber bokeh in background, 50mm lens",
                            shotType = "Macro Detail",
                            durationSeconds = 3.5f,
                            suggestedSceneNumber = index + 1,
                            reason = "Supports narration about software development and engineering focus.",
                            startPositionSeconds = 0.5f,
                            endPositionSeconds = 4.0f,
                            narrationAlignment = "software development"
                        )
                    )
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "Architectural planning",
                            title = "Glass Whiteboard System Architecture",
                            visualPrompt = "Rack focus across glass whiteboard filled with neon marker flowcharts and wireframe diagrams",
                            shotType = "Rack Focus Cutaway",
                            durationSeconds = 3.0f,
                            suggestedSceneNumber = index + 1,
                            reason = "Visually illustrates system planning and architectural diagrams.",
                            startPositionSeconds = 1.0f,
                            endPositionSeconds = 4.0f,
                            narrationAlignment = "system architecture"
                        )
                    )
                }
                text.contains("world") || text.contains("city") || text.contains("global") || text.contains("future") -> {
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "Global reach & expansive vision",
                            title = "Panoramic Metropolis Skyline",
                            visualPrompt = "Sweeping golden hour aerial drone shot over bustling modern city with light trails on arterial highways, 24mm lens",
                            shotType = "Drone Vista",
                            durationSeconds = 3.0f
                        )
                    )
                }
                text.contains("struggle") || text.contains("doubt") || text.contains("crisis") || text.contains("error") -> {
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "Tension and late-night exhaustion",
                            title = "Empty Coffee Cup & Digital Clock",
                            visualPrompt = "Moody still-life of half-empty ceramic coffee cup next to glowing red LED clock displaying 3:42 AM, deep shadows, 50mm lens",
                            shotType = "Atmospheric Still Life",
                            durationSeconds = 2.0f
                        )
                    )
                }
                else -> {
                    // Generic aesthetic cutaway
                    suggestions.add(
                        BRollSuggestion(
                            id = UUID.randomUUID().toString(),
                            sceneIndex = index,
                            narrationTrigger = "Atmospheric pacing",
                            title = "Subtle Ambient Environmental Drift",
                            visualPrompt = "Cinematic slow motion cutaway of warm sunlight drifting through window blinds, dust particles glowing in air, 50mm lens",
                            shotType = "Atmospheric Cutaway",
                            durationSeconds = 2.0f
                        )
                    )
                }
            }
        }

        return suggestions.distinctBy { it.title }
    }

    fun convertSuggestionToScene(suggestion: BRollSuggestion, sceneNumber: Int): TextToVideoScene {
        return TextToVideoScene(
            sceneNumber = sceneNumber,
            durationSeconds = suggestion.durationSeconds,
            title = suggestion.title,
            visualDescription = suggestion.visualPrompt,
            narrationText = "",
            cameraDirection = CameraDirectionType.TRACKING_SHOT,
            cameraShotType = suggestion.shotType,
            styleName = "Cinematic B-Roll Insert"
        )
    }

    fun replaceSceneWithBRoll(originalScene: TextToVideoScene, suggestion: BRollSuggestion): TextToVideoScene {
        return originalScene.copy(
            title = suggestion.title,
            visualDescription = suggestion.visualPrompt,
            cameraShotType = suggestion.shotType,
            durationSeconds = suggestion.durationSeconds,
            isVisualReady = false,
            generatedMediaUri = ""
        )
    }
}
