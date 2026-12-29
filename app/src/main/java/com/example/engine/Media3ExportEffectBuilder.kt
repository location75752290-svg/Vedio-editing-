package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextureOverlay
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Parameter bundle for constructing Media3 1.5.1 video export effects cleanly and deterministically.
 */
data class Media3VideoExportSpec(
    val filterId: String = "Normal",
    val filterIntensity: Float = 1.0f,
    val grade: SerpProGradeConfig = SerpProGradeConfig(),
    val speed: Float = 1.0f,
    val transition: String = "",
    val cropRatio: String = "Original",
    val cropScale: Float = 1.0f,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val resolution: String = "1080p",
    val selectedCapCutFx: String = "None",
    val bgBlurAmount: Float = 0f,
    val pipOverlayBitmap: Bitmap? = null,
    val freezeFrameBitmap: Bitmap? = null,
    val freezeFrameOverlayEnabled: Boolean = false,
    val proColorGrading: ColorGradingConfig? = null,
    val clipEffects: com.example.domain.model.ClipEffectsConfig? = null,
    val fadeInDurationMs: Long = 0L,
    val fadeOutDurationMs: Long = 0L,
    val clipDurationMs: Long = 0L
)

/**
 * Media3 RgbMatrix wrapping SerpFilterStudioEngine's 4x4 column-major color transform.
 */
@OptIn(UnstableApi::class)
class SerpRgbMatrixEffect(
    val filterId: String,
    val intensity: Float,
    private val columnMajor4x4: FloatArray
) : RgbMatrix {
    init {
        require(columnMajor4x4.size == 16) { "Expected 4x4 column-major matrix (16 floats)" }
    }

    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        return columnMajor4x4
    }

    fun matrixCopy(): FloatArray = columnMajor4x4.copyOf()
}

/**
 * Builds real Media3 1.5.1 Effect chains for MP4 Transformer rendering.
 */
@OptIn(UnstableApi::class)
object Media3ExportEffectBuilder {

    fun buildCoreVideoEffects(
        spec: Media3VideoExportSpec,
        overlayWidth: Int = 1080,
        overlayHeight: Int = 1920
    ): MutableList<Effect> {
        val effects = mutableListOf<Effect>()

        // 1. Transform: Rotation, Horizontal/Vertical Flip, Free Crop Scale
        val normalizedRot = ((spec.rotationDegrees % 360f) + 360f) % 360f
        val needsScaleX = if (spec.flipHorizontal) -1f else 1f
        val needsScaleY = if (spec.flipVertical) -1f else 1f
        val freeScale = if (spec.cropRatio == "Free" && spec.cropScale != 1.0f) {
            spec.cropScale.coerceIn(0.5f, 3.0f)
        } else {
            1.0f
        }
        val finalScaleX = freeScale * needsScaleX
        val finalScaleY = freeScale * needsScaleY
        if (abs(normalizedRot) > 0.01f || abs(finalScaleX - 1f) > 0.001f || abs(finalScaleY - 1f) > 0.001f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(finalScaleX, finalScaleY)
                    .setRotationDegrees(normalizedRot)
                    .build()
            )
        }

        // 2. Aspect Ratio Crop Presentation
        val aspectRatioValue = when (spec.cropRatio) {
            "16:9" -> 16f / 9f
            "1:1" -> 1f
            "9:16" -> 9f / 16f
            "4:5" -> 4f / 5f
            else -> null
        }
        if (aspectRatioValue != null) {
            runCatching {
                effects.add(
                    Presentation.createForAspectRatio(
                        aspectRatioValue,
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    )
                )
            }
        }

        // 3. Target Output Resolution Height
        val targetHeight = when {
            spec.resolution.contains("4K", ignoreCase = true) -> 2160
            spec.resolution.contains("2K", ignoreCase = true) -> 1440
            spec.resolution.contains("1080p", ignoreCase = true) -> 1080
            spec.resolution.contains("720p", ignoreCase = true) -> 720
            else -> -1
        }
        if (targetHeight > 0) {
            runCatching {
                effects.add(Presentation.createForHeight(targetHeight))
            }
        }

        // 4. Speed Change Effect
        if (abs(spec.speed - 1.0f) > 0.001f) {
            effects.add(SpeedChangeEffect(spec.speed.coerceIn(0.1f, 8.0f)))
        }

        // 5. Full SERP HD Pro Color Matrix + Highlights/Shadows tonal bias (Saturation routed via HslAdjustment)
        val filterSpec = SerpFilterStudioEngine.findSerpFilter(spec.filterId)
        val effectiveFilterActive = filterSpec.id != "normal" && spec.filterIntensity > 0.01f
        val toneMergedGrade = if (effectiveFilterActive) {
            spec.grade.combineWith(filterSpec.defaultGrade, spec.filterIntensity)
        } else {
            spec.grade
        }
        // Fold mild highlights/shadows exposure balance into brightness/contrast for GL pipeline
        val glGradeWithoutUserSat = spec.grade.copy(
            saturation = 0f,
            brightness = (spec.grade.brightness + (spec.grade.highlights + spec.grade.shadows) * 0.12f).coerceIn(-100f, 100f),
            contrast = (spec.grade.contrast + (spec.grade.highlights - spec.grade.shadows) * 0.10f).coerceIn(-100f, 100f)
        )
        val needsMatrix = effectiveFilterActive ||
            abs(glGradeWithoutUserSat.brightness) > 0.01f ||
            abs(glGradeWithoutUserSat.contrast) > 0.01f ||
            abs(glGradeWithoutUserSat.temperature) > 0.01f ||
            abs(glGradeWithoutUserSat.tint) > 0.01f ||
            glGradeWithoutUserSat.fade > 0.01f

