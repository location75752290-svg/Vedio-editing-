package com.example.engine

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream

/**
 * Filter Specification for StoryForge
 * Shared between Video Editor, Photo Editor, and SERP HD Pro Filter Studio.
 */
data class VisionCutFilterSpec(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val previewGradient: List<Color>,
    val baseMatrix: FloatArray
)

data class PhotoAdjustments(
    val brightness: Float = 0f,    // -100 to +100
    val contrast: Float = 1f,      // 0.25 to 2.5
    val saturation: Float = 1f,    // 0.0 to 2.5
    val warmth: Float = 0f,        // -50 to +50
    val vignette: Float = 0f,      // 0 to 100
    val sharpness: Float = 0f,     // 0 to 100
    val tint: Float = 0f,          // -100 to +100
    val highlights: Float = 0f,    // -100 to +100
    val shadows: Float = 0f,       // -100 to +100
    val fade: Float = 0f,          // 0 to 100
    val grain: Float = 0f          // 0 to 100
) {
    fun toSerpGradeConfig(): SerpProGradeConfig {
        return SerpProGradeConfig(
            brightness = brightness,
            contrast = ((contrast - 1f) * 100f).coerceIn(-100f, 100f),
            saturation = ((saturation - 1f) * 100f).coerceIn(-100f, 100f),
            temperature = (warmth * 2f).coerceIn(-100f, 100f),
            tint = tint.coerceIn(-100f, 100f),
            highlights = highlights.coerceIn(-100f, 100f),
            shadows = shadows.coerceIn(-100f, 100f),
            sharpen = sharpness.coerceIn(0f, 100f),
            fade = fade.coerceIn(0f, 100f),
            vignette = vignette.coerceIn(0f, 100f),
            grain = grain.coerceIn(0f, 100f)
        )
    }
}

/**
 * Unified Filter & GPU Color Engine for StoryForge.
 * Delegates filter catalog and grading math to SerpFilterStudioEngine (15 SERP HD Pro Filters)
 * while maintaining full backwards-compatibility with legacy filter IDs and PhotoAdjustments.
 */
object VisionCutFilterEngine {

    val IDENTITY_MATRIX = SerpFilterStudioEngine.IDENTITY_MATRIX

    // Exactly 15 SERP HD Pro Filters
    val ALL_15_FILTERS: List<VisionCutFilterSpec> =
        SerpFilterStudioEngine.SERP_PRO_FILTERS.map { it.toVisionCutSpec() }

    fun findFilter(filterId: String): VisionCutFilterSpec {
        return SerpFilterStudioEngine.findSerpFilter(filterId).toVisionCutSpec()
    }

    fun getBlendedMatrix(
        filterId: String,
        intensity: Float = 1.0f,
        adjustments: PhotoAdjustments = PhotoAdjustments()
    ): FloatArray {
        return SerpFilterStudioEngine.computeBlendedColorMatrix4x5(
            filterId = filterId,
            intensity = intensity,
            adjustments = adjustments.toSerpGradeConfig(),
            includeFilterTonePreset = true
        )
    }

    fun applyFilterToBitmap(
        sourceBitmap: Bitmap,
        filterId: String,
        intensity: Float = 1.0f,
        adjustments: PhotoAdjustments = PhotoAdjustments()
    ): Bitmap {
        return SerpFilterStudioEngine.applySerpGradeToBitmap(
            source = sourceBitmap,
            filterId = filterId,
            intensity = intensity,
            adjustments = adjustments.toSerpGradeConfig(),
            includeFilterTonePreset = true,
            applySharpen = true
        )
    }

    fun saveBitmapToFile(bitmap: Bitmap, targetFile: File, quality: Int = 95): Boolean {
        return try {
            FileOutputStream(targetFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
