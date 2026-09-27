package com.example.domain.model

import java.util.UUID

enum class VideoPromptCategory(val displayName: String, val defaultDuration: Int) {
    SHORT_PROMPT("Quick Prompt", 15),
    FULL_STORY("Full Story Arc", 45),
    AD_SCRIPT("Product / Ad Commercial", 30),
    YOUTUBE_SCRIPT("YouTube Explainer", 60),
    TIKTOK_REELS("TikTok / Reels Viral", 20),
    MOTIVATIONAL("Motivational Reel", 30),
    CINEMATIC("Cinematic Movie Trailer", 45),
    PRODUCT_DESC("Product Showcase", 25),
    EDUCATIONAL("Educational Topic", 40),
    NEWS_EXPLAINER("News & Trend Report", 35),
    TRAVEL_STORY("Travel & Adventure", 30),
    GAMING_STORY("Gaming Lore & Hype", 25)
}

enum class VideoVisualStyle(val displayName: String, val promptEnhancer: String) {
    CINEMATIC("Cinematic 35mm", "shot on 35mm anamorphic lens, Arri Alexa cinematic lighting, film grain, photorealistic color grading"),
    REALISTIC("Ultra Realistic", "hyper-realistic, 8k resolution, crisp detail, natural lighting, documentary photography"),
    DOCUMENTARY("Documentary Style", "National Geographic documentary photography, authentic ambient lighting, archival realism"),
    ANIME("Anime / Manga Studio", "Makoto Shinkai style, vibrant skies, anime key visual aesthetic, soft glowing highlights"),
    ANIMATION_3D("3D Pixar / DreamWorks", "Pixar style 3D render, octane render, subsurface scattering, soft studio lighting"),
    CARTOON("Stylized Cartoon", "colorful stylized modern animation, expressive character design, bold outlines"),
    CYBERPUNK("Cyberpunk Neo-Tokyo", "neon-lit rain streets, glowing holograms, high-contrast violet and cyan reflections"),
    FANTASY("Epic High Fantasy", "ethereal lighting, magical atmosphere, ancient ruins, misty enchanted forest vibes"),
    HORROR("Cinematic Dark Horror", "moody dark atmosphere, high tension, shadowy volumetric lighting, eerie mist"),
    GAMING("AAA Game Cinematic", "Unreal Engine 5 cinematic render, ray tracing, dynamic particle effects, cinematic post-processing"),
    LUXURY("Luxury Commercial", "high-fashion editorial look, clean gold and marble tones, sleek elegant lighting"),
    MINIMAL("Minimal Modern", "clean geometric framing, pastel flat colors, minimalist negative space"),
    SOCIAL_MEDIA("Viral Social Dynamic", "punchy saturated colors, high energy lighting, eye-catching foreground subject"),
    PRODUCT_COMMERCIAL("Commercial Studio", "spotlight studio lighting, clean floating composition, premium product render"),
    CUSTOM("Custom Style", "custom artistic aesthetic")
}

enum class TtvAspectRatio(val displayName: String, val ratioWidth: Float, val ratioHeight: Float, val label: String) {
    PORTRAIT_9_16("9:16 (TikTok / Reels / Shorts)", 9f, 16f, "9:16"),
    LANDSCAPE_16_9("16:9 (YouTube / Cinema)", 16f, 9f, "16:9"),
    SQUARE_1_1("1:1 (Instagram / Square)", 1f, 1f, "1:1"),
    PORTRAIT_4_5("4:5 (Social Feed)", 4f, 5f, "4:5"),
    CINEMASCOPE_2_39("2.39:1 (Anamorphic Cinema)", 2.39f, 1f, "2.39:1")
}

enum class TtvProjectStatus {
    DRAFT,
    ANALYZING_SCRIPT,
    GENERATING_STORYBOARD,
    GENERATING_VISUALS,
    GENERATING_VOICE,
    MIXING_AUDIO,
    ASSEMBLING_TIMELINE,
    READY_FOR_EXPORT,
    EXPORTING,
    COMPLETED,
    ERROR
}

data class TtvCharacter(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val age: String = "20s",
    val gender: String = "Male",
    val appearance: String = "Athletic build, friendly warm expression",
    val clothes: String = "Dark minimalist hoodie and sneakers",
    val hair: String = "Short textured dark brown hair",
    val skinTone: String = "Tan complexion",
    val personality: String = "Ambitious and creative developer",
    val voiceProfileId: String = "voice_en_m_cinematic",
    val referenceImageUri: String = "",
    val bodyDescription: String = "Proportional cinematic build",
    val referenceAssets: List<String> = emptyList(),
    val characterPrompt: String = "",
    val isLocked: Boolean = true
)

data class TtvVoiceProfile(
    val voiceId: String = "voice_en_m_cinematic",
    val name: String = "Marcus (Deep Cinematic)",
    val language: String = "English (US)",
    val gender: String = "Male",
    val accent: String = "American",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val emotion: String = "Inspiring & Confident",
    val pausesMs: Long = 200L
)

data class TtvMusicConfig(
    val mood: String = "Cinematic Inspiration",
    val genre: String = "Hybrid Orchestral",
    val volume: Float = 0.35f,
    val autoDucking: Boolean = true,
    val fadeInMs: Long = 800L,
    val fadeOutMs: Long = 1200L,
    val beatSync: Boolean = true
)

data class TextToVideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled AI Video",
    val rawPrompt: String = "",
    val promptCategory: VideoPromptCategory = VideoPromptCategory.SHORT_PROMPT,
    val visualStyle: VideoVisualStyle = VideoVisualStyle.CINEMATIC,
    val aspectRatio: TtvAspectRatio = TtvAspectRatio.PORTRAIT_9_16,
    val resolution: String = "1080p Full HD",
    val fps: Int = 30,
    val scenes: List<TextToVideoScene> = emptyList(),
    val characters: List<TtvCharacter> = emptyList(),
    val voiceProfile: TtvVoiceProfile = TtvVoiceProfile(),
    val musicConfig: TtvMusicConfig = TtvMusicConfig(),
    val captionStyle: String = "Bold Kinetic Neon",
    val status: TtvProjectStatus = TtvProjectStatus.DRAFT,
    val progressPercent: Int = 0,
    val statusMessage: String = "Ready to start",
    val timelineDataJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
