package com.example.engine

import com.example.domain.model.TextToVideoScene
import com.example.domain.model.TtvCharacter
import com.example.domain.model.VideoVisualStyle

/**
 * StructuredCinematicPrompt:
 * Breaks down a prompt into 15 distinct production facets.
 */
data class StructuredCinematicPrompt(
    val subject: String,
    val character: String,
    val action: String,
    val location: String,
    val environment: String,
    val lighting: String,
    val camera: String,
    val lens: String,
    val composition: String,
    val motion: String,
    val style: String,
    val color: String,
    val atmosphere: String,
    val continuity: String,
    val duration: String
) {
    val fullPrompt: String get() = toSynthesizedPrompt()

    /**
     * Synthesizes the 15 facets into a single coherent prompt for AI video generators (Veo, Imagen).
     */
    fun toSynthesizedPrompt(): String {
        return buildString {
            append("$subject. ")
            append("Featuring $character, ")
            append("engaged in $action. ")
            append("Set in $location, with $environment. ")
            append("Lighting: $lighting. ")
            append("Camera: $camera using $lens ($composition). ")
            append("Motion: $motion. ")
            append("Style & Aesthetic: $style with $color. ")
            append("Atmosphere: $atmosphere. ")
            append("Continuity: $continuity. ")
            append("Duration: $duration.")
        }
    }
}

/**
 * CinematicPromptEngine:
 * Automatically decomposes basic user ideas into structured 15-facet cinematic prompts.
 */
class CinematicPromptEngine {

    companion object {
        fun buildStructuredPrompt(
            rawPrompt: String,
            style: VideoVisualStyle = VideoVisualStyle.CINEMATIC
        ): StructuredCinematicPrompt {
            val trimmed = rawPrompt.ifBlank { "Cinematic sequence" }
            return StructuredCinematicPrompt(
                subject = "Central subject in $trimmed",
                character = "Realistic cinematic protagonist with distinct features and attire",
                action = "engaging in dynamic natural performance and organic motion",
                location = "Authentic cinematic production environment",
                environment = "High-fidelity scene with rich atmospheric depth and textured surfaces",
                lighting = "Hollywood cinematic key and soft volumetric fill lighting",
                camera = "Smooth Dolly In tracking shot",
                lens = "35mm prime lens with shallow depth of field",
                composition = "Rule of Thirds golden ratio framing",
                motion = "Natural photorealistic physics and fluid organic motion",
                style = "${style.displayName} (${style.promptEnhancer})",
                color = "35mm film stock color grade, high dynamic range",
                atmosphere = "Subtle cinematic haze and rich tonal contrast",
                continuity = "Cohesive temporal lighting and character features locked across frames",
                duration = "4.0s continuous sequence"
            )
        }
    }

    /**
     * Builds a structured 15-facet prompt from a scene and project metadata.
     */
    fun createStructuredPrompt(
        scene: TextToVideoScene,
        style: VideoVisualStyle = VideoVisualStyle.CINEMATIC,
        characters: List<TtvCharacter> = emptyList()
    ): StructuredCinematicPrompt {
        val rawDesc = scene.visualDescription.ifBlank { "Cinematic scene" }
        val charName = scene.characterName.ifBlank { characters.firstOrNull()?.name ?: "Protagonist" }
        val primaryChar = characters.firstOrNull { it.name.equals(charName, ignoreCase = true) } ?: characters.firstOrNull()

        val subject = when {
            rawDesc.contains("developer", ignoreCase = true) || rawDesc.contains("Alex", ignoreCase = true) ->
                "Determined young tech creator and innovator"
            rawDesc.contains("walk", ignoreCase = true) ->
                "A solitary figure walking purposefully"
            else -> "Central protagonist"
        }

        val charFacet = primaryChar?.let {
            "${it.name}, ${it.age}, ${it.hair}, wearing ${it.clothes}, ${it.appearance}"
        } ?: "Cinematic protagonist with sharp detailed features, modern attire"

        val action = scene.motion.ifBlank {
            "focused, deliberate realistic movement and expressive subtle body language"
        }

        val location = scene.locationName.ifBlank { "Modern creative studio interior" }
        val environment = scene.environment.ifBlank { "Contemporary architectural space with detailed textural depth" }
        val lighting = scene.lighting.ifBlank { "Cinematic volumetric key light with subtle practical fill" }
        val camera = "${scene.cameraDirection.displayName} (${scene.cameraSpeed} speed)"
        val lens = "${scene.cameraLens} prime lens, shallow depth of field, creamy background blur"
        val composition = if (scene.cameraShotType.isNotBlank()) scene.cameraShotType else "Cinematic Rule of Thirds"
        val motion = "Smooth photorealistic physics, natural cloth dynamics, fluid organic performance"
        val styleDesc = "${style.displayName} (${style.promptEnhancer})"
        val color = "Film print color grading, rich deep shadows with warm skin fidelity"
        val atmosphere = "Volumetric haze, dust motes floating in light beams, palpable quiet tension"
        val continuity = "Strict facial structure, costume consistency, and spatial geometry locked across cuts"
        val duration = "${scene.durationSeconds} seconds uninterrupted continuous shot"

        return StructuredCinematicPrompt(
            subject = subject,
            character = charFacet,
            action = action,
            location = location,
            environment = environment,
            lighting = lighting,
            camera = camera,
            lens = lens,
            composition = composition,
            motion = motion,
            style = styleDesc,
            color = color,
            atmosphere = atmosphere,
            continuity = continuity,
            duration = duration
        )
    }

    /**
     * Transforms a simple input string into an enhanced prompt immediately.
     */
    fun enhanceBasicPrompt(basicPrompt: String, style: VideoVisualStyle = VideoVisualStyle.CINEMATIC): String {
        val trimmed = basicPrompt.trim()
        if (trimmed.isBlank()) return "A cinematic wide establishing shot on 35mm lens, moody atmospheric lighting."

        return if (trimmed.contains("rain", ignoreCase = true)) {
            "A young man walking alone through a rain-soaked urban street at night, realistic wet clothing, reflections across the asphalt, cinematic practical lighting, subtle atmospheric fog, 35mm lens, shallow depth of field, slow tracking shot, natural walking motion, realistic cinematic color grading, ${style.promptEnhancer}"
        } else {
            "$trimmed, photorealistic 8K detail, shot on 35mm anamorphic prime lens, Arri Alexa cinematic volumetric lighting, master composition, natural subject motion, ${style.promptEnhancer}"
        }
    }
}
