package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

/**
 * 5 Categories for 50 Pro Filters & Effects
 */
enum class ProEffectCategory(val label: String) {
    CINEMATIC("Cinematic & Color"),
    LIGHT("Light & Glow"),
    CREATIVE("Creative & Digital"),
    MOTION("Motion & Camera"),
    ARTISTIC("Style & Artistic");

    val displayName: String get() = label
}

/**
 * Exactly 50 Real Pro Filter & Effect Types
 */
enum class ProEffectType(
    val id: String,
    val displayName: String,
    val category: ProEffectCategory,
    val description: String,
    val defaultIntensity: Float = 0.8f
) {
    // 1. CINEMATIC / COLOR (1-10)
    CINEMATIC("cin_01", "Cinematic", ProEffectCategory.CINEMATIC, "Rich golden highlights, deep cyan-teal shadows, wide dynamic range", 0.85f),
    FILM("cin_02", "35mm Film", ProEffectCategory.CINEMATIC, "Organic 35mm film curve, lifted black floor, subtle magenta warmth", 0.80f),
    KODAK("cin_03", "Kodak Chrome", ProEffectCategory.CINEMATIC, "Vibrant Kodachrome reds, warm amber hues, crisp contrast", 0.80f),
    FUJI("cin_04", "Fuji Pastel", ProEffectCategory.CINEMATIC, "Fujichrome cool greens, soft pastel skies, luminous skin tones", 0.75f),
    TEAL_ORANGE("cin_05", "Teal & Orange", ProEffectCategory.CINEMATIC, "Hollywood blockbuster complementary color contrast separation", 0.90f),
    WARM_CINEMA("cin_06", "Warm Cinema", ProEffectCategory.CINEMATIC, "Amber & tungsten warm golden hour vintage cinema grade", 0.80f),
    COLD_CINEMA("cin_07", "Cold Cinema", ProEffectCategory.CINEMATIC, "Nordic noir arctic blues, muted warm tones, high suspense", 0.80f),
    VINTAGE_FILM("cin_08", "Vintage 70s", ProEffectCategory.CINEMATIC, "1970s retro washed highlights, soft yellow tint, nostalgic mood", 0.75f),
    BLACK_WHITE("cin_09", "B&W Cinema", ProEffectCategory.CINEMATIC, "Tri-X high contrast monochrome with tonal gradient depth", 1.0f),
    SEPIA("cin_10", "Archival Sepia", ProEffectCategory.CINEMATIC, "Early 1900s archival sepia tone with aged photographic patina", 0.85f),

    // 2. LIGHT / GLOW (11-20)
    SOFT_GLOW("lgt_11", "Soft Glow", ProEffectCategory.LIGHT, "Diffusion mist filter with delicate highlight atmospheric radiance", 0.70f),
    BLOOM("lgt_12", "Luminance Bloom", ProEffectCategory.LIGHT, "High-luminance threshold glow bleeding over high-contrast edges", 0.80f),
    DREAM_GLOW("lgt_13", "Dream Glow", ProEffectCategory.LIGHT, "Ethereal dreamy aura with soft highlight dispersion & haze", 0.75f),
    LIGHT_LEAK("lgt_14", "Light Leak", ProEffectCategory.LIGHT, "Dynamic vintage animated corner lens flare & warm light leak", 0.85f),
    LENS_FLARE("lgt_15", "Anamorphic Flare", ProEffectCategory.LIGHT, "Horizontal blue optical streak flare with spectral shimmer", 0.80f),
    GOLDEN_HOUR("lgt_16", "Golden Hour", ProEffectCategory.LIGHT, "Intense 5400K golden sunlight wash & ambient warmth", 0.85f),
    SUNSET_GLOW("lgt_17", "Sunset Glow", ProEffectCategory.LIGHT, "Vibrant crimson-orange gradient overlay with soft light blend", 0.80f),
    EXPOSURE_BOOST("lgt_18", "Exposure Boost", ProEffectCategory.LIGHT, "Linear luminous exposure compensation without clipping", 0.60f),
    HIGHLIGHT_GLOW("lgt_19", "Highlight Glow", ProEffectCategory.LIGHT, "Selective spectral highlight luminosity boost & shimmer", 0.75f),
    SHADOW_LIFT("lgt_20", "Shadow Lift", ProEffectCategory.LIGHT, "HDR shadow recovery with detail uncrushing in dark zones", 0.70f),

    // 3. CREATIVE / DIGITAL (21-30)
    VHS("crt_21", "VHS Tape 1995", ProEffectCategory.CREATIVE, "Retro magnetic tape tracking lines, scanline jitter & CRT noise", 0.85f),
    GLITCH("crt_22", "RGB Glitch", ProEffectCategory.CREATIVE, "Dynamic RGB block shift displacement & sync-strip distortion", 0.80f),
    RGB_SPLIT("crt_23", "RGB Channel Split", ProEffectCategory.CREATIVE, "Horizontal red-cyan chromatic channel separation offset", 0.75f),
    CHROMATIC_ABERRATION("crt_24", "Chromatic Aberration", ProEffectCategory.CREATIVE, "Radial optical lens prism color fringe & edge dispersion", 0.70f),
    PIXELATE("crt_25", "8-Bit Pixelate", ProEffectCategory.CREATIVE, "Retro mosaic pixel downsampling & quantization grid", 0.65f),
    SCANLINES("crt_26", "CRT Scanlines", ProEffectCategory.CREATIVE, "Cathode ray tube horizontal phosphor raster lines", 0.75f),
    DIGITAL_NOISE("crt_27", "Digital Noise", ProEffectCategory.CREATIVE, "ISO sensor noise & dynamic granular texture overlay", 0.60f),
    CYBERPUNK("crt_28", "Cyberpunk 2077", ProEffectCategory.CREATIVE, "Neon magenta & electric cyan night city high-tech grade", 0.90f),
    NEON("crt_29", "Ultraviolet Neon", ProEffectCategory.CREATIVE, "UV electric high-frequency neon edge luminescence", 0.85f),
    MATRIX("crt_30", "Matrix Code", ProEffectCategory.CREATIVE, "Cyber emerald green monochrome tint & phosphor rain bloom", 0.90f),

    // 4. MOTION / CAMERA (31-40)
    MOTION_BLUR("mot_31", "Motion Blur", ProEffectCategory.MOTION, "Directional dynamic velocity blur & temporal frame smear", 0.70f),
    ZOOM_PULSE("mot_32", "Zoom Pulse", ProEffectCategory.MOTION, "Rhythmic dynamic punch zoom oscillation synced with tempo", 0.75f),
    SHAKE("mot_33", "Camera Shake", ProEffectCategory.MOTION, "Handheld camera velocity impulse & documentary action jolt", 0.70f),
    SMOOTH_SHAKE("mot_34", "Steadicam Shake", ProEffectCategory.MOTION, "Organic subtle floating motion with gentle gyro sway", 0.60f),
    CAMERA_PUSH("mot_35", "Camera Push-In", ProEffectCategory.MOTION, "Slow cinematic dolly zoom forward toward central subject", 0.80f),
    CAMERA_PULL("mot_36", "Camera Pull-Out", ProEffectCategory.MOTION, "Cinematic dolly reveal zooming backward to wide frame", 0.80f),
    SPIN("mot_37", "Centrifugal Spin", ProEffectCategory.MOTION, "Dynamic 360-degree rotational camera roll & vortex twist", 0.65f),
    KEN_BURNS("mot_38", "Ken Burns", ProEffectCategory.MOTION, "Classic documentary pan & scan across subject diagonal", 0.85f),
    PARALLAX("mot_39", "2.5D Parallax", ProEffectCategory.MOTION, "Multi-plane spatial depth shift & foreground displacement", 0.75f),
    DYNAMIC_ZOOM("mot_40", "Dynamic Zoom", ProEffectCategory.MOTION, "Continuous responsive framing zoom with ease in/out curve", 0.75f),

    // 5. STYLE / ARTISTIC (41-50)
    CARTOON("art_41", "Cartoon Toon", ProEffectCategory.ARTISTIC, "Toon shading, bold color quantization & dark contour outlines", 0.85f),
    SKETCH("art_42", "Architectural Sketch", ProEffectCategory.ARTISTIC, "Graphite line drawing & textured drafting paper background", 0.85f),
    COMIC("art_43", "Pop-Art Comic", ProEffectCategory.ARTISTIC, "Vintage comic halftone dot printing & high-contrast inks", 0.85f),
    POSTERIZE("art_44", "Posterize", ProEffectCategory.ARTISTIC, "Reduced tonal color levels & bold graphic screen-print look", 0.80f),
    OIL_PAINT("art_45", "Oil Painting", ProEffectCategory.ARTISTIC, "Impressionist pigment brushstroke texture & paint pooling", 0.80f),
    PENCIL("art_46", "Charcoal Pencil", ProEffectCategory.ARTISTIC, "Fine charcoal cross-hatching & tactile paper grain", 0.80f),
    DUOTONE("art_47", "Graphic Duotone", ProEffectCategory.ARTISTIC, "Two-tone gradient mapping in bold navy and radiant coral", 0.90f),
    NEGATIVE("art_48", "Film Negative", ProEffectCategory.ARTISTIC, "Inverted photographic color negative with luminescent tones", 1.0f),
    MIRROR("art_49", "Mirror Symmetry", ProEffectCategory.ARTISTIC, "Horizontal bilateral reflection creating surreal geometry", 0.90f),
    KALEIDOSCOPE("art_50", "Kaleidoscope", ProEffectCategory.ARTISTIC, "8-way radial kaleidoscopic mirror symmetry & mandala pattern", 0.90f);

    val intensity: Float get() = defaultIntensity

    companion object {
        fun findById(id: String): ProEffectType? = entries.find { it.id == id }
    }
}

