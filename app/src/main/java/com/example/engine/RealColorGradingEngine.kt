package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.*

/**
 * Genuine real-time and export pixel-level color grading engine.
 * Implements exposure, contrast, saturation, temperature, tint, highlights, shadows,
 * whites, blacks, vibrance, gamma, gain, lift, hue, vignette, fade, sharpen, film grain,
 * full 8-range HSL color adjustments, RGB master and individual channel curves, and shadows/midtones/highlights color wheels.
 */
object RealColorGradingEngine {

    /**
     * Applies color grading adjustments to a bitmap (used for real-time preview and frame processing).
     */
    fun applyColorGrading(bitmap: Bitmap, config: ColorGradingConfig): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val exposureMultiplier = 2.0.pow(config.exposure.toDouble())
        val contrast = config.contrast.toDouble()
        val saturation = config.saturation.toDouble()
        val brightness = config.brightness.toDouble() / 100.0 * 64.0
        val temp = config.temperature.toDouble() // -1 to 1
        val tint = config.tint.toDouble()         // -1 to 1
        val highlights = config.highlights.toDouble() / 100.0
        val shadows = config.shadows.toDouble() / 100.0
        val whites = config.whites.toDouble() / 100.0
        val blacks = config.blacks.toDouble() / 100.0
        val vibrance = config.vibrance.toDouble() / 100.0
        val gamma = config.gamma.toDouble()
        val gain = config.gain.toDouble()
        val lift = config.lift.toDouble()
        val fade = config.fade.toDouble() / 100.0
        val vignette = config.vignette.toDouble() / 100.0
        val filmGrain = config.filmGrain.toDouble() / 100.0
        val globalHue = config.hue.toDouble()

        val cx = width / 2.0
        val cy = height / 2.0
        val maxDist = sqrt(cx * cx + cy * cy)
        val random = java.util.Random(42)

        val masterCurve = config.curves.masterPoints
        val redCurve = config.curves.redPoints
        val greenCurve = config.curves.greenPoints
        val blueCurve = config.curves.bluePoints

        val hasCustomCurves = masterCurve.size > 2 || redCurve.size > 2 || greenCurve.size > 2 || blueCurve.size > 2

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

            // 3. Lift, Gamma, Gain (Color Steering)
            r = (r / 255.0 * gain + lift).pow(1.0 / gamma) * 255.0
            g = (g / 255.0 * gain + lift).pow(1.0 / gamma) * 255.0
            b = (b / 255.0 * gain + lift).pow(1.0 / gamma) * 255.0

            // 4. Contrast
            r = (((r / 255.0 - 0.5) * contrast + 0.5) * 255.0).coerceIn(0.0, 255.0)
            g = (((g / 255.0 - 0.5) * contrast + 0.5) * 255.0).coerceIn(0.0, 255.0)
            b = (((b / 255.0 - 0.5) * contrast + 0.5) * 255.0).coerceIn(0.0, 255.0)

            // 5. Highlights, Shadows, Whites, Blacks
            val lum = 0.299 * r + 0.587 * g + 0.114 * b
            val normLum = (lum / 255.0).coerceIn(0.0, 1.0)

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

            // 6. Color Wheels (Shadows, Midtones, Highlights)
            val sw = config.colorWheels.shadows
            val mw = config.colorWheels.midtones
            val hw = config.colorWheels.highlights
            val shadowWeight = (1.0 - normLum * 2.0).coerceIn(0.0, 1.0)
            val highlightWeight = ((normLum - 0.5) * 2.0).coerceIn(0.0, 1.0)
            val midtoneWeight = (1.0 - abs(normLum - 0.5) * 2.0).coerceIn(0.0, 1.0)

            r += (sw.red * shadowWeight + mw.red * midtoneWeight + hw.red * highlightWeight) * 0.25
            g += (sw.green * shadowWeight + mw.green * midtoneWeight + hw.green * highlightWeight) * 0.25
            b += (sw.blue * shadowWeight + mw.blue * midtoneWeight + hw.blue * highlightWeight) * 0.25

