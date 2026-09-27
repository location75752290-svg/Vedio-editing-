package com.example.engine

import android.content.Context
import com.example.domain.model.TtvCharacter
import java.util.UUID

/**
 * CharacterReferenceManager:
 * Manages character assets, visual reference locking, and multi-scene character identity persistence.
 * Guarantees that locked characters inject immutable prompt tokens across all scenes.
 */
class CharacterReferenceManager(private val context: Context? = null) {

    /**
     * Builds an authoritative character prompt token for scene visual generators.
     */
    fun buildLockedCharacterToken(character: TtvCharacter): String {
        return buildString {
            append("CHARACTER_LOCK: [Name: ${character.name}; ")
            append("Age: ${character.age}; ")
            append("Gender: ${character.gender}; ")
            append("Facial/Appearance: ${character.appearance}; ")
            append("Hair: ${character.hair}; ")
            append("Body/Frame: ${character.bodyDescription}; ")
            append("Signature Attire: ${character.clothes}; ")
            append("Skin Tone: ${character.skinTone}; ")
            if (character.characterPrompt.isNotBlank()) {
                append("Custom Anchor: ${character.characterPrompt}; ")
            }
            append("Consistency Rule: Strict facial and wardrobe geometry match, zero hallucinated alterations]")
        }
    }

    /**
     * Injects locked characters into a raw scene visual prompt.
     */
    fun injectCharactersIntoPrompt(
        scenePrompt: String,
        characters: List<TtvCharacter>,
        sceneCharacterName: String = ""
    ): String {
        val targetChars = if (sceneCharacterName.isNotBlank()) {
            characters.filter { it.name.equals(sceneCharacterName, ignoreCase = true) || it.isLocked }
        } else {
            characters.filter { it.isLocked }
        }

        if (targetChars.isEmpty()) return scenePrompt

        val charTokens = targetChars.joinToString("\n") { buildLockedCharacterToken(it) }
        return "$scenePrompt\n\n$charTokens"
    }

    /**
     * Creates a new character profile with default cinematic attributes.
     */
    fun createNewCharacter(name: String = "Protagonist"): TtvCharacter {
        return TtvCharacter(
            id = UUID.randomUUID().toString(),
            name = name,
            age = "Mid 20s",
            gender = "Male",
            appearance = "Expressive eyes, sharp jawline, cinematic presence",
            clothes = "Matte black tech hoodie, dark denim trousers",
            hair = "Short textured dark fade haircut",
            skinTone = "Tan complexion",
            personality = "Passionate and focused innovator",
            bodyDescription = "Athletic proportional build",
            characterPrompt = "consistent facial structure, photorealistic skin textures, high fidelity portrait",
            isLocked = true
        )
    }

    /**
     * Toggles lock state for a character.
     */
    fun toggleLock(character: TtvCharacter): TtvCharacter {
        return character.copy(isLocked = !character.isLocked)
    }

    /**
     * Updates character reference image URI (from user upload or generation).
     */
    fun setReferenceImage(character: TtvCharacter, imageUri: String): TtvCharacter {
        val updatedAssets = (character.referenceAssets + imageUri).distinct()
        return character.copy(
            referenceImageUri = imageUri,
            referenceAssets = updatedAssets
        )
    }
}
