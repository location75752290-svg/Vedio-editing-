package com.example.domain.model

/**
 * Provider-neutral Video Generation Request.
 * Only sends fields actually supported by the selected provider.
 */
data class VideoGenerationRequest(
    val prompt: String,
    val negativePrompt: String = "blurry, low quality, distorted, extra limbs, bad anatomy, noise, watermark",
    val duration: Float = 4.0f,
    val aspectRatio: String = "16:9",
    val resolution: String = "1080p",
    val fps: Int = 30,
    val cameraMotion: String = "Dolly In",
    val shotType: String = "Medium Shot",
    val lensSpecification: String = "35mm Anamorphic",
    val lighting: String = "Cinematic volumetric lighting",
    val style: String = "Cinematic",
    val characterDescription: String = "",
    val locationDescription: String = "",
    val referenceImages: List<String> = emptyList(),
    val seed: Long? = null,
    val metadata: Map<String, String> = emptyMap()
)
