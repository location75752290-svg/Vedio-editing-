package com.example.domain.model

/**
 * ProviderCapabilityMatrix:
 * Accurately catalogs real-world capabilities for each video/image/audio provider.
 * Follows the AI Studio honesty mandate: Never claim unsupported capabilities.
 */
enum class CapabilityStatus(val displayName: String) {
    SUPPORTED("Supported"),
    UNSUPPORTED("Unsupported"),
    PROVIDER_DEPENDENT("Provider-Dependent")
}

data class DetailedCapabilityMatrix(
    val textGeneration: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val imageGeneration: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val videoGeneration: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val imageToVideo: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val referenceImage: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val characterReference: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val cameraInstructions: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val lensInstructions: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val aspectRatioSupport: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val resolutionSelection: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val durationControl: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val audioGeneration: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val negativePrompt: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val seedControl: CapabilityStatus = CapabilityStatus.UNSUPPORTED,
    val motionControls: CapabilityStatus = CapabilityStatus.UNSUPPORTED
)

data class ProviderCapabilityProfile(
    val providerId: String,
    val providerName: String,
    val supportsText: Boolean = false,
    val supportsImage: Boolean = false,
    val supportsVideo: Boolean = false,
    val referenceImageSupport: CapabilitySupportLevel = CapabilitySupportLevel.UNSUPPORTED,
    val characterConsistencySupport: CapabilitySupportLevel = CapabilitySupportLevel.TEXT_PROMPT_ONLY,
    val cameraInstructionsSupport: Boolean = true,
    val supportedAspectRatios: List<String> = listOf("16:9", "9:16", "1:1"),
    val maxResolution: String = "1080p",
    val maxDurationSeconds: Int = 10,
    val supportsAudio: CapabilitySupportLevel = CapabilitySupportLevel.UNSUPPORTED,
    val supportsLipSync: CapabilitySupportLevel = CapabilitySupportLevel.UNSUPPORTED,
    val description: String = "",
    val matrix: DetailedCapabilityMatrix = DetailedCapabilityMatrix()
)

enum class CapabilitySupportLevel(val label: String, val isNativelySupported: Boolean) {
    FULL_NATIVE("Fully Supported (Native)", true),
    PROVIDER_DEPENDENT("Provider-Dependent / Experimental", true),
    TEXT_PROMPT_ONLY("Textual Consistency Prompting Only", false),
    UNSUPPORTED("Not Supported", false)
}

object ProviderCapabilityMatrix {