        if (needsMatrix) {
            val row4x5 = SerpFilterStudioEngine.computeBlendedColorMatrix4x5(
                filterId = spec.filterId,
                intensity = spec.filterIntensity,
                adjustments = glGradeWithoutUserSat,
                includeFilterTonePreset = true
            )
            val mat4x4 = SerpFilterStudioEngine.toMedia3ColumnMajor4x4Matrix(row4x5)
            effects.add(
                SerpRgbMatrixEffect(
                    filterId = filterSpec.id,
                    intensity = spec.filterIntensity,
                    columnMajor4x4 = mat4x4
                )
            )
        }

        // User Saturation slider applied natively with Media3 HslAdjustment
        createSaturationAdjustment(spec.grade.saturation)?.let { effects.add(it) }

        // 5b. Full SERP Pro Color Grading GLSL shader (single source of truth for preview + MP4 export)
        val proGrading = spec.proColorGrading
        val hasProGrading = proGrading != null && proGrading.hasActiveGrading()
        if (hasProGrading && proGrading != null) {
            effects.add(SerpColorGradingGlEffect(proGrading))
        }

        // 6. Real Vignette OverlayEffect if active via Filter preset or Vignette slider
        // Skip duplicate vignette overlay when SERP Pro GLSL shader already applies vignette.
        val proHandlesVignette = hasProGrading && (proGrading?.vignette ?: 0f) > 0f
        if (!proHandlesVignette && toneMergedGrade.vignette > 2f) {
            runCatching {
                val vigW = overlayWidth.coerceIn(64, 720)
                val vigH = overlayHeight.coerceIn(64, 1280)
                val vigBmp = Bitmap.createBitmap(vigW, vigH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(vigBmp)
                val radius = hypot(vigW / 2.0, vigH / 2.0).toFloat().coerceAtLeast(1f)
                val alpha = ((toneMergedGrade.vignette / 100f).coerceIn(0f, 1f) * 195).toInt()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        vigW / 2f,
                        vigH / 2f,
                        radius,
                        intArrayOf(android.graphics.Color.TRANSPARENT, android.graphics.Color.argb(alpha, 0, 0, 0)),
                        floatArrayOf(0.45f, 1.0f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, vigW.toFloat(), vigH.toFloat(), paint)
                val vigOverlay = BitmapOverlay.createStaticBitmapOverlay(vigBmp)
                effects.add(OverlayEffect(listOf(vigOverlay as TextureOverlay)))
            }
        }

        // 7. Optional GaussianBlur (from Background Blur, Blur FX, or per-clip Blur) + Sharpen micro-contrast
        val clipBlur = if (spec.clipEffects?.enabled == true) spec.clipEffects.blurAmount else 0f
        val effectiveBlur = maxOf(spec.bgBlurAmount, clipBlur)
        if (effectiveBlur > 1f) {
            val sigma = (effectiveBlur / 6f).coerceIn(0.5f, 12f)
            runCatching { effects.add(GaussianBlur(sigma)) }
        }
        val proHandlesSharpen = hasProGrading && (proGrading?.sharpen ?: 0f) > 0f
        if (!proHandlesSharpen && toneMergedGrade.sharpen > 10f) {
            val microContrast = ((toneMergedGrade.sharpen / 100f) * 0.16f).coerceIn(0f, 0.2f)
            effects.add(Contrast(microContrast))
        }

        // 8. CapCut Pro Video FX (prefer per-clip ClipEffectsConfig if configured)
        val effectiveCapCutFx = if (spec.clipEffects != null) {
            if (spec.clipEffects.enabled) spec.clipEffects.capCutFx else "None"
        } else {
            spec.selectedCapCutFx
        }
        appendCapCutFxEffects(effectiveCapCutFx, effects)

        // 9. Video Transition Effects (real GLSL boundary fades + legacy single-clip fallback)
        if (spec.fadeInDurationMs > 0L || spec.fadeOutDurationMs > 0L) {
            effects.add(
                ClipBoundaryFadeGlEffect(
                    fadeInDurationMs = spec.fadeInDurationMs,
                    fadeOutDurationMs = spec.fadeOutDurationMs,
                    clipDurationMs = spec.clipDurationMs
                )
            )
        } else {
            appendTransitionEffects(spec.transition, effects)
        }

        // 10. Optional PiP Image Overlay via OverlayEffect + OverlaySettings
        val pipBmp = spec.pipOverlayBitmap
        if (pipBmp != null && !pipBmp.isRecycled) {
            runCatching {
                val settings = OverlaySettings.Builder()
                    .setScale(0.32f, 0.32f)
                    .setBackgroundFrameAnchor(0.56f, 0.56f)
                    .setAlphaScale(0.95f)
                    .build()
                val pipOverlay = BitmapOverlay.createStaticBitmapOverlay(pipBmp, settings)
                effects.add(OverlayEffect(listOf(pipOverlay as TextureOverlay)))
            }
        }

        return effects
    }

