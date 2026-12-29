package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Single source of truth for StoryForge's SERP Pro Color Grading math.
 * Used directly by CPU frame grading and mirrored identically by [SerpColorGradingGlEffect]
 * (Media3 1.5.1 GLSL shader) for real-time preview and real MP4 export.
 */
object RealColorGradingEngine {

    const val CURVE_LUT_SIZE = 256

    val HSL_CENTER_HUES: FloatArray = floatArrayOf(
        0f,   // Red
        30f,  // Orange
        60f,  // Yellow
        120f, // Green
        180f, // Cyan
        240f, // Blue
        280f, // Purple
        315f  // Magenta
    )

    /**
     * Builds a 256x1 RGBA LUT combining channel curves with the master curve:
     * R = master(red(x)), G = master(green(x)), B = master(blue(x)), A = master(x).
     * Shared directly between CPU grading and the GLSL shader texture upload.
     */
    fun buildCurveLut256(curves: ColorCurveConfig): ByteArray {
        val lut = ByteArray(CURVE_LUT_SIZE * 4)
        val masterSorted = curves.masterPoints.sortedBy { it.x }
        val redSorted = curves.redPoints.sortedBy { it.x }
        val greenSorted = curves.greenPoints.sortedBy { it.x }
        val blueSorted = curves.bluePoints.sortedBy { it.x }

        for (i in 0 until CURVE_LUT_SIZE) {
            val x = i.toDouble() / (CURVE_LUT_SIZE - 1).toDouble()
            val m = evaluateSortedCurve(masterSorted, x).coerceIn(0.0, 1.0)
            val r = evaluateSortedCurve(masterSorted, evaluateSortedCurve(redSorted, x).coerceIn(0.0, 1.0)).coerceIn(0.0, 1.0)
            val g = evaluateSortedCurve(masterSorted, evaluateSortedCurve(greenSorted, x).coerceIn(0.0, 1.0)).coerceIn(0.0, 1.0)
            val b = evaluateSortedCurve(masterSorted, evaluateSortedCurve(blueSorted, x).coerceIn(0.0, 1.0)).coerceIn(0.0, 1.0)
            val base = i * 4
            lut[base] = (r * 255.0).roundToInt().coerceIn(0, 255).toByte()
            lut[base + 1] = (g * 255.0).roundToInt().coerceIn(0, 255).toByte()
            lut[base + 2] = (b * 255.0).roundToInt().coerceIn(0, 255).toByte()
            lut[base + 3] = (m * 255.0).roundToInt().coerceIn(0, 255).toByte()
        }
        return lut
    }

