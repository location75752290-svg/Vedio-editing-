package com.example.engine

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.pow

/**
 * Pure-Kotlin shader uniform snapshot derived from [ColorGradingConfig].
 * Enables deterministic JVM parity verification between [RealColorGradingEngine]
 * and [SerpColorGradingGlEffect] without requiring an OpenGL ES context.
 */
data class ColorGradingShaderParams(
    val exposureMultiplier: Float,
    val brightnessOffset: Float,   // normalized 0..1 space (brightness/100 * 64/255)
    val contrast: Float,
    val saturation: Float,
    val temperature: Float,        // -1..1
    val tint: Float,               // -1..1
    val highlights: Float,         // -1..1
    val shadows: Float,            // -1..1
    val whites: Float,             // -1..1
    val blacks: Float,             // -1..1
    val vibrance: Float,           // -1..1
    val invGamma: Float,           // 1 / safeGamma
    val gain: Float,
    val lift: Float,
    val globalHueDegrees: Float,
    val vignette: Float,           // 0..1
    val fade: Float,               // 0..1
    val sharpenAmount: Float,      // 0..0.65 (matching CPU 3x3 unsharp kernel)
    val filmGrain: Float,          // 0..1
    val shadowWheelRgbLum: FloatArray,     // length 4: R, G, B, Lum
    val midtoneWheelRgbLum: FloatArray,    // length 4: R, G, B, Lum
    val highlightWheelRgbLum: FloatArray,  // length 4: R, G, B, Lum
    val hslAdjustPacked: FloatArray,       // length 24: 8 ranges * (hueShift, satNorm, lightNorm)
    val hasHslWork: Boolean,
    val hasCustomCurves: Boolean,
    val curveLutRgba256: ByteArray         // 256 * 4 bytes (RGBA)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ColorGradingShaderParams) return false
        return exposureMultiplier == other.exposureMultiplier &&
            brightnessOffset == other.brightnessOffset &&
            contrast == other.contrast &&
            saturation == other.saturation &&
            temperature == other.temperature &&
            tint == other.tint &&
            highlights == other.highlights &&
            shadows == other.shadows &&
            whites == other.whites &&
            blacks == other.blacks &&
            vibrance == other.vibrance &&
            invGamma == other.invGamma &&
            gain == other.gain &&
            lift == other.lift &&
            globalHueDegrees == other.globalHueDegrees &&
            vignette == other.vignette &&
            fade == other.fade &&
            sharpenAmount == other.sharpenAmount &&
            filmGrain == other.filmGrain &&
            shadowWheelRgbLum.contentEquals(other.shadowWheelRgbLum) &&
            midtoneWheelRgbLum.contentEquals(other.midtoneWheelRgbLum) &&
            highlightWheelRgbLum.contentEquals(other.highlightWheelRgbLum) &&
            hslAdjustPacked.contentEquals(other.hslAdjustPacked) &&
            hasHslWork == other.hasHslWork &&
            hasCustomCurves == other.hasCustomCurves &&
            curveLutRgba256.contentEquals(other.curveLutRgba256)
    }

    override fun hashCode(): Int = exposureMultiplier.hashCode() * 31 + contrast.hashCode()

    companion object {
        fun fromConfig(config: ColorGradingConfig): ColorGradingShaderParams {
            val effective = config.resolveEffectiveConfig()
            val safeGamma = effective.gamma.toDouble().coerceIn(0.05, 5.0)
            val hslRanges = effective.normalizedHslRanges()
            val hslPacked = FloatArray(8 * 3)
            var anyHslRange = false
            for (i in 0 until 8) {
                val r = hslRanges[i]
                if (!r.isDefault()) anyHslRange = true
                hslPacked[i * 3] = r.hueShift
                hslPacked[i * 3 + 1] = r.saturation / 100f
                hslPacked[i * 3 + 2] = r.lightness / 100f
            }
            val sw = effective.colorWheels.shadows
            val mw = effective.colorWheels.midtones
            val hw = effective.colorWheels.highlights
            val hasCurves = !effective.curves.isDefault()
            return ColorGradingShaderParams(
                exposureMultiplier = 2.0.pow(effective.exposure.toDouble()).toFloat(),
                brightnessOffset = (effective.brightness / 100f) * (64f / 255f),
                contrast = effective.contrast,
                saturation = effective.saturation.coerceAtLeast(0f),
                temperature = effective.temperature.coerceIn(-1f, 1f),
                tint = effective.tint.coerceIn(-1f, 1f),
                highlights = (effective.highlights / 100f).coerceIn(-1f, 1f),
                shadows = (effective.shadows / 100f).coerceIn(-1f, 1f),
                whites = (effective.whites / 100f).coerceIn(-1f, 1f),
                blacks = (effective.blacks / 100f).coerceIn(-1f, 1f),
                vibrance = (effective.vibrance / 100f).coerceIn(-1f, 1f),
                invGamma = (1.0 / safeGamma).toFloat(),
                gain = effective.gain.coerceAtLeast(0f),
                lift = effective.lift,
                globalHueDegrees = effective.hue,
                vignette = (effective.vignette / 100f).coerceIn(0f, 1f),
                fade = (effective.fade / 100f).coerceIn(0f, 1f),
                sharpenAmount = ((effective.sharpen / 100f).coerceIn(0f, 1f)) * 0.65f,
                filmGrain = (effective.filmGrain / 100f).coerceIn(0f, 1f),
                shadowWheelRgbLum = floatArrayOf(sw.red, sw.green, sw.blue, sw.luminance),
                midtoneWheelRgbLum = floatArrayOf(mw.red, mw.green, mw.blue, mw.luminance),
                highlightWheelRgbLum = floatArrayOf(hw.red, hw.green, hw.blue, hw.luminance),
                hslAdjustPacked = hslPacked,
                hasHslWork = effective.hue != 0f || anyHslRange,
                hasCustomCurves = hasCurves,
                curveLutRgba256 = RealColorGradingEngine.buildCurveLut256(effective.curves)
            )
        }
    }
}

