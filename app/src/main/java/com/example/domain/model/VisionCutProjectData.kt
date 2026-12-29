package com.example.domain.model

import com.google.gson.annotations.SerializedName

/**
 * Real GLSL / composited transition configuration stored per clip junction or clip boundary.
 */
data class ClipTransitionConfig(
    @SerializedName("type") val type: String = TYPE_CROSS_DISSOLVE,
    @SerializedName("durationMs") val durationMs: Long = 800L,
    @SerializedName("direction") val direction: String = "Left",
    @SerializedName("enabled") val enabled: Boolean = true
) {
    fun isActive(): Boolean = enabled && type.isNotBlank() && type != TYPE_NONE && durationMs > 0L

    companion object {
        const val TYPE_NONE = "None"
        const val TYPE_CROSS_DISSOLVE = "Cross Dissolve"
        const val TYPE_FADE_IN = "Fade In"
        const val TYPE_FADE_OUT = "Fade Out"
        const val TYPE_WIPE_LEFT = "Wipe Left"
        const val TYPE_WIPE_RIGHT = "Wipe Right"
        const val TYPE_WIPE_UP = "Wipe Up"
        const val TYPE_WIPE_DOWN = "Wipe Down"
        const val TYPE_SLIDE_LEFT = "Slide Left"
        const val TYPE_SLIDE_RIGHT = "Slide Right"
        const val TYPE_ZOOM = "Zoom Transition"

        val ALL_REQUIRED_TYPES = listOf(
            TYPE_CROSS_DISSOLVE,
            TYPE_FADE_IN,
            TYPE_FADE_OUT,
            TYPE_WIPE_LEFT,
            TYPE_WIPE_RIGHT,
            TYPE_WIPE_UP,
            TYPE_WIPE_DOWN,
            TYPE_SLIDE_LEFT,
            TYPE_SLIDE_RIGHT,
            TYPE_ZOOM
        )
    }
}

/**
 * Per-clip isolated visual adjustments, CapCut FX, blur, and effect window.
 * Owned directly by each [ProjectCutItem] so edits on Clip 1 never mutate Clip 2.
 */
data class ClipEffectsConfig(
    @SerializedName("brightness") val brightness: Float = 0f,
    @SerializedName("contrast") val contrast: Float = 0f,
    @SerializedName("saturation") val saturation: Float = 0f,
    @SerializedName("warmth") val warmth: Float = 0f,
    @SerializedName("tint") val tint: Float = 0f,
    @SerializedName("highlights") val highlights: Float = 0f,
    @SerializedName("shadows") val shadows: Float = 0f,
    @SerializedName("sharpen") val sharpen: Float = 0f,
    @SerializedName("fade") val fade: Float = 0f,
    @SerializedName("vignette") val vignette: Float = 0f,
    @SerializedName("grain") val grain: Float = 0f,
    @SerializedName("blurAmount") val blurAmount: Float = 0f,
    @SerializedName("capCutFx") val capCutFx: String = "None",
    @SerializedName("clipAnimation") val clipAnimation: String = "None",
    @SerializedName("effectStartOffsetMs") val effectStartOffsetMs: Long = 0L,
    @SerializedName("effectEndOffsetMs") val effectEndOffsetMs: Long = -1L, // -1 = full clip duration
    @SerializedName("enabled") val enabled: Boolean = true
) {
    fun hasActiveAdjustments(): Boolean =
        enabled && (
            brightness != 0f || contrast != 0f || saturation != 0f ||
                warmth != 0f || tint != 0f || highlights != 0f ||
                shadows != 0f || sharpen != 0f || fade != 0f ||
                vignette != 0f || grain != 0f
            )

    fun hasActiveFxOrBlur(): Boolean =
        enabled && (
            blurAmount > 0.5f ||
                (capCutFx.isNotBlank() && capCutFx != "None") ||
                (clipAnimation.isNotBlank() && clipAnimation != "None")
            )

    fun hasAnyActive(): Boolean = hasActiveAdjustments() || hasActiveFxOrBlur()

    fun isEffectActiveAtClipRelativeMs(clipRelativeMs: Long, clipDurationMs: Long): Boolean {
        if (!enabled) return false
        val start = effectStartOffsetMs.coerceAtLeast(0L)
        val end = if (effectEndOffsetMs < 0L) clipDurationMs.coerceAtLeast(start) else effectEndOffsetMs.coerceAtLeast(start)
        return clipRelativeMs in start..end
    }
}

