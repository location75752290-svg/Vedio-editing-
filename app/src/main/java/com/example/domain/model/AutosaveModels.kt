package com.example.domain.model

import com.google.gson.annotations.SerializedName

enum class AutosaveEditorType {
    VIDEO_EDITOR,
    TIMELINE_EDITOR,
    TEXT_TO_VIDEO,
    BASIC_EDITOR
}

/**
 * Envelope persisted in Room `projects.clipsDataJson` (with `isAutoSavedDraft = true`)
 * so each project has an isolated, versioned autosave slot without altering Room v6 schema.
 */
data class AutosaveDraftEnvelope(
    @SerializedName("schemaVersion") val schemaVersion: Int = CURRENT_AUTOSAVE_SCHEMA_VERSION,
    @SerializedName("editorType") val editorType: String,
    @SerializedName("originalProjectId") val originalProjectId: String,
    @SerializedName("savedProjectTimestampMs") val savedProjectTimestampMs: Long = 0L,
    @SerializedName("draftUpdatedAtMs") val draftUpdatedAtMs: Long = System.currentTimeMillis(),
    @SerializedName("projectTitle") val projectTitle: String = "",
    @SerializedName("payloadJson") val payloadJson: String = ""
) {
    companion object {
        const val CURRENT_AUTOSAVE_SCHEMA_VERSION = 1
    }
}

/**
 * Full Video Editor autosave state covering canonical VisionCutProjectData plus all
 * in-editor controls (effects, speed curve, adjustments, voice/audio fades, bg remover, captions).
 */
