package com.example.domain.model

import java.util.UUID

/**
 * Platform presets for video production targeting specific social and broadcast formats.
 */
enum class PlatformPreset(
    val displayName: String,
    val targetRatio: TtvAspectRatio,
    val recommendedDurationSeconds: Int,
    val recommendedResolution: String,
    val safeZoneDescription: String,
    val captionPlacement: String
) {
    TIKTOK(
        displayName = "TikTok",
        targetRatio = TtvAspectRatio.PORTRAIT_9_16,
        recommendedDurationSeconds = 15,
        recommendedResolution = "1080x1920 (9:16)",
        safeZoneDescription = "Bottom 20% reserved for captions/buttons, Top 10% reserved for search/tabs",
        captionPlacement = "Center-Lower third with dynamic kinetic animation"
    ),
    INSTAGRAM_REELS(
        displayName = "Instagram Reels",
        targetRatio = TtvAspectRatio.PORTRAIT_9_16,
        recommendedDurationSeconds = 30,
        recommendedResolution = "1080x1920 (9:16)",
        safeZoneDescription = "Right side 15% reserved for engagement buttons, Bottom 18% for caption text",
        captionPlacement = "Mid-lower center, bold outline styling"
    ),
    YOUTUBE_SHORTS(
        displayName = "YouTube Shorts",
        targetRatio = TtvAspectRatio.PORTRAIT_9_16,
        recommendedDurationSeconds = 45,
        recommendedResolution = "1080x1920 (9:16)",
        safeZoneDescription = "Bottom 15% reserved for title/subscribe pill, Right 12% for action icons",
        captionPlacement = "Upper-lower center with high contrast box"
    ),
    YOUTUBE(
        displayName = "YouTube Longform",
        targetRatio = TtvAspectRatio.LANDSCAPE_16_9,
        recommendedDurationSeconds = 120,
        recommendedResolution = "1920x1080 (16:9)",
        safeZoneDescription = "Full 16:9 cinematic framing with standard 5% title safe margins",
        captionPlacement = "Standard lower third cinematic subtitles"
    ),
    INSTAGRAM_FEED(
        displayName = "Instagram Feed (1:1 / 4:5)",
        targetRatio = TtvAspectRatio.SQUARE_1_1,
        recommendedDurationSeconds = 30,
        recommendedResolution = "1080x1080 (1:1)",
        safeZoneDescription = "Center square composition, universal social crop safe",
        captionPlacement = "Bottom center bordered box"
    ),
    CINEMATIC(
        displayName = "Cinematic (2.39:1)",
        targetRatio = TtvAspectRatio.CINEMASCOPE_2_39,
        recommendedDurationSeconds = 60,
        recommendedResolution = "2560x1080 (2.39:1)",
        safeZoneDescription = "Anamorphic widescreen with deep horizontal framing safe zones",
        captionPlacement = "Classic theatrical letterbox subtitles"
    ),
    PRESENTATION(
        displayName = "Presentation / Pitch",
        targetRatio = TtvAspectRatio.LANDSCAPE_16_9,
        recommendedDurationSeconds = 90,
        recommendedResolution = "1920x1080 (16:9)",
        safeZoneDescription = "Left 60% subject focus, Right 40% graphic overlay safe area",
        captionPlacement = "Clean modern corporate typography bottom aligned"
    ),
    CUSTOM(
        displayName = "Custom Format",
        targetRatio = TtvAspectRatio.PORTRAIT_9_16,
        recommendedDurationSeconds = 30,
        recommendedResolution = "Custom",
        safeZoneDescription = "User-defined safe zones",
        captionPlacement = "Custom customizable track"
    )
}

/**
 * Structured Director Project Brief.
 */