    /**
     * Applies full color grading adjustments to a bitmap (matches [SerpColorGradingGlEffect] math).
     */
    fun applyColorGrading(bitmap: Bitmap, config: ColorGradingConfig): Bitmap {
        val effective = config.resolveEffectiveConfig()
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val exposureMultiplier = 2.0.pow(effective.exposure.toDouble())
        val contrast = effective.contrast.toDouble()
        val saturation = effective.saturation.toDouble().coerceAtLeast(0.0)
        val brightness = effective.brightness.toDouble() / 100.0 * 64.0
        val temp = effective.temperature.toDouble().coerceIn(-1.0, 1.0)
        val tint = effective.tint.toDouble().coerceIn(-1.0, 1.0)
        val highlights = (effective.highlights.toDouble() / 100.0).coerceIn(-1.0, 1.0)
        val shadows = (effective.shadows.toDouble() / 100.0).coerceIn(-1.0, 1.0)
        val whites = (effective.whites.toDouble() / 100.0).coerceIn(-1.0, 1.0)
        val blacks = (effective.blacks.toDouble() / 100.0).coerceIn(-1.0, 1.0)
        val vibrance = (effective.vibrance.toDouble() / 100.0).coerceIn(-1.0, 1.0)
        val safeGamma = effective.gamma.toDouble().coerceIn(0.05, 5.0)
        val invGamma = 1.0 / safeGamma
        val gain = effective.gain.toDouble().coerceAtLeast(0.0)
        val lift = effective.lift.toDouble()
        val fade = (effective.fade.toDouble() / 100.0).coerceIn(0.0, 1.0)
        val vignette = (effective.vignette.toDouble() / 100.0).coerceIn(0.0, 1.0)
        val sharpen = (effective.sharpen.toDouble() / 100.0).coerceIn(0.0, 1.0)
        val filmGrain = (effective.filmGrain.toDouble() / 100.0).coerceIn(0.0, 1.0)
        val globalHue = effective.hue.toDouble()

        val sw = effective.colorWheels.shadows
        val mw = effective.colorWheels.midtones
        val hw = effective.colorWheels.highlights

        val hslRanges = effective.normalizedHslRanges()
        val hasHslWork = globalHue != 0.0 || hslRanges.any { !it.isDefault() }
        val hasCustomCurves = !effective.curves.isDefault()
        val curveLut = if (hasCustomCurves) buildCurveLut256(effective.curves) else null

        val cx = width / 2.0
        val cy = height / 2.0
        val maxDist = sqrt(cx * cx + cy * cy).coerceAtLeast(1.0)

        for (i in pixels.indices) {
            val px = pixels[i]
            var r = Color.red(px).toDouble()
            var g = Color.green(px).toDouble()
            var b = Color.blue(px).toDouble()
            val a = Color.alpha(px)

            // 1. Exposure & Brightness
            r = (r * exposureMultiplier + brightness).coerceIn(0.0, 255.0)
            g = (g * exposureMultiplier + brightness).coerceIn(0.0, 255.0)
            b = (b * exposureMultiplier + brightness).coerceIn(0.0, 255.0)

            // 2. Temperature & Tint
            if (temp != 0.0) {
                r = (r + temp * 25.0).coerceIn(0.0, 255.0)
                b = (b - temp * 25.0).coerceIn(0.0, 255.0)
            }
            if (tint != 0.0) {
                g = (g + tint * 20.0).coerceIn(0.0, 255.0)
            }

            // 3. Lift, Gamma, Gain (NaN-safe clamping before fractional exponent)
            r = (r / 255.0 * gain + lift).coerceAtLeast(0.0).pow(invGamma) * 255.0
            g = (g / 255.0 * gain + lift).coerceAtLeast(0.0).pow(invGamma) * 255.0
            b = (b / 255.0 * gain + lift).coerceAtLeast(0.0).pow(invGamma) * 255.0

            // 4. Contrast
            r = (((r / 255.0 - 0.5) * contrast + 0.5) * 255.0).coerceIn(0.0, 255.0)
            g = (((g / 255.0 - 0.5) * contrast + 0.5) * 255.0).coerceIn(0.0, 255.0)
            b = (((b / 255.0 - 0.5) * contrast + 0.5) * 255.0).coerceIn(0.0, 255.0)

            // 5. Highlights, Shadows, Whites, Blacks
            val normLum = ((0.299 * r + 0.587 * g + 0.114 * b) / 255.0).coerceIn(0.0, 1.0)

            if (highlights != 0.0 && normLum > 0.5) {
                val factor = 1.0 + (normLum - 0.5) * highlights * 0.6
                r = (r * factor).coerceIn(0.0, 255.0)
                g = (g * factor).coerceIn(0.0, 255.0)
                b = (b * factor).coerceIn(0.0, 255.0)
            }
            if (shadows != 0.0 && normLum < 0.5) {
                val factor = 1.0 + (0.5 - normLum) * shadows * 0.6
                r = (r * factor).coerceIn(0.0, 255.0)
                g = (g * factor).coerceIn(0.0, 255.0)
                b = (b * factor).coerceIn(0.0, 255.0)
            }
            if (whites != 0.0) {
                val whiteMask = smoothstep(0.55, 1.0, normLum)
                val delta = whites * whiteMask * 0.45 * 255.0
                r = (r + delta).coerceIn(0.0, 255.0)
                g = (g + delta).coerceIn(0.0, 255.0)
                b = (b + delta).coerceIn(0.0, 255.0)
            }
            if (blacks != 0.0) {
                val blackMask = 1.0 - smoothstep(0.0, 0.45, normLum)
                val delta = blacks * blackMask * 0.45 * 255.0
                r = (r + delta).coerceIn(0.0, 255.0)
                g = (g + delta).coerceIn(0.0, 255.0)
                b = (b + delta).coerceIn(0.0, 255.0)
            }

            // 6. Color Wheels (Shadows, Midtones, Highlights — RGB + Luminance)
            val shadowWeight = (1.0 - normLum * 2.0).coerceIn(0.0, 1.0)
            val highlightWeight = ((normLum - 0.5) * 2.0).coerceIn(0.0, 1.0)
            val midtoneWeight = (1.0 - abs(normLum - 0.5) * 2.0).coerceIn(0.0, 1.0)
            val wheelLumDelta = (sw.luminance * shadowWeight + mw.luminance * midtoneWeight + hw.luminance * highlightWeight) * 0.35

            r = (r + (sw.red * shadowWeight + mw.red * midtoneWeight + hw.red * highlightWeight) * 0.25 + wheelLumDelta).coerceIn(0.0, 255.0)
            g = (g + (sw.green * shadowWeight + mw.green * midtoneWeight + hw.green * highlightWeight) * 0.25 + wheelLumDelta).coerceIn(0.0, 255.0)
            b = (b + (sw.blue * shadowWeight + mw.blue * midtoneWeight + hw.blue * highlightWeight) * 0.25 + wheelLumDelta).coerceIn(0.0, 255.0)

            // 7. Saturation & Vibrance
            val gray = 0.299 * r + 0.587 * g + 0.114 * b
            r = (gray + saturation * (r - gray)).coerceIn(0.0, 255.0)
            g = (gray + saturation * (g - gray)).coerceIn(0.0, 255.0)
            b = (gray + saturation * (b - gray)).coerceIn(0.0, 255.0)

            if (vibrance != 0.0) {
                val maxC = maxOf(r, g, b) / 255.0
                val minC = minOf(r, g, b) / 255.0
                val currSat = (maxC - minC).coerceIn(0.0, 1.0)
                val vibFactor = (1.0 + vibrance * (1.0 - currSat) * 0.85).coerceAtLeast(0.0)
                val vGray = 0.299 * r + 0.587 * g + 0.114 * b
                r = (vGray + vibFactor * (r - vGray)).coerceIn(0.0, 255.0)
                g = (vGray + vibFactor * (g - vGray)).coerceIn(0.0, 255.0)
                b = (vGray + vibFactor * (b - vGray)).coerceIn(0.0, 255.0)
            }

            // 8. Global Hue & 8-Range HSL Color Adjustments
            if (hasHslWork) {
                val hsl = rgbToHsl(r, g, b) // h: 0..360, s: 0..1, l: 0..1
                var h = hsl[0]
                var s = hsl[1]
                var l = hsl[2]

                if (globalHue != 0.0) {
                    h = ((h + globalHue) % 360.0 + 360.0) % 360.0
                }

                for (range in hslRanges) {
                    if (range.isDefault()) continue
                    val centerHue = getHslRangeCenterHue(range.rangeName)
                    val diff = abs(h - centerHue).let { if (it > 180.0) 360.0 - it else it }
                    if (diff < 35.0) {
                        val weight = (1.0 - (diff / 35.0)).coerceIn(0.0, 1.0)
                        h = ((h + range.hueShift * weight * 0.5) % 360.0 + 360.0) % 360.0
                        s = (s + (range.saturation / 100.0) * weight * 0.4).coerceIn(0.0, 1.0)
                        l = (l + (range.lightness / 100.0) * weight * 0.4).coerceIn(0.0, 1.0)
                    }
                }
                val adjustedRgb = hslToRgb(h, s, l)
                r = adjustedRgb[0]
                g = adjustedRgb[1]
                b = adjustedRgb[2]
            }

            // 9. RGB & Master Curves (via shared 256-entry LUT matching GLSL texture)
            if (curveLut != null) {
                r = sampleCurveLut(curveLut, r / 255.0, 0) * 255.0
                g = sampleCurveLut(curveLut, g / 255.0, 1) * 255.0
                b = sampleCurveLut(curveLut, b / 255.0, 2) * 255.0
            }

            // 10. Fade
            if (fade > 0.0) {
                r = (r + (255.0 - r) * fade * 0.15).coerceIn(0.0, 255.0)
                g = (g + (255.0 - g) * fade * 0.15).coerceIn(0.0, 255.0)
                b = (b + (255.0 - b) * fade * 0.15).coerceIn(0.0, 255.0)
            }

            // 11. Vignette (fixed single /100 normalization)
            if (vignette > 0.0) {
                val xCoord = i % width
                val yCoord = i / width
                val dist = sqrt((xCoord - cx) * (xCoord - cx) + (yCoord - cy) * (yCoord - cy))
                val normDist = (dist / maxDist).coerceIn(0.0, 1.0)
                val vigFactor = (1.0 - normDist.pow(1.6) * vignette * 0.85).coerceIn(0.05, 1.0)
                r *= vigFactor
                g *= vigFactor
                b *= vigFactor
            }

            // 12. Deterministic Film Grain (matches GLSL hash function)
            if (filmGrain > 0.0) {
                val xCoord = i % width
                val yCoord = i / width
                val u = xCoord.toDouble() / max(1, width).toDouble()
                val v = yCoord.toDouble() / max(1, height).toDouble()
                val grainVal = (deterministicNoise(u, v) - 0.5) * filmGrain * 24.0
                r = (r + grainVal).coerceIn(0.0, 255.0)
                g = (g + grainVal).coerceIn(0.0, 255.0)
                b = (b + grainVal).coerceIn(0.0, 255.0)
            }

            pixels[i] = Color.argb(
                a,
                r.roundToInt().coerceIn(0, 255),
                g.roundToInt().coerceIn(0, 255),
                b.roundToInt().coerceIn(0, 255)
            )
        }

        // 13. Sharpen (4-neighbor unsharp mask kernel matching GLSL shader)
        val finalPixels = if (sharpen > 0.001 && width >= 3 && height >= 3) {
            applySharpenPass(pixels, width, height, sharpen * 0.65)
        } else {
            pixels
        }

        val outBitmap = Bitmap.createBitmap(width, height, bitmap.config ?: Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(finalPixels, 0, width, 0, 0, width, height)
        return outBitmap
    }

    private fun applySharpenPass(src: IntArray, width: Int, height: Int, amount: Double): IntArray {
        val dst = src.copyOf()
        for (y in 1 until height - 1) {
            val rowOffset = y * width
            for (x in 1 until width - 1) {
                val idx = rowOffset + x
                val c = src[idx]
                val l = src[idx - 1]
                val r = src[idx + 1]
                val u = src[idx - width]
                val d = src[idx + width]

                val outR = (Color.red(c) * (1.0 + 4.0 * amount) -
                    (Color.red(l) + Color.red(r) + Color.red(u) + Color.red(d)) * amount)
                    .roundToInt().coerceIn(0, 255)
                val outG = (Color.green(c) * (1.0 + 4.0 * amount) -
                    (Color.green(l) + Color.green(r) + Color.green(u) + Color.green(d)) * amount)
                    .roundToInt().coerceIn(0, 255)
                val outB = (Color.blue(c) * (1.0 + 4.0 * amount) -
                    (Color.blue(l) + Color.blue(r) + Color.blue(u) + Color.blue(d)) * amount)
                    .roundToInt().coerceIn(0, 255)
                dst[idx] = Color.argb(Color.alpha(c), outR, outG, outB)
            }
        }
        return dst
    }

    private fun sampleCurveLut(lut: ByteArray, input01: Double, channel: Int): Double {
        val pos = input01.coerceIn(0.0, 1.0) * (CURVE_LUT_SIZE - 1)
        val lo = pos.toInt().coerceIn(0, CURVE_LUT_SIZE - 1)
        val hi = min(lo + 1, CURVE_LUT_SIZE - 1)
        val frac = pos - lo
        val v0 = (lut[lo * 4 + channel].toInt() and 0xFF) / 255.0
        val v1 = (lut[hi * 4 + channel].toInt() and 0xFF) / 255.0
        return v0 + (v1 - v0) * frac
    }

    private fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    private fun deterministicNoise(u: Double, v: Double): Double {
        val dot = u * 12.9898 + v * 78.233
        val s = sin(dot) * 43758.5453
        return s - kotlin.math.floor(s)
    }

    fun getHslRangeCenterHue(name: String): Double = when (name.lowercase()) {
        "red" -> 0.0
        "orange" -> 30.0
        "yellow" -> 60.0
        "green" -> 120.0
        "cyan" -> 180.0
        "blue" -> 240.0
        "purple" -> 280.0
        "magenta" -> 315.0
        else -> 0.0
    }

    private fun rgbToHsl(r: Double, g: Double, b: Double): DoubleArray {
        val rd = r / 255.0
        val gd = g / 255.0
        val bd = b / 255.0
        val maxVal = maxOf(rd, gd, bd)
        val minVal = minOf(rd, gd, bd)
        var h = 0.0
        var s = 0.0
        val l = (maxVal + minVal) / 2.0

        if (maxVal != minVal) {
            val d = maxVal - minVal
            s = if (l > 0.5) d / (2.0 - maxVal - minVal) else d / (maxVal + minVal)
            h = when (maxVal) {
                rd -> (gd - bd) / d + (if (gd < bd) 6.0 else 0.0)
                gd -> (bd - rd) / d + 2.0
                else -> (rd - gd) / d + 4.0
            }
            h *= 60.0
        }
        return doubleArrayOf(h, s, l)
    }

    private fun hslToRgb(h: Double, s: Double, l: Double): DoubleArray {
        if (s <= 0.00001) {
            val v = l * 255.0
            return doubleArrayOf(v, v, v)
        }
        val q = if (l < 0.5) l * (1.0 + s) else l + s - l * s
        val p = 2.0 * l - q
        val hk = h / 360.0
        val r = hueToRgb(p, q, hk + 1.0 / 3.0) * 255.0
        val g = hueToRgb(p, q, hk) * 255.0
        val b = hueToRgb(p, q, hk - 1.0 / 3.0) * 255.0
        return doubleArrayOf(r, g, b)
    }

    private fun hueToRgb(p: Double, q: Double, t: Double): Double {
        var tc = t
        if (tc < 0.0) tc += 1.0
        if (tc > 1.0) tc -= 1.0
        if (tc < 1.0 / 6.0) return p + (q - p) * 6.0 * tc
        if (tc < 1.0 / 2.0) return q
        if (tc < 2.0 / 3.0) return p + (q - p) * (2.0 / 3.0 - tc) * 6.0
        return p
    }

    fun evaluateCurve(points: List<ColorPoint>, input: Double): Double {
        if (points.isEmpty()) return input
        return evaluateSortedCurve(points.sortedBy { it.x }, input)
    }

    private fun evaluateSortedCurve(sorted: List<ColorPoint>, input: Double): Double {
        if (sorted.isEmpty()) return input
        if (input <= sorted.first().x) return sorted.first().y.toDouble()
        if (input >= sorted.last().x) return sorted.last().y.toDouble()

        for (i in 0 until sorted.size - 1) {
            val p0 = sorted[i]
            val p1 = sorted[i + 1]
            if (input in p0.x..p1.x) {
                val span = (p1.x - p0.x).toDouble()
                if (span <= 0.0001) return p0.y.toDouble()
                val t = (input - p0.x) / span
                return p0.y + t * (p1.y - p0.y)
            }
        }
        return input
    }
}