    val PROFILES = listOf(
        ProviderCapabilityProfile(
            providerId = "google_veo",
            providerName = "Google Veo 2 / 3.1 Fast (Cloud API)",
            supportsText = false,
            supportsImage = true,
            supportsVideo = true,
            referenceImageSupport = CapabilitySupportLevel.PROVIDER_DEPENDENT,
            characterConsistencySupport = CapabilitySupportLevel.PROVIDER_DEPENDENT,
            cameraInstructionsSupport = true,
            supportedAspectRatios = listOf("16:9", "9:16"),
            maxResolution = "1080p Cinematic",
            maxDurationSeconds = 60,
            supportsAudio = CapabilitySupportLevel.PROVIDER_DEPENDENT,
            supportsLipSync = CapabilitySupportLevel.UNSUPPORTED,
            description = "Google's state-of-the-art cinematic video generation model with nuanced camera control and visual fidelity.",
            matrix = DetailedCapabilityMatrix(
                textGeneration = CapabilityStatus.UNSUPPORTED,
                imageGeneration = CapabilityStatus.PROVIDER_DEPENDENT,
                videoGeneration = CapabilityStatus.SUPPORTED,
                imageToVideo = CapabilityStatus.SUPPORTED,
                referenceImage = CapabilityStatus.PROVIDER_DEPENDENT,
                characterReference = CapabilityStatus.PROVIDER_DEPENDENT,
                cameraInstructions = CapabilityStatus.SUPPORTED,
                lensInstructions = CapabilityStatus.SUPPORTED,
                aspectRatioSupport = CapabilityStatus.SUPPORTED,
                resolutionSelection = CapabilityStatus.SUPPORTED,
                durationControl = CapabilityStatus.SUPPORTED,
                audioGeneration = CapabilityStatus.PROVIDER_DEPENDENT,
                negativePrompt = CapabilityStatus.SUPPORTED,
                seedControl = CapabilityStatus.SUPPORTED,
                motionControls = CapabilityStatus.SUPPORTED
            )
        ),
        ProviderCapabilityProfile(
            providerId = "gemini_multimodal",
            providerName = "Gemini 2.5 Flash / Pro (Script & Vision)",
            supportsText = true,
            supportsImage = true,
            supportsVideo = false,
            referenceImageSupport = CapabilitySupportLevel.FULL_NATIVE,
            characterConsistencySupport = CapabilitySupportLevel.FULL_NATIVE,
            cameraInstructionsSupport = true,
            supportedAspectRatios = listOf("16:9", "9:16", "1:1"),
            maxResolution = "Text/Token Reasoning",
            maxDurationSeconds = 0,
            supportsAudio = CapabilitySupportLevel.FULL_NATIVE,
            supportsLipSync = CapabilitySupportLevel.UNSUPPORTED,
            description = "Advanced reasoning engine for script breakdown, shot direction, continuity audit, and prompt engineering.",
            matrix = DetailedCapabilityMatrix(
                textGeneration = CapabilityStatus.SUPPORTED,
                imageGeneration = CapabilityStatus.SUPPORTED,
                videoGeneration = CapabilityStatus.UNSUPPORTED,
                imageToVideo = CapabilityStatus.UNSUPPORTED,
                referenceImage = CapabilityStatus.SUPPORTED,
                characterReference = CapabilityStatus.SUPPORTED,
                cameraInstructions = CapabilityStatus.SUPPORTED,
                lensInstructions = CapabilityStatus.SUPPORTED,
                aspectRatioSupport = CapabilityStatus.SUPPORTED,
                resolutionSelection = CapabilityStatus.SUPPORTED,
                durationControl = CapabilityStatus.UNSUPPORTED,
                audioGeneration = CapabilityStatus.PROVIDER_DEPENDENT,
                negativePrompt = CapabilityStatus.SUPPORTED,
                seedControl = CapabilityStatus.PROVIDER_DEPENDENT,
                motionControls = CapabilityStatus.UNSUPPORTED
            )
        ),
        ProviderCapabilityProfile(
            providerId = "google_imagen3",
            providerName = "Google Imagen 3 (Keyframe Art)",
            supportsText = false,
            supportsImage = true,
            supportsVideo = false,
            referenceImageSupport = CapabilitySupportLevel.PROVIDER_DEPENDENT,
            characterConsistencySupport = CapabilitySupportLevel.TEXT_PROMPT_ONLY,
            cameraInstructionsSupport = true,
            supportedAspectRatios = listOf("16:9", "9:16", "1:1", "4:3", "3:4"),
            maxResolution = "4K Photorealistic",
            maxDurationSeconds = 0,
            supportsAudio = CapabilitySupportLevel.UNSUPPORTED,
            supportsLipSync = CapabilitySupportLevel.UNSUPPORTED,
            description = "Photorealistic keyframe generator supporting simulated lens apertures, cinematic lighting, and aspect ratios.",
            matrix = DetailedCapabilityMatrix(
                textGeneration = CapabilityStatus.UNSUPPORTED,
                imageGeneration = CapabilityStatus.SUPPORTED,
                videoGeneration = CapabilityStatus.UNSUPPORTED,
                imageToVideo = CapabilityStatus.UNSUPPORTED,
                referenceImage = CapabilityStatus.PROVIDER_DEPENDENT,
                characterReference = CapabilityStatus.PROVIDER_DEPENDENT,
                cameraInstructions = CapabilityStatus.SUPPORTED,
                lensInstructions = CapabilityStatus.SUPPORTED,
                aspectRatioSupport = CapabilityStatus.SUPPORTED,
                resolutionSelection = CapabilityStatus.SUPPORTED,
                durationControl = CapabilityStatus.UNSUPPORTED,
                audioGeneration = CapabilityStatus.UNSUPPORTED,
                negativePrompt = CapabilityStatus.SUPPORTED,
                seedControl = CapabilityStatus.SUPPORTED,
                motionControls = CapabilityStatus.UNSUPPORTED
            )
        ),
        ProviderCapabilityProfile(
            providerId = "visioncut_motion_engine",
            providerName = "VisionCut Ken Burns & Depth Parallax Engine",
            supportsText = false,
            supportsImage = true,
            supportsVideo = true,
            referenceImageSupport = CapabilitySupportLevel.FULL_NATIVE,
            characterConsistencySupport = CapabilitySupportLevel.FULL_NATIVE,
            cameraInstructionsSupport = true,
            supportedAspectRatios = listOf("16:9", "9:16", "1:1"),
            maxResolution = "Native Device OpenGL ES 3.0",
            maxDurationSeconds = 60,
            supportsAudio = CapabilitySupportLevel.UNSUPPORTED,
            supportsLipSync = CapabilitySupportLevel.UNSUPPORTED,
            description = "Studio client-side motion engine providing real-time camera paths (dolly, pan, tilt, orbit, parallax depth layers).",
            matrix = DetailedCapabilityMatrix(
                textGeneration = CapabilityStatus.UNSUPPORTED,
                imageGeneration = CapabilityStatus.SUPPORTED,
                videoGeneration = CapabilityStatus.SUPPORTED,
                imageToVideo = CapabilityStatus.SUPPORTED,
                referenceImage = CapabilityStatus.SUPPORTED,
                characterReference = CapabilityStatus.SUPPORTED,
                cameraInstructions = CapabilityStatus.SUPPORTED,
                lensInstructions = CapabilityStatus.SUPPORTED,
                aspectRatioSupport = CapabilityStatus.SUPPORTED,
                resolutionSelection = CapabilityStatus.SUPPORTED,
                durationControl = CapabilityStatus.SUPPORTED,
                audioGeneration = CapabilityStatus.UNSUPPORTED,
                negativePrompt = CapabilityStatus.UNSUPPORTED,
                seedControl = CapabilityStatus.SUPPORTED,
                motionControls = CapabilityStatus.SUPPORTED
            )
        ),
        ProviderCapabilityProfile(
            providerId = "elevenlabs_voice",
            providerName = "ElevenLabs / Android HD Voice Engine",
            supportsText = true,
            supportsImage = false,
            supportsVideo = false,
            referenceImageSupport = CapabilitySupportLevel.UNSUPPORTED,
            characterConsistencySupport = CapabilitySupportLevel.UNSUPPORTED,
            cameraInstructionsSupport = false,
            supportedAspectRatios = emptyList(),
            maxResolution = "48kHz 24-bit Lossless",
            maxDurationSeconds = 300,
            supportsAudio = CapabilitySupportLevel.FULL_NATIVE,
            supportsLipSync = CapabilitySupportLevel.PROVIDER_DEPENDENT,
            description = "Studio-grade neural voice synthesis with timbre consistency, emotive pacing, and dialogue ducking.",
            matrix = DetailedCapabilityMatrix(
                textGeneration = CapabilityStatus.UNSUPPORTED,
                imageGeneration = CapabilityStatus.UNSUPPORTED,
                videoGeneration = CapabilityStatus.UNSUPPORTED,
                imageToVideo = CapabilityStatus.UNSUPPORTED,
                referenceImage = CapabilityStatus.UNSUPPORTED,
                characterReference = CapabilityStatus.UNSUPPORTED,
                cameraInstructions = CapabilityStatus.UNSUPPORTED,
                lensInstructions = CapabilityStatus.UNSUPPORTED,
                aspectRatioSupport = CapabilityStatus.UNSUPPORTED,
                resolutionSelection = CapabilityStatus.UNSUPPORTED,
                durationControl = CapabilityStatus.SUPPORTED,
                audioGeneration = CapabilityStatus.SUPPORTED,
                negativePrompt = CapabilityStatus.UNSUPPORTED,
                seedControl = CapabilityStatus.UNSUPPORTED,
                motionControls = CapabilityStatus.UNSUPPORTED
            )
        ),
        ProviderCapabilityProfile(
            providerId = "suno_musicgen",
            providerName = "Studio AI Music & Soundscapes",
            supportsText = true,
            supportsImage = false,
            supportsVideo = false,
            referenceImageSupport = CapabilitySupportLevel.UNSUPPORTED,
            characterConsistencySupport = CapabilitySupportLevel.UNSUPPORTED,
            cameraInstructionsSupport = false,
            supportedAspectRatios = emptyList(),
            maxResolution = "Stereo 320kbps",
            maxDurationSeconds = 180,
            supportsAudio = CapabilitySupportLevel.FULL_NATIVE,
            supportsLipSync = CapabilitySupportLevel.UNSUPPORTED,
            description = "Algorithmic and generative cinematic soundtracks with beat sync and downbeat alignment.",
            matrix = DetailedCapabilityMatrix(
                textGeneration = CapabilityStatus.UNSUPPORTED,
                imageGeneration = CapabilityStatus.UNSUPPORTED,
                videoGeneration = CapabilityStatus.UNSUPPORTED,
                imageToVideo = CapabilityStatus.UNSUPPORTED,
                referenceImage = CapabilityStatus.UNSUPPORTED,
                characterReference = CapabilityStatus.UNSUPPORTED,
                cameraInstructions = CapabilityStatus.UNSUPPORTED,
                lensInstructions = CapabilityStatus.UNSUPPORTED,
                aspectRatioSupport = CapabilityStatus.UNSUPPORTED,
                resolutionSelection = CapabilityStatus.UNSUPPORTED,
                durationControl = CapabilityStatus.SUPPORTED,
                audioGeneration = CapabilityStatus.SUPPORTED,
                negativePrompt = CapabilityStatus.UNSUPPORTED,
                seedControl = CapabilityStatus.UNSUPPORTED,
                motionControls = CapabilityStatus.UNSUPPORTED
            )
        )
    )

    fun getProfile(providerId: String): ProviderCapabilityProfile {
        return PROFILES.find { it.providerId == providerId }
            ?: PROFILES.first()
    }
}