data class VideoEditorAutosaveState(
    @SerializedName("projectData") val projectData: VisionCutProjectData,
    @SerializedName("selectedTransition") val selectedTransition: String? = "Fade",
    @SerializedName("transitionDurationSec") val transitionDurationSec: Float = 0.8f,
    @SerializedName("overlayColorArgb") val overlayColorArgb: Int = -1,
    @SerializedName("overlayPosition") val overlayPosition: String = "Center",
    @SerializedName("stickerEmoji") val stickerEmoji: String = "",
    @SerializedName("videoVolume") val videoVolume: Float = 100f,
    @SerializedName("musicVolume") val musicVolume: Float = 100f,
    @SerializedName("selectedResolution") val selectedResolution: String = "1080p",
    @SerializedName("selectedFps") val selectedFps: Int = 30,
    @SerializedName("isHdrEnabled") val isHdrEnabled: Boolean = true,
    @SerializedName("selectedBitrate") val selectedBitrate: String = "Auto Recommended",
    @SerializedName("selectedColorGrading") val selectedColorGrading: String = "Rec.709 Standard",
    @SerializedName("selectedEncoder") val selectedEncoder: String = "H.264 AVC (Highly Compatible)",
    @SerializedName("showCaptions") val showCaptions: Boolean = true,
    @SerializedName("captionStyleJson") val captionStyleJson: String = "",
    @SerializedName("selectedSpeedCurve") val selectedSpeedCurve: String = "Standard",
    @SerializedName("adjBrightness") val adjBrightness: Float = 0f,
    @SerializedName("adjContrast") val adjContrast: Float = 0f,
    @SerializedName("adjSaturation") val adjSaturation: Float = 0f,
    @SerializedName("adjSharpen") val adjSharpen: Float = 0f,
    @SerializedName("adjVignette") val adjVignette: Float = 0f,
    @SerializedName("adjWarmth") val adjWarmth: Float = 0f,
    @SerializedName("selectedCapCutFx") val selectedCapCutFx: String = "None",
    @SerializedName("selectedClipAnimation") val selectedClipAnimation: String = "None",
    @SerializedName("isStabilizationEnabled") val isStabilizationEnabled: Boolean = false,
    @SerializedName("stabilizationMode") val stabilizationMode: String = "Standard",
    @SerializedName("isHdEnhancementEnabled") val isHdEnhancementEnabled: Boolean = false,
    @SerializedName("hdEnhancementLevel") val hdEnhancementLevel: Float = 60f,
    @SerializedName("isOpticalFlowEnabled") val isOpticalFlowEnabled: Boolean = false,
    @SerializedName("selectedVoiceEffect") val selectedVoiceEffect: String = "Normal",
    @SerializedName("audioFadeInSec") val audioFadeInSec: Float = 0f,
    @SerializedName("audioFadeOutSec") val audioFadeOutSec: Float = 0f,
    @SerializedName("selectedSoundFx") val selectedSoundFx: String = "",
    @SerializedName("videoSketchesJson") val videoSketchesJson: String = "",
    @SerializedName("newtonConfigJson") val newtonConfigJson: String = "",
    @SerializedName("tiktokWatermarkConfigJson") val tiktokWatermarkConfigJson: String = "",
    @SerializedName("spatial3DConfigJson") val spatial3DConfigJson: String = "",
    @SerializedName("vocalStemConfigJson") val vocalStemConfigJson: String = "",
    @SerializedName("hollywoodLutConfigJson") val hollywoodLutConfigJson: String = "",
    @SerializedName("filterIntensity") val filterIntensity: Float = 1.0f,
    @SerializedName("perFilterIntensitiesJson") val perFilterIntensitiesJson: String = "",
    @SerializedName("adjTint") val adjTint: Float = 0f,
    @SerializedName("adjHighlights") val adjHighlights: Float = 0f,
    @SerializedName("adjShadows") val adjShadows: Float = 0f,
    @SerializedName("adjFade") val adjFade: Float = 0f,
    @SerializedName("adjGrain") val adjGrain: Float = 0f,
    @SerializedName("rotationDegrees") val rotationDegrees: Float = 0f,
    @SerializedName("flipHorizontal") val flipHorizontal: Boolean = false,
    @SerializedName("flipVertical") val flipVertical: Boolean = false,
    @SerializedName("overlayFontStyle") val overlayFontStyle: String = "Sans",
    @SerializedName("pipOverlayUri") val pipOverlayUri: String = "",
    @SerializedName("clipSegmentsJson") val clipSegmentsJson: String = "",
    @SerializedName("activeClipSegmentId") val activeClipSegmentId: String = "clip_0",
    @SerializedName("freezeFrameUri") val freezeFrameUri: String = "",
    @SerializedName("freezeFrameAtMs") val freezeFrameAtMs: Long = -1L,
    @SerializedName("freezeFrameDurationSec") val freezeFrameDurationSec: Float = 0f,
    @SerializedName("reverseRequested") val reverseRequested: Boolean = false,
    @SerializedName("speedCurveJson") val speedCurveJson: String = "",
    @SerializedName("motionTrackingJson") val motionTrackingJson: String = "",
    @SerializedName("objectRemovalJson") val objectRemovalJson: String = "",
    @SerializedName("smartCutJson") val smartCutJson: String = "",
    @SerializedName("audioStudioJson") val audioStudioJson: String = "",
    @SerializedName("colorGradingJson") val colorGradingJson: String = "",
    @SerializedName("multitrackStateJson") val multitrackStateJson: String = ""
)

data class SerializableTimelineClip(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("durationSeconds") val durationSeconds: Float,
    @SerializedName("startOffsetSeconds") val startOffsetSeconds: Float,
    @SerializedName("colorArgb") val colorArgb: Long,
    @SerializedName("typeName") val typeName: String,
    @SerializedName("thumbnailRes") val thumbnailRes: Int? = null,
    @SerializedName("textContent") val textContent: String? = null
)

