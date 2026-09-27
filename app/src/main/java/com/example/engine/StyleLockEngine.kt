package com.example.engine

import com.example.domain.model.StyleLockConfig
import com.example.domain.model.VideoVisualStyle

/**
 * StyleLockEngine:
 * Enforces unified visual grammar across all scenes in a video project:
 * Color grading palette, lens aesthetics, grain structure, lighting key, contrast curve, and camera motion style.
 */
class StyleLockEngine {

    /**
     * Creates default style lock profile for a given visual style.
     */
    fun getStyleConfig(style: VideoVisualStyle): StyleLockConfig {
        return when (style) {
            VideoVisualStyle.CINEMATIC -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Kodak 2383 cinematic film print, rich teal shadows with warm amber skin tones",
                lensStyle = "Cooke Anamorphic /i Prime lenses with soft oval bokeh and subtle streak flare",
                filmGrain = "Subtle organic 35mm grain structure, zero digital sensor noise",
                lighting = "3-point volumetric lighting, soft diffused key, subtle rim highlight",
                contrast = "Medium-high filmic curve with deep blacks and gentle highlight roll-off",
                cameraLanguage = "Deliberate cinematic dolly, slow steady tracking, zero jitter",
                isLocked = true
            )
            VideoVisualStyle.REALISTIC -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "True-to-life neutral color gamut, accurate skin tones, clean whites",
                lensStyle = "Leica Summilux-C 50mm, razor sharp focus, zero chromatic aberration",
                filmGrain = "Pristine digital sensor 8K clarity, ultra clean",
                lighting = "Natural authentic ambient lighting, soft daylight fill",
                contrast = "Natural dynamic range, preserved shadow and specular details",
                cameraLanguage = "Fluid observational documentary movement, smooth organic pan",
                isLocked = true
            )
            VideoVisualStyle.ANIME -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Vibrant saturated blues, glowing purples, soft pastel clouds, high-key radiance",
                lensStyle = "Stylized 2D/3D anime cinema camera with volumetric sun flare",
                filmGrain = "Clean cel-shaded hand-painted texture finish with glowing bloom",
                lighting = "High-key anime studio lighting with radiant backlighting",
                contrast = "Dynamic anime contrast with glowing specular sparkles",
                cameraLanguage = "Sweeping cinematic dynamic angles, dramatic speed ramps",
                isLocked = true
            )
            VideoVisualStyle.ANIMATION_3D -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Pixar/Dreamworks vibrant cinematic palette, rich warm saturation",
                lensStyle = "Virtual 35mm cinema lens, soft creamy depth of field",
                filmGrain = "Smooth octane 3D render with subsurface scattering",
                lighting = "Studio character rim lighting with soft colorful bounce fills",
                contrast = "Punchy commercial dynamic contrast with soft cartoon highlights",
                cameraLanguage = "Playful expressive camera movement, smooth curved motion paths",
                isLocked = true
            )
            VideoVisualStyle.DOCUMENTARY -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Earthy organic tones, subdued saturation, National Geographic realism",
                lensStyle = "Canon K-35 vintage prime lenses, gentle halation",
                filmGrain = "Fine 16mm archival documentary grain",
                lighting = "Available natural ambient light, practical motivated fixtures",
                contrast = "Documentary film contrast, rich natural shadow depth",
                cameraLanguage = "Subtle organic handheld camera, realistic human eye pacing",
                isLocked = true
            )
            VideoVisualStyle.CYBERPUNK -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Saturated neon cyan, electric magenta, acid yellow against pitch blacks",
                lensStyle = "Anamorphic wide 28mm lens with intense horizontal flare streaks",
                filmGrain = "Slight digital scanline texture and gritty cybernetic atmosphere",
                lighting = "High-contrast neon signs, wet reflections, volumetric haze",
                contrast = "Ultra-high neon contrast with deep crushed blacks and glowing speculars",
                cameraLanguage = "Low-angle dynamic tracking, fast Dutch tilts and kinetic spins",
                isLocked = true
            )
            VideoVisualStyle.FANTASY -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Ethereal emerald greens, misty silvers, mystical glowing golds",
                lensStyle = "Vintage Dreamer lens with soft edge glow and swirly bokeh",
                filmGrain = "Soft painterly film grain with subtle fairy dust sparkles",
                lighting = "Mystical enchanted backlighting, god rays filtering through canopy",
                contrast = "Soft magical contrast with lifted velvety shadows",
                cameraLanguage = "Floating graceful aerial drift, smooth crane descents",
                isLocked = true
            )
            VideoVisualStyle.HORROR -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Desaturated cold slate, sickly olive greens, stark blood reds",
                lensStyle = "Ultra-wide 18mm distorting lens, uncomfortable proximity",
                filmGrain = "Heavy gritty 16mm grain and shadowy sensor noise",
                lighting = "Extreme chiaroscuro, single harsh practical light, deep impenetrable voids",
                contrast = "Severe high-contrast with crushed shadow details",
                cameraLanguage = "Slow dread-inducing push-in, unsettling static holds, Dutch angles",
                isLocked = true
            )
            VideoVisualStyle.PRODUCT_COMMERCIAL, VideoVisualStyle.LUXURY -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Polished obsidian, platinum, warm champagne gold highlights",
                lensStyle = "Master Macro 100mm, extreme shallow focus, crystalline separation",
                filmGrain = "Flawless zero-grain studio perfection",
                lighting = "Multi-strip softbox studio lighting, controlled specular reflections",
                contrast = "Commercial glossy punch with pristine white points",
                cameraLanguage = "Motorized robotic motion-control rig, buttery smooth orbiting",
                isLocked = true
            )
            VideoVisualStyle.GAMING -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Unreal Engine 5 ACES color space, dynamic high-impact saturation",
                lensStyle = "Cinematic game engine virtual camera, ray-traced bokeh",
                filmGrain = "Subtle cinematic post-processing film grain with motion blur",
                lighting = "Lumen dynamic global illumination, ray-traced contact shadows",
                contrast = "High-octane HDR contrast, glowing emissive materials",
                cameraLanguage = "Dynamic action camera, whip pans, explosive tracking shots",
                isLocked = true
            )
            else -> StyleLockConfig(
                visualStyle = style,
                colorPalette = "Cinematic balanced color grading",
                lensStyle = "Standard 35mm Prime",
                filmGrain = "Standard clean film grain",
                lighting = "Balanced 3-point lighting",
                contrast = "Standard cinematic contrast",
                cameraLanguage = "Smooth cinematic dolly",
                isLocked = true
            )
        }
    }

    /**
     * Builds style token string to append to visual generation prompts.
     */
    fun buildStyleLockToken(config: StyleLockConfig): String {
        if (!config.isLocked) return ""
        return buildString {
            append("STYLE_LOCK: [Palette: ${config.colorPalette}; ")
            append("Lenses: ${config.lensStyle}; ")
            append("Film Grain: ${config.filmGrain}; ")
            append("Lighting Grammar: ${config.lighting}; ")
            append("Contrast: ${config.contrast}; ")
            append("Camera Language: ${config.cameraLanguage}]")
        }
    }

    /**
     * Enforces style lock on any scene prompt.
     */
    fun applyStyleLock(scenePrompt: String, config: StyleLockConfig): String {
        val token = buildStyleLockToken(config)
        if (token.isBlank()) return scenePrompt
        return "$scenePrompt\n\n$token"
    }
}
