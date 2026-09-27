package com.example.domain.model

import androidx.compose.ui.graphics.Color
import com.google.gson.annotations.SerializedName

/**
 * Aspect ratio presets for Basic Crop Tool
 */
enum class CropAspectRatioPreset(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_1_1("1:1", 1f),
    RATIO_4_5("4:5", 4f / 5f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_239_1("2.39:1", 2.39f),
    FREE("Free Crop", null)
}

/**
 * Normalized crop bounding box (0.0 to 1.0)
 */
data class CropNormalizedRect(
    @SerializedName("left") val left: Float = 0f,
    @SerializedName("top") val top: Float = 0f,
    @SerializedName("right") val right: Float = 1f,
    @SerializedName("bottom") val bottom: Float = 1f
)

/**
 * Basic Filter Presets
 */
enum class BasicFilterPreset(val displayName: String, val description: String) {
    ORIGINAL("Original", "Natural colors without filter"),
    WARM("Warm", "Golden sunset tone and warm glow"),
    COOL("Cool", "Crisp oceanic and arctic cyan tones"),
    BRIGHT("Bright", "High exposure luminous boost"),
    CONTRAST("Contrast", "Punchy deep shadows and bright peaks"),
    VINTAGE("Vintage", "Nostalgic retro film character"),
    BLACK_AND_WHITE("Black & White", "Classic monochrome cinema look"),
    FADE("Fade", "Muted matte shadows and soft highlights"),
    VIVID("Vivid", "Rich high saturation colors"),
    SOFT("Soft", "Dreamy pastel aesthetic")
}

/**
 * Basic Adjustments model (-100 to +100)
 */
data class BasicAdjustments(
    @SerializedName("brightness") val brightness: Float = 0f,
    @SerializedName("contrast") val contrast: Float = 0f,
    @SerializedName("saturation") val saturation: Float = 0f,
    @SerializedName("temperature") val temperature: Float = 0f,
    @SerializedName("tint") val tint: Float = 0f,
    @SerializedName("highlights") val highlights: Float = 0f,
    @SerializedName("shadows") val shadows: Float = 0f,
    @SerializedName("sharpen") val sharpen: Float = 0f
) {
    val isDefault: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f &&
                temperature == 0f && tint == 0f && highlights == 0f &&
                shadows == 0f && sharpen == 0f
}

/**
 * Basic Transition Types
 */
enum class BasicTransitionType(val displayName: String) {
    NONE("None"),
    CUT("Cut"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    SLIDE_UP("Slide Up"),
    SLIDE_DOWN("Slide Down"),
    ZOOM("Zoom")
}

/**
 * Text Alignment Options
 */
enum class BasicTextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

/**
 * Basic Timeline Text Layer
 */
data class BasicTextLayer(
    @SerializedName("id") val id: String,
    @SerializedName("text") val text: String,
    @SerializedName("startTimeMs") val startTimeMs: Long,
    @SerializedName("endTimeMs") val endTimeMs: Long,
    @SerializedName("positionX") val positionX: Float = 0.5f,
    @SerializedName("positionY") val positionY: Float = 0.75f,
    @SerializedName("scale") val scale: Float = 1.0f,
    @SerializedName("rotation") val rotation: Float = 0f,
    @SerializedName("fontFamily") val fontFamily: String = "Bold",
    @SerializedName("fontSizeSp") val fontSizeSp: Float = 24f,
    @SerializedName("alignment") val alignment: BasicTextAlignment = BasicTextAlignment.CENTER,
    @SerializedName("textColorHex") val textColorHex: String = "#FFFFFF",
    @SerializedName("bgColorHex") val bgColorHex: String = "#00000000",
    @SerializedName("hasBackground") val hasBackground: Boolean = false,
    @SerializedName("bgRadiusDp") val bgRadiusDp: Float = 8f,
    @SerializedName("opacity") val opacity: Float = 1.0f
)

/**
 * Sticker Type categories
 */
enum class BasicStickerCategory(val label: String) {
    EMOJI("Emojis"),
    SHAPES("Shapes"),
    ARROWS("Arrows"),
    ICONS("Icons")
}

/**
 * Basic Timeline Sticker Layer
 */
data class BasicStickerLayer(
    @SerializedName("id") val id: String,
    @SerializedName("category") val category: BasicStickerCategory = BasicStickerCategory.EMOJI,
    @SerializedName("content") val content: String = "🔥",
    @SerializedName("startTimeMs") val startTimeMs: Long,
    @SerializedName("endTimeMs") val endTimeMs: Long,
    @SerializedName("positionX") val positionX: Float = 0.5f,
    @SerializedName("positionY") val positionY: Float = 0.5f,
    @SerializedName("scale") val scale: Float = 1.0f,
    @SerializedName("rotation") val rotation: Float = 0f,
    @SerializedName("opacity") val opacity: Float = 1.0f,
    @SerializedName("tintColorHex") val tintColorHex: String = "#FFFFFF"
)

/**
 * Audio Track on timeline
 */
data class BasicAudioClipModel(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("uri") val uri: String,
    @SerializedName("timelineStartMs") val timelineStartMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 5000L,
    @SerializedName("volume") val volume: Float = 0.8f,
    @SerializedName("isMuted") val isMuted: Boolean = false,
    @SerializedName("fadeInDurationMs") val fadeInDurationMs: Long = 0L,
    @SerializedName("fadeOutDurationMs") val fadeOutDurationMs: Long = 0L
)

/**
 * Master Basic Clip Model for non-destructive video editing
 */
data class BasicClipModel(
    @SerializedName("id") val id: String,
    @SerializedName("mediaUri") val mediaUri: String,
    @SerializedName("title") val title: String,
    @SerializedName("sourceDurationMs") val sourceDurationMs: Long,
    @SerializedName("trimStartMs") val trimStartMs: Long = 0L,
    @SerializedName("trimEndMs") val trimEndMs: Long = sourceDurationMs,
    @SerializedName("timelineStartMs") val timelineStartMs: Long = 0L,
    @SerializedName("speed") val speed: Float = 1.0f,
    @SerializedName("keepPitch") val keepPitch: Boolean = true,
    @SerializedName("volume") val volume: Float = 1.0f,
    @SerializedName("isMuted") val isMuted: Boolean = false,
    @SerializedName("fadeInDurationMs") val fadeInDurationMs: Long = 0L,
    @SerializedName("fadeOutDurationMs") val fadeOutDurationMs: Long = 0L,
    @SerializedName("rotationDegrees") val rotationDegrees: Int = 0,
    @SerializedName("flipHorizontal") val flipHorizontal: Boolean = false,
    @SerializedName("flipVertical") val flipVertical: Boolean = false,
    @SerializedName("cropPreset") val cropPreset: CropAspectRatioPreset = CropAspectRatioPreset.ORIGINAL,
    @SerializedName("cropRect") val cropRect: CropNormalizedRect = CropNormalizedRect(),
    @SerializedName("filterPreset") val filterPreset: BasicFilterPreset = BasicFilterPreset.ORIGINAL,
    @SerializedName("filterIntensity") val filterIntensity: Float = 1.0f,
    @SerializedName("adjustments") val adjustments: BasicAdjustments = BasicAdjustments(),
    @SerializedName("transitionIn") val transitionIn: BasicTransitionType = BasicTransitionType.NONE,
    @SerializedName("transitionInDurationMs") val transitionInDurationMs: Long = 500L,
    @SerializedName("effects") val effects: List<ProEffectInstance> = emptyList(),
    @SerializedName("trackIndex") val trackIndex: Int = 0,
    @SerializedName("width") val width: Int = 1920,
    @SerializedName("height") val height: Int = 1080,
    @SerializedName("fps") val fps: Int = 30
) {
    val trimmedDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(100L) / speed).toLong()

    val sourcePlayDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)
}

