package com.example.engine

import com.example.domain.model.TextToVideoScene
import java.util.Locale
import java.util.UUID

/**
 * AISoundDesignEngine:
 * Analyzes visual scripts and narration context per scene to synthesize
 * a layered Hollywood Foley / Sound Design map (Whoosh, Impact, Footsteps,
 * Environment, Rain, Wind, City, Keyboard, Door, Vehicle, Crowd, Nature).
 * Suggested SFX are placed on the audio track only with user approval.
 */
object AISoundDesignEngine {

    enum class SfxCategory(val displayName: String) {
        TRANSITION("Whoosh & Riser"),
        IMPACT("Sub Bass Impact"),
        FOOTSTEPS("Foley Footsteps"),
        ENVIRONMENT("Atmospheric Bed"),
        WEATHER("Weather / Rain / Wind"),
        URBAN("City / Traffic Ambience"),
        TECHNOLOGY("Mechanical Keyboard / Tech UI"),
        INTERIOR("Door / Room Tone"),
        VEHICLE("Engine / Passing Car"),
        CROWD("Crowd Murmur / Applause"),
        NATURE("Forest / Birds / Waves")
    }

    data class SfxRecommendation(
        val id: String = UUID.randomUUID().toString(),
        val sceneIndex: Int,
        val category: SfxCategory,
        val sfxName: String,
        val cueTimestampSeconds: Float,
        val durationSeconds: Float,
        val volumePercent: Int = 80,
        val description: String,
        val isApproved: Boolean = false
    )

    data class SceneSoundscape(
        val sceneIndex: Int,
        val sceneTitle: String,
        val primaryBedAmbience: String,
        val sfxList: List<SfxRecommendation>
    )

    /**
     * Inspects a scene and recommends appropriate Foley, risers, and environmental beds.
     */
    fun analyzeSceneAudio(scene: TextToVideoScene, index: Int, startTimeSeconds: Float): SceneSoundscape {
        val text = (scene.visualDescription + " " + scene.narrationText + " " + scene.sfxSuggestion).lowercase(Locale.ROOT)
        val sfx = mutableListOf<SfxRecommendation>()

        // 1. Transition sound at start of scene
        if (index > 0) {
            sfx.add(
                SfxRecommendation(
                    sceneIndex = index,
                    category = SfxCategory.TRANSITION,
                    sfxName = "Cinematic Whoosh Transition",
                    cueTimestampSeconds = startTimeSeconds,
                    durationSeconds = 1.2f,
                    volumePercent = 65,
                    description = "Soft whoosh smoothing cut into Scene ${index + 1}"
                )
            )
        }

        // 2. Specific situational Foley cues
        when {
            text.contains("rain") || text.contains("storm") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.WEATHER,
                        sfxName = "Gentle Rain on Pavement",
                        cueTimestampSeconds = startTimeSeconds + 0.2f,
                        durationSeconds = scene.durationSeconds,
                        volumePercent = 50,
                        description = "Atmospheric rain texture bed"
                    )
                )
            }
            text.contains("city") || text.contains("street") || text.contains("traffic") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.URBAN,
                        sfxName = "Distant Metropolitan Traffic",
                        cueTimestampSeconds = startTimeSeconds,
                        durationSeconds = scene.durationSeconds,
                        volumePercent = 40,
                        description = "City street texture with distant vehicle hum"
                    )
                )
            }
            text.contains("code") || text.contains("keyboard") || text.contains("typing") || text.contains("computer") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.TECHNOLOGY,
                        sfxName = "Mechanical Keyboard Typing",
                        cueTimestampSeconds = startTimeSeconds + 0.5f,
                        durationSeconds = 2.5f,
                        volumePercent = 70,
                        description = "Crisp mechanical switches typing cadence"
                    )
                )
            }
            text.contains("door") || text.contains("enter") || text.contains("walk in") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.INTERIOR,
                        sfxName = "Heavy Wooden Door Latch & Creak",
                        cueTimestampSeconds = startTimeSeconds + 0.8f,
                        durationSeconds = 1.5f,
                        volumePercent = 75,
                        description = "Interior acoustic door open and soft latch"
                    )
                )
            }
            text.contains("walk") || text.contains("step") || text.contains("run") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.FOOTSTEPS,
                        sfxName = "Hardwood Floor Footsteps",
                        cueTimestampSeconds = startTimeSeconds + 0.3f,
                        durationSeconds = 2.0f,
                        volumePercent = 60,
                        description = "Natural rhythmic footsteps"
                    )
                )
            }
            text.contains("car") || text.contains("drive") || text.contains("engine") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.VEHICLE,
                        sfxName = "Low Engine Hum Acceleration",
                        cueTimestampSeconds = startTimeSeconds,
                        durationSeconds = scene.durationSeconds,
                        volumePercent = 60,
                        description = "Smooth vehicle engine acoustic"
                    )
                )
            }
            text.contains("forest") || text.contains("nature") || text.contains("tree") || text.contains("wind") -> {
                sfx.add(
                    SfxRecommendation(
                        sceneIndex = index,
                        category = SfxCategory.NATURE,
                        sfxName = "Forest Canopy Wind & Soft Birds",
                        cueTimestampSeconds = startTimeSeconds,
                        durationSeconds = scene.durationSeconds,
                        volumePercent = 45,
                        description = "Tranquil outdoor organic ambience"
                    )
                )
            }
        }

        // 3. Impact climax cue if dramatic
        if (text.contains("shock") || text.contains("sudden") || text.contains("boom") || text.contains("climax")) {
            sfx.add(
                SfxRecommendation(
                    sceneIndex = index,
                    category = SfxCategory.IMPACT,
                    sfxName = "Cinematic Cinematic Sub-Bass Impact",
                    cueTimestampSeconds = startTimeSeconds + 1.0f,
                    durationSeconds = 2.5f,
                    volumePercent = 85,
                    description = "Low-end resonant dramatic boom"
                )
            )
        }

        val primaryAmbience = when {
            text.contains("studio") -> "Treated Acoustic Studio Tone"
            text.contains("city") -> "Urban Street Stereo Bed"
            text.contains("rain") -> "Hydrophobic Rain Ambient Bed"
            text.contains("nature") -> "Gentle Natural Air Movement"
            else -> "Subtle Room Presence Tone (-32dB)"
        }

        return SceneSoundscape(
            sceneIndex = index,
            sceneTitle = scene.title,
            primaryBedAmbience = primaryAmbience,
            sfxList = sfx
        )
    }

    /**
     * Synthesizes full soundscape across all project scenes.
     */
    fun generateProjectSoundscape(scenes: List<TextToVideoScene>): List<SceneSoundscape> {
        var currentTime = 0f
        return scenes.mapIndexed { index, scene ->
            val soundscape = analyzeSceneAudio(scene, index, currentTime)
            currentTime += scene.durationSeconds
            soundscape
        }
    }
}