data class ProjectCutItem(
    @SerializedName("id") val id: String,
    @SerializedName("startMs") val startMs: Long,
    @SerializedName("endMs") val endMs: Long,
    @SerializedName("label") val label: String = "",
    @SerializedName("filterName") val filterName: String = "Normal",
    @SerializedName("filterIntensity") val filterIntensity: Float = 1.0f,
    @SerializedName("speed") val speed: Float = 1.0f,
    @SerializedName("perFilterIntensities") val perFilterIntensities: Map<String, Float> = emptyMap(),
    @SerializedName("isReversed") val isReversed: Boolean = false,
    @SerializedName("speedCurve") val speedCurve: com.example.engine.SpeedCurveConfig? = null,
    @SerializedName("motionTracking") val motionTracking: com.example.engine.MotionTrackingConfig? = null,
    @SerializedName("objectRemoval") val objectRemoval: com.example.engine.ObjectRemovalConfig? = null,
    @SerializedName("smartCut") val smartCut: com.example.engine.SmartCutConfig? = null,
    @SerializedName("audioStudio") val audioStudio: com.example.engine.AudioStudioConfig? = null,
    @SerializedName("colorGrading") val colorGrading: com.example.engine.ColorGradingConfig? = null,
    @SerializedName("transitionToNext") val transitionToNext: ClipTransitionConfig? = null,
    @SerializedName("incomingTransition") val incomingTransition: ClipTransitionConfig? = null,
    @SerializedName("clipEffects") val clipEffects: ClipEffectsConfig? = null
)

data class ProjectCropConfig(
    @SerializedName("ratio") val ratio: String = "Original",
    @SerializedName("rectX") val rectX: Float = 0f,
    @SerializedName("rectY") val rectY: Float = 0f,
    @SerializedName("rectWidth") val rectWidth: Float = 1f,
    @SerializedName("rectHeight") val rectHeight: Float = 1f,
    @SerializedName("rotationDegrees") val rotationDegrees: Float = 0f,
    @SerializedName("flipHorizontal") val flipHorizontal: Boolean = false,
    @SerializedName("flipVertical") val flipVertical: Boolean = false
)

data class ProjectFilterConfig(
    @SerializedName("filterName") val filterName: String = "None",
    @SerializedName("intensity") val intensity: Float = 1.0f,
    @SerializedName("brightness") val brightness: Float = 0f,
    @SerializedName("contrast") val contrast: Float = 1.0f,
    @SerializedName("saturation") val saturation: Float = 1.0f,
    @SerializedName("vignette") val vignette: Float = 0f,
    @SerializedName("temperature") val temperature: Float = 0f,
    @SerializedName("tint") val tint: Float = 0f,
    @SerializedName("highlights") val highlights: Float = 0f,
    @SerializedName("shadows") val shadows: Float = 0f,
    @SerializedName("sharpen") val sharpen: Float = 0f,
    @SerializedName("fade") val fade: Float = 0f,
    @SerializedName("grain") val grain: Float = 0f,
    @SerializedName("perFilterIntensities") val perFilterIntensities: Map<String, Float> = emptyMap()
)

data class ProjectTextOverlay(
    @SerializedName("id") val id: String,
    @SerializedName("text") val text: String,
    @SerializedName("startMs") val startMs: Long,
    @SerializedName("endMs") val endMs: Long,
    @SerializedName("positionX") val positionX: Float = 0.5f,
    @SerializedName("positionY") val positionY: Float = 0.5f,
    @SerializedName("colorHex") val colorHex: String = "#FFFFFF",
    @SerializedName("fontSizeSp") val fontSizeSp: Float = 24f,
    @SerializedName("fontName") val fontName: String = "Medium",
    @SerializedName("fontStyle") val fontStyle: String = "Sans",
    @SerializedName("backgroundColorHex") val backgroundColorHex: String = "#00000000",
    @SerializedName("strokeColorHex") val strokeColorHex: String = "#000000",
    @SerializedName("strokeWidth") val strokeWidth: Float = 0f,
    @SerializedName("shadowEnabled") val shadowEnabled: Boolean = true,
    @SerializedName("opacity") val opacity: Float = 1.0f,
    @SerializedName("rotationDegrees") val rotationDegrees: Float = 0f,
    @SerializedName("scale") val scale: Float = 1.0f,
    @SerializedName("alignment") val alignment: String = "Center",
    @SerializedName("entryAnimation") val entryAnimation: String = "None",
    @SerializedName("exitAnimation") val exitAnimation: String = "None",
    @SerializedName("textAnimation") val textAnimation: String = "None",
    @SerializedName("zOrder") val zOrder: Int = 0,
    @SerializedName("isEnabled") val isEnabled: Boolean = true
)