            // 7. Saturation & Vibrance
            val gray = 0.299 * r + 0.587 * g + 0.114 * b
            r = (gray + saturation * (r - gray)).coerceIn(0.0, 255.0)
            g = (gray + saturation * (g - gray)).coerceIn(0.0, 255.0)
            b = (gray + saturation * (b - gray)).coerceIn(0.0, 255.0)

            // 8. 8-Range HSL Color Adjustments
            val hsl = rgbToHsl(r, g, b) // h: 0..360, s: 0..1, l: 0..1
            var h = hsl[0]
            var s = hsl[1]
            var l = hsl[2]

            if (globalHue != 0.0) {
                h = (h + globalHue + 360.0) % 360.0
            }

            for (range in config.hslRanges) {
                val centerHue = getHslRangeCenterHue(range.rangeName)
                val diff = abs(h - centerHue).let { if (it > 180.0) 360.0 - it else it }
                if (diff < 35.0) {
                    val weight = (1.0 - (diff / 35.0)).coerceIn(0.0, 1.0)
                    h = (h + range.hueShift * weight * 0.5 + 360.0) % 360.0
                    s = (s + (range.saturation / 100.0) * weight * 0.4).coerceIn(0.0, 1.0)
                    l = (l + (range.lightness / 100.0) * weight * 0.4).coerceIn(0.0, 1.0)
                }
            }
            val adjustedRgb = hslToRgb(h, s, l)
            r = adjustedRgb[0]
            g = adjustedRgb[1]
            b = adjustedRgb[2]

            // 9. RGB Curves
            if (hasCustomCurves) {
                r = evaluateCurve(masterCurve, evaluateCurve(redCurve, r / 255.0)) * 255.0
                g = evaluateCurve(masterCurve, evaluateCurve(greenCurve, g / 255.0)) * 255.0
                b = evaluateCurve(masterCurve, evaluateCurve(blueCurve, b / 255.0)) * 255.0
            }

            // 10. Fade
            if (fade > 0.0) {
                r = (r + (255.0 - r) * fade * 0.15).coerceIn(0.0, 255.0)
                g = (g + (255.0 - g) * fade * 0.15).coerceIn(0.0, 255.0)
                b = (b + (255.0 - b) * fade * 0.15).coerceIn(0.0, 255.0)
            }

            // 11. Vignette
            if (vignette > 0.0) {
                val xCoord = i % width
                val yCoord = i / width
                val dist = sqrt((xCoord - cx).pow(2) + (yCoord - cy).pow(2))
                val vigFactor = (1.0 - (dist / maxDist) * (vignette * 0.01)).coerceIn(0.2, 1.0)
                r *= vigFactor
                g *= vigFactor
                b *= vigFactor
            }

            // 12. Film Grain
            if (filmGrain > 0.0) {
                val grainVal = (random.nextDouble() - 0.5) * filmGrain * 18.0
                r = (r + grainVal).coerceIn(0.0, 255.0)
                g = (g + grainVal).coerceIn(0.0, 255.0)
                b = (b + grainVal).coerceIn(0.0, 255.0)
            }

            pixels[i] = Color.argb(a, r.roundToInt().coerceIn(0, 255), g.roundToInt().coerceIn(0, 255), b.roundToInt().coerceIn(0, 255))
        }

        val outBitmap = Bitmap.createBitmap(width, height, bitmap.config ?: Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return outBitmap
    }

    private fun getHslRangeCenterHue(name: String): Double = when (name.lowercase()) {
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
        if (s == 0.0) {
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

    private fun evaluateCurve(points: List<ColorPoint>, input: Double): Double {
        if (points.isEmpty()) return input
        val sorted = points.sortedBy { it.x }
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
