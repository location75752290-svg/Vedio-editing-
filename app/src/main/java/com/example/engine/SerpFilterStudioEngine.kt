package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 11-Channel Pro Color Grading Configuration used across Preview, Bitmap Export, and Media3 GL Export.
 * All sliders use intuitive -100..+100 (or 0..100 for unipolar) creator scales.
 */
data class SerpProGradeConfig(
    val brightness: Float = 0f,     // -100f .. +100f
    val contrast: Float = 0f,       // -100f .. +100f
    val saturation: Float = 0f,     // -100f .. +100f
    val temperature: Float = 0f,    // -100f .. +100f
    val tint: Float = 0f,           // -100f .. +100f (green <-> magenta)
    val highlights: Float = 0f,     // -100f .. +100f
    val shadows: Float = 0f,        // -100f .. +100f
    val sharpen: Float = 0f,        // 0f .. 100f
    val fade: Float = 0f,           // 0f .. 100f
    val vignette: Float = 0f,       // 0f .. 100f
    val grain: Float = 0f           // 0f .. 100f
) {
    fun hasAnyAdjustment(epsilon: Float = 0.01f): Boolean {
        return abs(brightness) > epsilon ||
            abs(contrast) > epsilon ||
            abs(saturation) > epsilon ||
            abs(temperature) > epsilon ||
            abs(tint) > epsilon ||
            abs(highlights) > epsilon ||
            abs(shadows) > epsilon ||
            sharpen > epsilon ||
            fade > epsilon ||
            vignette > epsilon ||
            grain > epsilon
    }

    fun combineWith(preset: SerpProGradeConfig, intensity: Float): SerpProGradeConfig {
        val t = intensity.coerceIn(0f, 1f)
        return SerpProGradeConfig(
            brightness = (brightness + preset.brightness * t).coerceIn(-100f, 100f),
            contrast = (contrast + preset.contrast * t).coerceIn(-100f, 100f),
            saturation = (saturation + preset.saturation * t).coerceIn(-100f, 100f),
            temperature = (temperature + preset.temperature * t).coerceIn(-100f, 100f),
            tint = (tint + preset.tint * t).coerceIn(-100f, 100f),
            highlights = (highlights + preset.highlights * t).coerceIn(-100f, 100f),
            shadows = (shadows + preset.shadows * t).coerceIn(-100f, 100f),
            sharpen = (sharpen + preset.sharpen * t).coerceIn(0f, 100f),
            fade = (fade + preset.fade * t).coerceIn(0f, 100f),
            vignette = (vignette + preset.vignette * t).coerceIn(0f, 100f),
            grain = (grain + preset.grain * t).coerceIn(0f, 100f)
        )
    }

    fun toLegacyPhotoAdjustments(): PhotoAdjustments {
        return PhotoAdjustments(
            brightness = brightness,
            contrast = (1f + contrast / 100f).coerceIn(0.25f, 2.5f),
            saturation = (1f + saturation / 100f).coerceIn(0f, 2.5f),
            warmth = (temperature / 2f).coerceIn(-50f, 50f),
            vignette = vignette,
            sharpness = sharpen
        )
    }

    companion object {
        fun fromLegacyValues(
            adjBrightness: Float,
            adjContrast: Float,
            adjSaturation: Float,
            adjWarmth: Float,
            adjTint: Float = 0f,
            adjHighlights: Float = 0f,
            adjShadows: Float = 0f,
            adjSharpen: Float = 0f,
            adjFade: Float = 0f,
            adjVignette: Float = 0f,
            adjGrain: Float = 0f
        ): SerpProGradeConfig {
            return SerpProGradeConfig(
                brightness = (adjBrightness * 1.4f).coerceIn(-100f, 100f),
                contrast = (adjContrast * 1.5f).coerceIn(-100f, 100f),
                saturation = (adjSaturation * 1.5f).coerceIn(-100f, 100f),
                temperature = (adjWarmth * 1.5f).coerceIn(-100f, 100f),
                tint = adjTint.coerceIn(-100f, 100f),
                highlights = adjHighlights.coerceIn(-100f, 100f),
                shadows = adjShadows.coerceIn(-100f, 100f),
                sharpen = adjSharpen.coerceIn(0f, 100f),
                fade = adjFade.coerceIn(0f, 100f),
                vignette = adjVignette.coerceIn(0f, 100f),
                grain = adjGrain.coerceIn(0f, 100f)
            )
        }
    }
}

