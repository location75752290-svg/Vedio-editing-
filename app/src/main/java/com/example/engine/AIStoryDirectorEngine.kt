package com.example.engine

import android.content.Context
import com.example.domain.model.*
import java.util.UUID

/**
 * AIStoryDirectorEngine:
 * Automatically develops a complete cinematic story plan from a simple concept
 * BEFORE video/storyboard generation begins.
 */
class AIStoryDirectorEngine(private val context: Context? = null) {

    /**
     * Generates a full cinematic story plan from user concept prompt.
     */
    fun generateStoryPlan(
        rawIdea: String,
        category: VideoPromptCategory = VideoPromptCategory.SHORT_PROMPT,
        style: VideoVisualStyle = VideoVisualStyle.CINEMATIC
    ): AIStoryPlan {
        val trimmed = if (rawIdea.isBlank()) "A visionary creator building the future of technology" else rawIdea.trim()

        val title = extractTitle(trimmed)
        val hook = "Imagine building something with your bare hands that changes the lives of millions overnight."
        val logline = "In a world of noise and skepticism, $trimmed unfolds through perseverance, breakthrough innovation, and triumphant resilience."
        val structure = when (category) {
            VideoPromptCategory.SHORT_PROMPT, VideoPromptCategory.TIKTOK_REELS -> "3-Beat Viral Arc: Hook -> Conflict -> Resolution"
            VideoPromptCategory.AD_SCRIPT, VideoPromptCategory.PRODUCT_DESC -> "Commercial Conversion Arc: Problem -> Feature Demo -> Call-To-Action"
            else -> "Classic 3-Act Narrative Arc: Setup -> Rising Stakes -> Climax & Triumph"
        }

        val sceneCount = when (category) {
            VideoPromptCategory.SHORT_PROMPT, VideoPromptCategory.TIKTOK_REELS -> 3
            VideoPromptCategory.AD_SCRIPT -> 4
            VideoPromptCategory.FULL_STORY, VideoPromptCategory.CINEMATIC -> 5
            else -> 4
        }

        val characters = listOf(
            TtvCharacter(
                name = "Alex",
                age = "Mid 20s",
                gender = "Male",
                appearance = "Athletic build, focused expressive eyes, sharp modern tech look",
                clothes = "Dark minimalist hoodie, dark trousers",
                hair = "Short textured dark brown fade haircut",
                skinTone = "Tan complexion",
                personality = "Relentless creator with vision and discipline",
                bodyDescription = "Proportional athletic frame with confident posture",
                isLocked = true
            )
        )

        val locations = listOf(
            TtvLocation(
                name = "Cyber Workspace",
                type = LocationType.BEDROOM,
                visualDescription = "Dimly lit modern workspace filled with glowing screens, mechanical keyboard, and code reflections",
                architecture = "Contemporary minimalist home studio",
                lighting = "Cool blue screen glow paired with warm Edison ambient fill",
                colorPalette = "Midnight blue, neon cyan, warm amber",
                props = listOf("Dual high-res monitors", "Code terminal", "Steaming coffee mug", "Whiteboard wireframes"),
                timeOfDay = "3:00 AM Night",
                isLocked = true
            ),
            TtvLocation(
                name = "City Summit Stage",
                type = LocationType.STADIUM,
                visualDescription = "Sleek glass auditorium overlooking towering city skyline, illuminated by modern stage lights",
                architecture = "Futuristic glass and brushed titanium amphitheater",
                lighting = "Bright stage key light with soft volumetric ambient fog",
                colorPalette = "Pure white, cobalt blue, gold specular highlights",
                props = listOf("Wireless presenter remote", "Holoscreen display", "Audience silhouettes"),
                timeOfDay = "Golden Hour Dawn",
                isLocked = true
            )
        )

        val sceneDescriptions = mutableListOf<String>()
        val narrations = mutableListOf<String>()
        val dialogues = mutableListOf<String>()
        val cameraPlans = mutableListOf<String>()

        when (sceneCount) {
            3 -> {
                sceneDescriptions.add("Alex sitting in a dark bedroom workspace at night, typing furiously on a glowing mechanical keyboard with lines of code dancing across his glasses.")
                narrations.add("They said it was impossible to build alone. But late nights and relentless focus tell a different story.")
                dialogues.add("Just one more line... it's finally working.")
                cameraPlans.add("Slow Dolly-In from wide room to tight intense close-up on Alex's focused eyes (35mm lens, Slow motion)")

                sceneDescriptions.add("Close-up macro angle of a phone screen glowing with an alert: 100,000 active downloads in 60 seconds, reflections vibrating with energy.")
                narrations.add("Within hours, the world noticed. What began as a solitary dream became an unstoppable movement.")
                dialogues.add("Look at those metrics climb!")
                cameraPlans.add("Dynamic Tracking Shot drifting over screen reflections into heroic low-angle (50mm lens, Medium speed)")

                sceneDescriptions.add("Alex stepping onto a grand sunlit terrace overlooking a breathtaking modern metropolis at golden hour, standing tall with quiet triumph.")
                narrations.add("Never let anyone tell you what you can't build. Start today.")
                dialogues.add("We're just getting started.")
                cameraPlans.add("Sweeping Orbit 360 rising into an expansive drone reveal of the cityscape (24mm lens, Cinematic drift)")
            }
            4 -> {
                sceneDescriptions.add("A solitary figure in a shadowy tech studio staring at an empty canvas and code editor, glowing in cool blue tones.")
                narrations.add("Every great breakthrough begins in complete silence and doubt.")
                dialogues.add("Everyone thinks I'm crazy to attempt this.")
                cameraPlans.add("Establishing Wide Shot slowly pushing forward (24mm lens, Slow)")

                sceneDescriptions.add("Montage of rapid typing, scribbled architectural diagrams on glass whiteboards, and intense problem solving.")
                narrations.add("Countless revisions. Relentless iteration. Pushing through every wall.")
                dialogues.add("Refactor the engine. Speed is everything.")
                cameraPlans.add("Handheld Tracking Shot with realistic organic micro-motion (35mm lens, Medium)")

                sceneDescriptions.add("The pivotal launch moment: a single button pressed on a sleek glass interface, initiating live global deployment.")
                narrations.add("When preparation meets courage, momentum takes over.")
                dialogues.add("Deploying version 1.0 to production right now.")
                cameraPlans.add("Extreme Close Up on finger press with shallow depth of field (85mm lens, Slow)")

                sceneDescriptions.add("Alex walking out toward an energetic crowd and panoramic city vista as bright sunrise floods the horizon.")
                narrations.add("Your story is waiting to be written. Build what matters.")
                dialogues.add("This is only the beginning.")
                cameraPlans.add("Heroic Low Angle pulling back into dramatic wide establishing vista (35mm lens, Slow)")
            }
            else -> {
                sceneDescriptions.add("Quiet modern room at 3 AM. Alex surrounded by notebooks, terminal windows, and empty coffee cups.")
                narrations.add("Most people only see the celebration. They never see the hours in the dark.")
                dialogues.add("No shortcuts. Just pure dedication.")
                cameraPlans.add("Slow Dolly In on Alex's determined face (50mm lens, Slow)")

                sceneDescriptions.add("A sudden catastrophic server error message flashes red, casting deep red shadows across the desk.")
                narrations.add("And right when you think you've made it, everything threatens to fall apart.")
                dialogues.add("Critical exception on cluster four! I need to patch this.")
                cameraPlans.add("Over Shoulder shot with high dramatic contrast (35mm lens, Medium)")

                sceneDescriptions.add("Alex working with laser focus, rewriting the algorithm with calm precision as the warning clears to bright green.")
                narrations.add("True creators aren't defined by the crises they face, but by how they answer.")
                dialogues.add("All tests passing. System is completely green.")
                cameraPlans.add("Low Angle push into high angle Dutch tilt (35mm lens, Slow)")

                sceneDescriptions.add("The application goes viral across the globe, visualized by illuminated data streams connecting major cities.")
                narrations.add("Overnight, the product reaches millions of creators around the world.")
                dialogues.add("We just hit number one on the global charts!")
                cameraPlans.add("Dynamic Drone Shot zooming across futuristic cityscape (24mm lens, Medium)")

                sceneDescriptions.add("Alex smiling with humble pride, looking out over a sun-drenched skyline alongside his team.")
                narrations.add("Dare to build your boldest ideas. The future belongs to those who create it.")
                dialogues.add("Thank you all. Let's make history.")
                cameraPlans.add("Orbit 360 circling into wide cinematic hero framing (35mm lens, Slow)")
            }
        }

        return AIStoryPlan(
            storyTitle = title,
            hook = hook,
            logline = logline,
            storyStructure = structure,
            sceneCount = sceneCount,
            sceneDescriptions = sceneDescriptions,
            characterList = characters,
            locations = locations,
            visualStyle = style,
            cameraPlan = cameraPlans,
            narration = narrations,
            dialogue = dialogues,
            musicMood = "Cinematic Inspiration & Rising Triumph",
            sfxSuggestions = listOf("Soft keyboard keystrokes", "Subtle server hum", "Heartbeat sub-bass pulse", "Uplifting orchestral swell"),
            ending = "Heroic vista with inspiring cinematic lighting",
            cta = "Discover more at visioncut.ai"
        )
    }

