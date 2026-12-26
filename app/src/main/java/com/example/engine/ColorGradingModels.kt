package com.example.engine

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class ColorPoint(
    @SerializedName("x") val x: Float, // 0.0 to 1.0
    @SerializedName("y") val y: Float  // 0.0 to 1.0
)

data class ColorCurveConfig(
    @SerializedName("masterPoints") val masterPoints: List<ColorPoint> = listOf(ColorPoint(0f, 0f), ColorPoint(1f, 1f)),
    @SerializedName("redPoints") val redPoints: List<ColorPoint> = listOf(ColorPoint(0f, 0f), ColorPoint(1f, 1f)),
    @SerializedName("greenPoints") val greenPoints: List<ColorPoint> = listOf(ColorPoint(0f, 0f), ColorPoint(1f, 1f)),
    @SerializedName("bluePoints") val bluePoints: List<ColorPoint> = listOf(ColorPoint(0f, 0f), ColorPoint(1f, 1f))
)

data class ColorWheelValues(
    @SerializedName("red") val red: Float = 0f,     // -100 to 100
    @SerializedName("green") val green: Float = 0f, // -100 to 100
    @SerializedName("blue") val blue: Float = 0f,   // -100 to 100
    @SerializedName("luminance") val luminance: Float = 0f // -100 to 100
)

data class ColorWheelsConfig(
    @SerializedName("shadows") val shadows: ColorWheelValues = ColorWheelValues(),
    @SerializedName("midtones") val midtones: ColorWheelValues = ColorWheelValues(),
    @SerializedName("highlights") val highlights: ColorWheelValues = ColorWheelValues()
)

data class HslRangeAdjust(
    @SerializedName("rangeName") val rangeName: String, // Red, Orange, Yellow, Green, Cyan, Blue, Purple, Magenta
    @SerializedName("hueShift") val hueShift: Float = 0f,         // -180 to 180
    @SerializedName("saturation") val saturation: Float = 0f,     // -100 to 100
    @SerializedName("lightness") val lightness: Float = 0f      // -100 to 100
)

data class ColorGradingPreset(
    @SerializedName("id") val id: String = UUID.randomUUID().toString(),
    @SerializedName("name") val name: String,
    @SerializedName("category") val category: String = "Standard",
    @SerializedName("exposure") val exposure: Float = 0f,
    @SerializedName("brightness") val brightness: Float = 0f,
    @SerializedName("contrast") val contrast: Float = 1.0f,
    @SerializedName("saturation") val saturation: Float = 1.0f,
    @SerializedName("temperature") val temperature: Float = 0f,
    @SerializedName("tint") val tint: Float = 0f,
    @SerializedName("highlights") val highlights: Float = 0f,
    @SerializedName("shadows") val shadows: Float = 0f,
    @SerializedName("vignette") val vignette: Float = 0f,
    @SerializedName("fade") val fade: Float = 0f,
    @SerializedName("sharpen") val sharpen: Float = 0f,
    @SerializedName("filmGrain") val filmGrain: Float = 0f,
    @SerializedName("vibrance") val vibrance: Float = 0f
) {
    companion object {
        fun getBuiltinPresets(): List<ColorGradingPreset> = listOf(
            ColorGradingPreset(name = "Cinematic", category = "Pro", contrast = 1.25f, saturation = 0.9f, temperature = 0.15f, shadows = -15f, highlights = 10f, vignette = 25f, fade = 10f, sharpen = 15f),
            ColorGradingPreset(name = "Teal & Orange", category = "Pro", contrast = 1.3f, saturation = 1.1f, temperature = 0.3f, tint = -0.2f, shadows = -20f, highlights = 15f, vignette = 30f),
            ColorGradingPreset(name = "Film Look", category = "Pro", contrast = 1.15f, saturation = 0.85f, fade = 20f, filmGrain = 25f, temperature = 0.1f),
            ColorGradingPreset(name = "Warm", category = "Mood", temperature = 0.35f, tint = 0.1f, saturation = 1.05f, highlights = 5f),
            ColorGradingPreset(name = "Cool", category = "Mood", temperature = -0.35f, tint = 0.05f, contrast = 1.1f, shadows = 10f),
            ColorGradingPreset(name = "Vintage", category = "Retro", contrast = 1.2f, saturation = 0.7f, fade = 35f, filmGrain = 40f, temperature = 0.2f),
            ColorGradingPreset(name = "Black & White", category = "Mono", saturation = 0.0f, contrast = 1.35f, filmGrain = 20f, vignette = 30f),
            ColorGradingPreset(name = "Natural", category = "Standard", contrast = 1.0f, saturation = 1.0f, exposure = 0f),
            ColorGradingPreset(name = "Portrait", category = "People", contrast = 1.05f, saturation = 0.95f, highlights = -10f, shadows = 15f, sharpen = 10f),
            ColorGradingPreset(name = "Landscape", category = "Nature", contrast = 1.2f, saturation = 1.2f, vibrance = 15f, sharpen = 25f, vignette = 15f)
        ).map { it }
    }
}