data class DirectorBrief(
    val id: String = UUID.randomUUID().toString(),
    val projectTitle: String = "Cinematic AI Odyssey",
    val concept: String = "A visionary creator building next-generation technology in a cyberpunk future.",
    val genre: String = "Sci-Fi / Thriller",
    val audience: String = "Tech creators, film enthusiasts, general audience",
    val platform: PlatformPreset = PlatformPreset.TIKTOK,
    val targetDurationSeconds: Int = 30,
    val aspectRatio: TtvAspectRatio = TtvAspectRatio.PORTRAIT_9_16,
    val visualStyle: VideoVisualStyle = VideoVisualStyle.CINEMATIC,
    val mood: String = "Mysterious, High-Energy, Inspiring",
    val language: String = "English (US)",
    val voiceStyle: String = "Deep Cinematic Narrator (Marcus)",
    val musicStyle: String = "Hybrid Cyberpunk Orchestral with heavy bass drops",
    val cameraStyle: String = "Dynamic Anamorphic with slow push-ins and orbiting sweeps",
    val pacing: String = "Fast-Hook, Steady-Build, Climactic Drop, Strong Resolution",
    val isAdvancedMode: Boolean = false,
    val rawScriptInput: String = ""
)

/**
 * Cinematic Shot Types and Lens Metadata for Shot Planning.
 */
enum class CinematicShotType(
    val displayName: String,
    val framingDescription: String,
    val recommendedLens: String,
    val psychologicalImpact: String
) {
    EXTREME_WIDE("Extreme Wide Shot (EWS)", "Expansive scale, establishes grand environment", "18mm", "Subject feels small, landscape dominates"),
    WIDE("Wide Shot (WS)", "Full subject from head to toe in immediate environment", "24mm", "Contextualizes subject and relationships"),
    FULL("Full Shot (FS)", "Complete character framing fitting top to bottom", "35mm", "Focuses on action, body language and costume"),
    MEDIUM_WIDE("Medium Wide (MWS)", "Framed from knees up (Cowboy shot)", "35mm", "Balanced narrative stance, readiness"),
    MEDIUM("Medium Shot (MS)", "Framed from waist up", "50mm", "Natural conversational perspective, standard cinema"),
    MEDIUM_CLOSE("Medium Close-Up (MCU)", "Framed from chest up", "50mm", "Deepens emotional connection without losing gesture"),
    CLOSE_UP("Close-Up (CU)", "Framed from neck to top of head", "85mm", "Intense focus on facial expression, emotion"),
    EXTREME_CLOSE_UP("Extreme Close-Up (ECU)", "Macro focus on eyes, lips, hands or key object", "135mm", "Maximum dramatic intimacy or psychological tension"),
    OVER_SHOULDER("Over the Shoulder (OTS)", "Looking over subject A's shoulder at subject B", "85mm", "Establishes conversational axis and spatial relationship"),
    POV("Point of View (POV)", "First-person perspective through subject's eyes", "24mm", "Direct subjective immersion"),
    LOW_ANGLE("Low Angle", "Camera positioned low looking up at subject", "24mm", "Power, dominance, heroic grandeur"),
    HIGH_ANGLE("High Angle", "Camera positioned high looking down at subject", "35mm", "Vulnerability, surveillance, spatial layout"),
    DUTCH_ANGLE("Dutch Angle (Canted)", "Tilted camera axis off-horizontal", "35mm", "Disorientation, psychological instability, danger"),
    TRACKING("Tracking / Dolly", "Camera moves alongside or ahead of subject", "35mm", "Kinetic momentum and forward journey"),
    PUSH_IN("Slow Push-In", "Camera steadily advances toward subject", "50mm", "Rising realization, mounting dramatic tension"),
    PULL_OUT("Slow Pull-Out", "Camera retreats revealing wider environment", "35mm", "Isolation, revelation, contemplative ending"),
    ORBIT("360 Orbit", "Camera smoothly sweeps around center axis", "50mm", "3D spatial parallax, epic hero moment"),
    CRANE("Crane / Jib", "Sweeping vertical ascension or descent", "24mm", "Transitional grandeur, cinematic scope"),
    PAN("Cinematic Pan", "Horizontal sweep across scene", "35mm", "Surveying territory, following lateral action"),
    TILT("Cinematic Tilt", "Vertical camera rotation", "35mm", "Revealing height, grandeur or ground details"),
    STATIC("Locked-Off Static", "Completely immovable tripod framing", "50mm", "Documentary purity, stillness, formal precision")
}

/**
 * Shot Planning Metadata for each scene.
 */
