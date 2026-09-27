package com.example.engine

import android.content.Context
import com.example.domain.model.*
import java.util.UUID

/**
 * AIDirectorPlanningEngine:
 * Core intelligent planning engine for AI Director Studio 6.0.
 * Synthesizes a DirectorBrief into a full-scale cinematic production plan.
 */
class AIDirectorPlanningEngine(private val context: Context? = null) {

    private val shotPlanner = CinematicShotPlanner()
    private val pacingEngine = EmotionalPacingEngine()

    /**
     * Generates a complete director storyboard plan based on a brief.
     */
    fun planProject(brief: DirectorBrief, characters: List<CharacterProfile>): DirectorStoryboardPlan {
        val sceneCount = when {
            brief.targetDurationSeconds <= 15 -> 4
            brief.targetDurationSeconds <= 30 -> 6
            brief.targetDurationSeconds <= 60 -> 8
            else -> 10
        }

        val hook = "Hook: In a world driven by rapid technological change, one visionary dares to redefine creation."
        val logline = "A fast-paced journey exploring the limits of ambition, creative mastery, and breakthrough technology."
        val actStructure = "Act 1: The Inciting Spark & Vision -> Act 2: The Crucible & Escalation -> Act 3: The Breakthrough & Triumphant Horizon"

        val scenes = generateInitialScenes(brief, sceneCount, characters)
        val shotPlans = scenes.mapIndexed { idx, sc -> shotPlanner.planShotForScene(sc, idx, scenes.size) }
        val emotionalBeats = pacingEngine.calculateBeats(scenes)

        val musicCue = when (brief.genre) {
            "Sci-Fi / Thriller" -> "Hybrid Synth-Orchestral with driving 128 BPM pulse and sub-bass impact"
            "Action / Sports" -> "High-octane electronic trailer beat with heavy rhythmic brass"
            "Cinematic Drama" -> "Deep emotive cello and soaring cinematic strings"
            "Documentary" -> "Ambient acoustic guitar with warm analog synthesizer pad"
            else -> "Modern cinematic beat with lush atmospheric texture"
        }

        val sfxCue = "Subtle cinematic risers, whoosh transitions, low-end boom hits, high-tech interface clicks"

        return DirectorStoryboardPlan(
            brief = brief,
            logline = logline,
            storyArc = "Three-Act Dramatic Progression with high-retention hook",
            hook = hook,
            actStructure = actStructure,
            sceneList = scenes,
            shotPlans = shotPlans,
            emotionalBeats = emotionalBeats,
            characters = characters,
            estimatedDurationSeconds = scenes.sumOf { it.durationSeconds.toDouble() }.toFloat(),
            musicCue = musicCue,
            sfxCue = sfxCue,
            dialogueLines = scenes.map { it.dialogue }.filter { it.isNotBlank() },
            narrationLines = scenes.map { it.narrationText }
        )
    }