/**
 * Basic Editor Active Tool Selection
 */
enum class BasicActiveTool(val label: String) {
    NONE("Select Tool"),
    TRIM("Trim"),
    SPLIT("Split"),
    CROP("Crop"),
    ROTATE("Rotate & Flip"),
    SPEED("Speed"),
    AUDIO("Audio"),
    FILTER("Filters"),
    ADJUST("Adjust"),
    EFFECTS("FX Pro"),
    TEXT("Text Overlay"),
    STICKER("Stickers"),
    TRANSITION("Transitions"),
    INSPECTOR("Inspector")
}

/**
 * Complete state for a basic editing project
 */
data class BasicTimelineProject(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("videoClips") val videoClips: List<BasicClipModel> = emptyList(),
    @SerializedName("audioClips") val audioClips: List<BasicAudioClipModel> = emptyList(),
    @SerializedName("textLayers") val textLayers: List<BasicTextLayer> = emptyList(),
    @SerializedName("stickerLayers") val stickerLayers: List<BasicStickerLayer> = emptyList(),
    @SerializedName("currentPlayheadMs") val currentPlayheadMs: Long = 0L,
    @SerializedName("lastModifiedMs") val lastModifiedMs: Long = System.currentTimeMillis()
) {
    val totalDurationMs: Long
        get() {
            var maxMs = 0L
            videoClips.forEach { clip ->
                val end = clip.timelineStartMs + clip.trimmedDurationMs
                if (end > maxMs) maxMs = end
            }
            audioClips.forEach { audio ->
                val end = audio.timelineStartMs + audio.durationMs
                if (end > maxMs) maxMs = end
            }
            textLayers.forEach { text ->
                if (text.endTimeMs > maxMs) maxMs = text.endTimeMs
            }
            stickerLayers.forEach { sticker ->
                if (sticker.endTimeMs > maxMs) maxMs = sticker.endTimeMs
            }
            return if (maxMs > 0L) maxMs else 5000L
        }
}
