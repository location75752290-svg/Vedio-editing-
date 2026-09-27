package com.example.domain.model

import java.util.UUID

enum class CameraDirectionType(val displayName: String, val promptModifier: String) {
    WIDE_SHOT("Wide Shot", "wide establishing shot, expansive environment, deep focus"),
    MEDIUM_SHOT("Medium Shot", "medium shot, waist-up framing, clear subject detail"),
    CLOSE_UP("Close Up", "cinematic close-up, expressive facial details, shallow depth of field"),
    EXTREME_CLOSE_UP("Extreme Close Up", "macro extreme close-up, intricate textures, dramatic lighting"),
    OVER_SHOULDER("Over Shoulder", "over-the-shoulder perspective, cinematic depth, conversational dynamic"),
    LOW_ANGLE("Low Angle", "dramatic low angle shot looking up, heroic scale, commanding presence"),
    HIGH_ANGLE("High Angle", "high angle perspective looking down, vulnerable mood, spatial overview"),
    DRONE_SHOT("Drone Shot", "sweeping aerial drone shot, smooth cinematic drift, majestic landscape view"),
    TRACKING_SHOT("Tracking Shot", "dynamic tracking camera following subject movement smoothly"),
    DOLLY_IN("Dolly In", "slow cinematic dolly push-in, rising dramatic tension"),
    DOLLY_OUT("Dolly Out", "slow cinematic dolly pull-back, revealing wider context"),
    PAN_LEFT("Pan Left", "smooth horizontal pan across the scene from right to left"),
    PAN_RIGHT("Pan Right", "smooth horizontal pan across the scene from left to right"),
    TILT_UP("Tilt Up", "vertical camera tilt upwards from ground to sky"),
    ORBIT("Orbit 360", "sweeping circular orbit around center subject, 3D spatial parallax"),
    HANDHELD("Handheld", "immersive organic handheld camera motion, subtle realistic shake"),
    SLOW_MOTION("Slow Motion", "ultra high framerate slow-motion, floating suspended motion, 120fps feel")
}

enum class MediaSourceType(val label: String, val badgeColorHex: String) {
    REAL_AI_VIDEO("Real AI-Generated Video", "#9D4EDD"),
    AI_IMAGE_MOTION("AI Image + Motion Video", "#2979FF"),
    DEMO_SAMPLE("Demo Sample Video", "#FFB300")
}

data class TextToVideoScene(
    val id: String = UUID.randomUUID().toString(),
    val sceneNumber: Int,
    val durationSeconds: Float = 4.0f,
    val title: String = "Scene $sceneNumber",
    val visualDescription: String,
    val narrationText: String,
    val cameraDirection: CameraDirectionType = CameraDirectionType.DOLLY_IN,
    val transitionSuggestion: String = "Cross Dissolve",
    val musicMood: String = "Cinematic Inspiration",
    val sfxSuggestion: String = "Subtle Ambience",
    val imagePrompt: String = "",
    val videoPrompt: String = "",
    val negativePrompt: String = "blurry, low quality, distorted, extra limbs, bad anatomy, noise, watermark",
    val lighting: String = "Cinematic volumetric lighting with rich ambient shadows",
    val environment: String = "Atmospheric modern studio interior",
    val characterInfo: String = "Protagonist with expressive creative focus",
    val styleName: String = "Cinematic 35mm",
    val voiceSettings: String = "Natural 1.0x, High Clarity",
    val mediaLabel: String = "AI Image + Motion Video",
    val mediaSourceType: MediaSourceType = MediaSourceType.AI_IMAGE_MOTION,
    val providerInfo: String = "VisionCut Motion Engine (Ken Burns)",
    val isNativeVideo: Boolean = false,
    val activeJobId: String? = null,
    val generatedMediaUri: String = "",
    val generatedVoiceUri: String = "",
    val isVisualReady: Boolean = false,
    val isVoiceReady: Boolean = false,
    val generationError: String? = null,
    val dialogue: String = "",
    val motion: String = "Natural subject movement",
    val locationName: String = "",
    val characterName: String = "",
    val cameraLens: String = "35mm",
    val cameraSpeed: String = "Slow",
    val cameraShotType: String = "Medium Shot",
    val transitionType: String = "Cross Dissolve",
    val audioTrackInfo: String = "Narration + Ambient FX",
    val colorGrade: String = "Cinematic Kodachrome",
    val lensChoice: String = "35mm",
    val previousMediaUri: String = "",
    val pendingAlternativeOptions: List<String> = emptyList()
)

data class ScriptAnalysisData(
    val title: String,
    val hook: String,
    val introduction: String,
    val mainThemes: List<String>,
    val musicMood: String,
    val sfxSuggestions: List<String>,
    val callToAction: String,
    val scenes: List<TextToVideoScene>
)