/**
 * Full specification for each of the 15 SERP HD Pro studio filters.
 */
data class SerpFilterSpec(
    val id: String,
    val name: String,
    val category: String = "SERP HD Pro",
    val badge: String = "SERP HD PRO",
    val description: String,
    val previewGradient: List<Color>,
    val baseMatrix: FloatArray,
    val defaultGrade: SerpProGradeConfig = SerpProGradeConfig()
) {
    fun toVisionCutSpec(): VisionCutFilterSpec {
        return VisionCutFilterSpec(
            id = id,
            name = name,
            category = category,
            description = description,
            previewGradient = previewGradient,
            baseMatrix = baseMatrix
        )
    }
}

/**
 * Non-destructive per-clip / per-filter state container for independent filter intensities & reset.
 */
data class PerClipSerpFilterState(
    val clipId: String = "clip_0",
    val activeFilterId: String = "Normal",
    val intensity: Float = 1.0f,
    val perFilterIntensities: Map<String, Float> = emptyMap(),
    val adjustments: SerpProGradeConfig = SerpProGradeConfig(),
    val compareOriginal: Boolean = false
) {
    fun selectFilter(newFilterId: String, defaultIntensity: Float = 1.0f): PerClipSerpFilterState {
        val updatedMap = perFilterIntensities.toMutableMap()
        if (!activeFilterId.equals("Normal", ignoreCase = true) && !activeFilterId.equals("normal", ignoreCase = true)) {
            updatedMap[activeFilterId] = intensity
        }
        val restoredIntensity = if (newFilterId.equals("Normal", ignoreCase = true)) {
            1.0f
        } else {
            updatedMap[newFilterId] ?: defaultIntensity
        }
        return copy(
            activeFilterId = newFilterId,
            intensity = restoredIntensity.coerceIn(0f, 1f),
            perFilterIntensities = updatedMap,
            compareOriginal = false
        )
    }

    fun updateIntensity(newIntensity: Float): PerClipSerpFilterState {
        val clamped = newIntensity.coerceIn(0f, 1f)
        val updatedMap = perFilterIntensities.toMutableMap()
        if (!activeFilterId.equals("Normal", ignoreCase = true)) {
            updatedMap[activeFilterId] = clamped
        }
        return copy(intensity = clamped, perFilterIntensities = updatedMap)
    }

    fun resetFilterOnly(): PerClipSerpFilterState {
        val updatedMap = perFilterIntensities.toMutableMap().apply { remove(activeFilterId) }
        return copy(
            activeFilterId = "Normal",
            intensity = 1.0f,
            perFilterIntensities = updatedMap,
            compareOriginal = false
        )
    }

    fun resetAll(): PerClipSerpFilterState {
        return PerClipSerpFilterState(clipId = clipId)
    }
}

/**
 * SharedPreferences-backed favorites persistence for SERP HD Pro filters.
 */
object SerpFavoritesStore {
    private const val PREFS_NAME = "storyforge_serp_filters_prefs"
    private const val KEY_FAVORITES = "favorite_serp_filter_ids"

    fun loadFavorites(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavorite(context: Context, filterId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet(KEY_FAVORITES, emptySet()) ?: emptySet()).toMutableSet()
        if (current.contains(filterId)) {
            current.remove(filterId)
        } else {
            current.add(filterId)
        }
        prefs.edit().putStringSet(KEY_FAVORITES, current).apply()
        return current.toSet()
    }
}

/**
 * Core SERP HD Pro Filter Studio Engine.
 * Provides:
 * - The 15 signature SERP HD Pro LUT-inspired 4x5 + tone grades
 * - Legacy filter ID resolution for VCP backward compatibility
 * - Blended 4x5 Android ColorMatrix & OpenGL 4x4 column-major conversion for Media3
 * - Real pixel-level highlights/shadows/sharpen/fade/grain/vignette processor for Bitmaps
 */
object SerpFilterStudioEngine {