    private fun generateInitialScenes(
        brief: DirectorBrief,
        count: Int,
        characters: List<CharacterProfile>
    ): List<TextToVideoScene> {
        val protagonist = characters.firstOrNull()?.name ?: "Protagonist"
        val sceneList = mutableListOf<TextToVideoScene>()

        for (i in 0 until count) {
            val sceneNum = i + 1
            val isFirst = i == 0
            val isLast = i == count - 1
            val isMid = i == count / 2

            val durationSec = (brief.targetDurationSeconds.toFloat() / count).coerceIn(3.0f, 7.0f)

            val (title, purpose, narration, dialogue, visualDesc, cameraDir, shotType) = when {
                isFirst -> {
                    Tuple7(
                        "The Inciting Spark",
                        "Immediate high-retention visual hook and world establishment",
                        "Every revolution begins with a single, undeniable spark of vision.",
                        "\"We're not just watching the future—we're creating it.\"",
                        "Cinematic wide establishing shot of a rain-slicked futuristic skyline at twilight, glowing neon reflections, slow camera push-in.",
                        CameraDirectionType.DOLLY_IN,
                        CinematicShotType.WIDE
                    )
                }
                isMid -> {
                    Tuple7(
                        "The Crucible of Innovation",
                        "Escalating action, intense creative focus, overcoming obstacles",
                        "Pushing through every obstacle to bring the impossible into focus.",
                        "\"Execution is everything.\"",
                        "Close-up of $protagonist in deep focus before luminous holographic interface screens, dynamic ambient lighting, high contrast.",
                        CameraDirectionType.CLOSE_UP,
                        CinematicShotType.CLOSE_UP
                    )
                }
                isLast -> {
                    Tuple7(
                        "The Breakthrough Horizon",
                        "Climactic resolution and commanding call to action",
                        "This is your canvas. Direct your next masterpiece today.",
                        "\"Create without boundaries.\"",
                        "Heroic low-angle shot of $protagonist standing atop a soaring modern rooftop overlooking an illuminated metropolis at sunrise, lens flare.",
                        CameraDirectionType.LOW_ANGLE,
                        CinematicShotType.LOW_ANGLE
                    )
                }
                else -> {
                    Tuple7(
                        "Scene $sceneNum: Escalation & Momentum",
                        "Progressing narrative momentum and visual rhythm",
                        "Layer by layer, the vision transforms into breathtaking reality.",
                        "",
                        "Medium tracking shot following $protagonist moving purposefully through a state-of-the-art creative studio, warm ambient lights.",
                        CameraDirectionType.TRACKING_SHOT,
                        CinematicShotType.MEDIUM
                    )
                }
            }

            sceneList.add(
                TextToVideoScene(
                    id = UUID.randomUUID().toString(),
                    sceneNumber = sceneNum,
                    durationSeconds = durationSec,
                    title = title,
                    visualDescription = visualDesc,
                    narrationText = narration,
                    dialogue = dialogue,
                    cameraDirection = cameraDir,
                    cameraShotType = shotType.displayName,
                    cameraLens = shotType.recommendedLens,
                    lighting = "Cinematic volumetric lighting with rich ambient shadows and golden rim light",
                    environment = "State-of-the-art cyberpunk tech lab and rooftop overlook",
                    characterInfo = "$protagonist in signature wardrobe",
                    characterName = protagonist,
                    styleName = brief.visualStyle.displayName,
                    musicMood = brief.mood,
                    sfxSuggestion = "Cinematic impact hit and gentle futuristic hum",
                    transitionSuggestion = if (isLast) "Fade to Black" else "Match Cut / Whip Pan",
                    transitionType = if (isLast) "Fade to Black" else "Cross Dissolve",
                    colorGrade = "Teal & Orange Hollywood Kodak 2383",
                    lensChoice = shotType.recommendedLens,
                    mediaSourceType = MediaSourceType.AI_IMAGE_MOTION,
                    mediaLabel = "AI Image + Motion Video",
                    providerInfo = "VisionCut 2.5D Motion Engine"
                )
            )
        }

        return sceneList
    }

    /**
     * Regenerates a single scene with fresh prompts and variations.
     */
    fun regenerateScene(scene: TextToVideoScene, brief: DirectorBrief): TextToVideoScene {
        return scene.copy(
            id = UUID.randomUUID().toString(),
            visualDescription = "${scene.visualDescription} (Alternate high-fidelity cinematic angle, enhanced depth, golden hour volumetric lighting)",
            isVisualReady = false,
            isVoiceReady = false,
            generatedMediaUri = "",
            previousMediaUri = scene.generatedMediaUri
        )
    }