/**
 * Genuine Media3 1.5.1 GPU shader [GlEffect] executing the complete StoryForge SERP Pro
 * Color Grading pipeline directly on decoded video frames during both ExoPlayer live preview
 * and Media3 Transformer MP4 export.
 */
@OptIn(UnstableApi::class)
class SerpColorGradingGlEffect(
    val config: ColorGradingConfig
) : GlEffect {

    val params: ColorGradingShaderParams = ColorGradingShaderParams.fromConfig(config)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return !config.hasActiveGrading()
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return SerpColorGradingShaderProgram(params, useHdr)
    }

    companion object {
        private const val TAG = "SerpColorGradingGl"

        const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(
                    aFramePosition.x * 0.5 + 0.5,
                    aFramePosition.y * 0.5 + 0.5
                );
            }
        """

        // GLSL ES 1.00 compatible fragment shader mirroring RealColorGradingEngine math.
        const val FRAGMENT_SHADER = """
            precision highp float;

            uniform sampler2D uTexSampler;
            uniform sampler2D uCurveLut;
            uniform vec2 uTexelSize;

            uniform float uExposureMul;
            uniform float uBrightnessOffset;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uTemperature;
            uniform float uTint;
            uniform float uHighlights;
            uniform float uShadows;
            uniform float uWhites;
            uniform float uBlacks;
            uniform float uVibrance;
            uniform float uInvGamma;
            uniform float uGain;
            uniform float uLift;
            uniform float uGlobalHueDeg;
            uniform float uVignette;
            uniform float uFade;
            uniform float uSharpenAmount;
            uniform float uFilmGrain;

            uniform vec4 uShadowWheel;
            uniform vec4 uMidtoneWheel;
            uniform vec4 uHighlightWheel;

            uniform float uHasHsl;
            uniform float uHasCurves;
            uniform vec3 uHsl0;
            uniform vec3 uHsl1;
            uniform vec3 uHsl2;
            uniform vec3 uHsl3;
            uniform vec3 uHsl4;
            uniform vec3 uHsl5;
            uniform vec3 uHsl6;
            uniform vec3 uHsl7;

            varying vec2 vTexSamplingCoord;

            vec3 rgbToHsl(vec3 c) {
                float maxVal = max(c.r, max(c.g, c.b));
                float minVal = min(c.r, min(c.g, c.b));
                float h = 0.0;
                float s = 0.0;
                float l = (maxVal + minVal) * 0.5;
                float d = maxVal - minVal;
                if (d > 0.00001) {
                    s = (l > 0.5) ? d / (2.0 - maxVal - minVal) : d / (maxVal + minVal);
                    if (maxVal == c.r) {
                        h = (c.g - c.b) / d + (c.g < c.b ? 6.0 : 0.0);
                    } else if (maxVal == c.g) {
                        h = (c.b - c.r) / d + 2.0;
                    } else {
                        h = (c.r - c.g) / d + 4.0;
                    }
                    h *= 60.0;
                }
                return vec3(h, s, l);
            }

            float hueToRgb(float p, float q, float t) {
                float tc = t;
                if (tc < 0.0) tc += 1.0;
                if (tc > 1.0) tc -= 1.0;
                if (tc < 1.0 / 6.0) return p + (q - p) * 6.0 * tc;
                if (tc < 0.5) return q;
                if (tc < 2.0 / 3.0) return p + (q - p) * (2.0 / 3.0 - tc) * 6.0;
                return p;
            }

            vec3 hslToRgb(vec3 hsl) {
                float h = hsl.x;
                float s = hsl.y;
                float l = hsl.z;
                if (s <= 0.00001) {
                    return vec3(l);
                }
                float q = (l < 0.5) ? l * (1.0 + s) : l + s - l * s;
                float p = 2.0 * l - q;
                float hk = h / 360.0;
                return vec3(
                    hueToRgb(p, q, hk + 1.0 / 3.0),
                    hueToRgb(p, q, hk),
                    hueToRgb(p, q, hk - 1.0 / 3.0)
                );
            }

            vec3 applyHslRange(vec3 hsl, float centerHue, vec3 adj) {
                if (abs(adj.x) < 0.001 && abs(adj.y) < 0.0001 && abs(adj.z) < 0.0001) {
                    return hsl;
                }
                float diff = abs(hsl.x - centerHue);
                if (diff > 180.0) diff = 360.0 - diff;
                if (diff < 35.0) {
                    float weight = clamp(1.0 - (diff / 35.0), 0.0, 1.0);
                    float h = mod(mod(hsl.x + adj.x * weight * 0.5, 360.0) + 360.0, 360.0);
                    float s = clamp(hsl.y + adj.y * weight * 0.4, 0.0, 1.0);
                    float l = clamp(hsl.z + adj.z * weight * 0.4, 0.0, 1.0);
                    return vec3(h, s, l);
                }
                return hsl;
            }

            float deterministicNoise(vec2 uv) {
                float dt = dot(uv, vec2(12.9898, 78.233));
                return fract(sin(dt) * 43758.5453);
            }

            vec3 applyColorGrade(vec3 srcRgb, vec2 uv) {
                vec3 col = clamp(srcRgb, 0.0, 1.0);

                // 1. Exposure & Brightness
                col = clamp(col * uExposureMul + vec3(uBrightnessOffset), 0.0, 1.0);

                // 2. Temperature & Tint (scaled from 0..255 CPU space to 0..1)
                col.r = clamp(col.r + uTemperature * (25.0 / 255.0), 0.0, 1.0);
                col.b = clamp(col.b - uTemperature * (25.0 / 255.0), 0.0, 1.0);
                col.g = clamp(col.g + uTint * (20.0 / 255.0), 0.0, 1.0);

                // 3. Lift, Gamma, Gain (NaN-safe)
                col = pow(max(col * uGain + vec3(uLift), vec3(0.0)), vec3(uInvGamma));

                // 4. Contrast
                col = clamp((col - 0.5) * uContrast + 0.5, 0.0, 1.0);

                // 5. Highlights, Shadows, Whites, Blacks
                float normLum = clamp(dot(col, vec3(0.299, 0.587, 0.114)), 0.0, 1.0);
                if (uHighlights != 0.0 && normLum > 0.5) {
                    float factor = 1.0 + (normLum - 0.5) * uHighlights * 0.6;
                    col = clamp(col * factor, 0.0, 1.0);
                }
                if (uShadows != 0.0 && normLum < 0.5) {
                    float factor = 1.0 + (0.5 - normLum) * uShadows * 0.6;
                    col = clamp(col * factor, 0.0, 1.0);
                }
                if (uWhites != 0.0) {
                    float whiteMask = smoothstep(0.55, 1.0, normLum);
                    col = clamp(col + vec3(uWhites * whiteMask * 0.45), 0.0, 1.0);
                }
                if (uBlacks != 0.0) {
                    float blackMask = 1.0 - smoothstep(0.0, 0.45, normLum);
                    col = clamp(col + vec3(uBlacks * blackMask * 0.45), 0.0, 1.0);
                }

                // 6. Color Wheels (Shadows, Midtones, Highlights - RGB + Luminance)
                float sW = clamp(1.0 - normLum * 2.0, 0.0, 1.0);
                float hW = clamp((normLum - 0.5) * 2.0, 0.0, 1.0);
                float mW = clamp(1.0 - abs(normLum - 0.5) * 2.0, 0.0, 1.0);
                vec3 wheelRgb = (uShadowWheel.rgb * sW + uMidtoneWheel.rgb * mW + uHighlightWheel.rgb * hW) * (0.25 / 255.0);
                float wheelLum = (uShadowWheel.a * sW + uMidtoneWheel.a * mW + uHighlightWheel.a * hW) * (0.35 / 255.0);
                col = clamp(col + wheelRgb + vec3(wheelLum), 0.0, 1.0);

                // 7. Saturation & Vibrance
                float gray = dot(col, vec3(0.299, 0.587, 0.114));
                col = clamp(vec3(gray) + uSaturation * (col - vec3(gray)), 0.0, 1.0);

                if (uVibrance != 0.0) {
                    float maxC = max(col.r, max(col.g, col.b));
                    float minC = min(col.r, min(col.g, col.b));
                    float currSat = clamp(maxC - minC, 0.0, 1.0);
                    float vibFactor = max(0.0, 1.0 + uVibrance * (1.0 - currSat) * 0.85);
                    float vGray = dot(col, vec3(0.299, 0.587, 0.114));
                    col = clamp(vec3(vGray) + vibFactor * (col - vec3(vGray)), 0.0, 1.0);
                }

                // 8. Global Hue & 8-Range HSL
                if (uHasHsl > 0.5) {
                    vec3 hsl = rgbToHsl(col);
                    if (uGlobalHueDeg != 0.0) {
                        hsl.x = mod(mod(hsl.x + uGlobalHueDeg, 360.0) + 360.0, 360.0);
                    }
                    hsl = applyHslRange(hsl, 0.0, uHsl0);
                    hsl = applyHslRange(hsl, 30.0, uHsl1);
                    hsl = applyHslRange(hsl, 60.0, uHsl2);
                    hsl = applyHslRange(hsl, 120.0, uHsl3);
                    hsl = applyHslRange(hsl, 180.0, uHsl4);
                    hsl = applyHslRange(hsl, 240.0, uHsl5);
                    hsl = applyHslRange(hsl, 280.0, uHsl6);
                    hsl = applyHslRange(hsl, 315.0, uHsl7);
                    col = clamp(hslToRgb(hsl), 0.0, 1.0);
                }

                // 9. RGB & Master Curves via shared 256x1 RGBA LUT texture
                if (uHasCurves > 0.5) {
                    float scale = 255.0 / 256.0;
                    float bias = 0.5 / 256.0;
                    col.r = texture2D(uCurveLut, vec2(col.r * scale + bias, 0.5)).r;
                    col.g = texture2D(uCurveLut, vec2(col.g * scale + bias, 0.5)).g;
                    col.b = texture2D(uCurveLut, vec2(col.b * scale + bias, 0.5)).b;
                }

                // 10. Fade
                if (uFade > 0.0) {
                    col = clamp(col + (vec3(1.0) - col) * (uFade * 0.15), 0.0, 1.0);
                }

                // 11. Vignette (fixed single /100 normalization)
                if (uVignette > 0.0) {
                    float maxDist = length(vec2(0.5, 0.5));
                    float normDist = clamp(length(uv - vec2(0.5, 0.5)) / maxDist, 0.0, 1.0);
                    float vigFactor = clamp(1.0 - pow(normDist, 1.6) * uVignette * 0.85, 0.05, 1.0);
                    col *= vigFactor;
                }

                // 12. Deterministic Film Grain
                if (uFilmGrain > 0.0) {
                    float grainVal = (deterministicNoise(uv) - 0.5) * uFilmGrain * (24.0 / 255.0);
                    col = clamp(col + vec3(grainVal), 0.0, 1.0);
                }

                return col;
            }

            void main() {
                vec4 baseSample = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 graded = applyColorGrade(baseSample.rgb, vTexSamplingCoord);

                // 13. Sharpen (4-neighbor unsharp mask kernel matching CPU pass)
                if (uSharpenAmount > 0.001) {
                    vec3 lCol = applyColorGrade(texture2D(uTexSampler, vTexSamplingCoord - vec2(uTexelSize.x, 0.0)).rgb, vTexSamplingCoord - vec2(uTexelSize.x, 0.0));
                    vec3 rCol = applyColorGrade(texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, 0.0)).rgb, vTexSamplingCoord + vec2(uTexelSize.x, 0.0));
                    vec3 uCol = applyColorGrade(texture2D(uTexSampler, vTexSamplingCoord - vec2(0.0, uTexelSize.y)).rgb, vTexSamplingCoord - vec2(0.0, uTexelSize.y));
                    vec3 dCol = applyColorGrade(texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, uTexelSize.y)).rgb, vTexSamplingCoord + vec2(0.0, uTexelSize.y));
                    graded = clamp(graded * (1.0 + 4.0 * uSharpenAmount) - (lCol + rCol + uCol + dCol) * uSharpenAmount, 0.0, 1.0);
                }

                gl_FragColor = vec4(graded, baseSample.a);
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class SerpColorGradingShaderProgram(
    private val params: ColorGradingShaderParams,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var curveLutTexId: Int = 0
    private var texelWidth: Float = 1f / 1080f
    private var texelHeight: Float = 1f / 1920f
    private var isInitialized: Boolean = false

    init {
        initializeGlResources()
    }

    private fun initializeGlResources() {
        try {
            val program = GlProgram(
                SerpColorGradingGlEffect.VERTEX_SHADER,
                SerpColorGradingGlEffect.FRAGMENT_SHADER
            )
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram = program
            curveLutTexId = createCurveLutTexture(params.curveLutRgba256)
            isInitialized = true
        } catch (e: IOException) {
            release()
            Log.e("SerpColorGradingGl", "Failed to load color grading GLSL program", e)
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            release()
            Log.e("SerpColorGradingGl", "GLSL compilation/link error in SERP color grading shader", e)
            throw VideoFrameProcessingException(e)
        }
    }

    private fun createCurveLutTexture(rgbaBytes: ByteArray): Int {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        if (texId == 0) {
            throw VideoFrameProcessingException("Failed to allocate curve LUT OpenGL texture")
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val prevUnpack = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_UNPACK_ALIGNMENT, prevUnpack, 0)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        val buf = ByteBuffer.allocateDirect(rgbaBytes.size).apply {
            put(rgbaBytes)
            position(0)
        }
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES20.GL_RGBA,
            RealColorGradingEngine.CURVE_LUT_SIZE,
            1,
            0,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            buf
        )
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, prevUnpack[0].coerceAtLeast(1))
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return texId
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val safeW = inputWidth.coerceAtLeast(1)
        val safeH = inputHeight.coerceAtLeast(1)
        texelWidth = 1f / safeW.toFloat()
        texelHeight = 1f / safeH.toFloat()
        return Size(safeW, safeH)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram
        if (!isInitialized || program == null) {
            throw VideoFrameProcessingException("Color grading shader program is not initialized")
        }
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            program.setSamplerTexIdUniform("uCurveLut", curveLutTexId, /* texUnitIndex= */ 1)
            program.setFloatsUniform("uTexelSize", floatArrayOf(texelWidth, texelHeight))

            program.setFloatUniform("uExposureMul", params.exposureMultiplier)
            program.setFloatUniform("uBrightnessOffset", params.brightnessOffset)
            program.setFloatUniform("uContrast", params.contrast)
            program.setFloatUniform("uSaturation", params.saturation)
            program.setFloatUniform("uTemperature", params.temperature)
            program.setFloatUniform("uTint", params.tint)
            program.setFloatUniform("uHighlights", params.highlights)
            program.setFloatUniform("uShadows", params.shadows)
            program.setFloatUniform("uWhites", params.whites)
            program.setFloatUniform("uBlacks", params.blacks)
            program.setFloatUniform("uVibrance", params.vibrance)
            program.setFloatUniform("uInvGamma", params.invGamma)
            program.setFloatUniform("uGain", params.gain)
            program.setFloatUniform("uLift", params.lift)
            program.setFloatUniform("uGlobalHueDeg", params.globalHueDegrees)
            program.setFloatUniform("uVignette", params.vignette)
            program.setFloatUniform("uFade", params.fade)
            program.setFloatUniform("uSharpenAmount", params.sharpenAmount)
            program.setFloatUniform("uFilmGrain", params.filmGrain)

            program.setFloatsUniform("uShadowWheel", params.shadowWheelRgbLum)
            program.setFloatsUniform("uMidtoneWheel", params.midtoneWheelRgbLum)
            program.setFloatsUniform("uHighlightWheel", params.highlightWheelRgbLum)

            program.setFloatUniform("uHasHsl", if (params.hasHslWork) 1f else 0f)
            program.setFloatUniform("uHasCurves", if (params.hasCustomCurves) 1f else 0f)

            val h = params.hslAdjustPacked
            for (idx in 0 until 8) {
                program.setFloatsUniform(
                    "uHsl$idx",
                    floatArrayOf(h[idx * 3], h[idx * 3 + 1], h[idx * 3 + 2])
                )
            }

            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        isInitialized = false
        try {
            glProgram?.delete()
        } catch (e: GlUtil.GlException) {
            Log.w("SerpColorGradingGl", "Error deleting GL program during release", e)
        } finally {
            glProgram = null
        }
        if (curveLutTexId != 0) {
            runCatching { GLES20.glDeleteTextures(1, intArrayOf(curveLutTexId), 0) }
            curveLutTexId = 0
        }
        super.release()
    }
}