    val IDENTITY_MATRIX = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    val NORMAL_IDENTITY_SPEC = SerpFilterSpec(
        id = "normal",
        name = "Normal",
        category = "Original",
        badge = "RAW",
        description = "Original ungraded capture without color shift",
        previewGradient = listOf(Color(0xFF4A5568), Color(0xFF2D3748)),
        baseMatrix = IDENTITY_MATRIX,
        defaultGrade = SerpProGradeConfig()
    )

    val SERP_PRO_FILTERS: List<SerpFilterSpec> = listOf(
        SerpFilterSpec(
            id = "serp_cinematic_pro",
            name = "SERP Cinematic Pro",
            description = "Balanced motion-picture contrast with deep clean shadows and natural skin",
            previewGradient = listOf(Color(0xFF1F3A52), Color(0xFFD9915B)),
            baseMatrix = floatArrayOf(
                1.14f, 0.04f, -0.06f, 0f, 4f,
                0.00f, 1.09f, 0.03f, 0f, 2f,
                -0.07f, 0.06f, 1.12f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 12f,
                highlights = -12f,
                shadows = 8f,
                sharpen = 14f,
                vignette = 16f
            )
        ),
        SerpFilterSpec(
            id = "serp_hdr_ultra",
            name = "SERP HDR Ultra",
            description = "Expanded dynamic range with lifted shadow detail and crisp clarity",
            previewGradient = listOf(Color(0xFF00C6FF), Color(0xFF0072FF)),
            baseMatrix = floatArrayOf(
                1.16f, -0.02f, -0.02f, 0f, 8f,
                -0.02f, 1.16f, -0.02f, 0f, 8f,
                -0.02f, -0.02f, 1.18f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 10f,
                saturation = 14f,
                highlights = -26f,
                shadows = 28f,
                sharpen = 26f
            )
        ),
        SerpFilterSpec(
            id = "serp_hollywood_gold",
            name = "SERP Hollywood Gold",
            description = "Luminous golden hour highlights paired with sculpted filmic depth",
            previewGradient = listOf(Color(0xFFFFD54F), Color(0xFFE65100)),
            baseMatrix = floatArrayOf(
                1.24f, 0.06f, -0.04f, 0f, 12f,
                0.02f, 1.12f, 0.01f, 0f, 5f,
                -0.12f, 0.02f, 0.90f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 10f,
                temperature = 18f,
                highlights = 10f,
                shadows = -8f,
                vignette = 14f
            )
        ),
        SerpFilterSpec(
            id = "serp_natural_skin",
            name = "SERP Natural Skin",
            description = "True-to-life portrait color science protecting natural skin undertones",
            previewGradient = listOf(Color(0xFFFFD8C2), Color(0xFFD98A6C)),
            baseMatrix = floatArrayOf(
                1.07f, 0.03f, 0.01f, 0f, 7f,
                0.02f, 1.05f, 0.02f, 0f, 5f,
                0.01f, 0.02f, 1.02f, 0f, 3f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                brightness = 4f,
                temperature = 6f,
                tint = 4f,
                highlights = -10f,
                shadows = 14f
            )
        ),
        SerpFilterSpec(
            id = "serp_portrait_glow",
            name = "SERP Portrait Glow",
            description = "Soft editorial highlight radiance and silky complexion balance",
            previewGradient = listOf(Color(0xFFFFC1CC), Color(0xFFFF8A80)),
            baseMatrix = floatArrayOf(
                1.14f, 0.05f, 0.04f, 0f, 13f,
                0.04f, 1.11f, 0.04f, 0f, 11f,
                0.04f, 0.04f, 1.08f, 0f, 9f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                brightness = 8f,
                highlights = 14f,
                shadows = 16f,
                fade = 8f,
                vignette = 10f
            )
        ),
        SerpFilterSpec(
            id = "serp_dark_cinema",
            name = "SERP Dark Cinema",
            description = "Low-key thriller palette with deep obsidian blacks and cool steel highlights",
            previewGradient = listOf(Color(0xFF1C2833), Color(0xFF566573)),
            baseMatrix = floatArrayOf(
                1.18f, -0.04f, -0.04f, 0f, -12f,
                -0.02f, 1.16f, 0.02f, 0f, -12f,
                0.00f, 0.04f, 1.24f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                brightness = -6f,
                contrast = 22f,
                saturation = -14f,
                shadows = -22f,
                vignette = 28f
            )
        ),
        SerpFilterSpec(
            id = "serp_vintage_film",
            name = "SERP Vintage Film",
            description = "Authentic 35mm film emulsion with warm highlights, matte shadows, and fine grain",
            previewGradient = listOf(Color(0xFFC68B59), Color(0xFF6B4226)),
            baseMatrix = floatArrayOf(
                1.08f, 0.09f, 0.02f, 0f, 12f,
                0.04f, 1.02f, 0.02f, 0f, 8f,
                -0.09f, 0.02f, 0.84f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                temperature = 14f,
                fade = 22f,
                grain = 22f,
                vignette = 18f
            )
        ),
        SerpFilterSpec(
            id = "serp_teal_orange",
            name = "SERP Teal Orange",
            description = "Iconic blockbuster separation: cyan-teal shadows and punchy amber highlights",
            previewGradient = listOf(Color(0xFFFF7043), Color(0xFF00897B)),
            baseMatrix = floatArrayOf(
                1.28f, -0.05f, -0.14f, 0f, 10f,
                -0.04f, 1.08f, 0.08f, 0f, -2f,
                -0.18f, 0.14f, 1.26f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 16f,
                saturation = 10f,
                highlights = -8f,
                vignette = 12f
            )
        ),
        SerpFilterSpec(
            id = "serp_cyber_neon",
            name = "SERP Cyber Neon",
            description = "High-energy nocturnal magenta and electric cyan neon studio grade",
            previewGradient = listOf(Color(0xFFFF007F), Color(0xFF00E5FF)),
            baseMatrix = floatArrayOf(
                1.36f, -0.14f, 0.08f, 0f, 10f,
                -0.10f, 1.18f, 0.24f, 0f, -4f,
                0.20f, 0.06f, 1.46f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 18f,
                saturation = 20f,
                tint = 16f,
                sharpen = 18f
            )
        ),
        SerpFilterSpec(
            id = "serp_moody_blue",
            name = "SERP Moody Blue",
            description = "Nordic twilight atmosphere with deep cobalt shadows and crisp highlights",
            previewGradient = listOf(Color(0xFF1565C0), Color(0xFF0D1B2A)),
            baseMatrix = floatArrayOf(
                0.84f, 0.00f, 0.02f, 0f, -10f,
                0.00f, 1.02f, 0.05f, 0f, 0f,
                0.06f, 0.10f, 1.34f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 12f,
                temperature = -20f,
                shadows = -10f,
                vignette = 20f
            )
        ),
        SerpFilterSpec(
            id = "serp_sunset_warm",
            name = "SERP Sunset Warm",
            description = "Sun-drenched amber horizon warmth with vibrant crimson midtones",
            previewGradient = listOf(Color(0xFFFF5722), Color(0xFFFFC107)),
            baseMatrix = floatArrayOf(
                1.32f, 0.04f, -0.02f, 0f, 18f,
                0.02f, 1.10f, -0.02f, 0f, 8f,
                -0.12f, -0.08f, 0.80f, 0f, -16f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                saturation = 12f,
                temperature = 24f,
                highlights = -8f
            )
        ),
        SerpFilterSpec(
            id = "serp_crystal_clear",
            name = "SERP Crystal Clear",
            description = "Razor-sharp clean commercial look with pure neutral whites and micro-contrast",
            previewGradient = listOf(Color(0xFFE0F7FA), Color(0xFF4DD0E1)),
            baseMatrix = floatArrayOf(
                1.18f, -0.03f, -0.03f, 0f, 6f,
                -0.03f, 1.18f, -0.03f, 0f, 6f,
                -0.03f, -0.03f, 1.20f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                brightness = 4f,
                contrast = 14f,
                sharpen = 36f
            )
        ),
        SerpFilterSpec(
            id = "serp_matte_pro",
            name = "SERP Matte Pro",
            description = "Modern editorial matte aesthetic with lifted shadows and soft pastel roll-off",
            previewGradient = listOf(Color(0xFF78909C), Color(0xFFCFD8DC)),
            baseMatrix = floatArrayOf(
                0.96f, 0.04f, 0.04f, 0f, 12f,
                0.04f, 0.96f, 0.04f, 0f, 12f,
                0.04f, 0.04f, 0.98f, 0f, 13f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = -10f,
                saturation = -16f,
                fade = 34f,
                grain = 10f
            )
        ),
        SerpFilterSpec(
            id = "serp_luxury_contrast",
            name = "SERP Luxury Contrast",
            description = "High-fashion glossy richness with deep blacks and sculpted specular punch",
            previewGradient = listOf(Color(0xFFD4AF37), Color(0xFF1A1A1A)),
            baseMatrix = floatArrayOf(
                1.30f, -0.06f, -0.06f, 0f, -8f,
                -0.06f, 1.28f, -0.06f, 0f, -8f,
                -0.06f, -0.06f, 1.26f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 26f,
                saturation = 8f,
                highlights = 12f,
                shadows = -18f,
                sharpen = 22f,
                vignette = 22f
            )
        ),
        SerpFilterSpec(
            id = "serp_bw_pro",
            name = "SERP Black & White Pro",
            description = "Dramatic Leica-style silver monochrome with deep blacks and crisp tonal separation",
            previewGradient = listOf(Color(0xFFE2E8F0), Color(0xFF1E293B)),
            baseMatrix = floatArrayOf(
                0.36f, 0.72f, 0.14f, 0f, -12f,
                0.36f, 0.72f, 0.14f, 0f, -12f,
                0.36f, 0.72f, 0.14f, 0f, -12f,
                0f, 0f, 0f, 1f, 0f
            ),
            defaultGrade = SerpProGradeConfig(
                contrast = 22f,
                sharpen = 20f,
                vignette = 22f,
                grain = 14f
            )
        )
    )

