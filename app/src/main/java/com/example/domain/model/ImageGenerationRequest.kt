package com.example.domain.model

/**
 * Provider-neutral Image Generation Request.
 */
data class ImageGenerationRequest(
    val prompt: String,
    val negativePrompt: String = "blurry, low quality, distorted, bad anatomy, watermark",
    val aspectRatio: String = "16:9",
    val resolution: String = "1080p",
    val style: String = "Cinematic",
    val referenceImage: String? = null,
    val seed: Long? = null,
    val metadata: Map<String, String> = emptyMap()
)