data class ProjectKeyframeItem(
    @SerializedName("timeMs") val timeMs: Long,
    @SerializedName("scale") val scale: Float = 1.0f,
    @SerializedName("rotation") val rotation: Float = 0f,
    @SerializedName("translateX") val translateX: Float = 0f,
    @SerializedName("translateY") val translateY: Float = 0f
)

data class ProjectCaptionWord(
    @SerializedName("word") val word: String,
    @SerializedName("startMs") val startMs: Long,
    @SerializedName("endMs") val endMs: Long
)

data class ProjectCaptionItem(
    @SerializedName("id") val id: String,
    @SerializedName("startMs") val startMs: Long,
    @SerializedName("endMs") val endMs: Long,
    @SerializedName("text") val text: String,
    @SerializedName("words") val words: List<ProjectCaptionWord> = emptyList()
)

data class ProjectMusicTrack(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("uri") val uri: String = "",
    @SerializedName("startMs") val startMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("volume") val volume: Float = 0.8f
)

data class ProjectBgRemoverConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("mode") val mode: String = "green_screen",
    @SerializedName("colorHex") val colorHex: String = "#00FF00",
    @SerializedName("featherAmount") val featherAmount: Int = 30,
    @SerializedName("blurAmount") val blurAmount: Int = 20,
    @SerializedName("isHighQuality") val isHighQuality: Boolean = false,
    @SerializedName("replaceBgUri") val replaceBgUri: String = ""
)

data class VisionCutProjectData(
    @SerializedName("version") val version: String = "1.8",
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("createdTimeMs") val createdTimeMs: Long,
    @SerializedName("lastModifiedMs") val lastModifiedMs: Long,
    @SerializedName("videoUri") val videoUri: String,
    @SerializedName("videoName") val videoName: String = "",
    @SerializedName("videoDurationMs") val videoDurationMs: Long,
    @SerializedName("projectDuration") val projectDuration: Float = 0f,
    @SerializedName("playheadPositionMs") val playheadPositionMs: Long = 0L,
    @SerializedName("musicUri") val musicUri: String = "",
    @SerializedName("cuts") val cuts: List<ProjectCutItem> = emptyList(),
    @SerializedName("crop") val crop: ProjectCropConfig = ProjectCropConfig(),
    @SerializedName("speed") val speed: Float = 1.0f,
    @SerializedName("filters") val filters: ProjectFilterConfig = ProjectFilterConfig(),
    @SerializedName("text") val text: List<ProjectTextOverlay> = emptyList(),
    @SerializedName("keyframes") val keyframes: List<ProjectKeyframeItem> = emptyList(),
    @SerializedName("captions") val captions: List<ProjectCaptionItem> = emptyList(),
    @SerializedName("music") val music: List<ProjectMusicTrack> = emptyList(),
    @SerializedName("bgRemover") val bgRemover: ProjectBgRemoverConfig = ProjectBgRemoverConfig(),
    @SerializedName("thumbnailPath") val thumbnailPath: String = "",
    @SerializedName("filePath") val filePath: String = "",
    @SerializedName("pipOverlayUri") val pipOverlayUri: String = "",
    @SerializedName("freezeFrameUri") val freezeFrameUri: String = "",
    @SerializedName("freezeFrameAtMs") val freezeFrameAtMs: Long = -1L,
    @SerializedName("freezeFrameDurationSec") val freezeFrameDurationSec: Float = 0f,
    @SerializedName("reverseRequested") val reverseRequested: Boolean = false,
    @SerializedName("speedCurve") val speedCurve: com.example.engine.SpeedCurveConfig? = null,
    @SerializedName("motionTracking") val motionTracking: com.example.engine.MotionTrackingConfig? = null,
    @SerializedName("objectRemoval") val objectRemoval: com.example.engine.ObjectRemovalConfig? = null,
    @SerializedName("smartCut") val smartCut: com.example.engine.SmartCutConfig? = null,
    @SerializedName("audioStudio") val audioStudio: com.example.engine.AudioStudioConfig? = null,
    @SerializedName("colorGrading") val colorGrading: com.example.engine.ColorGradingConfig? = null,
    @SerializedName("multitrackState") val multitrackState: com.example.engine.MultitrackTimelineState? = null
)
