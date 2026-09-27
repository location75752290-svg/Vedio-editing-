package com.example.engine

import android.content.Context
import com.example.domain.model.TtvCharacter
import java.util.UUID

/**
 * CharacterConsistencyEngine:
 * Manages character profiles and injects persistent visual anchors, clothing, hair,
 * and aesthetic tokens across multi-scene video generation prompts.
 */
class CharacterConsistencyEngine(private val context: Context) {

    /**
     * Builds a standardized character visual prompt token to append to scene image/video prompts
     */
    fun buildCharacterVisualPromptToken(character: TtvCharacter): String {
        return buildString {
            append("featuring character named ${character.name}, ")
            append("${character.age}, ${character.gender}, ")
            append("${character.skinTone}, ${character.hair}, ")
            append("wearing ${character.clothes}, ")
            append("${character.appearance}, ")
            append("consistent character visual identity throughout scenes")
        }
    }

    /**
     * Enriches a raw scene prompt with all active characters in the scene
     */
    fun enrichScenePromptWithCharacters(
        rawScenePrompt: String,
        characters: List<TtvCharacter>
    ): String {
        if (characters.isEmpty()) return rawScenePrompt

        val charTokens = characters.joinToString("; ") { buildCharacterVisualPromptToken(it) }
        return "$rawScenePrompt | [Character Consistency: $charTokens]"
    }

    /**
     * Creates default starter character templates
     */
    fun createDefaultCharacters(): List<TtvCharacter> {
        return listOf(
            TtvCharacter(
                name = "Alex",
                age = "Mid 20s",
                gender = "Male",
                appearance = "Athletic build, determined focused gaze, smart modern tech look",
                clothes = "Dark matte tech hoodie, slim charcoal trousers",
                hair = "Short textured dark brown fade haircut",
                skinTone = "Warm tan skin tone",
                personality = "Brilliant ambitious app developer and founder",
                voiceProfileId = "voice_en_m_cinematic"
            ),
            TtvCharacter(
                name = "Elena",
                age = "Late 20s",
                gender = "Female",
                appearance = "Confident cinematic presence, expressive eyes, modern professional",
                clothes = "Tailored emerald green blazer with gold accents",
                hair = "Shoulder-length wavy auburn hair",
                skinTone = "Fair radiant complexion",
                personality = "Visionary tech lead and creative storyteller",
                voiceProfileId = "voice_en_f_storyteller"
            )
        )
    }
}