data class TimelineEditorAutosaveState(
    @SerializedName("schemaVersion") val schemaVersion: Int = 1,
    @SerializedName("projectId") val projectId: String,
    @SerializedName("projectTitle") val projectTitle: String,
    @SerializedName("currentPlayheadSec") val currentPlayheadSec: Float = 0f,
    @SerializedName("totalDurationSec") val totalDurationSec: Float = 60f,
    @SerializedName("zoomLevel") val zoomLevel: Float = 1.0f,
    @SerializedName("isMagneticSnapEnabled") val isMagneticSnapEnabled: Boolean = true,
    @SerializedName("isGridOverlayVisible") val isGridOverlayVisible: Boolean = false,
    @SerializedName("activeAspectRatio") val activeAspectRatio: String = "16:9",
    @SerializedName("speedCurveMultiplier") val speedCurveMultiplier: Float = 1.0f,
    @SerializedName("volumeLevel") val volumeLevel: Float = 100f,
    @SerializedName("exposureValue") val exposureValue: Float = 0f,
    @SerializedName("contrastValue") val contrastValue: Float = 0f,
    @SerializedName("saturationValue") val saturationValue: Float = 0f,
    @SerializedName("selectedClipId") val selectedClipId: String? = null,
    @SerializedName("trackOrder") val trackOrder: List<String> = DEFAULT_TRACK_ORDER,
    @SerializedName("videoClips") val videoClips: List<SerializableTimelineClip> = emptyList(),
    @SerializedName("audioClips") val audioClips: List<SerializableTimelineClip> = emptyList(),
    @SerializedName("textClips") val textClips: List<SerializableTimelineClip> = emptyList(),
    @SerializedName("effectClips") val effectClips: List<SerializableTimelineClip> = emptyList(),
    @SerializedName("stickerClips") val stickerClips: List<SerializableTimelineClip> = emptyList()
) {
    companion object {
        val DEFAULT_TRACK_ORDER = listOf("VIDEO", "AUDIO", "TEXT", "EFFECT", "STICKER")
    }
}

data class RecoverableVideoEditorDraft(
    val draftRowId: String,
    val originalProjectId: String,
    val draftUpdatedAtMs: Long,
    val savedProjectTimestampMs: Long,
    val state: VideoEditorAutosaveState
)

data class RecoverableTimelineDraft(
    val draftRowId: String,
    val originalProjectId: String,
    val draftUpdatedAtMs: Long,
    val savedProjectTimestampMs: Long,
    val state: TimelineEditorAutosaveState
)

data class RecoverableTtvDraft(
    val draftRowId: String?, // null when recovered directly from incomplete text_to_video_projects row
    val originalProjectId: String,
    val draftUpdatedAtMs: Long,
    val savedProjectTimestampMs: Long,
    val project: TextToVideoProject,
    val isFromAutosaveDraftRow: Boolean
)

data class TimelineProjectLoadResult(
    val savedState: TimelineEditorAutosaveState?,
    val savedLastModifiedMs: Long,
    val recoverableDraft: RecoverableTimelineDraft?,
    val corruptDraftRowId: String? = null,
    val corruptDraftMessage: String? = null
)

data class TtvProjectLoadWithRecoveryResult(
    val savedProject: TextToVideoProject?,
    val recoverableDraft: RecoverableTtvDraft?,
    val corruptDraftRowId: String? = null,
    val corruptDraftMessage: String? = null
)

/**
 * Full Basic Editor autosave & saved-project state covering BasicTimelineProject
 * plus active selection/zoom parameters (ephemeral undo/redo stacks are intentionally excluded).
 */
data class BasicEditorAutosaveState(
    @SerializedName("schemaVersion") val schemaVersion: Int = CURRENT_BASIC_SCHEMA_VERSION,
    @SerializedName("project") val project: BasicTimelineProject,
    @SerializedName("selectedClipId") val selectedClipId: String? = null,
    @SerializedName("selectedTextId") val selectedTextId: String? = null,
    @SerializedName("selectedStickerId") val selectedStickerId: String? = null,
    @SerializedName("timelineZoom") val timelineZoom: Float = 1.0f
) {
    companion object {
        const val CURRENT_BASIC_SCHEMA_VERSION = 1
    }
}

data class RecoverableBasicEditorDraft(
    val draftRowId: String,
    val originalProjectId: String,
    val draftUpdatedAtMs: Long,
    val savedProjectTimestampMs: Long,
    val state: BasicEditorAutosaveState
)

data class BasicEditorProjectLoadResult(
    val savedState: BasicEditorAutosaveState?,
    val savedLastModifiedMs: Long,
    val recoverableDraft: RecoverableBasicEditorDraft?,
    val corruptDraftRowId: String? = null,
    val corruptDraftMessage: String? = null
)
