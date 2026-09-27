package com.example.engine

import com.example.domain.model.CharacterContinuityState
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.TtvCharacter

/**
 * CharacterContinuityEngine:
 * Tracks scene-to-scene state transitions for characters (clothing, location, props, objects held, time of day, emotions).
 * Ensures that changes only occur when explicitly scripted.
 */
class CharacterContinuityEngine {

    /**
     * Builds continuity state snapshots across a sequence of scenes.
     */
    fun computeContinuityTimeline(
        scenes: List<TextToVideoScene>,
        characters: List<TtvCharacter>
    ): List<CharacterContinuityState> {
        val timeline = mutableListOf<CharacterContinuityState>()
        val primaryChar = characters.firstOrNull() ?: return emptyList()

        var currentClothing = primaryChar.clothes
        var currentEmotionalState = "Focused and determined"
        var currentProps = listOf("Smartphone", "Notepad")
        var currentObjectsHeld = listOf<String>()
        var currentTimeOfDay = "Day"

        scenes.forEachIndexed { index, scene ->
            // Check for explicit script changes
            val descLower = scene.visualDescription.lowercase()
            val narLower = scene.narrationText.lowercase()

            if (descLower.contains("jacket") || descLower.contains("hoodie") || descLower.contains("suit") || descLower.contains("shirt")) {
                // If explicitly described, update current clothing
                when {
                    descLower.contains("blue jacket") -> currentClothing = "Blue tailored jacket"
                    descLower.contains("black jacket") -> currentClothing = "Black modern jacket"
                    descLower.contains("white shirt") -> currentClothing = "Crisp white button-down shirt"
                    descLower.contains("suit") -> currentClothing = "Sharp dark charcoal suit"
                }
            }

            if (descLower.contains("night") || descLower.contains("dark") || descLower.contains("evening") || descLower.contains("midnight")) {
                currentTimeOfDay = "Night"
            } else if (descLower.contains("morning") || descLower.contains("dawn") || descLower.contains("sunrise")) {
                currentTimeOfDay = "Morning"
            } else if (descLower.contains("sunset") || descLower.contains("golden hour")) {
                currentTimeOfDay = "Golden Hour"
            }

            if (descLower.contains("typing") || descLower.contains("keyboard")) {
                currentObjectsHeld = listOf("Mechanical keyboard")
            } else if (descLower.contains("coffee")) {
                currentObjectsHeld = listOf("Coffee mug")
            } else if (descLower.contains("phone")) {
                currentObjectsHeld = listOf("Smartphone")
            } else {
                currentObjectsHeld = emptyList()
            }

            if (descLower.contains("triumph") || narLower.contains("won") || narLower.contains("success")) {
                currentEmotionalState = "Triumphant and relieved"
            } else if (descLower.contains("error") || narLower.contains("crisis") || narLower.contains("doubt")) {
                currentEmotionalState = "Tense and urgently concentrated"
            }

            val state = CharacterContinuityState(
                sceneIndex = index,
                characterId = primaryChar.id,
                characterName = primaryChar.name,
                clothing = currentClothing,
                location = scene.locationName.ifBlank { "Studio Workspace" },
                props = currentProps,
                position = if (index % 2 == 0) "Medium close framing, center" else "Waist-up dynamic three-quarters profile",
                timeOfDay = currentTimeOfDay,
                emotionalState = currentEmotionalState,
                injuriesOrChanges = "None",
                objectsHeld = currentObjectsHeld
            )
            timeline.add(state)
        }

        return timeline
    }

    /**
     * Enforces character continuity rules by appending strict state modifiers to scene prompts.
     */
    fun applyContinuityToScenePrompt(
        scenePrompt: String,
        state: CharacterContinuityState
    ): String {
        return buildString {
            append(scenePrompt)
            append("\n[STATE_CONTINUITY: Character ${state.characterName} wearing exact ${state.clothing}, ")
            append("in ${state.location} at ${state.timeOfDay}, emotion: ${state.emotionalState}")
            if (state.objectsHeld.isNotEmpty()) {
                append(", holding ${state.objectsHeld.joinToString(", ")}")
            }
            append("]")
        }
    }
}