    private val legacyAliasMap = mapOf(
        "4k_cinema_gold" to "serp_hollywood_gold",
        "4k_hdr_bloom" to "serp_hdr_ultra",
        "4k_studio_port" to "serp_natural_skin",
        "4k_sunset_glow" to "serp_sunset_warm",
        "4k_vintage_chrome" to "serp_vintage_film",
        "4k_cyber_neon" to "serp_cyber_neon",
        "4k_glacial_cold" to "serp_moody_blue",
        "4k_forest_mist" to "serp_cinematic_pro",
        "4k_matte_noir" to "serp_bw_pro",
        "4k_rose_dream" to "serp_portrait_glow",
        "4k_emerald_film" to "serp_cinematic_pro",
        "4k_classic_lomo" to "serp_luxury_contrast",
        "4k_moody_teal" to "serp_teal_orange",
        "4k_pastel_breeze" to "serp_matte_pro",
        "4k_hollywood_orange" to "serp_teal_orange",
        "4k_royal_velvet" to "serp_dark_cinema",
        "4k_soft_velvet" to "serp_portrait_glow",
        "4k_cozy_cabin" to "serp_vintage_film",
        "4k_arctic_ice" to "serp_crystal_clear",
        "4k_dynamic_vivid" to "serp_hdr_ultra",
        "film" to "serp_cinematic_pro",
        "blockbuster" to "serp_teal_orange",
        "warm" to "serp_sunset_warm",
        "cold" to "serp_moody_blue",
        "vintage" to "serp_vintage_film",
        "glow" to "serp_portrait_glow",
        "smooth" to "serp_natural_skin",
        "white" to "serp_crystal_clear",
        "pink" to "serp_portrait_glow",
        "dream" to "serp_portrait_glow",
        "cyberpunk" to "serp_cyber_neon",
        "neon" to "serp_cyber_neon",
        "retro" to "serp_vintage_film",
        "bw" to "serp_bw_pro",
        "b&w" to "serp_bw_pro",
        "clarity" to "serp_hdr_ultra",
        "faded_glory" to "serp_matte_pro",
        "cozy_warmth" to "serp_hollywood_gold",
        "ocean_breeze" to "serp_moody_blue",
        "sepia_vintage" to "serp_vintage_film",
        "crimson_vibe" to "serp_sunset_warm",
        "polaroid_1984" to "serp_vintage_film",
        "noir_classic" to "serp_bw_pro",
        "candy_pop" to "serp_cyber_neon",
        "autumn_leaves" to "serp_sunset_warm",
        "urban_concrete" to "serp_dark_cinema",
        "misty_morning" to "serp_matte_pro",
        "desert_sand" to "serp_hollywood_gold",
        "midnight_blue" to "serp_moody_blue",
        "neon_sunset" to "serp_cyber_neon"
    )