/**
 * Non-destructive Instance of a Pro Effect applied to a clip
 */
data class ProEffectInstance(
    @SerializedName("id") val id: String = UUID.randomUUID().toString().take(8),
    @SerializedName("type") val type: ProEffectType = ProEffectType.CINEMATIC,
    @SerializedName("isEnabled") val isEnabled: Boolean = true,
    @SerializedName("intensity") val intensity: Float = type.defaultIntensity, // 0.0 to 1.0
    @SerializedName("speed") val speed: Float = 1.0f,     // 0.1 to 3.0
    @SerializedName("amount") val amount: Float = 1.0f,   // 0.0 to 2.0
    @SerializedName("radius") val radius: Float = 1.0f,   // 0.0 to 3.0
    @SerializedName("scale") val scale: Float = 1.0f,     // 0.5 to 2.0
    @SerializedName("opacity") val opacity: Float = 1.0f, // 0.0 to 1.0
    @SerializedName("blendMode") val blendMode: String = "Normal", // Normal, Multiply, Screen, Overlay, Soft Light
    @SerializedName("rotationDeg") val rotationDeg: Float = 0f, // -180 to +180
    @SerializedName("posX") val posX: Float = 0f,         // -100 to +100
    @SerializedName("posY") val posY: Float = 0f,         // -100 to +100
    @SerializedName("startMs") val startMs: Long = 0L,
    @SerializedName("endMs") val endMs: Long = Long.MAX_VALUE
) {
    fun isActiveAt(timeMs: Long): Boolean {
        return isEnabled && timeMs >= startMs && timeMs <= endMs
    }
}