data class ColorGradingConfig(
    @SerializedName("id") val id: String = "cgc_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("exposure") val exposure: Float = 0f,         // -2.0 to +2.0 EV
    @SerializedName("brightness") val brightness: Float = 0f,     // -100 to 100
    @SerializedName("contrast") val contrast: Float = 1.0f,       // 0.5 to 2.0
    @SerializedName("saturation") val saturation: Float = 1.0f,   // 0.0 to 2.0
    @SerializedName("temperature") val temperature: Float = 0f, // -1.0 to 1.0 (Cool to Warm)
    @SerializedName("tint") val tint: Float = 0f,             // -1.0 to 1.0 (Green to Magenta)
    @SerializedName("highlights") val highlights: Float = 0f,   // -100 to 100
    @SerializedName("shadows") val shadows: Float = 0f,         // -100 to 100
    @SerializedName("whites") val whites: Float = 0f,           // -100 to 100
    @SerializedName("blacks") val blacks: Float = 0f,           // -100 to 100
    @SerializedName("vibrance") val vibrance: Float = 0f,       // -100 to 100
    @SerializedName("gamma") val gamma: Float = 1.0f,           // 0.5 to 2.0
    @SerializedName("gain") val gain: Float = 1.0f,             // 0.0 to 2.0
    @SerializedName("lift") val lift: Float = 0f,             // -1.0 to 1.0
    @SerializedName("hue") val hue: Float = 0f,                 // -180 to 180 degrees
    @SerializedName("vignette") val vignette: Float = 0f,       // 0 to 100
    @SerializedName("fade") val fade: Float = 0f,               // 0 to 100
    @SerializedName("sharpen") val sharpen: Float = 0f,         // 0 to 100
    @SerializedName("filmGrain") val filmGrain: Float = 0f,     // 0 to 100
    @SerializedName("selectedPresetName") val selectedPresetName: String = "Normal",
    @SerializedName("presetIntensity") val presetIntensity: Float = 1.0f, // 0.0 to 1.0
    @SerializedName("curves") val curves: ColorCurveConfig = ColorCurveConfig(),
    @SerializedName("colorWheels") val colorWheels: ColorWheelsConfig = ColorWheelsConfig(),
    @SerializedName("hslRanges") val hslRanges: List<HslRangeAdjust> = listOf(
        HslRangeAdjust("Red"), HslRangeAdjust("Orange"), HslRangeAdjust("Yellow"),
        HslRangeAdjust("Green"), HslRangeAdjust("Cyan"), HslRangeAdjust("Blue"),
        HslRangeAdjust("Purple"), HslRangeAdjust("Magenta")
    ),
    @SerializedName("customPresets") val customPresets: List<ColorGradingPreset> = emptyList(),
    @SerializedName("sidecarFileName") val sidecarFileName: String = ""
) {
    fun hasActiveGrading(): Boolean =
        exposure != 0f || brightness != 0f || contrast != 1.0f || saturation != 1.0f ||
        temperature != 0f || tint != 0f || highlights != 0f || shadows != 0f ||
        whites != 0f || blacks != 0f || vibrance != 0f || gamma != 1.0f ||
        gain != 1.0f || lift != 0f || hue != 0f || vignette > 0f || fade > 0f ||
        sharpen > 0f || filmGrain > 0f || selectedPresetName != "Normal"
}

object ColorGradingSidecarStore {
    private const val DIR_NAME = "color_grading_data"
    private val gson = Gson()
    private val SAFE_NAME_REGEX = Regex("[^a-zA-Z0-9_\\-]")

    fun sidecarDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun buildFileName(projectId: String, clipId: String): String {
        val safeProj = projectId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "proj" }
        val safeClip = clipId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "clip" }
        return "cgr_${safeProj}_${safeClip}.json"
    }

    fun saveConfig(context: Context, fileName: String, config: ColorGradingConfig): Result<File> = runCatching {
        val dir = sidecarDir(context)
        val cleanName = File(fileName).name.ifBlank { "cgr_default.json" }
        val target = File(dir, cleanName)
        val tmp = File(dir, "$cleanName.tmp")
        tmp.writeText(gson.toJson(config))
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        target
    }

    fun loadConfig(context: Context, fileName: String): ColorGradingConfig? {
        if (fileName.isBlank()) return null
        val target = File(sidecarDir(context), File(fileName).name)
        if (!target.exists() || target.length() <= 0L) return null
        return runCatching {
            gson.fromJson(target.readText(), ColorGradingConfig::class.java)
        }.getOrNull()
    }
}