data class ShotPlan(
    val id: String = UUID.randomUUID().toString(),
    val sceneId: String,
    val sceneNumber: Int,
    val shotType: CinematicShotType = CinematicShotType.MEDIUM,
    val cameraLens: String = "50mm",
    val aperture: String = "f/2.8",
    val cameraMotion: String = "Slow Cinematic Push-In",
    val framing: String = "Rule of thirds, subject on right power point",
    val depthOfField: String = "Shallow depth of field with soft bokeh background",
    val lightingMood: String = "High-contrast rim light with warm key fill",
    val durationSeconds: Float = 4.0f,
    val cameraSpeed: String = "Slow & Smooth",
    val visualObjective: String = "Establish character focus and futuristic setting"
)

/**
 * Emotional Intensity Beats across 9 recognized cinema states.
 */
enum class EmotionalBeatType(val displayName: String, val intensityLevel: Float, val colorHex: String) {
    CALM("Calm / Contemplative", 0.15f, "#4FC3F7"),
    CURIOUS("Curious / Inquisitive", 0.35f, "#81C784"),
    TENSION("Rising Tension", 0.60f, "#FFB74D"),
    EXCITEMENT("Excitement / Action", 0.85f, "#FF8A65"),
    FEAR("Fear / Dread", 0.75f, "#BA68C8"),
    JOY("Joy / Triumph", 0.90f, "#FFD54F"),
    SADNESS("Melancholy / Loss", 0.40f, "#90A4AE"),
    CLIMAX("Peak Climax", 1.00f, "#FF1744"),
    RESOLUTION("Resolution / Peace", 0.25f, "#00E5FF")
}

/**
 * Emotional Pacing Point for graph visualization.
 */
data class EmotionalBeat(
    val sceneNumber: Int,
    val timeOffsetSeconds: Float,
    val beatType: EmotionalBeatType,
    val intensity: Float,
    val description: String,
    val suggestedMusicDynamics: String
)

/**
 * Character Profile in the Character Bible.
 */
data class CharacterProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: String = "Protagonist",
    val description: String,
    val appearance: String,
    val clothing: String,
    val hair: String,
    val skinTone: String,
    val personality: String,
    val voiceProfileId: String = "voice_en_m_cinematic",
    val ageRange: String = "20s",
    val referenceImageUri: String = "",
    val referenceImages: List<String> = emptyList(),
    val colorIdentity: String = "#00E5FF", // Signature color
    val expressionSets: List<String> = listOf("Neutral Focus", "Determined", "Surprised", "Triumphant"),
    val wardrobeSets: List<String> = listOf("Signature Matte Tech Hoodie", "Formal Cyber Suit", "Casual Gear"),
    val poseSets: List<String> = listOf("Center Standing Heroic", "Close Profile Gaze", "Action Stance"),
    val isLocked: Boolean = true
)

/**
 * Project Snapshot Checkpoint for rollback & safety.
 */
data class ProjectSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val title: String,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val sceneCount: Int,
    val stateJson: String
)

/**
 * Serializable full state captured inside an AI Director Studio snapshot.
 */
data class DirectorStudioSnapshotState(
    val schemaVersion: Int = 1,
    val projectId: String,
    val brief: DirectorBrief,
    val characters: List<CharacterProfile> = emptyList(),
    val storyboardPlan: DirectorStoryboardPlan,
    val isStyleLocked: Boolean = true,
    val savedAtMs: Long = System.currentTimeMillis()
)

/**
 * Alternative Scene variation for Smart Scene Alternatives.
 */
data class SceneAlternative(
    val id: String = UUID.randomUUID().toString(),
    val sceneId: String,
    val sceneNumber: Int,
    val label: String, // "Alternative A (Cinematic Drama)", "Alternative B (High-Energy Action)", "Alternative C (Minimal Macro)"
    val visualPrompt: String,
    val shotType: CinematicShotType,
    val lensChoice: String,
    val lighting: String,
    val pacingAdjustment: String,
    val mediaUri: String = "",
    val isActive: Boolean = false
)

/**
 * Complete AI Director Storyboard Plan.
 */
data class DirectorStoryboardPlan(
    val brief: DirectorBrief,
    val logline: String,
    val storyArc: String,
    val hook: String,
    val actStructure: String, // 3-Act Structure
    val sceneList: List<TextToVideoScene>,
    val shotPlans: List<ShotPlan>,
    val emotionalBeats: List<EmotionalBeat>,
    val characters: List<CharacterProfile>,
    val estimatedDurationSeconds: Float,
    val musicCue: String,
    val sfxCue: String,
    val dialogueLines: List<String>,
    val narrationLines: List<String>
)