    /**
     * Rewrites scene script and narration.
     */
    fun rewriteSceneScript(scene: TextToVideoScene, tone: String = "High Energy"): TextToVideoScene {
        val updatedNarration = when (tone) {
            "High Energy" -> "Feel the rush of total creative freedom. Every second counts."
            "Deeply Emotional" -> "In the quiet moments before the storm, the true vision emerges."
            "Minimal Punchy" -> "Precision. Power. Perfection."
            else -> scene.narrationText
        }
        return scene.copy(narrationText = updatedNarration)
    }

    /**
     * Shortens scene duration and condenses narration.
     */
    fun shortenScene(scene: TextToVideoScene): TextToVideoScene {
        val newDuration = (scene.durationSeconds - 1.5f).coerceAtLeast(2.5f)
        val condensedWords = scene.narrationText.split(" ").take(10).joinToString(" ")
        return scene.copy(durationSeconds = newDuration, narrationText = condensedWords)
    }

    /**
     * Expands scene duration for deeper visual immersion.
     */
    fun expandScene(scene: TextToVideoScene): TextToVideoScene {
        val newDuration = (scene.durationSeconds + 2.0f).coerceAtMost(10.0f)
        return scene.copy(durationSeconds = newDuration)
    }

    /**
     * Changes camera lens / angle on a scene.
     */
    fun changeCamera(scene: TextToVideoScene, shotType: CinematicShotType): TextToVideoScene {
        return scene.copy(
            cameraShotType = shotType.displayName,
            cameraLens = shotType.recommendedLens,
            lensChoice = shotType.recommendedLens
        )
    }

    /**
     * Changes visual style and color grading of a scene.
     */
    fun changeVisualStyle(scene: TextToVideoScene, style: VideoVisualStyle): TextToVideoScene {
        return scene.copy(
            styleName = style.displayName,
            colorGrade = when (style) {
                VideoVisualStyle.CYBERPUNK -> "Neon Cyan & Magenta High-Contrast"
                VideoVisualStyle.ANIME -> "Vibrant Sky Radiant Shinkai"
                VideoVisualStyle.DOCUMENTARY -> "Kodak Natural Archival"
                VideoVisualStyle.LUXURY -> "Obsidian & Champagne Gold"
                else -> "Teal & Orange Hollywood Kodak 2383"
            }
        )
    }

    /**
     * Generates 3 smart alternatives for a given scene.
     */
    fun generateSceneAlternatives(scene: TextToVideoScene): List<SceneAlternative> {
        return listOf(
            SceneAlternative(
                sceneId = scene.id,
                sceneNumber = scene.sceneNumber,
                label = "Alternative A: Cinematic Dramatic Push-In",
                visualPrompt = "${scene.visualDescription}, slow 50mm push-in, rich anamorphic bokeh",
                shotType = CinematicShotType.PUSH_IN,
                lensChoice = "50mm f/1.8",
                lighting = "Moody volumetric chiaroscuro with soft rim highlight",
                pacingAdjustment = "Slow & deliberate"
            ),
            SceneAlternative(
                sceneId = scene.id,
                sceneNumber = scene.sceneNumber,
                label = "Alternative B: Dynamic Action Tracking",
                visualPrompt = "${scene.visualDescription}, fast kinetic tracking shot, 35mm wide lens, intense motion",
                shotType = CinematicShotType.TRACKING,
                lensChoice = "35mm f/2.8",
                lighting = "High-energy strobe accents and vibrant saturated reflections",
                pacingAdjustment = "Fast & rhythmic"
            ),
            SceneAlternative(
                sceneId = scene.id,
                sceneNumber = scene.sceneNumber,
                label = "Alternative C: Intimate Macro Detail",
                visualPrompt = "${scene.visualDescription}, extreme close-up on focal details, 85mm portrait compression",
                shotType = CinematicShotType.CLOSE_UP,
                lensChoice = "85mm f/1.4",
                lighting = "Soft wrap-around diffused studio lighting",
                pacingAdjustment = "Contemplative hold"
            )
        )
    }

    private data class Tuple7<A, B, C, D, E, F, G>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
        val sixth: F,
        val seventh: G
    )
}