    /**
     * Converts a generated AIStoryPlan into ready-to-render TextToVideoScene models.
     */
    fun convertPlanToScenes(plan: AIStoryPlan): List<TextToVideoScene> {
        val result = mutableListOf<TextToVideoScene>()
        val primaryChar = plan.characterList.firstOrNull()?.name ?: "Protagonist"
        val primaryLocation = plan.locations.firstOrNull()?.name ?: "Studio"

        for (i in 0 until plan.sceneCount) {
            val sceneNum = i + 1
            val desc = plan.sceneDescriptions.getOrElse(i) { "Cinematic scene $sceneNum capturing $primaryChar in $primaryLocation" }
            val nar = plan.narration.getOrElse(i) { "The journey continues." }
            val dia = plan.dialogue.getOrElse(i) { "" }
            val cam = plan.cameraPlan.getOrElse(i) { "Slow Dolly-In" }

            val cameraDir = when {
                cam.contains("Orbit", ignoreCase = true) -> CameraDirectionType.ORBIT
                cam.contains("Drone", ignoreCase = true) -> CameraDirectionType.DRONE_SHOT
                cam.contains("Wide", ignoreCase = true) -> CameraDirectionType.WIDE_SHOT
                cam.contains("Tracking", ignoreCase = true) -> CameraDirectionType.TRACKING_SHOT
                cam.contains("Close", ignoreCase = true) -> CameraDirectionType.CLOSE_UP
                cam.contains("Low", ignoreCase = true) -> CameraDirectionType.LOW_ANGLE
                cam.contains("Over Shoulder", ignoreCase = true) -> CameraDirectionType.OVER_SHOULDER
                cam.contains("Handheld", ignoreCase = true) -> CameraDirectionType.HANDHELD
                else -> CameraDirectionType.DOLLY_IN
            }

            // Smart duration calculation
            val wordCount = nar.split("\\s+".toRegex()).size + dia.split("\\s+".toRegex()).size
            val smartDuration = ((wordCount / 2.2f) + 1.2f).coerceIn(4.0f, 10.0f)

            result.add(
                TextToVideoScene(
                    id = UUID.randomUUID().toString(),
                    sceneNumber = sceneNum,
                    durationSeconds = smartDuration,
                    title = "Scene 0$sceneNum",
                    visualDescription = desc,
                    narrationText = nar,
                    dialogue = dia,
                    cameraDirection = cameraDir,
                    transitionSuggestion = if (i == plan.sceneCount - 1) "Fade to Black" else "Cross Dissolve",
                    musicMood = plan.musicMood,
                    sfxSuggestion = plan.sfxSuggestions.getOrElse(i % plan.sfxSuggestions.size) { "Cinematic Ambience" },
                    characterInfo = primaryChar,
                    characterName = primaryChar,
                    locationName = if (i < plan.sceneCount / 2) plan.locations.firstOrNull()?.name ?: "Studio" else plan.locations.lastOrNull()?.name ?: "Terrace",
                    lighting = if (i == 0) "Dim atmospheric screen glow with subtle amber practicals" else "Warm golden hour natural rim light",
                    environment = if (i < plan.sceneCount / 2) "Modern minimalist workspace interior" else "Grand open urban terrace",
                    motion = "Subtle organic character performance with continuous camera drift",
                    cameraLens = if (cameraDir == CameraDirectionType.CLOSE_UP) "85mm" else "35mm",
                    cameraSpeed = "Slow",
                    styleName = plan.visualStyle.displayName,
                    mediaSourceType = MediaSourceType.AI_IMAGE_MOTION,
                    providerInfo = "VisionCut Motion Engine (Ken Burns 2.5D)",
                    mediaLabel = MediaSourceType.AI_IMAGE_MOTION.label
                )
            )
        }

        return result
    }

    private fun extractTitle(idea: String): String {
        val words = idea.split(" ").take(6).joinToString(" ")
        return when {
            words.length < 5 -> "The Creator's Odyssey"
            words.length > 35 -> words.take(32) + "..."
            else -> words.replaceFirstChar { it.uppercase() }
        }
    }
}