/**
 * Computed Evaluation of the Pro Effect Stack at a given timestamp
 */
data class EvaluatedEffectState(
    val scaleX: Float = 1.0f,
    val scaleY: Float = 1.0f,
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val rotationZ: Float = 0f,
    val alpha: Float = 1.0f,
    val colorMatrix: FloatArray? = null,
    val activeOverlays: List<ProOverlayEffect> = emptyList()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as EvaluatedEffectState
        if (scaleX != other.scaleX || scaleY != other.scaleY) return false
        if (translationX != other.translationX || translationY != other.translationY) return false
        if (rotationZ != other.rotationZ || alpha != other.alpha) return false
        if (colorMatrix != null) {
            if (other.colorMatrix == null || !colorMatrix.contentEquals(other.colorMatrix)) return false
        } else if (other.colorMatrix != null) return false
        if (activeOverlays != other.activeOverlays) return false
        return true
    }

    override fun hashCode(): Int {
        var result = scaleX.hashCode()
        result = 31 * result + scaleY.hashCode()
        result = 31 * result + translationX.hashCode()
        result = 31 * result + translationY.hashCode()
        result = 31 * result + rotationZ.hashCode()
        result = 31 * result + alpha.hashCode()
        result = 31 * result + (colorMatrix?.contentHashCode() ?: 0)
        result = 31 * result + activeOverlays.hashCode()
        return result
    }
}

/**
 * Visual Overlay definitions rendered on Canvas
 */
sealed class ProOverlayEffect {
    data class Scanlines(val density: Float, val alpha: Float) : ProOverlayEffect()
    data class VhsNoise(val seed: Float, val trackingOffset: Float, val alpha: Float) : ProOverlayEffect()
    data class GlitchBands(val seed: Float, val intensity: Float, val sliceCount: Int) : ProOverlayEffect()
    data class LightLeak(val phase: Float, val intensity: Float, val warmHue: Boolean) : ProOverlayEffect()
    data class LensFlare(val positionX: Float, val positionY: Float, val intensity: Float) : ProOverlayEffect()
    data class HalftoneDots(val dotSize: Float, val alpha: Float) : ProOverlayEffect()
    data class SketchGrain(val strokeDensity: Float, val alpha: Float) : ProOverlayEffect()
    data class Vignette(val radius: Float, val darkness: Float) : ProOverlayEffect()
    data class DreamBloom(val dispersion: Float, val alpha: Float) : ProOverlayEffect()
    data class MirrorReflection(val isVertical: Boolean, val splitPos: Float) : ProOverlayEffect()
    data class KaleidoscopeSymmetry(val segments: Int, val rotation: Float) : ProOverlayEffect()
    data class PixelGrid(val pixelSizeDp: Float, val alpha: Float) : ProOverlayEffect()
}
