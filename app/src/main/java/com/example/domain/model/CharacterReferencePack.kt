package com.example.domain.model

import java.util.UUID

/**
 * CharacterReferencePack:
 * Encapsulates complete character continuity data for AI Video Generation 3.0.
 * Respects provider capability: if the provider accepts image reference embeddings,
 * the reference is conditioned directly; otherwise, textual consistency prompting is used.
 */
data class CharacterReferencePack(
    val id: String = UUID.randomUUID().toString(),
    val characterName: String,
    val referenceImageUri: String = "",
    val faceDescription: String = "Symmetrical facial features, distinctive jawline, expressive eyes",
    val hair: String = "Short dark brown hair, textured style",
    val clothing: String = "Charcoal minimalist jacket over dark crewneck t-shirt",
    val body: String = "Athletic build, medium height",
    val age: String = "Late 20s",
    val style: String = "Photorealistic cinematic, natural skin pores, 8k portrait clarity",
    val voiceId: String = "en-US-Studio-Cinematic",
    val characterPrompt: String = "",
    val negativeConstraints: String = "inconsistent facial structure, wrong clothing, extra limbs, anime style, deformed hands",
    val isReferenceImageConditioningSupported: Boolean = false,
    val isLocked: Boolean = true
) {
    /**
     * Generates textual prompt conditioning tag to ensure visual consistency
     * across scenes when image-to-image conditioning is not natively supported by the provider.
     */
    fun toConsistencyPrompt(): String {
        return "Character: $characterName, $age, $body, $hair, wearing $clothing. Facial features: $faceDescription. Style: $style."
    }

    /**
     * Returns whether native image conditioning can be honestly reported.
     */
    fun getConditioningLabel(): String {
        return if (referenceImageUri.isNotBlank() && isReferenceImageConditioningSupported) {
            "Native Image-Referenced Conditioning"
        } else {
            "Textual Consistency Prompting (Fallback)"
        }
    }
}
