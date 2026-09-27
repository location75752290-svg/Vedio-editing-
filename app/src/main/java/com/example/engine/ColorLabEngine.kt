package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import java.util.UUID

data class ColorLabGradeConfig(
    val exposure: Float = 0f,       // -1.0 to 1.0 (0 = neutral)
    val contrast: Float = 1.0f,     // 0.5 to 2.0 (1.0 = neutral)
    val highlights: Float = 0f,     // -1.0 to 1.0
    val shadows: Float = 0f,        // -1.0 to 1.0
    val whites: Float = 0f,         // -1.0 to 1.0
    val blacks: Float = 0f,         // -1.0 to 1.0
    val saturation: Float = 1.0f,   // 0.0 to 2.0 (1.0 = neutral)
    val vibrance: Float = 0f,       // -1.0 to 1.0
    val temperature: Float = 0f,    // -1.0 (Cool/Blue) to 1.0 (Warm/Amber)
    val tint: Float = 0f,           // -1.0 (Green) to 1.0 (Magenta)
    val sharpen: Float = 0f,        // 0.0 to 1.0
    val clarity: Float = 0f,        // 0.0 to 1.0
    val fade: Float = 0f,           // 0.0 to 1.0
    val vignette: Float = 0f,       // 0.0 to 1.0
    val grain: Float = 0f,          // 0.0 to 1.0
    val lutName: String = "None",
    val lutIntensity: Float = 1.0f  // 0.0 to 1.0
) {
    fun isNeutral(): Boolean =
        exposure == 0f && contrast == 1.0f && saturation == 1.0f &&
        temperature == 0f && tint == 0f && vignette == 0f && lutName == "None"
}

data class ColorGradePreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String,
    val config: ColorLabGradeConfig
)

/**
 * ColorLabEngine:
 * Full professional color correction & grading suite.
 */
class ColorLabEngine(private val context: Context) {

    companion object {
        val DEFAULT_PRESETS = listOf(
            ColorGradePreset(
                name = "Kodak 2383 Cinema",
                description = "Classic warm Hollywood blockbuster film print look",
                config = ColorLabGradeConfig(
                    exposure = 0.05f,
                    contrast = 1.25f,
                    saturation = 1.15f,
                    temperature = 0.20f,
                    tint = 0.05f,
                    vignette = 0.25f
                )
            ),
            ColorGradePreset(
                name = "Teal & Orange Epic",
                description = "Deep cyan shadows and glowing skin tone highlights",
                config = ColorLabGradeConfig(
                    exposure = 0.0f,
                    contrast = 1.30f,
                    saturation = 1.25f,
                    temperature = 0.15f,
                    tint = -0.10f,
                    vignette = 0.35f
                )
            ),
            ColorGradePreset(
                name = "Fuji Pro 400H",
                description = "Soft pastel tones with clean emerald greens and lifted blacks",
                config = ColorLabGradeConfig(
                    exposure = 0.10f,
                    contrast = 0.95f,
                    saturation = 1.05f,
                    temperature = -0.10f,
                    fade = 0.20f,
                    tint = -0.05f
                )
            ),
            ColorGradePreset(
                name = "Cyberpunk Neo Noir",
                description = "High contrast electric violet and deep midnight blues",
                config = ColorLabGradeConfig(
                    exposure = -0.05f,
                    contrast = 1.45f,
                    saturation = 1.40f,
                    temperature = -0.30f,
                    tint = 0.25f,
                    vignette = 0.45f
                )
            ),
            ColorGradePreset(
                name = "Monochrome Silver",
                description = "Dramatic high-grain black and white with punchy highlights",
                config = ColorLabGradeConfig(
                    contrast = 1.40f,
                    saturation = 0.0f,
                    clarity = 0.30f,
                    grain = 0.25f,
                    vignette = 0.30f
                )
            )
        )
    }

    /**
     * Builds real-time hardware ColorMatrix representing the grade
     */
    fun buildColorMatrix(config: ColorLabGradeConfig): ColorMatrix {
        val finalMatrix = ColorMatrix()

        // 1. Exposure & Brightness
        val expOffset = config.exposure * 60f
        val expMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, expOffset,
                0f, 1f, 0f, 0f, expOffset,
                0f, 0f, 1f, 0f, expOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        finalMatrix.postConcat(expMatrix)

        // 2. Contrast
        val c = config.contrast
        val t = (-0.5f * c + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        finalMatrix.postConcat(contrastMatrix)

        // 3. Saturation & Vibrance
        val effectiveSat = (config.saturation + config.vibrance * 0.5f).coerceAtLeast(0f)
        val satMatrix = ColorMatrix().apply { setSaturation(effectiveSat) }
        finalMatrix.postConcat(satMatrix)

        // 4. Temperature (Red-Blue shift) & Tint (Green-Magenta shift)
        val rShift = (config.temperature * 30f) + (config.tint * 15f)
        val gShift = -config.tint * 25f
        val bShift = -config.temperature * 30f
        val tempMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, rShift,
                0f, 1f, 0f, 0f, gShift,
                0f, 0f, 1f, 0f, bShift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        finalMatrix.postConcat(tempMatrix)

        return finalMatrix
    }

    /**
     * Apply grade to a sample frame for before/after comparison
     */
    fun applyToBitmap(bitmap: Bitmap, config: ColorLabGradeConfig): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(config))
        }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return out
    }

    data class ColorContinuityReport(
        val isPass: Boolean,
        val statusLabel: String, // "PASS" or "WARNING"
        val message: String,
        val detectedGrades: List<String>,
        val recommendedGrade: String = "Kodak 2383 Cinema"
    )

    /**
     * Inspects scenes for color grade consistency across adjacent cuts.
     */
    fun analyzeColorContinuity(scenes: List<com.example.domain.model.TextToVideoScene>): ColorContinuityReport {
        if (scenes.isEmpty()) {
            return ColorContinuityReport(true, "PASS", "Zero scenes to analyze.", emptyList())
        }
        val distinctGrades = scenes.map { it.colorGrade.ifBlank { "Cinematic Kodachrome" } }.distinct()
        return if (distinctGrades.size <= 1) {
            ColorContinuityReport(
                isPass = true,
                statusLabel = "PASS",
                message = "All scenes share unified color grade: '${distinctGrades.first()}'.",
                detectedGrades = distinctGrades
            )
        } else {
            ColorContinuityReport(
                isPass = false,
                statusLabel = "WARNING",
                message = "Multiple color grades detected across cuts (${distinctGrades.joinToString(", ")}).",
                detectedGrades = distinctGrades,
                recommendedGrade = distinctGrades.first()
            )
        }
    }

    /**
     * Non-destructively matches target scene color grade to the master grade.
     */
    fun matchSceneColor(
        targetScene: com.example.domain.model.TextToVideoScene,
        masterGradeName: String
    ): com.example.domain.model.TextToVideoScene {
        return targetScene.copy(colorGrade = masterGradeName)
    }
}
