package com.example.engine

import android.graphics.ColorMatrix
import com.example.domain.model.EvaluatedEffectState
import com.example.domain.model.ProEffectCategory
import com.example.domain.model.ProEffectInstance
import com.example.domain.model.ProEffectType
import com.example.domain.model.ProOverlayEffect
import kotlin.math.cos
import kotlin.math.sin

/**
 * ProFilterPipeline:
 * High-performance deterministic evaluation of the 50 Pro Filters & Effects stack.
 *
 * Deterministic Execution Order:
 * 1. Motion & Camera Transforms (scale, translation, rotation)
 * 2. Color & Light Matrix Calculations (Cinematic, LUT, Exposure, Glow matrices)
 * 3. Creative & Digital Overlay Artifacts (VHS, Glitch, Scanlines, Noise, Bloom, Flare)
 * 4. Style & Artistic Shaders (Halftone, Cartoon, Sketch, Mirror, Duotone)
 */
object ProFilterPipeline {

    /**
     * Evaluates the active effect stack on a clip at [timeInClipMs].
     */
    fun evaluateEffectStack(
        effects: List<ProEffectInstance>,
        timeInClipMs: Long,
        clipDurationMs: Long = 10000L
    ): EvaluatedEffectState {
        val activeEffects = effects.filter { it.isActiveAt(timeInClipMs) }
        if (activeEffects.isEmpty()) {
            return EvaluatedEffectState()
        }

        var scaleX = 1.0f
        var scaleY = 1.0f
        var translationX = 0f
        var translationY = 0f
        var rotationZ = 0f
        var alpha = 1.0f

        val activeOverlays = mutableListOf<ProOverlayEffect>()
        var combinedColorMatrix: FloatArray? = null

        val tSec = (timeInClipMs / 1000f)
        val progress = (timeInClipMs.toFloat() / clipDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

        // 1. TRANSFORM / MOTION PASS
        for (effect in activeEffects) {
            val k = effect.intensity
            val spd = effect.speed
            val amt = effect.amount

            translationX += effect.posX
            translationY += effect.posY
            rotationZ += effect.rotationDeg
            if (effect.scale != 1.0f) {
                scaleX *= effect.scale
                scaleY *= effect.scale
            }
            if (effect.opacity != 1.0f) {
                alpha *= effect.opacity
            }

            when (effect.type) {
                ProEffectType.ZOOM_PULSE -> {
                    val pulse = 1.0f + (sin(tSec * 6f * spd) * 0.08f * k * amt)
                    scaleX *= pulse
                    scaleY *= pulse
                }
                ProEffectType.SHAKE -> {
                    val joltX = (sin(tSec * 24f * spd) * cos(tSec * 37f) * 18f * k * amt)
                    val joltY = (cos(tSec * 29f * spd) * sin(tSec * 43f) * 14f * k * amt)
                    val joltRot = (sin(tSec * 19f * spd) * 2.5f * k * amt)
                    translationX += joltX
                    translationY += joltY
                    rotationZ += joltRot
                }
                ProEffectType.SMOOTH_SHAKE -> {
                    val swayX = (sin(tSec * 3.5f * spd) * 8f * k * amt)
                    val swayY = (cos(tSec * 2.8f * spd) * 6f * k * amt)
                    val swayRot = (sin(tSec * 2.1f * spd) * 1.2f * k * amt)
                    translationX += swayX
                    translationY += swayY
                    rotationZ += swayRot
                }
                ProEffectType.CAMERA_PUSH -> {
                    val pushScale = 1.0f + (progress * 0.25f * k * amt)
                    scaleX *= pushScale
                    scaleY *= pushScale
                }
                ProEffectType.CAMERA_PULL -> {
                    val pullScale = (1.0f + 0.25f * k * amt) - (progress * 0.25f * k * amt)
                    scaleX *= pullScale
                    scaleY *= pullScale
                }
                ProEffectType.SPIN -> {
                    val spinDeg = (tSec * 45f * spd * k * amt) % 360f
                    rotationZ += spinDeg
                }
                ProEffectType.KEN_BURNS -> {
                    val kbScale = 1.0f + (progress * 0.20f * k)
                    val kbTransX = ((progress - 0.5f) * 40f * k * amt)
                    val kbTransY = ((progress - 0.5f) * -25f * k * amt)
                    scaleX *= kbScale
                    scaleY *= kbScale
                    translationX += kbTransX
                    translationY += kbTransY
                }
                ProEffectType.PARALLAX -> {
                    val pX = sin(tSec * 2.0f * spd) * 15f * k * amt
                    val pY = cos(tSec * 1.8f * spd) * 10f * k * amt
                    translationX += pX
                    translationY += pY
                }
                ProEffectType.DYNAMIC_ZOOM -> {
                    val dyn = 1.05f + (sin(tSec * 1.5f * spd) * 0.12f * k * amt)
                    scaleX *= dyn
                    scaleY *= dyn
                }
                ProEffectType.MIRROR -> {
                    activeOverlays.add(ProOverlayEffect.MirrorReflection(isVertical = false, splitPos = 0.5f))
                }
                ProEffectType.KALEIDOSCOPE -> {
                    val rot = (tSec * 20f * spd) % 360f
                    activeOverlays.add(ProOverlayEffect.KaleidoscopeSymmetry(segments = 8, rotation = rot))
                }
                else -> {}
            }
        }

        // 2. COLOR & LIGHT COLORMATRIX PASS
        for (effect in activeEffects) {
            val mat = getEffectColorMatrix(effect.type, effect.intensity, effect.amount)
            if (mat != null) {
                combinedColorMatrix = if (combinedColorMatrix == null) {
                    mat
                } else {
                    multiplyColorMatrices(combinedColorMatrix, mat)
                }
            }
        }

        // 3. OVERLAY PASS (Creative, Light, Style)
        for (effect in activeEffects) {
            val k = effect.intensity
            val spd = effect.speed

            when (effect.type) {
                ProEffectType.VHS -> {
                    val seed = (tSec * 60f * spd) % 1000f
                    val tracking = (sin(tSec * 2f * spd) * 20f * k)
                    activeOverlays.add(ProOverlayEffect.VhsNoise(seed, tracking, 0.45f * k))
                    activeOverlays.add(ProOverlayEffect.Scanlines(density = 1.2f, alpha = 0.35f * k))
                }
                ProEffectType.GLITCH -> {
                    val seed = (tSec * 12f * spd)
                    activeOverlays.add(ProOverlayEffect.GlitchBands(seed, intensity = k, sliceCount = (6 * k).toInt().coerceAtLeast(2)))
                }
                ProEffectType.SCANLINES -> {
                    activeOverlays.add(ProOverlayEffect.Scanlines(density = 1.0f * effect.scale, alpha = 0.5f * k))
                }
                ProEffectType.DIGITAL_NOISE -> {
                    activeOverlays.add(ProOverlayEffect.VhsNoise(seed = tSec * 120f, trackingOffset = 0f, alpha = 0.30f * k))
                }
                ProEffectType.PIXELATE -> {
                    activeOverlays.add(ProOverlayEffect.PixelGrid(pixelSizeDp = (12f * k).coerceAtLeast(4f), alpha = 0.4f * k))
                }
                ProEffectType.LIGHT_LEAK -> {
                    activeOverlays.add(ProOverlayEffect.LightLeak(phase = tSec * 0.8f * spd, intensity = k, warmHue = true))
                }
                ProEffectType.LENS_FLARE -> {
                    val flareX = 0.3f + (sin(tSec * 0.5f * spd) * 0.3f)
                    val flareY = 0.4f + (cos(tSec * 0.4f * spd) * 0.15f)
                    activeOverlays.add(ProOverlayEffect.LensFlare(flareX, flareY, intensity = k))
                }
                ProEffectType.BLOOM, ProEffectType.DREAM_GLOW, ProEffectType.SOFT_GLOW -> {
                    activeOverlays.add(ProOverlayEffect.DreamBloom(dispersion = 1.5f * k, alpha = 0.35f * k))
                }
                ProEffectType.COMIC -> {
                    activeOverlays.add(ProOverlayEffect.HalftoneDots(dotSize = 4f * effect.scale, alpha = 0.45f * k))
                }
                ProEffectType.SKETCH, ProEffectType.PENCIL -> {
                    activeOverlays.add(ProOverlayEffect.SketchGrain(strokeDensity = 1.5f, alpha = 0.55f * k))
                }
                ProEffectType.CINEMATIC, ProEffectType.FILM, ProEffectType.VINTAGE_FILM -> {
                    activeOverlays.add(ProOverlayEffect.Vignette(radius = 0.85f, darkness = 0.4f * k))
                }
                else -> {}
            }
        }

        return EvaluatedEffectState(
            scaleX = scaleX,
            scaleY = scaleY,
            translationX = translationX,
            translationY = translationY,
            rotationZ = rotationZ,
            alpha = alpha,
            colorMatrix = combinedColorMatrix,
            activeOverlays = activeOverlays
        )
    }

    /**
     * Computes the precise 4x5 ColorMatrix for each of the 50 effect types
     */
    fun getEffectColorMatrix(type: ProEffectType, intensity: Float, amount: Float = 1.0f): FloatArray? {
        val k = intensity.coerceIn(0f, 1f) * amount.coerceIn(0f, 2f)
        if (k <= 0.001f) return null

        return when (type) {
            // 1. CINEMATIC / COLOR
            ProEffectType.CINEMATIC -> floatArrayOf(
                1f + 0.18f * k, 0f, 0f, 0f, 8f * k,
                0f, 1f + 0.05f * k, 0f, 0f, 2f * k,
                0f, 0f, 1f + 0.25f * k, 0f, 15f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.FILM -> floatArrayOf(
                1f + 0.12f * k, 0f, 0f, 0f, 14f * k,
                0f, 1f + 0.08f * k, 0f, 0f, 10f * k,
                0f, 0f, 1f - 0.08f * k, 0f, 4f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.KODAK -> floatArrayOf(
                1f + 0.25f * k, 0f, 0f, 0f, 16f * k,
                0f, 1f + 0.10f * k, 0f, 0f, 6f * k,
                0f, 0f, 1f - 0.15f * k, 0f, -6f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.FUJI -> floatArrayOf(
                1f - 0.05f * k, 0f, 0f, 0f, 4f * k,
                0f, 1f + 0.22f * k, 0f, 0f, 14f * k,
                0f, 0f, 1f + 0.18f * k, 0f, 12f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.TEAL_ORANGE -> floatArrayOf(
                1f + 0.35f * k, 0f, 0f, 0f, 18f * k,
                0f, 1f + 0.08f * k, 0f, 0f, 0f,
                0f, 0f, 1f + 0.40f * k, 0f, 24f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.WARM_CINEMA -> floatArrayOf(
                1f + 0.28f * k, 0f, 0f, 0f, 22f * k,
                0f, 1f + 0.14f * k, 0f, 0f, 12f * k,
                0f, 0f, 1f - 0.20f * k, 0f, -14f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.COLD_CINEMA -> floatArrayOf(
                1f - 0.15f * k, 0f, 0f, 0f, -8f * k,
                0f, 1f + 0.05f * k, 0f, 0f, 4f * k,
                0f, 0f, 1f + 0.35f * k, 0f, 26f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.VINTAGE_FILM -> floatArrayOf(
                1f + 0.20f * k, 0f, 0f, 0f, 18f * k,
                0f, 1f + 0.12f * k, 0f, 0f, 14f * k,
                0f, 0f, 0.85f * (1f - k) + 0.85f * k, 0f, 4f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.BLACK_WHITE -> {
                val r = 0.299f * k
                val g = 0.587f * k
                val b = 0.114f * k
                val inv = 1f - k
                floatArrayOf(
                    inv + r, g, b, 0f, 0f,
                    r, inv + g, b, 0f, 0f,
                    r, g, inv + b, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            ProEffectType.SEPIA -> {
                val inv = 1f - k
                floatArrayOf(
                    inv + 0.393f * k, 0.769f * k, 0.189f * k, 0f, 0f,
                    0.349f * k, inv + 0.686f * k, 0.168f * k, 0f, 0f,
                    0.272f * k, 0.534f * k, inv + 0.131f * k, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            }

            // 2. LIGHT / GLOW
            ProEffectType.SOFT_GLOW -> floatArrayOf(
                1f + 0.10f * k, 0f, 0f, 0f, 16f * k,
                0f, 1f + 0.10f * k, 0f, 0f, 16f * k,
                0f, 0f, 1f + 0.10f * k, 0f, 16f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.BLOOM -> floatArrayOf(
                1f + 0.15f * k, 0f, 0f, 0f, 24f * k,
                0f, 1f + 0.15f * k, 0f, 0f, 24f * k,
                0f, 0f, 1f + 0.15f * k, 0f, 24f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.DREAM_GLOW -> floatArrayOf(
                1f + 0.12f * k, 0f, 0f, 0f, 20f * k,
                0f, 1f + 0.10f * k, 0f, 0f, 18f * k,
                0f, 0f, 1f + 0.16f * k, 0f, 26f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.GOLDEN_HOUR -> floatArrayOf(
                1f + 0.32f * k, 0f, 0f, 0f, 28f * k,
                0f, 1f + 0.18f * k, 0f, 0f, 16f * k,
                0f, 0f, 1f - 0.22f * k, 0f, -16f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.SUNSET_GLOW -> floatArrayOf(
                1f + 0.36f * k, 0f, 0f, 0f, 30f * k,
                0f, 1f + 0.12f * k, 0f, 0f, 8f * k,
                0f, 0f, 1f + 0.20f * k, 0f, 14f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.EXPOSURE_BOOST -> {
                val exp = 1.0f + 0.40f * k
                floatArrayOf(
                    exp, 0f, 0f, 0f, 20f * k,
                    0f, exp, 0f, 0f, 20f * k,
                    0f, 0f, exp, 0f, 20f * k,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            ProEffectType.HIGHLIGHT_GLOW -> floatArrayOf(
                1f + 0.20f * k, 0f, 0f, 0f, 28f * k,
                0f, 1f + 0.20f * k, 0f, 0f, 28f * k,
                0f, 0f, 1f + 0.20f * k, 0f, 28f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.SHADOW_LIFT -> floatArrayOf(
                1f, 0f, 0f, 0f, 32f * k,
                0f, 1f, 0f, 0f, 32f * k,
                0f, 0f, 1f, 0f, 32f * k,
                0f, 0f, 0f, 1f, 0f
            )

            // 3. CREATIVE / DIGITAL
            ProEffectType.CYBERPUNK -> floatArrayOf(
                1f + 0.45f * k, 0f, 0f, 0f, 20f * k,
                0f, 1f - 0.20f * k, 0f, 0f, -10f * k,
                0f, 0f, 1f + 0.55f * k, 0f, 35f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.NEON -> floatArrayOf(
                1f + 0.35f * k, 0f, 0f, 0f, 22f * k,
                0f, 1f + 0.10f * k, 0f, 0f, 12f * k,
                0f, 0f, 1f + 0.50f * k, 0f, 38f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.MATRIX -> floatArrayOf(
                1f - 0.40f * k, 0f, 0f, 0f, -20f * k,
                0f, 1f + 0.65f * k, 0f, 0f, 38f * k,
                0f, 0f, 1f - 0.40f * k, 0f, -20f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.RGB_SPLIT, ProEffectType.CHROMATIC_ABERRATION -> floatArrayOf(
                1f + 0.30f * k, 0f, 0f, 0f, 12f * k,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f + 0.35f * k, 0f, 20f * k,
                0f, 0f, 0f, 1f, 0f
            )

            // 5. STYLE / ARTISTIC
            ProEffectType.CARTOON -> floatArrayOf(
                1f + 0.35f * k, 0f, 0f, 0f, 10f * k,
                0f, 1f + 0.35f * k, 0f, 0f, 10f * k,
                0f, 0f, 1f + 0.35f * k, 0f, 10f * k,
                0f, 0f, 0f, 1f, 0f
            )
            ProEffectType.POSTERIZE -> {
                val contrast = 1.0f + 0.55f * k
                floatArrayOf(
                    contrast, 0f, 0f, 0f, -20f * k,
                    0f, contrast, 0f, 0f, -20f * k,
                    0f, 0f, contrast, 0f, -20f * k,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            ProEffectType.DUOTONE -> {
                // Navy (#0A192F) and Coral (#FF5A5F)
                val inv = 1f - k
                floatArrayOf(
                    inv + 0.85f * k, 0f, 0f, 0f, 30f * k,
                    0f, inv + 0.35f * k, 0f, 0f, 10f * k,
                    0f, 0f, inv + 0.90f * k, 0f, 40f * k,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            ProEffectType.NEGATIVE -> {
                val inv = 1f - 2f * k
                floatArrayOf(
                    inv, 0f, 0f, 0f, 255f * k,
                    0f, inv, 0f, 0f, 255f * k,
                    0f, 0f, inv, 0f, 255f * k,
                    0f, 0f, 0f, 1f, 0f
                )
            }
            else -> null
        }
    }

    /**
     * Multiplies two 4x5 ColorMatrices (m1 x m2)
     */
    private fun multiplyColorMatrices(m1: FloatArray, m2: FloatArray): FloatArray {
        val result = FloatArray(20)
        for (row in 0..3) {
            for (col in 0..3) {
                var sum = 0f
                for (k in 0..3) {
                    sum += m1[row * 5 + k] * m2[k * 5 + col]
                }
                result[row * 5 + col] = sum
            }
            // translation column
            result[row * 5 + 4] = m1[row * 5 + 4] + m2[row * 5 + 4]
        }
        return result
    }
}