    fun findSerpFilter(filterIdOrName: String): SerpFilterSpec {
        val trimmed = filterIdOrName.trim()
        if (trimmed.isEmpty() || trimmed.equals("normal", ignoreCase = true) || trimmed.equals("original", ignoreCase = true)) {
            return NORMAL_IDENTITY_SPEC
        }
        SERP_PRO_FILTERS.firstOrNull {
            it.id.equals(trimmed, ignoreCase = true) || it.name.equals(trimmed, ignoreCase = true)
        }?.let { return it }

        val mappedId = legacyAliasMap[trimmed.lowercase()]
        if (mappedId != null) {
            SERP_PRO_FILTERS.firstOrNull { it.id == mappedId }?.let { return it }
        }
        return SERP_PRO_FILTERS.first()
    }

    /**
     * Computes the blended 4x5 Android ColorMatrix combining filter baseMatrix (scaled by intensity)
     * and full SerpProGradeConfig (preset default grade + user adjustments).
     */
    fun computeBlendedColorMatrix4x5(
        filterId: String,
        intensity: Float = 1.0f,
        adjustments: SerpProGradeConfig = SerpProGradeConfig(),
        includeFilterTonePreset: Boolean = true
    ): FloatArray {
        val spec = findSerpFilter(filterId)
        val t = if (spec.id == "normal") 0f else intensity.coerceIn(0f, 1f)
        val effectiveGrade = if (includeFilterTonePreset && spec.id != "normal") {
            adjustments.combineWith(spec.defaultGrade, t)
        } else {
            adjustments
        }

        val blended = FloatArray(20)
        for (i in 0 until 20) {
            blended[i] = IDENTITY_MATRIX[i] + t * (spec.baseMatrix[i] - IDENTITY_MATRIX[i])
        }

        val cm = ColorMatrix(blended)

        // Saturation (-100..+100 -> 0..2)
        if (abs(effectiveGrade.saturation) > 0.01f) {
            val sat = (1f + effectiveGrade.saturation / 100f).coerceIn(0f, 2.2f)
            cm.postConcat(ColorMatrix().apply { setSaturation(sat) })
        }

        // Contrast (-100..+100 -> 0.2..2.2)
        if (abs(effectiveGrade.contrast) > 0.01f) {
            val c = (1f + effectiveGrade.contrast / 100f).coerceIn(0.2f, 2.2f)
            val offset = (1f - c) * 128f
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, offset,
                        0f, c, 0f, 0f, offset,
                        0f, 0f, c, 0f, offset,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Brightness (-100..+100)
        if (abs(effectiveGrade.brightness) > 0.01f) {
            val b = effectiveGrade.brightness * 0.9f
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, b,
                        0f, 1f, 0f, 0f, b,
                        0f, 0f, 1f, 0f, b,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Temperature (-100..+100: warm amber vs cool blue)
        if (abs(effectiveGrade.temperature) > 0.01f) {
            val w = effectiveGrade.temperature * 0.45f
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, w * 0.85f,
                        0f, 1f, 0f, 0f, w * 0.22f,
                        0f, 0f, 1f, 0f, -w * 0.90f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Tint (-100..+100: negative = green, positive = magenta)
        if (abs(effectiveGrade.tint) > 0.01f) {
            val gTint = effectiveGrade.tint * 0.35f
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, gTint * 0.45f,
                        0f, 1f, 0f, 0f, -gTint * 0.70f,
                        0f, 0f, 1f, 0f, gTint * 0.55f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Fade (0..100: lifted black floor)
        if (effectiveGrade.fade > 0.01f) {
            val f = (effectiveGrade.fade / 100f).coerceIn(0f, 1f)
            val lift = f * 38f
            val scale = 1f - f * 0.14f
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, lift,
                        0f, scale, 0f, 0f, lift,
                        0f, 0f, scale, 0f, lift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        return cm.array
    }

    /**
     * Converts Android 4x5 row-major ColorMatrix (translations in 0..255) into a
     * 4x4 column-major OpenGL RGBA matrix (translations normalized to -1..+1) required by
     * Media3 `RgbMatrix.getMatrix(presentationTimeUs, useHdr)`.
     */
    fun toMedia3ColumnMajor4x4Matrix(rowMajor4x5: FloatArray): FloatArray {
        require(rowMajor4x5.size >= 20) { "Expected 20-element 4x5 ColorMatrix" }
        return floatArrayOf(
            // Column 0 (Red contributions across R, G, B, A)
            rowMajor4x5[0],
            rowMajor4x5[5],
            rowMajor4x5[10],
            rowMajor4x5[15],
            // Column 1 (Green contributions)
            rowMajor4x5[1],
            rowMajor4x5[6],
            rowMajor4x5[11],
            rowMajor4x5[16],
            // Column 2 (Blue contributions)
            rowMajor4x5[2],
            rowMajor4x5[7],
            rowMajor4x5[12],
            rowMajor4x5[17],
            // Column 3 (Normalized translation offsets in [-1, 1] + alpha preserve)
            rowMajor4x5[4] / 255f,
            rowMajor4x5[9] / 255f,
            rowMajor4x5[14] / 255f,
            rowMajor4x5[18]
        )
    }

    /**
     * Real pixel-accurate processor applying all 11 pro adjustments + active SERP preset
     * (ColorMatrix + highlights/shadows curve + sharpen + fade + vignette + film grain).
     */
    fun applySerpGradeToBitmap(
        source: Bitmap,
        filterId: String,
        intensity: Float = 1.0f,
        adjustments: SerpProGradeConfig = SerpProGradeConfig(),
        includeFilterTonePreset: Boolean = true,
        applySharpen: Boolean = true
    ): Bitmap {
        val width = source.width.coerceAtLeast(1)
        val height = source.height.coerceAtLeast(1)
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val spec = findSerpFilter(filterId)
        val t = if (spec.id == "normal") 0f else intensity.coerceIn(0f, 1f)
        val effectiveGrade = if (includeFilterTonePreset && spec.id != "normal") {
            adjustments.combineWith(spec.defaultGrade, t)
        } else {
            adjustments
        }

        val matrixArray = computeBlendedColorMatrix4x5(
            filterId = filterId,
            intensity = intensity,
            adjustments = adjustments,
            includeFilterTonePreset = includeFilterTonePreset
        )
        paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(matrixArray))
        canvas.drawBitmap(source, 0f, 0f, paint)

        val needsToneOrGrain = abs(effectiveGrade.highlights) > 0.5f ||
            abs(effectiveGrade.shadows) > 0.5f ||
            effectiveGrade.grain > 0.5f

        if (needsToneOrGrain) {
            applyToneAndGrainInPlace(output, effectiveGrade)
        }

        if (applySharpen && effectiveGrade.sharpen > 1f && width >= 3 && height >= 3) {
            applySharpenInPlace(output, (effectiveGrade.sharpen / 100f).coerceIn(0f, 1f))
        }

        if (effectiveGrade.vignette > 0.5f) {
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val radius = hypot(width / 2.0, height / 2.0).toFloat().coerceAtLeast(1f)
            val alphaPercent = (effectiveGrade.vignette / 100f).coerceIn(0f, 1f)
            vignettePaint.shader = RadialGradient(
                width / 2f,
                height / 2f,
                radius,
                intArrayOf(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.argb((alphaPercent * 205).toInt(), 0, 0, 0)
                ),
                floatArrayOf(0.42f, 1.0f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)
        }

        return output
    }

    private fun applyToneAndGrainInPlace(bitmap: Bitmap, grade: SerpProGradeConfig) {
        val w = bitmap.width
        val h = bitmap.height
        val total = w * h
        val pixels = IntArray(total)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val hiShift = (grade.highlights / 100f).coerceIn(-1f, 1f) * 58f
        val shShift = (grade.shadows / 100f).coerceIn(-1f, 1f) * 62f
        val grainStrength = (grade.grain / 100f).coerceIn(0f, 1f) * 26f
        val hasTone = abs(hiShift) > 0.25f || abs(shShift) > 0.25f
        val hasGrain = grainStrength > 0.25f

        for (idx in 0 until total) {
            val c = pixels[idx]
            val a = (c ushr 24) and 0xFF
            var r = (c ushr 16) and 0xFF
            var g = (c ushr 8) and 0xFF
            var b = c and 0xFF

            if (hasTone) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                val hiWeight = lum * lum * (3f - 2f * lum)
                val invLum = 1f - lum
                val shWeight = invLum * invLum * (3f - 2f * invLum)
                val delta = (hiShift * hiWeight + shShift * shWeight).roundToInt()
                if (delta != 0) {
                    r = (r + delta).coerceIn(0, 255)
                    g = (g + delta).coerceIn(0, 255)
                    b = (b + delta).coerceIn(0, 255)
                }
            }

            if (hasGrain) {
                // Fast deterministic pseudo-random per pixel index so previews remain stable cleanly
                var hash = idx * 0x27d4eb2d
                hash = (hash xor (hash ushr 15)) * -2048144789
                hash = hash xor (hash ushr 13)
                val norm = ((hash and 0xFFFF) / 32767.5f) - 1f
                val grainDelta = (norm * grainStrength).roundToInt()
                r = (r + grainDelta).coerceIn(0, 255)
                g = (g + grainDelta).coerceIn(0, 255)
                b = (b + grainDelta).coerceIn(0, 255)
            }

            pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun applySharpenInPlace(bitmap: Bitmap, amount01: Float) {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 3 || h < 3 || amount01 <= 0.01f) return
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        val dst = src.copyOf()
        val strength = amount01 * 0.65f

        for (y in 1 until h - 1) {
            val rowOffset = y * w
            for (x in 1 until w - 1) {
                val i = rowOffset + x
                val c = src[i]
                val a = (c ushr 24) and 0xFF
                val rC = (c ushr 16) and 0xFF
                val gC = (c ushr 8) and 0xFF
                val bC = c and 0xFF

                val up = src[i - w]
                val dn = src[i + w]
                val lf = src[i - 1]
                val rt = src[i + 1]

                val rBlur = (((up ushr 16) and 0xFF) + ((dn ushr 16) and 0xFF) + ((lf ushr 16) and 0xFF) + ((rt ushr 16) and 0xFF)) / 4
                val gBlur = (((up ushr 8) and 0xFF) + ((dn ushr 8) and 0xFF) + ((lf ushr 8) and 0xFF) + ((rt ushr 8) and 0xFF)) / 4
                val bBlur = ((up and 0xFF) + (dn and 0xFF) + (lf and 0xFF) + (rt and 0xFF)) / 4

                val rOut = (rC + ((rC - rBlur) * strength).roundToInt()).coerceIn(0, 255)
                val gOut = (gC + ((gC - gBlur) * strength).roundToInt()).coerceIn(0, 255)
                val bOut = (bC + ((bC - bBlur) * strength).roundToInt()).coerceIn(0, 255)

                dst[i] = (a shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
            }
        }
        bitmap.setPixels(dst, 0, w, 0, 0, w, h)
    }

    /**
     * Generates a cached pixel-processed thumbnail bitmap for a specific SERP filter so each
     * thumbnail renders real distinct grading from the supplied portrait or frame bitmap.
     */
    fun renderDistinctFilterThumbnail(
        baseBitmap: Bitmap,
        filterId: String,
        cache: LruCache<String, Bitmap>? = null
    ): Bitmap {
        val cacheKey = "serp_thumb_${filterId}_${baseBitmap.hashCode()}_${baseBitmap.width}x${baseBitmap.height}"
        cache?.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val graded = applySerpGradeToBitmap(
            source = baseBitmap,
            filterId = filterId,
            intensity = 1.0f,
            adjustments = SerpProGradeConfig(),
            includeFilterTonePreset = true,
            applySharpen = true
        )
        cache?.put(cacheKey, graded)
        return graded
    }

    /**
     * Generates all 15 distinct filter preview bitmaps at once (useful for batch tests and prewarm).
     */
    fun generateAll15FilterThumbnails(
        baseBitmap: Bitmap,
        cache: LruCache<String, Bitmap>? = null
    ): Map<String, Bitmap> {
        return SERP_PRO_FILTERS.associate { spec ->
            spec.id to renderDistinctFilterThumbnail(baseBitmap, spec.id, cache)
        }
    }
}