    private fun appendCapCutFxEffects(selectedCapCutFx: String, effects: MutableList<Effect>) {
        when (selectedCapCutFx) {
            "Flash Strobe", "Electro Strobe" ->
                effects.add(RgbAdjustment.Builder().setRedScale(1.4f).setGreenScale(1.4f).setBlueScale(1.4f).build())
            "Neon Outline", "Neon Halo" ->
                effects.add(RgbAdjustment.Builder().setRedScale(1.45f).setGreenScale(1.05f).setBlueScale(1.75f).build())
            "Retro VHS Glitch" ->
                effects.add(RgbAdjustment.Builder().setRedScale(1.3f).setGreenScale(0.9f).setBlueScale(1.2f).build())
            "Soft Dreamy Glow", "Dreamy Glow Pro" ->
                effects.add(RgbAdjustment.Builder().setRedScale(1.22f).setGreenScale(1.22f).setBlueScale(1.22f).build())
            "RGB Split" ->
                effects.add(ScaleAndRotateTransformation.Builder().setScale(1.08f, 1.08f).setRotationDegrees(1.5f).build())
            "Zoom Shake" ->
                effects.add(ScaleAndRotateTransformation.Builder().setScale(1.15f, 1.15f).setRotationDegrees(-2.0f).build())
            "Cinema Grain 4K", "Classic Grain" ->
                effects.add(Contrast(0.22f))
            "Vlog Vintage", "Super 8 Vintage" -> {
                effects.add(RgbAdjustment.Builder().setRedScale(1.18f).setGreenScale(1.08f).setBlueScale(0.84f).build())
                effects.add(Contrast(-0.06f))
            }
            "Cyberpunk Light" ->
                effects.add(RgbAdjustment.Builder().setRedScale(1.45f).setGreenScale(1.05f).setBlueScale(1.55f).build())
            "Matrix Digital" ->
                effects.add(RgbAdjustment.Builder().setRedScale(0.8f).setGreenScale(1.4f).setBlueScale(0.8f).build())
            "Mirror Reflection" ->
                effects.add(ScaleAndRotateTransformation.Builder().setScale(-1f, 1f).build())
            "Pixel Blur", "Depth Field Blur" ->
                effects.add(GaussianBlur(3.2f))
            "Soft Mist Focus" ->
                effects.add(GaussianBlur(1.8f))
            "Black & White Classic" ->
                effects.add(RgbFilter.createGrayscaleFilter())
            "S-Log Look" ->
                effects.add(Contrast(-0.32f))
            "Anamorphic Flare" ->
                effects.add(RgbAdjustment.Builder().setRedScale(0.95f).setGreenScale(1.05f).setBlueScale(1.40f).build())
            "Sunlight Leak", "Warm Sunfire" ->
                effects.add(RgbAdjustment.Builder().setRedScale(1.34f).setGreenScale(1.12f).setBlueScale(0.84f).build())
            "Midnight Moonlight" ->
                effects.add(RgbAdjustment.Builder().setRedScale(0.82f).setGreenScale(0.95f).setBlueScale(1.30f).build())
            "Dynamic Zoom" ->
                effects.add(ScaleAndRotateTransformation.Builder().setScale(1.12f, 1.12f).build())
            "Radial Spin" ->
                effects.add(ScaleAndRotateTransformation.Builder().setRotationDegrees(2.5f).build())
        }
    }

    private fun appendTransitionEffects(transition: String, effects: MutableList<Effect>) {
        when (transition) {
            "Fade" -> effects.add(RgbAdjustment.Builder().setRedScale(0.88f).setGreenScale(0.88f).setBlueScale(0.88f).build())
            "Zoom In" -> effects.add(ScaleAndRotateTransformation.Builder().setScale(1.14f, 1.14f).build())
            "Zoom Out" -> effects.add(ScaleAndRotateTransformation.Builder().setScale(0.90f, 0.90f).build())
            "Slide Left" -> effects.add(ScaleAndRotateTransformation.Builder().setScale(1.04f, 1.04f).setRotationDegrees(-2.0f).build())
            "Slide Right" -> effects.add(ScaleAndRotateTransformation.Builder().setScale(1.04f, 1.04f).setRotationDegrees(2.0f).build())
            "Dissolve" -> effects.add(RgbAdjustment.Builder().setRedScale(1.12f).setGreenScale(1.12f).setBlueScale(1.12f).build())
            "Wipe" -> effects.add(Contrast(0.35f))
            "Blur" -> effects.add(GaussianBlur(2.2f))
        }
    }
}
