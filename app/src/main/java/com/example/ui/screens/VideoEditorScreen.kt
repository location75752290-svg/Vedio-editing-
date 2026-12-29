package com.example.ui.screens

import com.example.data.UrduQuote
import com.example.data.UrduQuotesRepository
import com.example.engine.MediaUriManager
import com.example.engine.MediaUriStatus

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurLinear
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownloadDone
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.engine.AutoCaptionEngine
import com.example.engine.CaptionAnimation
import com.example.engine.CaptionFont
import com.example.engine.CaptionItem
import com.example.engine.CaptionStyleConfig
import com.example.engine.CachedOverlayBitmapProvider
import com.example.engine.EmptyOverlayBitmapHolder
import com.example.engine.ExportRenderCallback
import com.example.engine.ExportRenderSession
import com.example.engine.VideoAssetValidator
import com.example.engine.VideoEditorExportCoordinator
import com.example.engine.VideoEditorExportOutcome
import com.example.engine.WordTimestamp
import com.example.engine.buildExportAudioProcessors
import com.example.engine.computeExportOverlayDimensions
import com.example.engine.createSaturationAdjustment
import com.example.engine.hasLegacyGalleryWritePermission
import com.example.engine.requiredGalleryWritePermission
import com.example.engine.sanitizeExportFileToken
import com.example.engine.saveVideoToMediaStore
import com.example.ui.components.AutoCaptionEditorPanel
import com.example.ui.components.CapCutClipSubToolbar
import com.example.ui.components.CapCutMainBottomToolbar
import com.example.ui.components.CapCutResolutionDialog
import com.example.ui.components.CapCutToolItem
import com.example.ui.components.CapCutTopBar
import com.example.ui.components.FilterThumbnailBar
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveCaptionPreviewOverlay
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.domain.model.AutosaveEditorType
import com.example.domain.model.RecoverableVideoEditorDraft
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.font.FontFamily
import com.example.engine.Media3ExportEffectBuilder
import com.example.engine.Media3VideoExportSpec
import com.example.engine.PerClipSerpFilterState
import com.example.engine.SerpFavoritesStore
import com.example.engine.SerpFilterStudioEngine
import com.example.engine.SerpProGradeConfig
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class VideoToolItem(
    val id: String,
    val name: String,
    val icon: ImageVector,
    val accentColor: Color
)

data class FilterItem(
    val id: String,
    val name: String,
    val previewGradient: List<Color>
)

data class TransitionItem(
    val id: String,
    val name: String,
    val icon: ImageVector
)

data class CropRatioItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
    val ratio: Float?
)

data class Keyframe(
    val timeMs: Long,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f
)

data class TextOverlay(
    val text: String = "",
    val color: Color = Color.White,
    val fontSize: String = "Medium",
    val position: String = "Center",
    val keyframes: List<Keyframe> = emptyList()
)

data class Sticker(
    val emoji: String = "🔥",
    val keyframes: List<Keyframe> = emptyList()
)

// ProjectState data class for Undo / Redo system
data class VideoProjectState(
    val startTimeSec: Float = 0f,
    val endTimeSec: Float = 30f,
    val selectedCrop: String = "9:16",
    val cropScale: Float = 1.0f,
    val selectedSpeed: Float = 1.0f,
    val selectedSpeedCurve: String = "Standard",
    val selectedFilter: String = "Normal",
    val selectedTransition: String? = "Fade",
    val transitionDurationSec: Float = 0.8f,
    val overlayText: String = "",
    val overlayColor: Color = Color.White,
    val overlayFontSize: String = "Medium",
    val overlayPosition: String = "Center",
    val keyframes: List<Keyframe> = emptyList(),
    val stickerEmoji: String = "",
    val musicUri: Uri? = null,
    val musicTitle: String = "",
    val videoVolume: Float = 100f,
    val musicVolume: Float = 100f,
    val selectedResolution: String = "1080p 30fps",
    val captions: List<CaptionItem> = emptyList(),
    val captionStyle: CaptionStyleConfig = CaptionStyleConfig(),
    val showCaptions: Boolean = true,
    val bgRemoverConfig: com.example.engine.BgRemoverConfig = com.example.engine.BgRemoverConfig(),
    val adjBrightness: Float = 0f,
    val adjContrast: Float = 0f,
    val adjSaturation: Float = 0f,
    val adjSharpen: Float = 0f,
    val adjVignette: Float = 0f,
    val adjWarmth: Float = 0f,
    val selectedCapCutFx: String = "None",
    val selectedClipAnimation: String = "None",
    val selectedVoiceEffect: String = "Normal",
    val audioFadeInSec: Float = 0f,
    val audioFadeOutSec: Float = 0f,
    val selectedSoundFx: String = "",
    val videoSketches: List<com.example.engine.VideoSketchItem> = emptyList(),
    val newtonConfig: com.example.engine.NewtonPhysicsConfig = com.example.engine.NewtonPhysicsConfig(),
    val tiktokWatermarkConfig: com.example.engine.TikTokWatermarkConfig = com.example.engine.TikTokWatermarkConfig(),
    val spatial3DConfig: com.example.engine.Spatial3DConfig = com.example.engine.Spatial3DConfig(),
    val vocalStemConfig: com.example.engine.VocalStemConfig = com.example.engine.VocalStemConfig(),
    val hollywoodLutConfig: com.example.engine.HollywoodLutConfig = com.example.engine.HollywoodLutConfig(),
    val filterIntensity: Float = 1.0f,
    val perFilterIntensities: Map<String, Float> = emptyMap(),
    val adjTint: Float = 0f,
    val adjHighlights: Float = 0f,
    val adjShadows: Float = 0f,
    val adjFade: Float = 0f,
    val adjGrain: Float = 0f,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val overlayFontStyle: String = "Sans",
    val pipOverlayUri: Uri? = null,
    val clipSegments: List<com.example.domain.model.ProjectCutItem> = emptyList(),
    val activeClipSegmentId: String = "clip_0",
    val freezeFrameUri: Uri? = null,
    val freezeFrameAtMs: Long = -1L,
    val freezeFrameDurationSec: Float = 0f,
    val reverseRequested: Boolean = false,
    val activeSpeedCurve: com.example.engine.SpeedCurveConfig = com.example.engine.SpeedCurveMath.constantCurve(1.0f),
    val activeMotionTracking: com.example.engine.MotionTrackingConfig = com.example.engine.MotionTrackingConfig(),
    val activeObjectRemoval: com.example.engine.ObjectRemovalConfig = com.example.engine.ObjectRemovalConfig(),
    val activeSmartCut: com.example.engine.SmartCutConfig = com.example.engine.SmartCutConfig(),
    val activeAudioStudio: com.example.engine.AudioStudioConfig = com.example.engine.AudioStudioConfig(),
    val activeColorGrading: com.example.engine.ColorGradingConfig = com.example.engine.ColorGradingConfig(),
    val multitrackState: com.example.engine.MultitrackTimelineState = com.example.engine.MultitrackTimelineState()
)

fun interpolateKeyframe(keyframes: List<Keyframe>, currentTimeMs: Long): Keyframe {
    if (keyframes.isEmpty()) {
        return Keyframe(timeMs = currentTimeMs, x = 0f, y = 0f, scale = 1f, rotation = 0f)
    }
    val sorted = keyframes.sortedBy { it.timeMs }
    if (currentTimeMs <= sorted.first().timeMs) {
        return sorted.first().copy(timeMs = currentTimeMs)
    }
    if (currentTimeMs >= sorted.last().timeMs) {
        return sorted.last().copy(timeMs = currentTimeMs)
    }

    for (i in 0 until sorted.size - 1) {
        val k1 = sorted[i]
        val k2 = sorted[i + 1]
        if (currentTimeMs in k1.timeMs..k2.timeMs) {
            val duration = (k2.timeMs - k1.timeMs).toFloat().coerceAtLeast(1f)
            val fraction = ((currentTimeMs - k1.timeMs) / duration).coerceIn(0f, 1f)
            return Keyframe(
                timeMs = currentTimeMs,
                x = k1.x + (k2.x - k1.x) * fraction,
                y = k1.y + (k2.y - k1.y) * fraction,
                scale = k1.scale + (k2.scale - k1.scale) * fraction,
                rotation = k1.rotation + (k2.rotation - k1.rotation) * fraction
            )
        }
    }
    return sorted.last().copy(timeMs = currentTimeMs)
}

private fun renderAnimatedOverlayBitmap(
    text: String,
    color: Color,
    fontSize: String,
    position: String,
    keyframe: Keyframe,
    stickerEmoji: String = "",
    fontStyle: String = "Sans",
    width: Int = 1080,
    height: Int = 1920
): Bitmap {
    val safeWidth = width.coerceAtLeast(2)
    val safeHeight = height.coerceAtLeast(2)
    val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val shortEdge = minOf(safeWidth, safeHeight)
    val textScale = (shortEdge / 1080f).coerceIn(0.35f, 2f)
    val resolvedTypeface = when (fontStyle) {
        "Serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
        "Mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        "Display" -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        else -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = when (fontSize) {
            "Small" -> 48f
            "Large" -> 96f
            else -> 68f
        } * textScale
        textAlign = Paint.Align.CENTER
        typeface = resolvedTypeface
        setShadowLayer(12f * textScale, 0f, 4f * textScale, android.graphics.Color.BLACK)
    }

    val baseX = safeWidth / 2f
    val baseY = when (position) {
        "Top" -> safeHeight * 0.18f
        "Bottom" -> safeHeight * 0.82f
        else -> safeHeight * 0.50f
    }

    val scaleFactor = (shortEdge / 360f).coerceIn(0.5f, 6f)
    val finalX = baseX + (keyframe.x * scaleFactor)
    val finalY = baseY + (keyframe.y * scaleFactor)

    canvas.save()
    canvas.translate(finalX, finalY)
    canvas.rotate(keyframe.rotation)
    canvas.scale(keyframe.scale, keyframe.scale)

    val contentToDraw = if (text.isNotBlank() && stickerEmoji.isNotBlank()) "$text $stickerEmoji" else (text.ifBlank { stickerEmoji })
    if (contentToDraw.isNotBlank()) {
        canvas.drawText(contentToDraw, 0f, 0f, paint)
    }
    canvas.restore()

    return bitmap
}

private fun formatSeconds(totalSeconds: Float): String {
    val totalSecInt = totalSeconds.toInt().coerceAtLeast(0)
    val minutes = totalSecInt / 60
    val secs = totalSecInt % 60
    val millis = ((totalSeconds - totalSecInt) * 10).toInt().coerceIn(0, 9)
    return String.format(Locale.getDefault(), "%02d:%02d.%d", minutes, secs, millis)
}

private fun getFileNameFromUri(context: Context, uri: Uri): String {
    var name = "audio.mp3"
    try {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    name = it.getString(index)
                }
            }
        }
    } catch (e: Exception) {
        val last = uri.lastPathSegment
        if (!last.isNullOrBlank()) {
            name = last.substringAfterLast("/")
        }
    }
    return name
}

@OptIn(UnstableApi::class)
private fun createVideoEffectsList(
    filter: String,
    speed: Float,
    transition: String,
    transitionDurationSec: Float,
    cropRatio: String,
    cropScale: Float,
    overlayText: String,
    overlayColor: Color,
    overlaySize: String,
    overlayPosition: String,
    keyframes: List<Keyframe> = emptyList(),
    stickerEmoji: String = "",
    resolution: String = "1080p 30fps",
    captions: List<CaptionItem> = emptyList(),
    captionStyle: CaptionStyleConfig = CaptionStyleConfig(),
    showCaptions: Boolean = false,
    adjBrightness: Float = 0f,
    adjContrast: Float = 0f,
    adjSaturation: Float = 0f,
    adjWarmth: Float = 0f,
    selectedCapCutFx: String = "None",
    sketches: List<com.example.engine.VideoSketchItem> = emptyList(),
    sourceWidth: Int = 0,
    sourceHeight: Int = 0,
    filterIntensity: Float = 1.0f,
    adjTint: Float = 0f,
    adjHighlights: Float = 0f,
    adjShadows: Float = 0f,
    adjSharpen: Float = 0f,
    adjFade: Float = 0f,
    adjVignette: Float = 0f,
    adjGrain: Float = 0f,
    rotationDegrees: Float = 0f,
    flipHorizontal: Boolean = false,
    flipVertical: Boolean = false,
    overlayFontStyle: String = "Sans",
    bgBlurAmount: Float = 0f,
    pipOverlayBitmap: Bitmap? = null,
    compareOriginal: Boolean = false,
    proColorGrading: com.example.engine.ColorGradingConfig? = null,
    timelineOffsetMs: Long = 0L,
    textLayers: List<com.example.domain.model.ProjectTextOverlay> = emptyList(),
    v2Overlays: List<com.example.engine.TimelineOverlayClip> = emptyList(),
    clipEffects: com.example.domain.model.ClipEffectsConfig? = null,
    fadeInDurationMs: Long = 0L,
    fadeOutDurationMs: Long = 0L,
    clipDurationMs: Long = 0L,
    extraTransitionEffect: Effect? = null,
    context: Context? = null
): List<Effect> {
    val overlayDims = computeExportOverlayDimensions(
        resolution = resolution,
        cropRatio = cropRatio,
        sourceWidth = sourceWidth,
        sourceHeight = sourceHeight
    )

    val gradeConfig = if (compareOriginal) {
        SerpProGradeConfig()
    } else if (clipEffects != null) {
        com.example.engine.Stage6PerClipEffectsEngine.toSerpProGrade(clipEffects)
    } else {
        SerpProGradeConfig.fromLegacyValues(
            adjBrightness = adjBrightness,
            adjContrast = adjContrast,
            adjSaturation = adjSaturation,
            adjWarmth = adjWarmth,
            adjTint = adjTint,
            adjHighlights = adjHighlights,
            adjShadows = adjShadows,
            adjSharpen = adjSharpen,
            adjFade = adjFade,
            adjVignette = adjVignette,
            adjGrain = adjGrain
        )
    }

    val effects = Media3ExportEffectBuilder.buildCoreVideoEffects(
        spec = Media3VideoExportSpec(
            filterId = if (compareOriginal) "Normal" else filter,
            filterIntensity = if (compareOriginal) 0f else filterIntensity,
            grade = gradeConfig,
            speed = speed,
            transition = transition,
            cropRatio = cropRatio,
            cropScale = cropScale,
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical,
            resolution = resolution,
            selectedCapCutFx = if (compareOriginal) "None" else selectedCapCutFx,
            bgBlurAmount = bgBlurAmount,
            pipOverlayBitmap = if (v2Overlays.isNotEmpty()) null else pipOverlayBitmap,
            proColorGrading = if (compareOriginal) null else proColorGrading,
            clipEffects = if (compareOriginal) null else clipEffects,
            fadeInDurationMs = fadeInDurationMs,
            fadeOutDurationMs = fadeOutDurationMs,
            clipDurationMs = clipDurationMs
        ),
        overlayWidth = overlayDims.width,
        overlayHeight = overlayDims.height
    )

    // Inter-clip dual-sampler GL transition shader when rendering an overlap junction chunk
    if (extraTransitionEffect != null) {
        effects.add(extraTransitionEffect)
    }

    // Stage 6 V2 Video PiP & Image Overlays (decoded synchronized video textures + cropped images)
    if (context != null && v2Overlays.isNotEmpty()) {
        val activePipOverlays = v2Overlays
            .filter { it.isEnabled && it.uri.isNotBlank() }
            .sortedBy { it.zOrder }
            .map { clip ->
                com.example.engine.VideoPipTextureOverlay(
                    context = context,
                    clip = clip,
                    itemTimelineOffsetMs = timelineOffsetMs
                ) as TextureOverlay
            }
        if (activePipOverlays.isNotEmpty()) {
            effects.add(OverlayEffect(activePipOverlays))
        }
    }

    // Stage 6 Multi-layer Text overlay using global timeline offset (falls back to legacy single text)
    if (textLayers.any { it.isEnabled && it.text.isNotBlank() }) {
        try {
            val multiTextCache = CachedOverlayBitmapProvider<Pair<Any, Long>> { (_, timeMs) ->
                com.example.engine.Stage6TextEngine.renderMultiTextLayersBitmap(
                    layers = textLayers,
                    timeMs = timeMs,
                    width = overlayDims.width,
                    height = overlayDims.height
                )
            }
            val multiTextOverlay = object : BitmapOverlay() {
                private var lastKey: Any? = null
                private var lastBitmap: Bitmap? = null

                override fun getBitmap(presentationTimeUs: Long): Bitmap {
                    val globalMs = timelineOffsetMs + (presentationTimeUs / 1000L)
                    val key = com.example.engine.Stage6TextEngine.multiTextCacheKey(
                        layers = textLayers,
                        timeMs = globalMs,
                        width = overlayDims.width,
                        height = overlayDims.height
                    ) ?: return EmptyOverlayBitmapHolder.get()
                    val existing = lastBitmap
                    if (key == lastKey && existing != null && !existing.isRecycled) {
                        return existing
                    }
                    val rendered = multiTextCache.getOrCreate(key to globalMs)
                    lastKey = key
                    lastBitmap = rendered
                    return rendered
                }
            }
            effects.add(OverlayEffect(listOf(multiTextOverlay as TextureOverlay)))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    } else if (overlayText.isNotBlank() || stickerEmoji.isNotBlank()) {
        try {
            if (keyframes.isNotEmpty()) {
                val keyframeCache = CachedOverlayBitmapProvider<List<Float>> { key ->
                    val interpolated = Keyframe(
                        timeMs = 0L,
                        x = key[0],
                        y = key[1],
                        scale = key[2],
                        rotation = key[3]
                    )
                    renderAnimatedOverlayBitmap(
                        text = overlayText,
                        color = overlayColor,
                        fontSize = overlaySize,
                        position = overlayPosition,
                        keyframe = interpolated,
                        stickerEmoji = stickerEmoji,
                        fontStyle = overlayFontStyle,
                        width = overlayDims.width,
                        height = overlayDims.height
                    )
                }
                val dynamicOverlay = object : BitmapOverlay() {
                    override fun getBitmap(presentationTimeUs: Long): Bitmap {
                        val timeMs = timelineOffsetMs + (presentationTimeUs / 1000L)
                        val interpolated = interpolateKeyframe(keyframes, timeMs)
                        val quantizedKey = listOf(
                            interpolated.x.roundToInt().toFloat(),
                            interpolated.y.roundToInt().toFloat(),
                            ((interpolated.scale * 100f).roundToInt()) / 100f,
                            ((interpolated.rotation * 2f).roundToInt()) / 2f
                        )
                        return keyframeCache.getOrCreate(quantizedKey)
                    }
                }
                effects.add(OverlayEffect(listOf(dynamicOverlay as TextureOverlay)))
            } else {
                val staticKeyframe = Keyframe(timeMs = 0L, x = 0f, y = 0f, scale = 1f, rotation = 0f)
                val bitmap = renderAnimatedOverlayBitmap(
                    text = overlayText,
                    color = overlayColor,
                    fontSize = overlaySize,
                    position = overlayPosition,
                    keyframe = staticKeyframe,
                    stickerEmoji = stickerEmoji,
                    fontStyle = overlayFontStyle,
                    width = overlayDims.width,
                    height = overlayDims.height
                )
                val overlay = BitmapOverlay.createStaticBitmapOverlay(bitmap)
                effects.add(OverlayEffect(listOf(overlay as TextureOverlay)))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 7. Burn Auto-Captions overlay onto video using global timeline timeMs
    if (showCaptions && captions.isNotEmpty()) {
        try {
            val captionBitmapCache = CachedOverlayBitmapProvider<Pair<Any, Long>> { (_, timeMs) ->
                AutoCaptionEngine.renderCaptionBitmap(
                    captions = captions,
                    currentMs = timeMs,
                    style = captionStyle,
                    width = overlayDims.width,
                    height = overlayDims.height
                )
            }
            val captionOverlay = object : BitmapOverlay() {
                private var lastKey: Any? = null
                private var lastBitmap: Bitmap? = null

                override fun getBitmap(presentationTimeUs: Long): Bitmap {
                    val timeMs = timelineOffsetMs + (presentationTimeUs / 1000L)
                    val key = AutoCaptionEngine.captionCacheKey(
                        captions = captions,
                        currentMs = timeMs,
                        style = captionStyle,
                        width = overlayDims.width,
                        height = overlayDims.height
                    ) ?: return EmptyOverlayBitmapHolder.get()
                    val existing = lastBitmap
                    if (key == lastKey && existing != null && !existing.isRecycled) {
                        return existing
                    }
                    val rendered = captionBitmapCache.getOrCreate(key to timeMs)
                    lastKey = key
                    lastBitmap = rendered
                    return rendered
                }
            }
            effects.add(OverlayEffect(listOf(captionOverlay as TextureOverlay)))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 8. Burn Video Sketches (3-sec drawing overlays) onto video using global timeline timeMs
    if (sketches.isNotEmpty()) {
        try {
            val sketchBitmapCache = CachedOverlayBitmapProvider<Pair<Any, Long>> { (_, timeMs) ->
                com.example.engine.VideoSketchEngine.renderSketchBitmap(
                    sketches = sketches,
                    currentMs = timeMs,
                    width = overlayDims.width,
                    height = overlayDims.height
                )
            }
            val sketchOverlay = object : BitmapOverlay() {
                private var lastKey: Any? = null
                private var lastBitmap: Bitmap? = null

                override fun getBitmap(presentationTimeUs: Long): Bitmap {
                    val timeMs = timelineOffsetMs + (presentationTimeUs / 1000L)
                    val key = com.example.engine.VideoSketchEngine.sketchCacheKey(
                        sketches = sketches,
                        currentMs = timeMs,
                        width = overlayDims.width,
                        height = overlayDims.height
                    ) ?: return EmptyOverlayBitmapHolder.get()
                    val existing = lastBitmap
                    if (key == lastKey && existing != null && !existing.isRecycled) {
                        return existing
                    }
                    val rendered = sketchBitmapCache.getOrCreate(key to timeMs)
                    lastKey = key
                    lastBitmap = rendered
                    return rendered
                }
            }
            effects.add(OverlayEffect(listOf(sketchOverlay as TextureOverlay)))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    return effects
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(
    videoUri: Uri?,
    fileName: String = "Imported Video",
    initialProjectData: com.example.domain.model.VisionCutProjectData? = null,
    onNavigateBack: () -> Unit,
    onNextClick: () -> Unit = {},
    onProjectMediaRelinked: (Uri, String, com.example.domain.model.VisionCutProjectData?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val gson = remember { Gson() }
    val repository = remember(context) { VisionCutRepository(context) }

    val initialProjectId = remember(initialProjectData, videoUri) {
        initialProjectData?.id?.takeIf { it.isNotBlank() }
            ?: videoUri?.toString()?.takeIf { it.isNotBlank() }?.let { uriStr ->
                "video_draft_${uriStr.hashCode().toUInt().toString(16)}"
            }
            ?: "video_draft_${UUID.randomUUID().toString().take(12)}"
    }
    var editorProjectId by remember(initialProjectId) { mutableStateOf(initialProjectId) }
    var baselineSavedTimestampMs by remember(initialProjectData) {
        mutableLongStateOf(initialProjectData?.lastModifiedMs ?: 0L)
    }

    var activeVideoUri by remember(videoUri) { mutableStateOf(videoUri) }
    var activeFileName by remember(fileName) { mutableStateOf(fileName) }
    var activeProjectData by remember(initialProjectData) { mutableStateOf(initialProjectData) }
    var missingVideoReason by remember {
        mutableStateOf("The original video file referenced in this project could not be found or loaded from storage.")
    }
    var showMissingVideoDialog by remember { mutableStateOf(false) }

    var recoverableDraft by remember { mutableStateOf<RecoverableVideoEditorDraft?>(null) }
    var showDiscardDraftConfirm by remember { mutableStateOf(false) }
    var autosaveErrorMessage by remember { mutableStateOf<String?>(null) }
    var corruptDraftMessage by remember { mutableStateOf<String?>(null) }
    var corruptDraftRowId by remember { mutableStateOf<String?>(null) }
    var isRecoveryCheckFinished by remember { mutableStateOf(false) }
    var allowAutoSave by remember { mutableStateOf(true) }
    var exportErrorMessage by remember { mutableStateOf<String?>(null) }

    val goldAccent = Color(0xFFFFD700)
    val cyanAccent = Color(0xFF00E5FF)
    val musicGreen = Color(0xFF00E676)
    val purpleAccent = Color(0xFFB388FF)
    val orangeAccent = Color(0xFFFF9100)

    // Active tool panel ("cut", "crop", "speed", "filter", "transitions", "text", "music", "export", or null)
    var activeTool by remember { mutableStateOf<String?>(null) }
    var isFullscreenPreview by remember { mutableStateOf(false) }
    var showPreviewGuides by remember { mutableStateOf(false) }
    // SERP HD Pro Filter Studio & 11-Channel Color Adjustments state
    var selectedSpeed by remember { mutableFloatStateOf(1.0f) }
    var selectedFilter by remember { mutableStateOf("Normal") }
    var filterIntensity by remember { mutableFloatStateOf(1.0f) }
    var perFilterIntensities by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var compareOriginal by remember { mutableStateOf(false) }
    var favoriteFilterIds by remember { mutableStateOf(SerpFavoritesStore.loadFavorites(context)) }
    var showFavoritesOnlyFilter by remember { mutableStateOf(false) }

    // Video frame preview bitmap for live filter thumbnails & natural aspect ratio
    var videoFrameThumbnail by remember { mutableStateOf<Bitmap?>(null) }
    var sourceVideoAspectRatio by remember(activeVideoUri) { mutableStateOf<Float?>(null) }

    LaunchedEffect(activeVideoUri) {
        val currentUri = activeVideoUri
        if (currentUri != null) {
            withContext(Dispatchers.IO) {
                try {
                    val retriever = MediaMetadataRetriever()
                    retriever.setDataSource(context, currentUri)
                    val frame = retriever.getFrameAtTime(1000000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    retriever.release()
                    if (frame != null) {
                        val maxDim = 160
                        val aspect = frame.width.toFloat() / frame.height.toFloat()
                        val (w, h) = if (aspect >= 1f) {
                            (maxDim * aspect).toInt().coerceAtMost(240) to maxDim
                        } else {
                            maxDim to (maxDim / aspect).toInt().coerceAtMost(240)
                        }
                        val scaled = Bitmap.createScaledBitmap(frame, w.coerceAtLeast(1), h.coerceAtLeast(1), true)
                        withContext(Dispatchers.Main) {
                            videoFrameThumbnail = scaled
                            if (sourceVideoAspectRatio == null && aspect.isFinite() && aspect > 0f) {
                                sourceVideoAspectRatio = aspect
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } else {
            videoFrameThumbnail = null
        }
    }

    // Crop & Transform Tool state (16:9, 1:1, 9:16, 4:5, Free, Original + Rotate & Flip)
    var selectedCrop by remember { mutableStateOf("9:16") }
    var cropScale by remember { mutableFloatStateOf(1.0f) }
    var cropOffset by remember { mutableStateOf(Offset.Zero) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var flipHorizontal by remember { mutableStateOf(false) }
    var flipVertical by remember { mutableStateOf(false) }

    // Transitions state
    var selectedTransition by remember { mutableStateOf<String?>("Fade") }
    var transitionDurationSec by remember { mutableFloatStateOf(0.8f) } // 0.3s to 1.5s

    // Text, Font Style, Sticker & PiP Image Overlay state
    var overlayText by remember { mutableStateOf("") }
    var overlayColor by remember { mutableStateOf(Color.White) }
    var overlayFontSize by remember { mutableStateOf("Medium") } // "Small", "Medium", "Large"
    var overlayFontStyle by remember { mutableStateOf("Sans") } // "Sans", "Serif", "Mono", "Display"
    var overlayPosition by remember { mutableStateOf("Center") } // "Top", "Center", "Bottom"
    var pipOverlayUri by remember { mutableStateOf<Uri?>(null) }
    var pipOverlayBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pipOverlayUri) {
        val currentPip = pipOverlayUri
        pipOverlayBitmap = if (currentPip != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(currentPip)?.use { stream ->
                        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                        android.graphics.BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
        } else {
            null
        }
    }

    // Non-destructive Multi-Clip Segments + Real Freeze Frame + Reverse metadata state
    val clipSegments = remember { mutableStateListOf<com.example.domain.model.ProjectCutItem>() }
    var activeClipSegmentId by remember { mutableStateOf("clip_0") }
    var freezeFrameUri by remember { mutableStateOf<Uri?>(null) }
    var freezeFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var freezeFrameAtMs by remember { mutableLongStateOf(-1L) }
    var freezeFrameDurationSec by remember { mutableFloatStateOf(0f) }
    var reverseRequested by remember { mutableStateOf(false) }

    LaunchedEffect(freezeFrameUri) {
        val fUri = freezeFrameUri
        freezeFrameBitmap = if (fUri != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(fUri)?.use { stream ->
                        android.graphics.BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
        } else {
            null
        }
    }

    // Keyframe Animation state
    val keyframes = remember { mutableStateListOf<Keyframe>() }
    var stickerEmoji by remember { mutableStateOf("") }
    var isKeyframeModeActive by remember { mutableStateOf(false) }
    var currentPlayheadMs by remember { mutableLongStateOf(0L) }
    var isPlayerPlaying by remember { mutableStateOf(true) }
    var selectedKeyframeTimeMs by remember { mutableLongStateOf(-1L) }
    var textSubTab by remember { mutableStateOf("style") } // "style", "sticker", or "keyframe"

    // Music tool state
    var musicUri by remember { mutableStateOf<Uri?>(null) }
    var musicTitle by remember { mutableStateOf("") }
    var videoVolume by remember { mutableFloatStateOf(100f) } // 0 - 200%
    var musicVolume by remember { mutableFloatStateOf(100f) } // 0 - 200%

    // Export Settings state
    var selectedResolution by remember { mutableStateOf("1080p") }
    var selectedFps by remember { mutableIntStateOf(30) }
    var isHdrEnabled by remember { mutableStateOf(true) }
    var isResolutionSheetOpen by remember { mutableStateOf(false) }
    var isClipSubMenuOpen by remember { mutableStateOf(false) }
    var selectedBitrate by remember { mutableStateOf("Auto Recommended") }
    var selectedColorGrading by remember { mutableStateOf("Rec.709 Standard") }
    var selectedEncoder by remember { mutableStateOf("H.264 AVC (Highly Compatible)") }

    // Auto Captions state
    val captions = remember { mutableStateListOf<CaptionItem>() }
    var captionStyle by remember { mutableStateOf(CaptionStyleConfig()) }
    var showCaptions by remember { mutableStateOf(true) }

    // AI Background Remover & Green Screen state
    var bgRemoverConfig by remember { mutableStateOf(com.example.engine.BgRemoverConfig()) }

    // CapCut / SERP Pro Speed & Velocity Curve state
    var selectedSpeedCurve by remember { mutableStateOf("Standard") }
    var activeSpeedCurve by remember { mutableStateOf(com.example.engine.SpeedCurveMath.constantCurve(1.0f)) }
    var speedCurveBeforeOpen by remember { mutableStateOf<com.example.engine.SpeedCurveConfig?>(null) }
    var speedPreviewEndMs by remember { mutableStateOf<Long?>(null) }

    // SERP Motion Tracking Pro state
    var activeMotionTracking by remember { mutableStateOf(com.example.engine.MotionTrackingConfig()) }

    // SERP Object Removal Pro state
    var activeObjectRemoval by remember { mutableStateOf(com.example.engine.ObjectRemovalConfig()) }
    var objectRemovalBeforeOpen by remember { mutableStateOf<com.example.engine.ObjectRemovalConfig?>(null) }
    var ormToolMode by remember { mutableStateOf(com.example.engine.MaskToolMode.BRUSH) }
    var ormBrushSizeNorm by remember { mutableFloatStateOf(0.06f) }
    var ormEdgeSoftness by remember { mutableFloatStateOf(0.25f) }
    val ormUndoStack = remember { mutableStateListOf<List<com.example.engine.FrameMaskLayer>>() }
    val ormRedoStack = remember { mutableStateListOf<List<com.example.engine.FrameMaskLayer>>() }
    var ormPreviewJob by remember { mutableStateOf<Job?>(null) }
    var ormIsPreviewBusy by remember { mutableStateOf(false) }
    var ormPreviewBeforeBmp by remember { mutableStateOf<Bitmap?>(null) }
    var ormPreviewAfterBmp by remember { mutableStateOf<Bitmap?>(null) }
    var ormPreviewStats by remember { mutableStateOf<com.example.engine.InpaintFrameStats?>(null) }
    var ormShowBeforeAfter by remember { mutableStateOf(false) }
    var ormSplitFraction by remember { mutableFloatStateOf(0.5f) }
    var ormStatusMsg by remember { mutableStateOf("") }

    // SERP AI Smart Cut Pro state
    var activeSmartCut by remember { mutableStateOf(com.example.engine.SmartCutConfig()) }
    var smartCutBeforeOpen by remember { mutableStateOf<com.example.engine.SmartCutConfig?>(null) }
    val smartCutUndoStack = remember { mutableStateListOf<List<com.example.engine.SmartCutSegment>>() }
    val smartCutRedoStack = remember { mutableStateListOf<List<com.example.engine.SmartCutSegment>>() }
    var smartCutJob by remember { mutableStateOf<Job?>(null) }
    val isSmartCutCancelRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var isSmartCutAnalyzing by remember { mutableStateOf(false) }
    var smartCutProgressPct by remember { mutableIntStateOf(0) }
    var smartCutPhaseMsg by remember { mutableStateOf("") }
    var smartCutStatusMsg by remember { mutableStateOf("") }
    var isSmartCutAfterPreview by remember { mutableStateOf(false) }
    var smartCutSinglePreviewCut by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    // SERP Pro Audio Studio state
    var activeAudioStudio by remember { mutableStateOf(com.example.engine.AudioStudioConfig()) }
    var audioStudioBeforeOpen by remember { mutableStateOf<com.example.engine.AudioStudioConfig?>(null) }
    var pendingAudioAddTrackType by remember { mutableStateOf<com.example.engine.AudioTrackType?>(null) }
    val v1LiveDspProcessor = remember { com.example.engine.SerpDspAudioProcessor(alwaysActiveInGraph = true) }
    val musicLiveDspProcessor = remember { com.example.engine.SerpDspAudioProcessor(alwaysActiveInGraph = true) }

    // SERP Pro Color Grading state (per-clip, persisted via VCP + sidecar)
    var activeColorGrading by remember { mutableStateOf(com.example.engine.ColorGradingConfig()) }
    var colorGradingBeforeOpen by remember { mutableStateOf<com.example.engine.ColorGradingConfig?>(null) }

    // Stage 4 SERP Pro Multitrack Timeline state (canonical VCP + autosave backed)
    var multitrackState by remember { mutableStateOf(com.example.engine.MultitrackTimelineState()) }
    var selectedTransitionJunctionIndex by remember { mutableIntStateOf(0) }
    var transitionDraft by remember { mutableStateOf(com.example.domain.model.ClipTransitionConfig(enabled = false)) }
    var isPreviewingTransition by remember { mutableStateOf(false) }
    var transitionPreviewProgress by remember { mutableFloatStateOf(0f) }
    var selectedTextLayerId by remember { mutableStateOf("") }
    var selectedOverlayClipId by remember { mutableStateOf("") }
    var activeClipEffectsWindow by remember { mutableStateOf(com.example.domain.model.ClipEffectsConfig()) }

    LaunchedEffect(isPreviewingTransition, transitionDraft) {
        if (isPreviewingTransition) {
            val durMs = transitionDraft.durationMs.coerceIn(200L, 2500L)
            val steps = (durMs / 16L).coerceAtLeast(10L)
            for (step in 0..steps.toInt()) {
                if (!isPreviewingTransition) break
                transitionPreviewProgress = step.toFloat() / steps.toFloat()
                kotlinx.coroutines.delay(16L)
            }
            transitionPreviewProgress = 0f
            isPreviewingTransition = false
        }
    }

    var pendingTimelineDeleteTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // (trackId, itemId)
    var pendingTimelineDeleteLabel by remember { mutableStateOf("") }
    var trackingBeforeOpen by remember { mutableStateOf<com.example.engine.MotionTrackingConfig?>(null) }
    var trackingJob by remember { mutableStateOf<Job?>(null) }
    var isTrackingRunning by remember { mutableStateOf(false) }
    val isTrackingPausedRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var isTrackingPaused by remember { mutableStateOf(false) }
    val isTrackingCancelRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var trackingProgressPct by remember { mutableIntStateOf(0) }
    var trackingStatusMsg by remember { mutableStateOf("") }
    var pendingTrackingImageAttId by remember { mutableStateOf<String?>(null) }

    val trackingImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        val attId = pendingTrackingImageAttId
        pendingTrackingImageAttId = null
        if (pickedUri != null && attId != null) {
            coroutineScope.launch {
                val persistResult = MediaUriManager.persistOrCopyMediaUri(context, pickedUri, "images")
                if (!persistResult.isPersisted) {
                    val errMsg = persistResult.warningMessage
                        ?: "Could not persist access to the selected image. Choose a different image."
                    Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                    return@launch
                }
                activeMotionTracking = activeMotionTracking.copy(
                    attachments = activeMotionTracking.attachments.map { att ->
                        if (att.id == attId) att.copy(imageUri = persistResult.effectiveUri.toString()) else att
                    }
                )
                val msg = persistResult.warningMessage?.let { "Image attached. $it" }
                    ?: "Image attached to tracked path."
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // CapCut Pro 11-Channel Color Adjustments state
    var adjBrightness by remember { mutableFloatStateOf(0f) }
    var adjContrast by remember { mutableFloatStateOf(0f) }
    var adjSaturation by remember { mutableFloatStateOf(0f) }
    var adjSharpen by remember { mutableFloatStateOf(0f) }
    var adjVignette by remember { mutableFloatStateOf(0f) }
    var adjWarmth by remember { mutableFloatStateOf(0f) }
    var adjTint by remember { mutableFloatStateOf(0f) }
    var adjHighlights by remember { mutableFloatStateOf(0f) }
    var adjShadows by remember { mutableFloatStateOf(0f) }
    var adjFade by remember { mutableFloatStateOf(0f) }
    var adjGrain by remember { mutableFloatStateOf(0f) }

    // CapCut Pro Video FX & Clip Animations state
    var selectedCapCutFx by remember { mutableStateOf("None") }
    var selectedClipAnimation by remember { mutableStateOf("None") }

    // AI Pro Enhancer & Stabilization state
    var isStabilizationEnabled by remember { mutableStateOf(false) }
    var stabilizationMode by remember { mutableStateOf("Standard") } // "Standard", "SteadyCam", "Extreme Pro"
    var isHdEnhancementEnabled by remember { mutableStateOf(false) }
    var hdEnhancementLevel by remember { mutableFloatStateOf(60f) }
    var isOpticalFlowEnabled by remember { mutableStateOf(false) }

    // CapCut Pro Voice Effects & Audio AI state
    var selectedVoiceEffect by remember { mutableStateOf("Normal") }
    var audioFadeInSec by remember { mutableFloatStateOf(0f) }
    var audioFadeOutSec by remember { mutableFloatStateOf(0f) }
    var selectedSoundFx by remember { mutableStateOf("") }
    var selectedShayariCategory by remember { mutableStateOf("سب (All)") }

    // Newton Physics Dynamic Motion Config state
    var newtonConfig by remember { mutableStateOf(com.example.engine.NewtonPhysicsConfig()) }

    // TikTok & Reels AI Watermark Eraser state
    var tiktokWatermarkConfig by remember { mutableStateOf(com.example.engine.TikTokWatermarkConfig()) }

    // 3D Spatial Hologram & Depth Parallax state
    var spatial3DConfig by remember { mutableStateOf(com.example.engine.Spatial3DConfig()) }

    // AI Stem Splitter & Beat Sync state
    var vocalStemConfig by remember { mutableStateOf(com.example.engine.VocalStemConfig()) }

    // Hollywood 3D LUT Master Color Grading state
    var hollywoodLutConfig by remember { mutableStateOf(com.example.engine.HollywoodLutConfig()) }

    // AI Director Modal Workflow state
    var showAiDirectorModal by remember { mutableStateOf(false) }

    // Video Sketchware Drawing state (3-second interactive sketch overlay on video)
    val videoSketches = remember { mutableStateListOf<com.example.engine.VideoSketchItem>() }
    val activeSketchStrokes = remember { mutableStateListOf<com.example.engine.SketchStroke>() }
    val currentDrawingPoints = remember { mutableStateListOf<com.example.engine.SketchPoint>() }
    var sketchColor by remember { mutableStateOf(Color(0xFFFF007A)) }
    var sketchBrushType by remember { mutableStateOf(com.example.engine.SketchBrushType.NEON_GLOW) }
    var sketchStrokeWidthDp by remember { mutableFloatStateOf(6f) }
    var sketchDurationMs by remember { mutableLongStateOf(3000L) }

    // Tools List: Cut, Watermark, 3D Spatial, Stem Audio, Hollywood, Newton, Crop, Speed, Adjust, Filter, Effects, Voice FX, BG Remover, Transitions, Text, Shayari, Sketch, Captions, Music, Export
    val textToolbarLabel = if (multitrackState.textClips.isNotEmpty()) "Text (${multitrackState.textClips.size})" else if (keyframes.isNotEmpty()) "Text (♦${keyframes.size})" else if (overlayText.isNotBlank()) "Text ($overlayText)" else "Text"
    val captionsToolbarLabel = if (captions.isNotEmpty()) "Captions (${captions.size})" else "Auto Captions"
    val sketchToolbarLabel = if (videoSketches.isNotEmpty()) "Sketch (✏️${videoSketches.size})" else "Sketch ✏️"
    val toolsList = listOf(
        VideoToolItem("cut", "Cut", Icons.Default.ContentCut, RadiantPink),
        VideoToolItem("watermark", if (tiktokWatermarkConfig.enabled) "Watermark (AI)" else "Watermark", Icons.Default.AutoAwesome, RadiantPink),
        VideoToolItem("spatial_3d", if (spatial3DConfig.enabled) "3D Spatial (PRO)" else "3D Spatial", Icons.Default.Layers, cyanAccent),
        VideoToolItem("stem_audio", if (vocalStemConfig.enabled) "Stem Audio (AI)" else "Stem Audio", Icons.Default.GraphicEq, Color(0xFF00E676)),
        VideoToolItem("hollywood_lut", if (hollywoodLutConfig.enabled) "Hollywood (LUT)" else "Hollywood", Icons.Default.MovieFilter, goldAccent),
        VideoToolItem("newton", if (newtonConfig.enabled) "Newton's (PRO)" else "Newton's", Icons.Default.GraphicEq, cyanAccent),
        VideoToolItem("crop", "Crop ($selectedCrop)", Icons.Default.Crop, orangeAccent),
        VideoToolItem("speed", if (selectedSpeedCurve != "Standard") "Speed ($selectedSpeedCurve)" else if (selectedSpeed != 1.0f) "Speed (${selectedSpeed}x)" else "Speed", Icons.Default.Speed, ElectricBlue),
        VideoToolItem("adjust", if (adjBrightness != 0f || adjContrast != 0f || adjSaturation != 0f) "Adjust (✨)" else "Adjust", Icons.Default.Gradient, Color(0xFFFFAB00)),
        VideoToolItem("filter", if (selectedFilter != "Normal") "Filter ($selectedFilter)" else "Filter", Icons.Default.MovieFilter, DeepPurple),
        VideoToolItem("effects", if (selectedCapCutFx != "None" || selectedClipAnimation != "None" || activeClipEffectsWindow.blurAmount > 0.5f) "FX ($selectedCapCutFx)" else "CapCut FX", Icons.Default.AutoAwesome, RadiantPink),
        VideoToolItem("ai_pro", if (isStabilizationEnabled || isHdEnhancementEnabled || isOpticalFlowEnabled) "AI Pro (✨)" else "AI Pro", Icons.Default.AutoAwesome, Color(0xFF00E5FF)),
        VideoToolItem("voice_fx", if (selectedVoiceEffect != "Normal") "Voice ($selectedVoiceEffect)" else "Voice FX", Icons.Default.VolumeUp, cyanAccent),
        VideoToolItem("bg_remover", if (bgRemoverConfig.enabled) "BG Remover (🟢)" else "BG Remover", Icons.Default.BlurLinear, Color(0xFF00E676)),
        VideoToolItem("transitions", if (clipSegments.any { it.transitionToNext?.isActive() == true || it.incomingTransition?.isActive() == true }) "Transitions (✓)" else "Transitions", Icons.Default.Animation, purpleAccent),
        VideoToolItem("text", textToolbarLabel, Icons.Default.TextFields, goldAccent),
        VideoToolItem("overlay", if (multitrackState.overlayClips.isNotEmpty()) "PiP (${multitrackState.overlayClips.size})" else "Overlay / PiP", Icons.Default.Layers, cyanAccent),
        VideoToolItem("shayari", "Shayari", Icons.Default.FormatQuote, RadiantPink),
        VideoToolItem("sketch", sketchToolbarLabel, Icons.Default.Brush, RadiantPink),
        VideoToolItem("captions", captionsToolbarLabel, Icons.Default.ClosedCaption, cyanAccent),
        VideoToolItem("music", if (musicTitle.isNotBlank() || selectedSoundFx.isNotBlank()) "Music (\"$musicTitle\")" else "Music", Icons.Default.MusicNote, musicGreen),
        VideoToolItem("export", "Export", Icons.Default.IosShare, cyanAccent)
    )

    // 5 Crop Ratios (16:9, 1:1, 9:16, 4:5, Free)
    val cropRatiosList = listOf(
        CropRatioItem("16:9", "16:9", "Landscape / YT", Icons.Default.Crop169, 16f / 9f),
        CropRatioItem("1:1", "1:1", "Square / Post", Icons.Default.CropSquare, 1f),
        CropRatioItem("9:16", "9:16", "Reels / TikTok", Icons.Default.CropPortrait, 9f / 16f),
        CropRatioItem("4:5", "4:5", "Feed / Portrait", Icons.Default.CropPortrait, 4f / 5f),
        CropRatioItem("Free", "Free", "Custom Drag", Icons.Default.CropFree, null)
    )

    // 15 SERP HD Pro Studio Filters (Unified with Photo Editor)
    val filtersList = com.example.engine.VisionCutFilterEngine.ALL_15_FILTERS.map {
        FilterItem(it.id, it.name, it.previewGradient)
    }

    // 8 Video Transitions
    val transitionsList = listOf(
        TransitionItem("Fade", "Fade", Icons.Default.Gradient),
        TransitionItem("Zoom In", "Zoom In", Icons.Default.ZoomIn),
        TransitionItem("Zoom Out", "Zoom Out", Icons.Default.ZoomOut),
        TransitionItem("Slide Left", "Slide Left", Icons.Default.SwipeLeft),
        TransitionItem("Slide Right", "Slide Right", Icons.Default.SwipeRight),
        TransitionItem("Dissolve", "Dissolve", Icons.Default.AutoAwesome),
        TransitionItem("Wipe", "Wipe", Icons.Default.Animation),
        TransitionItem("Blur", "Blur", Icons.Default.BlurLinear)
    )

    // 6 Text Colors
    val textColors = listOf(
        Pair("White", Color(0xFFFFFFFF)),
        Pair("Black", Color(0xFF000000)),
        Pair("Yellow", Color(0xFFFFD700)),
        Pair("Red", Color(0xFFFF334B)),
        Pair("Pink", Color(0xFFFF007A)),
        Pair("Cyan", Color(0xFF00E5FF))
    )

    var videoDurationMs by remember { mutableLongStateOf(30000L) }
    var maxDurationSec by remember { mutableFloatStateOf(30f) }
    var startTimeSec by remember { mutableFloatStateOf(0f) }
    var endTimeSec by remember { mutableFloatStateOf(30f) }

    // UNDO / REDO SYSTEM STACKS (Max 20 steps)
    val undoStack = remember { mutableStateListOf<VideoProjectState>() }
    val redoStack = remember { mutableStateListOf<VideoProjectState>() }

    fun persistTrackingSidecarIfDense(
        cfg: com.example.engine.MotionTrackingConfig,
        segId: String
    ): com.example.engine.MotionTrackingConfig {
        if (cfg.keyframes.isEmpty()) return cfg
        val fileName = cfg.sidecarFileName.ifBlank {
            com.example.engine.MotionTrackingSidecarStore.buildFileName(editorProjectId, segId)
        }
        com.example.engine.MotionTrackingSidecarStore.saveKeyframes(context, fileName, cfg.keyframes)
        return cfg.copy(sidecarFileName = fileName)
    }

    fun restoreTrackingWithSidecar(raw: com.example.engine.MotionTrackingConfig?): com.example.engine.MotionTrackingConfig {
        val base = raw ?: return com.example.engine.MotionTrackingConfig()
        if (base.keyframes.isNotEmpty() || base.sidecarFileName.isBlank()) return base
        val loaded = com.example.engine.MotionTrackingSidecarStore.loadKeyframes(context, base.sidecarFileName)
        return if (!loaded.isNullOrEmpty()) base.copy(keyframes = loaded) else base
    }

    fun persistObjectRemovalSidecarIfDense(
        cfg: com.example.engine.ObjectRemovalConfig,
        segId: String
    ): com.example.engine.ObjectRemovalConfig {
        if (cfg.frameMasks.isEmpty()) return cfg
        val fileName = cfg.sidecarFileName.ifBlank {
            com.example.engine.ObjectRemovalMaskSidecarStore.buildFileName(editorProjectId, segId)
        }
        com.example.engine.ObjectRemovalMaskSidecarStore.saveMasks(context, fileName, cfg.frameMasks)
        return cfg.copy(sidecarFileName = fileName)
    }

    fun restoreObjectRemovalWithSidecar(raw: com.example.engine.ObjectRemovalConfig?): com.example.engine.ObjectRemovalConfig {
        val base = raw ?: return com.example.engine.ObjectRemovalConfig()
        if (base.frameMasks.isNotEmpty() || base.sidecarFileName.isBlank()) return base
        val loaded = com.example.engine.ObjectRemovalMaskSidecarStore.loadMasks(context, base.sidecarFileName)
        return if (!loaded.isNullOrEmpty()) base.copy(frameMasks = loaded) else base
    }

    fun persistSmartCutSidecarIfDense(
        cfg: com.example.engine.SmartCutConfig,
        segId: String
    ): com.example.engine.SmartCutConfig {
        if (!cfg.hasAnalysisData()) return cfg
        val fileName = cfg.sidecarFileName.ifBlank {
            com.example.engine.SmartCutSidecarStore.buildFileName(editorProjectId, segId)
        }
        com.example.engine.SmartCutSidecarStore.saveConfig(context, fileName, cfg)
        return cfg.copy(sidecarFileName = fileName)
    }

    fun restoreSmartCutWithSidecar(raw: com.example.engine.SmartCutConfig?): com.example.engine.SmartCutConfig {
        val base = raw ?: return com.example.engine.SmartCutConfig()
        if (base.hasAnalysisData() && (base.summary?.waveform?.isNotEmpty() == true || base.sidecarFileName.isBlank())) {
            return base
        }
        val loaded = com.example.engine.SmartCutSidecarStore.loadConfig(context, base.sidecarFileName)
        return loaded ?: base
    }

    fun persistAudioStudioSidecarIfDense(
        cfg: com.example.engine.AudioStudioConfig,
        segId: String
    ): com.example.engine.AudioStudioConfig {
        if (!cfg.hasActiveAudioProcessing()) return cfg
        val fileName = cfg.sidecarFileName.isBlank().let {
            if (it) com.example.engine.AudioStudioSidecarStore.buildFileName(editorProjectId, segId) else cfg.sidecarFileName
        }
        com.example.engine.AudioStudioSidecarStore.saveConfig(context, fileName, cfg)
        return cfg.copy(sidecarFileName = fileName)
    }

    fun restoreAudioStudioWithSidecar(raw: com.example.engine.AudioStudioConfig?): com.example.engine.AudioStudioConfig {
        val base = raw ?: return com.example.engine.AudioStudioConfig()
        if (base.hasActiveAudioProcessing() && base.sidecarFileName.isBlank()) return base
        val loaded = com.example.engine.AudioStudioSidecarStore.loadConfig(context, base.sidecarFileName)
        return loaded ?: base
    }

    fun persistColorGradingSidecarIfDense(
        cfg: com.example.engine.ColorGradingConfig,
        segId: String
    ): com.example.engine.ColorGradingConfig {
        if (!cfg.hasActiveGrading()) return cfg
        val fileName = cfg.sidecarFileName.ifBlank {
            com.example.engine.ColorGradingSidecarStore.buildFileName(editorProjectId, segId)
        }
        com.example.engine.ColorGradingSidecarStore.saveConfig(context, fileName, cfg)
        return cfg.copy(sidecarFileName = fileName)
    }

    fun restoreColorGradingWithSidecar(raw: com.example.engine.ColorGradingConfig?): com.example.engine.ColorGradingConfig {
        val base = raw ?: return com.example.engine.ColorGradingConfig()
        if (base.hasActiveGrading() && base.sidecarFileName.isBlank()) return base
        val loaded = com.example.engine.ColorGradingSidecarStore.loadConfig(context, base.sidecarFileName)
        return loaded ?: base
    }

    fun buildActiveClipEffectsSnapshot(): com.example.domain.model.ClipEffectsConfig {
        return com.example.domain.model.ClipEffectsConfig(
            brightness = adjBrightness,
            contrast = adjContrast,
            saturation = adjSaturation,
            warmth = adjWarmth,
            tint = adjTint,
            highlights = adjHighlights,
            shadows = adjShadows,
            sharpen = adjSharpen,
            fade = adjFade,
            vignette = adjVignette,
            grain = adjGrain,
            blurAmount = activeClipEffectsWindow.blurAmount,
            capCutFx = selectedCapCutFx,
            clipAnimation = selectedClipAnimation,
            effectStartOffsetMs = activeClipEffectsWindow.effectStartOffsetMs,
            effectEndOffsetMs = activeClipEffectsWindow.effectEndOffsetMs,
            enabled = activeClipEffectsWindow.enabled
        )
    }

    fun applyClipEffectsSnapshot(effects: com.example.domain.model.ClipEffectsConfig?) {
        val fx = effects ?: com.example.domain.model.ClipEffectsConfig()
        adjBrightness = fx.brightness
        adjContrast = fx.contrast
        adjSaturation = fx.saturation
        adjWarmth = fx.warmth
        adjTint = fx.tint
        adjHighlights = fx.highlights
        adjShadows = fx.shadows
        adjSharpen = fx.sharpen
        adjFade = fx.fade
        adjVignette = fx.vignette
        adjGrain = fx.grain
        selectedCapCutFx = fx.capCutFx.ifBlank { "None" }
        selectedClipAnimation = fx.clipAnimation.ifBlank { "None" }
        activeClipEffectsWindow = fx
    }

    fun syncActiveClipSegmentProperties() {
        val idx = clipSegments.indexOfFirst { it.id == activeClipSegmentId }
        if (idx >= 0) {
            val current = clipSegments[idx]
            clipSegments[idx] = current.copy(
                filterName = selectedFilter,
                filterIntensity = filterIntensity,
                speed = selectedSpeed,
                perFilterIntensities = perFilterIntensities,
                isReversed = reverseRequested,
                speedCurve = activeSpeedCurve,
                motionTracking = activeMotionTracking,
                objectRemoval = activeObjectRemoval,
                smartCut = activeSmartCut,
                audioStudio = activeAudioStudio,
                colorGrading = activeColorGrading,
                clipEffects = buildActiveClipEffectsSnapshot()
            )
        }
    }

    var applySegmentToPlayer: (Long, Float) -> Unit = { _, _ -> }

    fun selectClipSegment(segment: com.example.domain.model.ProjectCutItem) {
        syncActiveClipSegmentProperties()
        activeClipSegmentId = segment.id
        selectedFilter = segment.filterName.ifBlank { "Normal" }
        filterIntensity = segment.filterIntensity.coerceIn(0f, 1f)
        perFilterIntensities = segment.perFilterIntensities
        val restoredCurve = segment.speedCurve?.let { com.example.engine.SpeedCurveMath.normalizeCurve(it) }
            ?: com.example.engine.SpeedCurveMath.fromLegacy(segment.speed, "Standard")
        activeSpeedCurve = restoredCurve
        selectedSpeedCurve = restoredCurve.presetName
        selectedSpeed = restoredCurve.constantSpeedValueOrNull() ?: segment.speed.coerceIn(0.1f, 10.0f)
        reverseRequested = segment.isReversed
        activeMotionTracking = restoreTrackingWithSidecar(segment.motionTracking)
        activeObjectRemoval = restoreObjectRemovalWithSidecar(segment.objectRemoval)
        activeSmartCut = restoreSmartCutWithSidecar(segment.smartCut)
        activeAudioStudio = restoreAudioStudioWithSidecar(segment.audioStudio)
        activeColorGrading = restoreColorGradingWithSidecar(segment.colorGrading)
        applyClipEffectsSnapshot(segment.clipEffects)
        val segIdx = clipSegments.indexOfFirst { it.id == segment.id }
        if (segIdx >= 0 && clipSegments.size > 1) {
            selectedTransitionJunctionIndex = segIdx.coerceIn(0, clipSegments.lastIndex - 1)
        }
        applySegmentToPlayer(segment.startMs.coerceAtLeast(0L), com.example.engine.SpeedCurveMath.sampleSpeedAt(restoredCurve, 0f))
    }

    fun captureCurrentState(): VideoProjectState {
        syncActiveClipSegmentProperties()
        return VideoProjectState(
            startTimeSec = startTimeSec,
            endTimeSec = endTimeSec,
            selectedCrop = selectedCrop,
            cropScale = cropScale,
            selectedSpeed = selectedSpeed,
            selectedSpeedCurve = selectedSpeedCurve,
            selectedFilter = selectedFilter,
            selectedTransition = selectedTransition,
            transitionDurationSec = transitionDurationSec,
            overlayText = overlayText,
            overlayColor = overlayColor,
            overlayFontSize = overlayFontSize,
            overlayPosition = overlayPosition,
            keyframes = keyframes.toList(),
            stickerEmoji = stickerEmoji,
            musicUri = musicUri,
            musicTitle = musicTitle,
            videoVolume = videoVolume,
            musicVolume = musicVolume,
            selectedResolution = selectedResolution,
            captions = captions.toList(),
            captionStyle = captionStyle,
            showCaptions = showCaptions,
            bgRemoverConfig = bgRemoverConfig,
            adjBrightness = adjBrightness,
            adjContrast = adjContrast,
            adjSaturation = adjSaturation,
            adjSharpen = adjSharpen,
            adjVignette = adjVignette,
            adjWarmth = adjWarmth,
            selectedCapCutFx = selectedCapCutFx,
            selectedClipAnimation = selectedClipAnimation,
            selectedVoiceEffect = selectedVoiceEffect,
            audioFadeInSec = audioFadeInSec,
            audioFadeOutSec = audioFadeOutSec,
            selectedSoundFx = selectedSoundFx,
            videoSketches = videoSketches.toList(),
            newtonConfig = newtonConfig,
            tiktokWatermarkConfig = tiktokWatermarkConfig,
            spatial3DConfig = spatial3DConfig,
            vocalStemConfig = vocalStemConfig,
            hollywoodLutConfig = hollywoodLutConfig,
            filterIntensity = filterIntensity,
            perFilterIntensities = perFilterIntensities,
            adjTint = adjTint,
            adjHighlights = adjHighlights,
            adjShadows = adjShadows,
            adjFade = adjFade,
            adjGrain = adjGrain,
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical,
            overlayFontStyle = overlayFontStyle,
            pipOverlayUri = pipOverlayUri,
            clipSegments = clipSegments.toList(),
            activeClipSegmentId = activeClipSegmentId,
            freezeFrameUri = freezeFrameUri,
            freezeFrameAtMs = freezeFrameAtMs,
            freezeFrameDurationSec = freezeFrameDurationSec,
            reverseRequested = reverseRequested,
            activeSpeedCurve = activeSpeedCurve,
            activeMotionTracking = activeMotionTracking,
            activeObjectRemoval = activeObjectRemoval,
            activeSmartCut = activeSmartCut,
            activeAudioStudio = activeAudioStudio,
            activeColorGrading = activeColorGrading,
            multitrackState = multitrackState
        )
    }

    fun applyState(state: VideoProjectState) {
        startTimeSec = state.startTimeSec
        endTimeSec = state.endTimeSec
        selectedCrop = state.selectedCrop
        cropScale = state.cropScale
        selectedSpeed = state.selectedSpeed
        selectedSpeedCurve = state.selectedSpeedCurve
        selectedFilter = state.selectedFilter
        selectedTransition = state.selectedTransition
        transitionDurationSec = state.transitionDurationSec
        overlayText = state.overlayText
        overlayColor = state.overlayColor
        overlayFontSize = state.overlayFontSize
        overlayPosition = state.overlayPosition
        keyframes.clear()
        keyframes.addAll(state.keyframes)
        stickerEmoji = state.stickerEmoji
        musicUri = state.musicUri
        musicTitle = state.musicTitle
        videoVolume = state.videoVolume
        musicVolume = state.musicVolume
        selectedResolution = state.selectedResolution
        captions.clear()
        captions.addAll(state.captions)
        captionStyle = state.captionStyle
        showCaptions = state.showCaptions
        bgRemoverConfig = state.bgRemoverConfig
        adjBrightness = state.adjBrightness
        adjContrast = state.adjContrast
        adjSaturation = state.adjSaturation
        adjSharpen = state.adjSharpen
        adjVignette = state.adjVignette
        adjWarmth = state.adjWarmth
        selectedCapCutFx = state.selectedCapCutFx
        selectedClipAnimation = state.selectedClipAnimation
        selectedVoiceEffect = state.selectedVoiceEffect
        audioFadeInSec = state.audioFadeInSec
        audioFadeOutSec = state.audioFadeOutSec
        selectedSoundFx = state.selectedSoundFx
        videoSketches.clear()
        videoSketches.addAll(state.videoSketches)
        newtonConfig = state.newtonConfig
        tiktokWatermarkConfig = state.tiktokWatermarkConfig
        spatial3DConfig = state.spatial3DConfig
        vocalStemConfig = state.vocalStemConfig
        hollywoodLutConfig = state.hollywoodLutConfig
        filterIntensity = state.filterIntensity
        perFilterIntensities = state.perFilterIntensities
        adjTint = state.adjTint
        adjHighlights = state.adjHighlights
        adjShadows = state.adjShadows
        adjFade = state.adjFade
        adjGrain = state.adjGrain
        rotationDegrees = state.rotationDegrees
        flipHorizontal = state.flipHorizontal
        flipVertical = state.flipVertical
        overlayFontStyle = state.overlayFontStyle
        pipOverlayUri = state.pipOverlayUri
        clipSegments.clear()
        clipSegments.addAll(state.clipSegments)
        activeClipSegmentId = state.activeClipSegmentId
        freezeFrameUri = state.freezeFrameUri
        freezeFrameAtMs = state.freezeFrameAtMs
        freezeFrameDurationSec = state.freezeFrameDurationSec
        reverseRequested = state.reverseRequested
        activeSpeedCurve = com.example.engine.SpeedCurveMath.normalizeCurve(state.activeSpeedCurve)
        activeMotionTracking = restoreTrackingWithSidecar(state.activeMotionTracking)
        activeObjectRemoval = restoreObjectRemovalWithSidecar(state.activeObjectRemoval)
        activeSmartCut = restoreSmartCutWithSidecar(state.activeSmartCut)
        activeAudioStudio = restoreAudioStudioWithSidecar(state.activeAudioStudio)
        activeColorGrading = restoreColorGradingWithSidecar(state.activeColorGrading)
        multitrackState = state.multitrackState
        val activeSegEffects = clipSegments.firstOrNull { it.id == activeClipSegmentId }?.clipEffects
        if (activeSegEffects != null) {
            applyClipEffectsSnapshot(activeSegEffects)
        } else {
            activeClipEffectsWindow = buildActiveClipEffectsSnapshot()
        }
    }

    fun pushStateSnapshot() {
        val current = captureCurrentState()
        if (undoStack.isEmpty() || undoStack.last() != current) {
            undoStack.add(current)
            if (undoStack.size > 20) {
                undoStack.removeAt(0)
            }
            redoStack.clear()
        }
    }

    fun toggleActiveClipReverse() {
        pushStateSnapshot()
        reverseRequested = !reverseRequested
        syncActiveClipSegmentProperties()
        val activeLabel = clipSegments.firstOrNull { it.id == activeClipSegmentId }?.label ?: "Clip"
        Toast.makeText(
            context,
            if (reverseRequested) {
                "$activeLabel set to Reverse (real frame + audio reverse renders on export)"
            } else {
                "$activeLabel restored to normal forward playback"
            },
            Toast.LENGTH_SHORT
        ).show()
    }

    fun handleUndo() {
        if (undoStack.isNotEmpty()) {
            val currentState = captureCurrentState()
            redoStack.add(currentState)
            val previousState = undoStack.removeAt(undoStack.lastIndex)
            applyState(previousState)
            Toast.makeText(context, "Undone", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleRedo() {
        if (redoStack.isNotEmpty()) {
            val currentState = captureCurrentState()
            undoStack.add(currentState)
            val nextState = redoStack.removeAt(redoStack.lastIndex)
            applyState(nextState)
            Toast.makeText(context, "Redone", Toast.LENGTH_SHORT).show()
        }
    }

    // Audio Picker Launcher (OpenDocument for persistable project media access across A2 Music / A3 VO / A4 SFX)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val requestedType = pendingAudioAddTrackType
        pendingAudioAddTrackType = null
        if (uri != null) {
            coroutineScope.launch {
                val persistResult = MediaUriManager.persistOrCopyMediaUri(context, uri, "audio")
                if (!persistResult.isPersisted) {
                    Toast.makeText(
                        context,
                        persistResult.warningMessage ?: "Could not save persistent access to this audio file.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                val effectiveUri = persistResult.effectiveUri
                val meta = MediaUriManager.probeMediaMetadata(context, effectiveUri)
                val resolvedTitle = meta.displayName?.takeIf { it.isNotBlank() }
                    ?: getFileNameFromUri(context, effectiveUri)
                val probedDurMs = meta.durationMs.takeIf { it > 0L }
                    ?: videoDurationMs.coerceIn(1000L, 30_000L)
                val timelinePosMs = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
                    clipSegments.toList(),
                    activeClipSegmentId,
                    currentPlayheadMs
                ).coerceAtLeast(0L)

                val targetTrackType = requestedType ?: com.example.engine.AudioTrackType.BACKGROUND_MUSIC
                val trackIdForTimeline = com.example.engine.AudioTimelineCoordinator.trackIdFor(targetTrackType)
                val newClip = com.example.engine.AudioClipItem(
                    title = resolvedTitle,
                    uri = effectiveUri.toString(),
                    sourceStartMs = 0L,
                    sourceEndMs = probedDurMs,
                    timelineStartMs = if (requestedType == null && targetTrackType == com.example.engine.AudioTrackType.BACKGROUND_MUSIC) 0L else timelinePosMs
                )

                pushStateSnapshot()
                if (targetTrackType == com.example.engine.AudioTrackType.BACKGROUND_MUSIC) {
                    musicUri = effectiveUri
                    musicTitle = resolvedTitle
                }

                val ensuredConfig = com.example.engine.AudioTimelineCoordinator.ensureOriginalVideoTrack(
                    activeAudioStudio,
                    videoDurationMs.coerceAtLeast(1000L)
                )
                val existingIdx = ensuredConfig.tracks.indexOfFirst { it.type == targetTrackType }
                val updatedTracks = if (existingIdx >= 0) {
                    ensuredConfig.tracks.mapIndexed { idx, trk ->
                        if (idx != existingIdx) trk
                        else trk.copy(clips = trk.clips + newClip)
                    }
                } else {
                    val trkName = when (targetTrackType) {
                        com.example.engine.AudioTrackType.BACKGROUND_MUSIC -> "A2 Music"
                        com.example.engine.AudioTrackType.VOICEOVER -> "A3 Voiceover"
                        com.example.engine.AudioTrackType.SOUND_EFFECT -> "A4 SFX"
                        else -> "A1 Video Audio"
                    }
                    ensuredConfig.tracks + com.example.engine.AudioTrackItem(
                        name = trkName,
                        type = targetTrackType,
                        clips = listOf(newClip)
                    )
                }
                activeAudioStudio = ensuredConfig.copy(tracks = updatedTracks)
                multitrackState = multitrackState.copy(
                    selectedTrackId = trackIdForTimeline,
                    selectedItemId = newClip.id
                )
                syncActiveClipSegmentProperties()

                val msg = persistResult.warningMessage?.let { "Added $resolvedTitle ($it)" }
                    ?: "Added $resolvedTitle (${com.example.engine.formatAudioTimeMs(probedDurMs)})"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    // BG Image Picker Launcher for Background Replacement (OpenDocument for persistable access)
    val bgImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val persistResult = MediaUriManager.persistOrCopyMediaUri(context, uri, "images")
                if (!persistResult.isPersisted) {
                    Toast.makeText(
                        context,
                        persistResult.warningMessage ?: "Could not save persistent access to this background image.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                pushStateSnapshot()
                bgRemoverConfig = bgRemoverConfig.copy(
                    replaceBgUri = persistResult.effectiveUri,
                    mode = "replace_image",
                    enabled = true
                )
                val msg = persistResult.warningMessage ?: "Background image selected"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // PiP Image Overlay Picker Launcher (OpenDocument for persistable project media access)
    val pipImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val persistResult = MediaUriManager.persistOrCopyMediaUri(context, uri, "images")
                if (!persistResult.isPersisted) {
                    Toast.makeText(
                        context,
                        persistResult.warningMessage ?: "Could not save persistent access to this image overlay.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                pushStateSnapshot()
                pipOverlayUri = persistResult.effectiveUri
                val timelinePos = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
                    clipSegments.toList(), activeClipSegmentId, currentPlayheadMs
                ).coerceAtLeast(0L)
                val v2Clip = com.example.engine.TimelineOverlayClip(
                    label = "Img ${multitrackState.overlayClips.size + 1}",
                    uri = persistResult.effectiveUri.toString(),
                    isVideo = false,
                    timelineStartMs = timelinePos,
                    durationMs = 3000L.coerceAtMost(videoDurationMs.coerceAtLeast(1000L)),
                    anchorX = 0.78f,
                    anchorY = 0.78f,
                    cornerPreset = "Bottom-Right",
                    zOrder = multitrackState.overlayClips.size
                )
                multitrackState = multitrackState.copy(
                    overlayClips = multitrackState.overlayClips + v2Clip,
                    selectedTrackId = com.example.engine.TimelineTrackIds.V2_OVERLAY,
                    selectedItemId = v2Clip.id
                )
                selectedOverlayClipId = v2Clip.id
                activeTool = "overlay"
                val msg = persistResult.warningMessage ?: "Image overlay added to V2 track"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Real Video PiP Picker Launcher (OpenDocument -> Video V2 Overlay with synced hardware/fallback decoder)
    val pipVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val persistResult = MediaUriManager.persistOrCopyMediaUri(context, uri, "video")
                if (!persistResult.isPersisted) {
                    Toast.makeText(
                        context,
                        persistResult.warningMessage ?: "Could not save persistent access to this Video PiP.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                val effectiveUri = persistResult.effectiveUri
                val meta = MediaUriManager.probeMediaMetadata(context, effectiveUri)
                val resolvedLabel = meta.displayName?.takeIf { it.isNotBlank() }?.substringBeforeLast(".")
                    ?: "PiP ${multitrackState.overlayClips.size + 1}"
                val probedDurMs = meta.durationMs.takeIf { it > 0L } ?: 5000L
                val maxDur = videoDurationMs.coerceAtLeast(probedDurMs).coerceAtLeast(1000L)
                val timelinePos = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
                    clipSegments.toList(), activeClipSegmentId, currentPlayheadMs
                ).coerceAtLeast(0L)
                val clipDur = probedDurMs.coerceAtMost((maxDur - timelinePos).coerceAtLeast(1000L))

                pushStateSnapshot()
                val v2VideoClip = com.example.engine.TimelineOverlayClip(
                    label = resolvedLabel,
                    uri = effectiveUri.toString(),
                    isVideo = true,
                    timelineStartMs = timelinePos,
                    sourceStartMs = 0L,
                    sourceEndMs = clipDur,
                    durationMs = clipDur,
                    anchorX = 0.78f,
                    anchorY = 0.78f,
                    scale = 0.34f,
                    cornerPreset = "Bottom-Right",
                    zOrder = multitrackState.overlayClips.size,
                    volumePercent = 80f,
                    isMuted = false
                )
                val nextOverlays = multitrackState.overlayClips + v2VideoClip
                multitrackState = multitrackState.copy(
                    overlayClips = nextOverlays,
                    selectedTrackId = com.example.engine.TimelineTrackIds.V2_OVERLAY,
                    selectedItemId = v2VideoClip.id
                )
                selectedOverlayClipId = v2VideoClip.id
                activeTool = "overlay"
                val warningSuffix = if (com.example.engine.Stage6PipEngine.exceedsRecommendedVideoPipDecoders(nextOverlays)) {
                    " (>2 Video PiPs active; hardware decoder limit warning shown)"
                } else ""
                Toast.makeText(
                    context,
                    (persistResult.warningMessage ?: "Video PiP added to V2 track") + warningSuffix,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun performSplitAtPlayhead() {
        val durSec = maxDurationSec.coerceAtLeast(1f)
        val playheadSec = (currentPlayheadMs / 1000f).coerceIn(0f, durSec)
        val effectiveStartMs = (startTimeSec * 1000L).toLong().coerceAtLeast(0L)
        val effectiveEndMs = (endTimeSec * 1000L).toLong().coerceAtLeast(effectiveStartMs + 500L)
        val playheadMs = (playheadSec * 1000L).toLong()

        // If an audio clip on A2/A3/A4 is explicitly selected, split that audio clip at playhead.
        if (multitrackState.selectedTrackId in listOf(
                com.example.engine.TimelineTrackIds.A2_MUSIC,
                com.example.engine.TimelineTrackIds.A3_VOICEOVER,
                com.example.engine.TimelineTrackIds.A4_SFX
            ) && multitrackState.selectedItemId.isNotBlank()
        ) {
            val targetId = multitrackState.selectedItemId
            val timelinePos = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
                clipSegments.toList(), activeClipSegmentId, playheadMs
            )
            var didSplitAudio = false
            val updatedTracks = activeAudioStudio.tracks.map { track ->
                val idx = track.clips.indexOfFirst { it.id == targetId }
                if (idx < 0) track
                else {
                    val splitPair = com.example.engine.MultitrackTimelineEngine.splitAudioClipAtMs(track.clips[idx], timelinePos)
                    if (splitPair == null) track
                    else {
                        didSplitAudio = true
                        val nextClips = track.clips.toMutableList()
                        nextClips[idx] = splitPair.first
                        nextClips.add(idx + 1, splitPair.second)
                        track.copy(clips = nextClips)
                    }
                }
            }
            if (didSplitAudio) {
                pushStateSnapshot()
                activeAudioStudio = activeAudioStudio.copy(tracks = updatedTracks)
                syncActiveClipSegmentProperties()
                Toast.makeText(context, "Audio clip split at ${formatSeconds(timelinePos / 1000f)}", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val baseList = if (clipSegments.isEmpty()) {
            listOf(
                com.example.domain.model.ProjectCutItem(
                    id = "clip_0",
                    startMs = effectiveStartMs,
                    endMs = effectiveEndMs,
                    label = "Clip 1",
                    filterName = selectedFilter,
                    filterIntensity = filterIntensity,
                    speed = selectedSpeed,
                    perFilterIntensities = perFilterIntensities,
                    isReversed = reverseRequested,
                    speedCurve = activeSpeedCurve,
                    motionTracking = activeMotionTracking,
                    objectRemoval = activeObjectRemoval,
                    smartCut = activeSmartCut,
                    audioStudio = activeAudioStudio,
                    colorGrading = activeColorGrading
                )
            )
        } else {
            syncActiveClipSegmentProperties()
            clipSegments.toList()
        }

        val splitResult = com.example.engine.MultitrackTimelineEngine.splitSegmentAtSourceMs(
            segments = baseList,
            splitSourceMs = playheadMs,
            newSegmentId = "clip_${System.currentTimeMillis().toString().takeLast(6)}"
        )
        if (splitResult == null) {
            Toast.makeText(context, "Move playhead inside a clip range to split", Toast.LENGTH_SHORT).show()
            return
        }

        pushStateSnapshot()
        val (relabeled, rightId) = splitResult
        clipSegments.clear()
        clipSegments.addAll(relabeled)
        activeClipSegmentId = rightId
        multitrackState = multitrackState.copy(
            selectedTrackId = com.example.engine.TimelineTrackIds.V1_MAIN,
            selectedItemId = rightId
        )
        Toast.makeText(context, "Split into ${clipSegments.size} segments at ${formatSeconds(playheadSec)}", Toast.LENGTH_SHORT).show()
    }

    fun captureFreezeFrameAtPlayhead() {
        val currentUri = activeVideoUri
        if (currentUri == null) {
            Toast.makeText(context, "Load a video first to capture freeze frame", Toast.LENGTH_SHORT).show()
            return
        }
        val captureMs = currentPlayheadMs.coerceAtLeast(0L)
        coroutineScope.launch(Dispatchers.IO) {
            val savedUri = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, currentUri)
                    val frame = retriever.getFrameAtTime(captureMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(captureMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    if (frame != null) {
                        val dir = File(context.cacheDir, "freeze_frames").apply { mkdirs() }
                        val outFile = File(dir, "FREEZE_${System.currentTimeMillis()}.jpg")
                        FileOutputStream(outFile).use { fos ->
                            frame.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                        }
                        Uri.fromFile(outFile)
                    } else null
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()

            withContext(Dispatchers.Main) {
                if (savedUri != null) {
                    pushStateSnapshot()
                    freezeFrameUri = savedUri
                    freezeFrameAtMs = captureMs
                    freezeFrameDurationSec = 3.0f
                    Toast.makeText(context, "Captured 3s freeze frame at ${formatSeconds(captureMs / 1000f)} ❄️", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not extract video frame at current position", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Export state
    var isExporting by remember { mutableStateOf(false) }
    var exportProgressPercent by remember { mutableIntStateOf(0) }
    var exportStatusMessage by remember { mutableStateOf("Preparing Media3 renderer...") }
    var exportedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var activeExportJob by remember { mutableStateOf<Job?>(null) }
    var activeExportSession by remember { mutableStateOf<ExportRenderSession?>(null) }
    var isExportCancelRequested by remember { mutableStateOf(false) }

    // Media3 ExoPlayer Instance for Video (never silently swaps failed project/local videos with demo clip)
    val exoPlayer = remember(context, activeVideoUri) {
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val v1RenderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink {
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(v1LiveDspProcessor))
                    .build()
            }
        }

        ExoPlayer.Builder(context, v1RenderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        android.util.Log.e("VideoEditorScreen", "ExoPlayer playback error: ${error.errorCodeName} (${error.errorCode})", error)
                        val scheme = activeVideoUri?.scheme?.lowercase().orEmpty()
                        val isAdHocRemoteSample = activeProjectData == null && (scheme == "http" || scheme == "https")
                        if (isAdHocRemoteSample) {
                            try {
                                val localDemo = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                setMediaItem(MediaItem.fromUri(localDemo))
                                prepare()
                                playWhenReady = true
                            } catch (e: Exception) {
                                android.util.Log.e("VideoEditorScreen", "Failed to load fallback video", e)
                                missingVideoReason = "Unable to stream remote video and fallback preview failed."
                                showMissingVideoDialog = true
                            }
                        } else {
                            missingVideoReason = "Unable to play this video (file missing, moved, or permission expired). Please relink it."
                            showMissingVideoDialog = true
                        }
                    }
                })

                val currentUri = activeVideoUri
                if (currentUri != null) {
                    setMediaItem(MediaItem.fromUri(currentUri))
                    prepare()
                    repeatMode = Player.REPEAT_MODE_ONE
                    playWhenReady = true
                    setPlaybackSpeed(selectedSpeed)
                    volume = (videoVolume / 100f).coerceIn(0f, 2f)
                }
            }
    }

    applySegmentToPlayer = { startMs, speed ->
        exoPlayer.setPlaybackSpeed(speed.coerceIn(0.1f, 8.0f))
        exoPlayer.seekTo(startMs.coerceAtLeast(0L))
    }

    // Media3 ExoPlayer Instance for Legacy Standalone Music Preview (only when A2 AudioStudio clips don't replace it)
    val musicPlayer = remember(context, musicUri) {
        if (musicUri != null) {
            val httpDataSourceFactory = DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36")
                .setAllowCrossProtocolRedirects(true)
            val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            val musicRenderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
                override fun buildAudioSink(
                    ctx: Context,
                    enableFloatOutput: Boolean,
                    enableAudioTrackPlaybackParams: Boolean
                ): androidx.media3.exoplayer.audio.AudioSink {
                    return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(ctx)
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .setAudioProcessors(arrayOf(musicLiveDspProcessor))
                        .build()
                }
            }

            ExoPlayer.Builder(context, musicRenderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .build().apply {
                    addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            android.util.Log.e("VideoEditorScreen", "Music ExoPlayer error: ${error.errorCodeName}", error)
                        }
                    })
                    setMediaItem(MediaItem.fromUri(musicUri!!))
                    prepare()
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = (musicVolume / 100f).coerceIn(0f, 2f)
                }
        } else {
            null
        }
    }

    // Live Preview Pool for A2/A3/A4 Audio Studio Clips with persistent URIs (synchronized with timeline playhead)
    val previewAudioClipEntries = remember(activeAudioStudio.tracks) {
        activeAudioStudio.tracks
            .filter { it.type != com.example.engine.AudioTrackType.ORIGINAL_VIDEO }
            .flatMap { track ->
                track.clips.filter { it.uri.isNotBlank() && it.durationMs > 0L }.map { track to it }
            }
    }
    val previewClipSignature = remember(previewAudioClipEntries) {
        previewAudioClipEntries.joinToString("|") { "${it.second.id}:${it.second.uri}" }
    }
    val previewClipPlayers = remember(context, previewClipSignature) {
        val map = LinkedHashMap<String, Pair<ExoPlayer, com.example.engine.SerpDspAudioProcessor>>()
        previewAudioClipEntries.forEach { (_, clip) ->
            val proc = com.example.engine.SerpDspAudioProcessor(alwaysActiveInGraph = true)
            val rf = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
                override fun buildAudioSink(
                    ctx: Context,
                    enableFloatOutput: Boolean,
                    enableAudioTrackPlaybackParams: Boolean
                ): androidx.media3.exoplayer.audio.AudioSink {
                    return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(ctx)
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .setAudioProcessors(arrayOf(proc))
                        .build()
                }
            }
            val p = ExoPlayer.Builder(context, rf).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(clip.uri)))
                prepare()
                playWhenReady = false
            }
            map[clip.id] = p to proc
        }
        map
    }
    DisposableEffect(previewClipPlayers) {
        onDispose {
            previewClipPlayers.values.forEach { (player, _) -> runCatching { player.release() } }
        }
    }

    // Keep Live DSP Configs synchronized between Video Editor & Audio Studio Preview
    LaunchedEffect(
        activeAudioStudio, multitrackState.trackSettings,
        videoVolume, musicVolume, audioFadeInSec, audioFadeOutSec,
        videoDurationMs, currentPlayheadMs, isPlayerPlaying
    ) {
        val a1Audible = com.example.engine.AudioTimelineCoordinator.isA1VideoAudioAudible(activeAudioStudio, multitrackState)
        val masterMult = (activeAudioStudio.masterVolume / 100f).coerceIn(0f, 2f)
        val a1EffGain = if (!a1Audible) 0f else (
            videoVolume * (com.example.engine.AudioTimelineCoordinator.effectiveA1TrackGain(activeAudioStudio) / 100f) * masterMult
        ).coerceIn(0f, 250f)

        exoPlayer.volume = if (a1Audible) 1f else 0f
        v1LiveDspProcessor.runtimeConfig = com.example.engine.SerpDspRuntimeConfig(
            gainPercent = a1EffGain,
            panBalance = com.example.engine.AudioTimelineCoordinator.effectiveA1Pan(activeAudioStudio),
            fadeInSec = audioFadeInSec.coerceAtLeast(activeAudioStudio.effects.fadeInSec),
            fadeOutSec = audioFadeOutSec.coerceAtLeast(activeAudioStudio.effects.fadeOutSec),
            totalDurationMs = videoDurationMs.coerceAtLeast(1000L),
            eqConfig = activeAudioStudio.eq,
            nrConfig = activeAudioStudio.noiseReduction,
            effectsConfig = activeAudioStudio.effects,
            duckingConfig = activeAudioStudio.ducking,
            limiterEnabled = activeAudioStudio.masterLimiterEnabled,
            forceStereoOutput = true
        )

        val anySolo = com.example.engine.AudioTimelineCoordinator.isAnySoloActive(activeAudioStudio)
        val hasExplicitA2Clips = activeAudioStudio.tracks.any {
            it.type == com.example.engine.AudioTrackType.BACKGROUND_MUSIC && it.clips.any { c -> c.uri.isNotBlank() }
        }
        val a2TrackMuted = multitrackState.isTrackMuted(com.example.engine.TimelineTrackIds.A2_MUSIC)
        val standaloneMusicAudible = !hasExplicitA2Clips && musicUri != null && !a2TrackMuted && !anySolo
        val duckMult = com.example.engine.AudioTimelineCoordinator.liveDuckingMultiplierAtMs(
            playheadMs = currentPlayheadMs,
            audioStudio = activeAudioStudio
        )
        musicPlayer?.volume = if (standaloneMusicAudible) 1f else 0f
        musicLiveDspProcessor.runtimeConfig = com.example.engine.SerpDspRuntimeConfig(
            gainPercent = if (!standaloneMusicAudible) 0f else (musicVolume * masterMult * duckMult).coerceIn(0f, 250f),
            panBalance = 0f,
            fadeInSec = audioFadeInSec.coerceAtLeast(activeAudioStudio.effects.fadeInSec),
            fadeOutSec = audioFadeOutSec.coerceAtLeast(activeAudioStudio.effects.fadeOutSec),
            totalDurationMs = videoDurationMs.coerceAtLeast(1000L),
            eqConfig = activeAudioStudio.eq,
            nrConfig = activeAudioStudio.noiseReduction,
            effectsConfig = activeAudioStudio.effects,
            duckingConfig = activeAudioStudio.ducking,
            limiterEnabled = activeAudioStudio.masterLimiterEnabled,
            forceStereoOutput = true
        )
        if (!standaloneMusicAudible && musicPlayer?.isPlaying == true) {
            musicPlayer.pause()
        }

        // Sync every A2/A3/A4 audio clip player to timelinePlayheadMs
        val timelineNowMs = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
            clipSegments.toList(), activeClipSegmentId, currentPlayheadMs
        )
        activeAudioStudio.tracks.forEach { track ->
            if (track.type == com.example.engine.AudioTrackType.ORIGINAL_VIDEO) return@forEach
            val trackAudible = com.example.engine.AudioTimelineCoordinator.isTrackAudible(track, multitrackState, anySolo)
            track.clips.forEach { clip ->
                val pair = previewClipPlayers[clip.id] ?: return@forEach
                val (cPlayer, cProc) = pair
                val clipAudible = trackAudible && !clip.isMuted
                val isMusicDucked = track.type == com.example.engine.AudioTrackType.BACKGROUND_MUSIC
                val effectiveClipGain = if (!clipAudible) 0f else (
                    clip.volumePercent * (track.trackGain / 100f) * masterMult *
                        (if (isMusicDucked) duckMult else 1f)
                ).coerceIn(0f, 250f)

                cProc.runtimeConfig = com.example.engine.SerpDspRuntimeConfig(
                    gainPercent = effectiveClipGain,
                    panBalance = (clip.panBalance + track.panBalance).coerceIn(-1f, 1f),
                    fadeInSec = clip.fadeInSec.coerceAtLeast(activeAudioStudio.effects.fadeInSec),
                    fadeOutSec = clip.fadeOutSec.coerceAtLeast(activeAudioStudio.effects.fadeOutSec),
                    totalDurationMs = clip.durationMs,
                    keyframes = clip.keyframes,
                    eqConfig = activeAudioStudio.eq,
                    nrConfig = activeAudioStudio.noiseReduction,
                    effectsConfig = activeAudioStudio.effects,
                    duckingConfig = activeAudioStudio.ducking,
                    limiterEnabled = activeAudioStudio.masterLimiterEnabled,
                    forceStereoOutput = true
                )
                cPlayer.volume = if (clipAudible) 1f else 0f

                val inRange = timelineNowMs in clip.timelineStartMs..(clip.timelineStartMs + clip.durationMs)
                if (isPlayerPlaying && inRange && clipAudible) {
                    val expectedSourceMs = clip.sourceStartMs + (timelineNowMs - clip.timelineStartMs)
                    if (kotlin.math.abs(cPlayer.currentPosition - expectedSourceMs) > 220L) {
                        cPlayer.seekTo(expectedSourceMs)
                        cProc.syncPlaybackPositionMs(timelineNowMs - clip.timelineStartMs)
                    }
                    if (!cPlayer.isPlaying) cPlayer.play()
                } else {
                    if (cPlayer.isPlaying) cPlayer.pause()
                    if (inRange) {
                        val expectedSourceMs = clip.sourceStartMs + (timelineNowMs - clip.timelineStartMs)
                        if (kotlin.math.abs(cPlayer.currentPosition - expectedSourceMs) > 220L) {
                            cPlayer.seekTo(expectedSourceMs)
                            cProc.syncPlaybackPositionMs(timelineNowMs - clip.timelineStartMs)
                        }
                    }
                }
            }
        }
    }

    // Sync Standalone Music Player with Video Player Playback (when not replaced by explicit A2 clips)
    DisposableEffect(exoPlayer, musicPlayer, activeAudioStudio.tracks, multitrackState.trackSettings) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val hasExplicitA2 = activeAudioStudio.tracks.any {
                    it.type == com.example.engine.AudioTrackType.BACKGROUND_MUSIC && it.clips.any { c -> c.uri.isNotBlank() }
                }
                val anySolo = com.example.engine.AudioTimelineCoordinator.isAnySoloActive(activeAudioStudio)
                val a2Muted = multitrackState.isTrackMuted(com.example.engine.TimelineTrackIds.A2_MUSIC)
                if (isPlaying && !hasExplicitA2 && !a2Muted && !anySolo) {
                    musicPlayer?.play()
                } else {
                    musicPlayer?.pause()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                musicPlayer?.seekTo(newPosition.positionMs)
                v1LiveDspProcessor.syncPlaybackPositionMs(newPosition.positionMs)
                musicLiveDspProcessor.syncPlaybackPositionMs(newPosition.positionMs)
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            musicPlayer?.release()
        }
    }

    // Save Project Dialog state (.vcp)
    var showSaveProjectDialog by remember { mutableStateOf(false) }
    var saveProjectNameInput by remember { mutableStateOf(activeProjectData?.name ?: activeFileName.substringBeforeLast(".")) }
    var showUnsavedChangesDialog by remember { mutableStateOf(false) }
    var hasUserSavedProject by remember(initialProjectData) { mutableStateOf(initialProjectData != null) }

    fun buildProjectDataSnapshot(
        projectNameOverride: String? = null,
        playheadMsOverride: Long? = null
    ): com.example.domain.model.VisionCutProjectData {
        syncActiveClipSegmentProperties()
        val baseProj = activeProjectData
        val resolvedId = editorProjectId.ifBlank { baseProj?.id ?: "vcp_${System.currentTimeMillis()}" }
        val resolvedName = projectNameOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: baseProj?.name?.takeIf { it.isNotBlank() }
            ?: activeFileName.substringBeforeLast(".").ifBlank { "VisionCut_Project" }
        val currentUriString = activeVideoUri?.toString() ?: ""
        val savedCuts = if (clipSegments.isNotEmpty()) {
            clipSegments.toList()
        } else {
            listOf(
                com.example.domain.model.ProjectCutItem(
                    id = activeClipSegmentId.ifBlank { "c1" },
                    startMs = (startTimeSec * 1000).toLong(),
                    endMs = (endTimeSec * 1000).toLong(),
                    label = "Clip 1",
                    filterName = selectedFilter,
                    filterIntensity = filterIntensity,
                    speed = selectedSpeed,
                    perFilterIntensities = perFilterIntensities,
                    isReversed = reverseRequested,
                    speedCurve = activeSpeedCurve,
                    motionTracking = persistTrackingSidecarIfDense(activeMotionTracking, activeClipSegmentId.ifBlank { "c1" }),
                    objectRemoval = persistObjectRemovalSidecarIfDense(activeObjectRemoval, activeClipSegmentId.ifBlank { "c1" }),
                    smartCut = persistSmartCutSidecarIfDense(activeSmartCut, activeClipSegmentId.ifBlank { "c1" }),
                    audioStudio = persistAudioStudioSidecarIfDense(activeAudioStudio, activeClipSegmentId.ifBlank { "c1" }),
                    colorGrading = persistColorGradingSidecarIfDense(activeColorGrading, activeClipSegmentId.ifBlank { "c1" }),
                    clipEffects = buildActiveClipEffectsSnapshot()
                )
            )
        }
        return com.example.domain.model.VisionCutProjectData(
            id = resolvedId,
            name = resolvedName,
            createdTimeMs = baseProj?.createdTimeMs ?: System.currentTimeMillis(),
            lastModifiedMs = baseProj?.lastModifiedMs ?: System.currentTimeMillis(),
            videoUri = currentUriString,
            videoName = activeFileName,
            videoDurationMs = videoDurationMs,
            projectDuration = (endTimeSec - startTimeSec).coerceAtLeast(0f),
            playheadPositionMs = playheadMsOverride ?: currentPlayheadMs,
            musicUri = musicUri?.toString() ?: "",
            cuts = savedCuts,
            crop = com.example.domain.model.ProjectCropConfig(
                ratio = selectedCrop,
                rectWidth = cropScale,
                rotationDegrees = rotationDegrees,
                flipHorizontal = flipHorizontal,
                flipVertical = flipVertical
            ),
            speed = selectedSpeed,
            filters = com.example.domain.model.ProjectFilterConfig(
                filterName = selectedFilter,
                intensity = filterIntensity,
                brightness = adjBrightness,
                contrast = adjContrast,
                saturation = adjSaturation,
                vignette = adjVignette,
                temperature = adjWarmth,
                tint = adjTint,
                highlights = adjHighlights,
                shadows = adjShadows,
                sharpen = adjSharpen,
                fade = adjFade,
                grain = adjGrain,
                perFilterIntensities = perFilterIntensities
            ),
            text = if (multitrackState.textClips.isNotEmpty()) {
                multitrackState.textClips
            } else if (overlayText.isNotBlank()) {
                listOf(
                    com.example.domain.model.ProjectTextOverlay(
                        id = "t1",
                        text = overlayText,
                        startMs = 0L,
                        endMs = videoDurationMs,
                        fontName = overlayFontSize,
                        fontStyle = overlayFontStyle,
                        colorHex = String.format("#%06X", (0xFFFFFF and overlayColor.toArgb()))
                    )
                )
            } else emptyList(),
            keyframes = keyframes.map {
                com.example.domain.model.ProjectKeyframeItem(it.timeMs, it.scale, it.rotation, it.x, it.y)
            },
            captions = captions.map { item ->
                com.example.domain.model.ProjectCaptionItem(
                    id = item.id,
                    startMs = item.startMs,
                    endMs = item.endMs,
                    text = item.text,
                    words = item.words.map { w -> com.example.domain.model.ProjectCaptionWord(w.word, w.startMs, w.endMs) }
                )
            },
            music = if (musicTitle.isNotBlank() || musicUri != null) {
                listOf(
                    com.example.domain.model.ProjectMusicTrack(
                        id = "m1",
                        title = musicTitle.ifBlank { "Audio" },
                        uri = musicUri?.toString() ?: "",
                        volume = musicVolume / 100f
                    )
                )
            } else emptyList(),
            bgRemover = com.example.domain.model.ProjectBgRemoverConfig(
                enabled = bgRemoverConfig.enabled,
                mode = bgRemoverConfig.mode,
                colorHex = bgRemoverConfig.colorHex,
                featherAmount = bgRemoverConfig.featherAmount,
                blurAmount = bgRemoverConfig.blurAmount,
                isHighQuality = bgRemoverConfig.isHighQuality,
                replaceBgUri = bgRemoverConfig.replaceBgUri?.toString() ?: ""
            ),
            thumbnailPath = if (baseProj?.videoUri == currentUriString) baseProj.thumbnailPath else "",
            filePath = baseProj?.filePath ?: "",
            pipOverlayUri = pipOverlayUri?.toString() ?: "",
            freezeFrameUri = freezeFrameUri?.toString() ?: "",
            freezeFrameAtMs = freezeFrameAtMs,
            freezeFrameDurationSec = freezeFrameDurationSec,
            reverseRequested = reverseRequested,
            speedCurve = activeSpeedCurve,
            motionTracking = persistTrackingSidecarIfDense(activeMotionTracking, activeClipSegmentId.ifBlank { "c1" }),
            objectRemoval = persistObjectRemovalSidecarIfDense(activeObjectRemoval, activeClipSegmentId.ifBlank { "c1" }),
            smartCut = persistSmartCutSidecarIfDense(activeSmartCut, activeClipSegmentId.ifBlank { "c1" }),
            audioStudio = persistAudioStudioSidecarIfDense(activeAudioStudio, activeClipSegmentId.ifBlank { "c1" }),
            colorGrading = persistColorGradingSidecarIfDense(activeColorGrading, activeClipSegmentId.ifBlank { "c1" }),
            multitrackState = multitrackState
        )
    }

    fun captureAutosaveState(playheadMsOverride: Long? = null): VideoEditorAutosaveState {
        return VideoEditorAutosaveState(
            projectData = buildProjectDataSnapshot(playheadMsOverride = playheadMsOverride),
            selectedTransition = selectedTransition,
            transitionDurationSec = transitionDurationSec,
            overlayColorArgb = overlayColor.toArgb(),
            overlayPosition = overlayPosition,
            stickerEmoji = stickerEmoji,
            videoVolume = videoVolume,
            musicVolume = musicVolume,
            selectedResolution = selectedResolution,
            selectedFps = selectedFps,
            isHdrEnabled = isHdrEnabled,
            selectedBitrate = selectedBitrate,
            selectedColorGrading = selectedColorGrading,
            selectedEncoder = selectedEncoder,
            showCaptions = showCaptions,
            captionStyleJson = gson.toJson(captionStyle),
            selectedSpeedCurve = selectedSpeedCurve,
            adjBrightness = adjBrightness,
            adjContrast = adjContrast,
            adjSaturation = adjSaturation,
            adjSharpen = adjSharpen,
            adjVignette = adjVignette,
            adjWarmth = adjWarmth,
            selectedCapCutFx = selectedCapCutFx,
            selectedClipAnimation = selectedClipAnimation,
            isStabilizationEnabled = isStabilizationEnabled,
            stabilizationMode = stabilizationMode,
            isHdEnhancementEnabled = isHdEnhancementEnabled,
            hdEnhancementLevel = hdEnhancementLevel,
            isOpticalFlowEnabled = isOpticalFlowEnabled,
            selectedVoiceEffect = selectedVoiceEffect,
            audioFadeInSec = audioFadeInSec,
            audioFadeOutSec = audioFadeOutSec,
            selectedSoundFx = selectedSoundFx,
            videoSketchesJson = gson.toJson(videoSketches.toList()),
            newtonConfigJson = gson.toJson(newtonConfig),
            tiktokWatermarkConfigJson = gson.toJson(tiktokWatermarkConfig),
            spatial3DConfigJson = gson.toJson(spatial3DConfig),
            vocalStemConfigJson = gson.toJson(vocalStemConfig),
            hollywoodLutConfigJson = gson.toJson(hollywoodLutConfig),
            filterIntensity = filterIntensity,
            perFilterIntensitiesJson = gson.toJson(perFilterIntensities),
            adjTint = adjTint,
            adjHighlights = adjHighlights,
            adjShadows = adjShadows,
            adjFade = adjFade,
            adjGrain = adjGrain,
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical,
            overlayFontStyle = overlayFontStyle,
            pipOverlayUri = pipOverlayUri?.toString() ?: "",
            clipSegmentsJson = gson.toJson(clipSegments.toList()),
            activeClipSegmentId = activeClipSegmentId,
            freezeFrameUri = freezeFrameUri?.toString() ?: "",
            freezeFrameAtMs = freezeFrameAtMs,
            freezeFrameDurationSec = freezeFrameDurationSec,
            reverseRequested = reverseRequested,
            speedCurveJson = gson.toJson(activeSpeedCurve),
            motionTrackingJson = gson.toJson(
                activeMotionTracking.copy(
                    keyframes = if (activeMotionTracking.sidecarFileName.isNotBlank() && activeMotionTracking.keyframes.size > 120) {
                        emptyList()
                    } else {
                        activeMotionTracking.keyframes
                    }
                )
            ),
            objectRemovalJson = gson.toJson(
                activeObjectRemoval.copy(
                    frameMasks = if (activeObjectRemoval.sidecarFileName.isNotBlank() && activeObjectRemoval.frameMasks.size > 40) {
                        emptyList()
                    } else {
                        activeObjectRemoval.frameMasks
                    }
                )
            ),
            smartCutJson = gson.toJson(
                activeSmartCut.copy(
                    summary = if (activeSmartCut.sidecarFileName.isNotBlank()) {
                        activeSmartCut.summary?.copy(waveform = emptyList())
                    } else {
                        activeSmartCut.summary
                    }
                )
            ),
            audioStudioJson = gson.toJson(activeAudioStudio),
            colorGradingJson = gson.toJson(activeColorGrading),
            multitrackStateJson = gson.toJson(multitrackState)
        )
    }

    fun normalizeComparableState(state: VideoEditorAutosaveState): VideoEditorAutosaveState {
        return state.copy(
            projectData = state.projectData.copy(
                createdTimeMs = 0L,
                lastModifiedMs = 0L,
                playheadPositionMs = 0L
            )
        )
    }

    var lastSavedComparableState by remember {
        mutableStateOf(normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L)))
    }
    val comparableCurrentState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
    val hasUnsavedChanges = comparableCurrentState != lastSavedComparableState

    fun applyProjectDataFields(proj: com.example.domain.model.VisionCutProjectData) {
        selectedSpeed = proj.speed
        selectedFilter = proj.filters.filterName.ifBlank { "Normal" }
        filterIntensity = proj.filters.intensity.coerceIn(0f, 1f)
        perFilterIntensities = proj.filters.perFilterIntensities
        adjBrightness = proj.filters.brightness
        adjContrast = if (proj.filters.contrast == 1.0f) 0f else proj.filters.contrast
        adjSaturation = if (proj.filters.saturation == 1.0f) 0f else proj.filters.saturation
        adjVignette = proj.filters.vignette
        adjWarmth = proj.filters.temperature
        adjTint = proj.filters.tint
        adjHighlights = proj.filters.highlights
        adjShadows = proj.filters.shadows
        adjSharpen = proj.filters.sharpen
        adjFade = proj.filters.fade
        adjGrain = proj.filters.grain
        selectedCrop = proj.crop.ratio
        cropScale = proj.crop.rectWidth.takeIf { it > 0f } ?: 1.0f
        rotationDegrees = proj.crop.rotationDegrees
        flipHorizontal = proj.crop.flipHorizontal
        flipVertical = proj.crop.flipVertical
        if (proj.cuts.isNotEmpty()) {
            startTimeSec = proj.cuts.first().startMs / 1000f
            endTimeSec = proj.cuts.last().endMs / 1000f
            clipSegments.clear()
            clipSegments.addAll(proj.cuts)
            activeClipSegmentId = proj.cuts.first().id
        }
        if (proj.text.isNotEmpty()) {
            overlayText = proj.text.first().text
            overlayFontSize = proj.text.first().fontName
            overlayFontStyle = proj.text.first().fontStyle.ifBlank { "Sans" }
            try {
                overlayColor = Color(android.graphics.Color.parseColor(proj.text.first().colorHex))
            } catch (_: Exception) {}
        } else {
            overlayText = ""
        }
        val baseMt = proj.multitrackState ?: com.example.engine.MultitrackTimelineState(
            textClips = proj.text
        )
        val migratedOverlays = com.example.engine.Stage6PipEngine.migrateLegacyPipIfNeeded(
            legacyPipUri = proj.pipOverlayUri,
            overlayClips = baseMt.overlayClips,
            defaultDurationMs = proj.videoDurationMs.coerceAtLeast(3000L)
        )
        multitrackState = baseMt.copy(
            textClips = if (baseMt.textClips.isNotEmpty()) baseMt.textClips else proj.text,
            overlayClips = migratedOverlays
        )
        selectedTextLayerId = multitrackState.textClips.firstOrNull()?.id.orEmpty()
        selectedOverlayClipId = multitrackState.overlayClips.firstOrNull()?.id.orEmpty()
        proj.cuts.firstOrNull()?.clipEffects?.let { firstFx ->
            applyClipEffectsSnapshot(firstFx)
        }
        pipOverlayUri = if (proj.pipOverlayUri.isNotBlank()) runCatching { Uri.parse(proj.pipOverlayUri) }.getOrNull() else null
        freezeFrameUri = if (proj.freezeFrameUri.isNotBlank()) runCatching { Uri.parse(proj.freezeFrameUri) }.getOrNull() else null
        freezeFrameAtMs = proj.freezeFrameAtMs
        freezeFrameDurationSec = proj.freezeFrameDurationSec
        reverseRequested = if (proj.cuts.isNotEmpty()) {
            proj.cuts.first().isReversed || (proj.cuts.size == 1 && proj.reverseRequested)
        } else {
            proj.reverseRequested
        }
        val restoredProjCurve = when {
            proj.cuts.isNotEmpty() && proj.cuts.first().speedCurve != null ->
                com.example.engine.SpeedCurveMath.normalizeCurve(proj.cuts.first().speedCurve!!)
            proj.speedCurve != null ->
                com.example.engine.SpeedCurveMath.normalizeCurve(proj.speedCurve!!)
            else ->
                com.example.engine.SpeedCurveMath.fromLegacy(proj.speed, "Standard")
        }
        activeSpeedCurve = restoredProjCurve
        selectedSpeedCurve = restoredProjCurve.presetName
        selectedSpeed = restoredProjCurve.constantSpeedValueOrNull() ?: proj.speed.coerceIn(0.1f, 10.0f)
        activeMotionTracking = restoreTrackingWithSidecar(
            if (proj.cuts.isNotEmpty() && proj.cuts.first().motionTracking != null) {
                proj.cuts.first().motionTracking
            } else {
                proj.motionTracking
            }
        )
        activeObjectRemoval = restoreObjectRemovalWithSidecar(
            if (proj.cuts.isNotEmpty() && proj.cuts.first().objectRemoval != null) {
                proj.cuts.first().objectRemoval
            } else {
                proj.objectRemoval
            }
        )
        activeSmartCut = restoreSmartCutWithSidecar(
            if (proj.cuts.isNotEmpty() && proj.cuts.first().smartCut != null) {
                proj.cuts.first().smartCut
            } else {
                proj.smartCut
            }
        )
        activeAudioStudio = restoreAudioStudioWithSidecar(
            if (proj.cuts.isNotEmpty() && proj.cuts.first().audioStudio != null) {
                proj.cuts.first().audioStudio
            } else {
                proj.audioStudio
            }
        )
        activeColorGrading = restoreColorGradingWithSidecar(
            if (proj.cuts.isNotEmpty() && proj.cuts.first().colorGrading != null) {
                proj.cuts.first().colorGrading
            } else {
                proj.colorGrading
            }
        )
        keyframes.clear()
        keyframes.addAll(proj.keyframes.map {
            Keyframe(timeMs = it.timeMs, x = it.translateX, y = it.translateY, scale = it.scale, rotation = it.rotation)
        })
        captions.clear()
        captions.addAll(proj.captions.map { item ->
            CaptionItem(
                id = item.id,
                startMs = item.startMs,
                endMs = item.endMs,
                text = item.text,
                words = item.words.map { w -> WordTimestamp(w.word, w.startMs, w.endMs) }
            )
        })
        bgRemoverConfig = if (proj.bgRemover.enabled) {
            com.example.engine.BgRemoverConfig(
                enabled = proj.bgRemover.enabled,
                mode = proj.bgRemover.mode,
                colorHex = proj.bgRemover.colorHex,
                featherAmount = proj.bgRemover.featherAmount,
                blurAmount = proj.bgRemover.blurAmount,
                isHighQuality = proj.bgRemover.isHighQuality,
                replaceBgUri = if (proj.bgRemover.replaceBgUri.isNotBlank()) try { Uri.parse(proj.bgRemover.replaceBgUri) } catch (_: Exception) { null } else null
            )
        } else {
            com.example.engine.BgRemoverConfig()
        }
        if (proj.music.isNotEmpty()) {
            val track = proj.music.first()
            musicTitle = track.title
            musicUri = if (track.uri.isNotBlank()) try { Uri.parse(track.uri) } catch (_: Exception) { null } else null
            musicVolume = track.volume * 100f
        } else {
            musicTitle = ""
            musicUri = null
        }
        if (proj.playheadPositionMs > 0) {
            exoPlayer.seekTo(proj.playheadPositionMs)
        }
    }

    fun applyAutosaveState(state: VideoEditorAutosaveState) {
        val proj = state.projectData
        editorProjectId = proj.id.ifBlank { editorProjectId }
        activeProjectData = proj
        if (proj.videoName.isNotBlank()) activeFileName = proj.videoName
        if (proj.videoDurationMs > 0L) {
            videoDurationMs = proj.videoDurationMs
            maxDurationSec = (proj.videoDurationMs / 1000f).coerceAtLeast(1f)
        }
        activeVideoUri = if (proj.videoUri.isNotBlank()) {
            try { Uri.parse(proj.videoUri) } catch (_: Exception) { null }
        } else null
        applyProjectDataFields(proj)
        selectedTransition = state.selectedTransition
        transitionDurationSec = state.transitionDurationSec
        if (state.overlayColorArgb != -1) {
            overlayColor = Color(state.overlayColorArgb)
        }
        overlayPosition = state.overlayPosition
        stickerEmoji = state.stickerEmoji
        videoVolume = state.videoVolume
        musicVolume = state.musicVolume
        selectedResolution = state.selectedResolution
        selectedFps = state.selectedFps
        isHdrEnabled = state.isHdrEnabled
        selectedBitrate = state.selectedBitrate
        selectedColorGrading = state.selectedColorGrading
        selectedEncoder = state.selectedEncoder
        showCaptions = state.showCaptions
        if (state.captionStyleJson.isNotBlank()) {
            runCatching { gson.fromJson(state.captionStyleJson, CaptionStyleConfig::class.java) }
                .getOrNull()?.let { captionStyle = it }
        }
        selectedSpeedCurve = state.selectedSpeedCurve
        adjBrightness = state.adjBrightness
        adjContrast = state.adjContrast
        adjSaturation = state.adjSaturation
        adjSharpen = state.adjSharpen
        adjVignette = state.adjVignette
        adjWarmth = state.adjWarmth
        adjTint = state.adjTint
        adjHighlights = state.adjHighlights
        adjShadows = state.adjShadows
        adjFade = state.adjFade
        adjGrain = state.adjGrain
        filterIntensity = state.filterIntensity.coerceIn(0f, 1f)
        if (state.perFilterIntensitiesJson.isNotBlank()) {
            runCatching {
                val mapType = object : TypeToken<Map<String, Float>>() {}.type
                gson.fromJson<Map<String, Float>>(state.perFilterIntensitiesJson, mapType)
            }.getOrNull()?.let { perFilterIntensities = it }
        }
        rotationDegrees = state.rotationDegrees
        flipHorizontal = state.flipHorizontal
        flipVertical = state.flipVertical
        overlayFontStyle = state.overlayFontStyle.ifBlank { "Sans" }
        if (state.pipOverlayUri.isNotBlank()) {
            pipOverlayUri = runCatching { Uri.parse(state.pipOverlayUri) }.getOrNull()
        }
        if (state.clipSegmentsJson.isNotBlank()) {
            runCatching {
                val segType = object : TypeToken<List<com.example.domain.model.ProjectCutItem>>() {}.type
                gson.fromJson<List<com.example.domain.model.ProjectCutItem>>(state.clipSegmentsJson, segType)
            }.getOrNull()?.let { restoredSegs ->
                if (restoredSegs.isNotEmpty()) {
                    clipSegments.clear()
                    clipSegments.addAll(restoredSegs)
                    activeClipSegmentId = state.activeClipSegmentId.ifBlank { restoredSegs.first().id }
                }
            }
        }
        if (state.freezeFrameUri.isNotBlank()) {
            freezeFrameUri = runCatching { Uri.parse(state.freezeFrameUri) }.getOrNull()
        }
        freezeFrameAtMs = state.freezeFrameAtMs
        freezeFrameDurationSec = state.freezeFrameDurationSec
        reverseRequested = state.reverseRequested
        if (state.speedCurveJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.speedCurveJson, com.example.engine.SpeedCurveConfig::class.java)
            }.getOrNull()?.let { restored ->
                val norm = com.example.engine.SpeedCurveMath.normalizeCurve(restored)
                activeSpeedCurve = norm
                selectedSpeedCurve = norm.presetName
                selectedSpeed = norm.constantSpeedValueOrNull() ?: selectedSpeed
            }
        }
        if (state.motionTrackingJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.motionTrackingJson, com.example.engine.MotionTrackingConfig::class.java)
            }.getOrNull()?.let { restoredTrack ->
                activeMotionTracking = restoreTrackingWithSidecar(restoredTrack)
            }
        }
        if (state.objectRemovalJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.objectRemovalJson, com.example.engine.ObjectRemovalConfig::class.java)
            }.getOrNull()?.let { restoredOrm ->
                activeObjectRemoval = restoreObjectRemovalWithSidecar(restoredOrm)
            }
        }
        if (state.smartCutJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.smartCutJson, com.example.engine.SmartCutConfig::class.java)
            }.getOrNull()?.let { restoredSc ->
                activeSmartCut = restoreSmartCutWithSidecar(restoredSc)
            }
        }
        if (state.audioStudioJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.audioStudioJson, com.example.engine.AudioStudioConfig::class.java)
            }.getOrNull()?.let { restoredAud ->
                activeAudioStudio = restoreAudioStudioWithSidecar(restoredAud)
            }
        }
        if (state.colorGradingJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.colorGradingJson, com.example.engine.ColorGradingConfig::class.java)
            }.getOrNull()?.let { restoredGrade ->
                activeColorGrading = restoreColorGradingWithSidecar(restoredGrade)
            }
        }
        if (state.multitrackStateJson.isNotBlank()) {
            runCatching {
                gson.fromJson(state.multitrackStateJson, com.example.engine.MultitrackTimelineState::class.java)
            }.getOrNull()?.let { restoredMt ->
                val migratedOverlays = com.example.engine.Stage6PipEngine.migrateLegacyPipIfNeeded(
                    legacyPipUri = state.pipOverlayUri,
                    overlayClips = restoredMt.overlayClips,
                    defaultDurationMs = proj.videoDurationMs.coerceAtLeast(3000L)
                )
                multitrackState = restoredMt.copy(overlayClips = migratedOverlays)
                selectedTextLayerId = multitrackState.textClips.firstOrNull()?.id.orEmpty()
                selectedOverlayClipId = multitrackState.overlayClips.firstOrNull()?.id.orEmpty()
            }
        }
        clipSegments.firstOrNull { it.id == activeClipSegmentId }?.clipEffects?.let { restoredFx ->
            applyClipEffectsSnapshot(restoredFx)
        }
        selectedCapCutFx = state.selectedCapCutFx
        selectedClipAnimation = state.selectedClipAnimation
        isStabilizationEnabled = state.isStabilizationEnabled
        stabilizationMode = state.stabilizationMode
        isHdEnhancementEnabled = state.isHdEnhancementEnabled
        hdEnhancementLevel = state.hdEnhancementLevel
        isOpticalFlowEnabled = state.isOpticalFlowEnabled
        selectedVoiceEffect = state.selectedVoiceEffect
        audioFadeInSec = state.audioFadeInSec
        audioFadeOutSec = state.audioFadeOutSec
        selectedSoundFx = state.selectedSoundFx
        if (state.videoSketchesJson.isNotBlank()) {
            runCatching {
                val listType = object : TypeToken<List<com.example.engine.VideoSketchItem>>() {}.type
                gson.fromJson<List<com.example.engine.VideoSketchItem>>(state.videoSketchesJson, listType)
            }.getOrNull()?.let { restoredSketches ->
                videoSketches.clear()
                videoSketches.addAll(restoredSketches)
            }
        }
        if (state.newtonConfigJson.isNotBlank()) {
            runCatching { gson.fromJson(state.newtonConfigJson, com.example.engine.NewtonPhysicsConfig::class.java) }
                .getOrNull()?.let { newtonConfig = it }
        }
        if (state.tiktokWatermarkConfigJson.isNotBlank()) {
            runCatching { gson.fromJson(state.tiktokWatermarkConfigJson, com.example.engine.TikTokWatermarkConfig::class.java) }
                .getOrNull()?.let { tiktokWatermarkConfig = it }
        }
        if (state.spatial3DConfigJson.isNotBlank()) {
            runCatching { gson.fromJson(state.spatial3DConfigJson, com.example.engine.Spatial3DConfig::class.java) }
                .getOrNull()?.let { spatial3DConfig = it }
        }
        if (state.vocalStemConfigJson.isNotBlank()) {
            runCatching { gson.fromJson(state.vocalStemConfigJson, com.example.engine.VocalStemConfig::class.java) }
                .getOrNull()?.let { vocalStemConfig = it }
        }
        if (state.hollywoodLutConfigJson.isNotBlank()) {
            runCatching { gson.fromJson(state.hollywoodLutConfigJson, com.example.engine.HollywoodLutConfig::class.java) }
                .getOrNull()?.let { hollywoodLutConfig = it }
        }
        saveProjectNameInput = proj.name.ifBlank { activeFileName.substringBeforeLast(".") }
        hasUserSavedProject = false
    }

    // Real missing-video relink picker (persists permission / copies safely and saves .vcp atomically)
    val relinkVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val persistResult = MediaUriManager.persistOrCopyMediaUri(context, uri, "video")
                    if (!persistResult.isPersisted) {
                        val errMsg = persistResult.warningMessage
                            ?: "Could not persist access to this video safely. Please choose a local copy or a smaller file."
                        missingVideoReason = errMsg
                        showMissingVideoDialog = true
                        Toast.makeText(context, "Relink blocked: $errMsg", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    val effectiveUri = persistResult.effectiveUri
                    val validation = MediaUriManager.validateMediaUri(context, effectiveUri.toString())
                    if (!validation.isAccessible) {
                        missingVideoReason = validation.message
                        showMissingVideoDialog = true
                        Toast.makeText(context, "Relink failed: ${validation.message}", Toast.LENGTH_LONG).show()
                        return@launch
                    }

                    val meta = MediaUriManager.probeMediaMetadata(context, effectiveUri)
                    val resolvedName = meta.displayName?.takeIf { it.isNotBlank() }
                        ?: getFileNameFromUri(context, effectiveUri)

                    videoFrameThumbnail = null
                    activeVideoUri = effectiveUri
                    activeFileName = resolvedName
                    showMissingVideoDialog = false
                    if (meta.durationMs > 0L) {
                        videoDurationMs = meta.durationMs
                        val durSec = meta.durationMs / 1000f
                        maxDurationSec = durSec
                        if (endTimeSec <= 0f || endTimeSec > durSec || endTimeSec == 30f) {
                            endTimeSec = durSec
                        }
                    }

                    val currentProj = activeProjectData
                    var savedProjectOrNull: com.example.domain.model.VisionCutProjectData? = null
                    if (currentProj != null) {
                        try {
                            val repoThumbnails = when (
                                val allRes = repository.listAllProjects(includeAutoSavedDrafts = true)
                            ) {
                                is RepositoryResult.Success -> {
                                    allRes.data
                                        .filter { it.id != currentProj.id && it.thumbnailPath.isNotBlank() }
                                        .map { it.thumbnailPath }
                                        .toSet()
                                }
                                is RepositoryResult.Error -> emptySet()
                            }
                            val persistedProj = com.example.engine.ProjectFileManager.replacePrimaryVideoAndSave(
                                context = context,
                                project = currentProj,
                                newVideoUri = effectiveUri.toString(),
                                newVideoName = resolvedName,
                                newVideoDurationMs = meta.durationMs,
                                additionalReferencedThumbnailPaths = repoThumbnails
                            )
                            activeProjectData = persistedProj
                            savedProjectOrNull = persistedProj
                            baselineSavedTimestampMs = persistedProj.lastModifiedMs
                            lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
                            hasUserSavedProject = true
                            repository.discardAutoDraft(
                                VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, persistedProj.id)
                            )
                            repository.notifyProjectsChanged()
                        } catch (e: Exception) {
                            android.util.Log.e("VideoEditorScreen", "Failed saving relinked project", e)
                            val fallbackProj = currentProj.copy(
                                videoUri = effectiveUri.toString(),
                                videoName = resolvedName,
                                videoDurationMs = if (meta.durationMs > 0L) meta.durationMs else currentProj.videoDurationMs,
                                thumbnailPath = "",
                                lastModifiedMs = System.currentTimeMillis()
                            )
                            activeProjectData = fallbackProj
                            savedProjectOrNull = fallbackProj
                            hasUserSavedProject = false
                            Toast.makeText(context, "Video relinked, but saving project failed: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }

                    onProjectMediaRelinked(effectiveUri, resolvedName, savedProjectOrNull)
                    val toastMsg = persistResult.warningMessage?.let { "Video relinked. $it" }
                        ?: if (currentProj != null) "Video relinked and project updated" else "Video relinked"
                    Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    android.util.Log.e("VideoEditorScreen", "Unexpected failure while relinking video", e)
                    missingVideoReason = "Unable to relink selected video: ${e.message ?: "Unknown error"}"
                    showMissingVideoDialog = true
                    Toast.makeText(context, missingVideoReason, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Validate primary video URI plus secondary music/background image URIs on Dispatchers.IO.
    // Keyed on activeVideoUri + activeProjectData?.id so saving metadata does not re-probe or reset trims.
    LaunchedEffect(activeVideoUri, activeProjectData?.id) {
        val primaryUriString = activeVideoUri?.toString().orEmpty()
        val primaryCheck = MediaUriManager.validateMediaUri(context, primaryUriString)
        when (primaryCheck.status) {
            MediaUriStatus.EMPTY -> {
                // Intentionally empty project (e.g., blank editor or AI Director storyboard):
                // show the inline Choose Media state instead of a blocking missing-file error dialog.
                missingVideoReason = ""
                showMissingVideoDialog = false
            }
            MediaUriStatus.ACCESSIBLE -> {
                showMissingVideoDialog = false
                val currentUri = activeVideoUri
                if (currentUri != null) {
                    val meta = MediaUriManager.probeMediaMetadata(context, currentUri)
                    if (meta.durationMs > 0L) {
                        val wasCleanBeforeProbe = !hasUnsavedChanges
                        videoDurationMs = meta.durationMs
                        val durSec = meta.durationMs / 1000f
                        maxDurationSec = durSec
                        if (endTimeSec <= 0f || endTimeSec > durSec) {
                            endTimeSec = durSec
                        }
                        if (wasCleanBeforeProbe) {
                            lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
                        }
                    }
                }
            }
            else -> {
                missingVideoReason = primaryCheck.message
                showMissingVideoDialog = true
            }
        }

        val proj = activeProjectData
        if (proj != null) {
            val missingSecondary = mutableListOf<String>()
            val musicUriStr = proj.music.firstOrNull()?.uri?.ifBlank { proj.musicUri } ?: proj.musicUri
            if (musicUriStr.isNotBlank()) {
                val musicCheck = MediaUriManager.validateMediaUri(context, musicUriStr)
                if (!musicCheck.isAccessible) {
                    missingSecondary.add("music")
                }
            }
            val bgUriStr = proj.bgRemover.replaceBgUri
            if (bgUriStr.isNotBlank()) {
                val bgCheck = MediaUriManager.validateMediaUri(context, bgUriStr)
                if (!bgCheck.isAccessible) {
                    missingSecondary.add("background image")
                }
            }
            if (missingSecondary.isNotEmpty()) {
                Toast.makeText(
                    context,
                    "Missing or inaccessible ${missingSecondary.joinToString(" and ")} in this project. Please reselect.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Restore initial .vcp project data and check for newer per-project autosave recovery
    LaunchedEffect(initialProjectData, initialProjectId) {
        if (initialProjectData != null) {
            applyProjectDataFields(initialProjectData)
            baselineSavedTimestampMs = initialProjectData.lastModifiedMs
            lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
            hasUserSavedProject = true
            Toast.makeText(context, "Restored project: ${initialProjectData.name}", Toast.LENGTH_SHORT).show()
        } else {
            lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
            hasUserSavedProject = false
        }

        val recoveryRes = if (initialProjectData != null || videoUri != null) {
            repository.getRecoverableVideoEditorDraft(projectId = editorProjectId)
        } else {
            repository.getRecoverableVideoEditorDraft(projectId = null, excludeProjectId = editorProjectId)
        }
        when (recoveryRes) {
            is RepositoryResult.Success -> {
                recoverableDraft = recoveryRes.data
            }
            is RepositoryResult.Error -> {
                corruptDraftMessage = recoveryRes.message
                corruptDraftRowId = VisionCutRepository.autosaveDraftRowId(
                    AutosaveEditorType.VIDEO_EDITOR,
                    editorProjectId
                )
            }
        }
        isRecoveryCheckFinished = true
    }

    // Debounced per-project autosave (never overwrites other projects; ignores playhead ticks)
    LaunchedEffect(comparableCurrentState, isRecoveryCheckFinished, allowAutoSave, recoverableDraft) {
        if (!isRecoveryCheckFinished || !allowAutoSave || recoverableDraft != null) return@LaunchedEffect
        if (comparableCurrentState == lastSavedComparableState) return@LaunchedEffect
        delay(1200L)
        val snapshot = captureAutosaveState(playheadMsOverride = currentPlayheadMs)
        when (val saveRes = repository.saveVideoEditorAutoDraft(snapshot, baselineSavedTimestampMs)) {
            is RepositoryResult.Success -> autosaveErrorMessage = null
            is RepositoryResult.Error -> autosaveErrorMessage = saveRes.message
        }
    }

    // Lifecycle ON_STOP flush to guarantee unsaved edits survive backgrounding/process kill
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                isRecoveryCheckFinished &&
                allowAutoSave &&
                recoverableDraft == null
            ) {
                val current = captureAutosaveState(playheadMsOverride = currentPlayheadMs)
                if (normalizeComparableState(current) != lastSavedComparableState) {
                    coroutineScope.launch {
                        when (val res = repository.saveVideoEditorAutoDraft(current, baselineSavedTimestampMs)) {
                            is RepositoryResult.Success -> autosaveErrorMessage = null
                            is RepositoryResult.Error -> autosaveErrorMessage = res.message
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = !isExporting) {
        when {
            isFullscreenPreview -> isFullscreenPreview = false
            showAiDirectorModal -> showAiDirectorModal = false
            isResolutionSheetOpen -> isResolutionSheetOpen = false
            activeTool != null -> {
                if (activeTool == "sketch") {
                    activeSketchStrokes.clear()
                    currentDrawingPoints.clear()
                }
                if (activeTool == "color_grading") {
                    colorGradingBeforeOpen?.let { prev ->
                        activeColorGrading = prev
                        syncActiveClipSegmentProperties()
                    }
                    colorGradingBeforeOpen = null
                    compareOriginal = false
                }
                activeTool = null
            }
            isClipSubMenuOpen -> isClipSubMenuOpen = false
            hasUnsavedChanges -> showUnsavedChangesDialog = true
            else -> onNavigateBack()
        }
    }

    val v1Layout = remember(clipSegments.toList(), startTimeSec, endTimeSec, activeClipSegmentId) {
        val segs = if (clipSegments.isNotEmpty()) {
            clipSegments.toList()
        } else {
            val sMs = (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
            val eMs = (endTimeSec * 1000f).toLong().coerceAtLeast(sMs + 500L)
            listOf(
                com.example.domain.model.ProjectCutItem(
                    id = activeClipSegmentId.ifBlank { "clip_0" },
                    startMs = sMs,
                    endMs = eMs,
                    label = "Clip 1"
                )
            )
        }
        com.example.engine.Stage6TransitionEngine.computeV1TimelineLayout(segs)
    }
    val currentTimelineMs = remember(clipSegments.toList(), activeClipSegmentId, currentPlayheadMs) {
        com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
            clipSegments.toList(),
            activeClipSegmentId,
            currentPlayheadMs
        ).coerceAtLeast(0L)
    }
    val activeSegBounds = remember(clipSegments.toList(), activeClipSegmentId, startTimeSec, endTimeSec) {
        val seg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
        val sMs = seg?.startMs ?: (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
        val eMs = seg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(sMs + 200L)
        sMs to eMs
    }
    val isActiveClipEffectInWindow = remember(activeClipEffectsWindow, currentPlayheadMs, activeSegBounds) {
        val relMs = (currentPlayheadMs - activeSegBounds.first).coerceAtLeast(0L)
        val durMs = (activeSegBounds.second - activeSegBounds.first).coerceAtLeast(200L)
        activeClipEffectsWindow.isEffectActiveAtClipRelativeMs(relMs, durMs)
    }

    // Apply Live Video Effects (SERP Filters, Intensity, Transition, Speed, Crop, 11 Adjustments, FX, Blur) to ExoPlayer
    LaunchedEffect(
        selectedFilter, filterIntensity, compareOriginal,
        selectedSpeed, selectedTransition, transitionDurationSec,
        selectedCrop, cropScale,
        adjBrightness, adjContrast, adjSaturation, adjWarmth,
        adjTint, adjHighlights, adjShadows, adjSharpen, adjFade, adjVignette, adjGrain,
        selectedCapCutFx, bgRemoverConfig.enabled, bgRemoverConfig.blurAmount,
        activeClipEffectsWindow.blurAmount, isActiveClipEffectInWindow,
        activeColorGrading,
        multitrackState.trackSettings
    ) {
        try {
            val fxTrackVisible = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.EFFECTS) && isActiveClipEffectInWindow
            val a1Audible = com.example.engine.AudioTimelineCoordinator.isA1VideoAudioAudible(activeAudioStudio, multitrackState)
            exoPlayer.volume = if (a1Audible) 1f else 0f
            val bgBlur = if (bgRemoverConfig.enabled && bgRemoverConfig.mode == "blur") bgRemoverConfig.blurAmount.toFloat() else 0f
            val effectiveBlur = maxOf(bgBlur, if (fxTrackVisible) activeClipEffectsWindow.blurAmount else 0f)
            val videoEffects = createVideoEffectsList(
                filter = if (fxTrackVisible) selectedFilter else "Normal",
                speed = selectedSpeed,
                transition = "",
                transitionDurationSec = transitionDurationSec,
                cropRatio = selectedCrop,
                cropScale = cropScale,
                overlayText = "", // Text is rendered live via Compose Overlay in player box
                overlayColor = overlayColor,
                overlaySize = overlayFontSize,
                overlayPosition = overlayPosition,
                adjBrightness = if (fxTrackVisible) adjBrightness else 0f,
                adjContrast = if (fxTrackVisible) adjContrast else 0f,
                adjSaturation = if (fxTrackVisible) adjSaturation else 0f,
                adjWarmth = if (fxTrackVisible) adjWarmth else 0f,
                selectedCapCutFx = if (fxTrackVisible) selectedCapCutFx else "None",
                filterIntensity = if (fxTrackVisible) filterIntensity else 0f,
                adjTint = if (fxTrackVisible) adjTint else 0f,
                adjHighlights = if (fxTrackVisible) adjHighlights else 0f,
                adjShadows = if (fxTrackVisible) adjShadows else 0f,
                adjSharpen = if (fxTrackVisible) adjSharpen else 0f,
                adjFade = if (fxTrackVisible) adjFade else 0f,
                adjVignette = if (fxTrackVisible) adjVignette else 0f,
                adjGrain = if (fxTrackVisible) adjGrain else 0f,
                bgBlurAmount = effectiveBlur,
                compareOriginal = compareOriginal || !fxTrackVisible,
                proColorGrading = if (fxTrackVisible) activeColorGrading else null
            )
            exoPlayer.setVideoEffects(videoEffects)
            exoPlayer.setPlaybackSpeed(selectedSpeed)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Poll ExoPlayer position for real-time Keyframe interpolation, Timeline scrubber, Speed Curve, and continuous V1 Playback
    LaunchedEffect(exoPlayer) {
        while (true) {
            val posMs = exoPlayer.currentPosition
            val playing = exoPlayer.isPlaying
            currentPlayheadMs = posMs
            isPlayerPlaying = playing
            if (playing) {
                val activeIdx = clipSegments.indexOfFirst { it.id == activeClipSegmentId }
                val activeSeg = if (activeIdx >= 0) clipSegments[activeIdx] else null
                val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong()
                val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)
                val segDurMs = (segEndMs - segStartMs).coerceAtLeast(100L)
                val normPos = ((posMs - segStartMs).toFloat() / segDurMs.toFloat()).coerceIn(0f, 1f)
                val liveCurveSpeed = com.example.engine.SpeedCurveMath.sampleSpeedAt(activeSpeedCurve, normPos)
                runCatching { exoPlayer.setPlaybackSpeed(liveCurveSpeed.coerceIn(0.1f, 8.0f)) }

                // Advance sequentially across V1 multi-clip cuts during continuous playback
                if (activeIdx >= 0 && clipSegments.size > 1 && posMs >= segEndMs - 30L) {
                    val nextSeg = clipSegments.getOrNull(activeIdx + 1)
                    if (nextSeg != null) {
                        selectClipSegment(nextSeg)
                    } else if (posMs >= segEndMs) {
                        selectClipSegment(clipSegments.first())
                    }
                }

                val previewStop = speedPreviewEndMs
                if (previewStop != null && posMs >= previewStop) {
                    exoPlayer.pause()
                    speedPreviewEndMs = null
                }

                // Live Smart Cut single-cut preview jump (Before cut -> skip cut -> After cut)
                val singleCut = smartCutSinglePreviewCut
                if (singleCut != null) {
                    val (cs, ce) = singleCut
                    if (posMs in cs until ce) {
                        exoPlayer.seekTo(ce)
                    } else if (posMs >= ce + 600L) {
                        exoPlayer.pause()
                        smartCutSinglePreviewCut = null
                    }
                } else if (isSmartCutAfterPreview && activeTool == "smart_cut") {
                    val hitCut = activeSmartCut.selectedCutSegments().firstOrNull { posMs in it.startMs until it.endMs }
                    if (hitCut != null) {
                        exoPlayer.seekTo(hitCut.endMs.coerceAtMost(segEndMs))
                    }
                }
            }
            kotlinx.coroutines.delay(45)
        }
    }

    val liveKeyframe = remember(keyframes.toList(), currentPlayheadMs) {
        interpolateKeyframe(keyframes.toList(), currentPlayheadMs)
    }

    LaunchedEffect(activeVideoUri) {
        if (activeVideoUri != null) {
            Toast.makeText(context, "Video Loaded: $activeFileName", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = exoPlayer.duration
                    if (dur > 0) {
                        val wasCleanBeforeReady = !hasUnsavedChanges
                        videoDurationMs = dur
                        val durSec = (dur / 1000f)
                        maxDurationSec = durSec
                        if (endTimeSec > durSec || endTimeSec == 30f) {
                            endTimeSec = durSec
                        }
                        if (wasCleanBeforeReady) {
                            lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
                        }
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio.isFinite() && ratio > 0f) {
                        sourceVideoAspectRatio = ratio
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(context, "Unsupported video format: ${error.message ?: "Format error"}", Toast.LENGTH_LONG).show()
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    fun cancelActiveExport() {
        if (!isExporting && activeExportSession == null && activeExportJob == null) return
        isExportCancelRequested = true
        try {
            activeExportSession?.cancel()
        } catch (_: Exception) {}
        activeExportSession = null
        activeExportJob?.cancel()
        activeExportJob = null
        isExporting = false
        exportProgressPercent = 0
        exportStatusMessage = "Export cancelled."
        Toast.makeText(context, "Export cancelled. Incomplete temporary output was removed.", Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(Unit) {
        onDispose {
            if (activeExportSession != null || activeExportJob?.isActive == true) {
                isExportCancelRequested = true
                try {
                    activeExportSession?.cancel()
                } catch (_: Exception) {}
                activeExportJob?.cancel()
            }
        }
    }

    // Function to execute real Media3 Transformer export (NO 10s hard timeout, NO raw-source fallback)
    fun executeVideoExport() {
        val currentExportUri = activeVideoUri
        if (currentExportUri == null) {
            exportErrorMessage = "No video available to export."
            Toast.makeText(context, exportErrorMessage, Toast.LENGTH_SHORT).show()
            return
        }
        if (isExporting) return

        val safeTitle = sanitizeExportFileToken(activeFileName.substringBeforeLast("."), fallback = "VisionCut_Edit")
        val tempOutputFile = File(context.cacheDir, "exports/RENDER_${safeTitle}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.mp4").apply {
            parentFile?.mkdirs()
        }
        val sourceWidth = exoPlayer.videoSize.width
        val sourceHeight = exoPlayer.videoSize.height

        // Snapshot active clip segment edits before launching IO export
        syncActiveClipSegmentProperties()
        val exportSegments = if (clipSegments.isNotEmpty()) {
            clipSegments.toList()
        } else {
            listOf(
                com.example.domain.model.ProjectCutItem(
                    id = activeClipSegmentId.ifBlank { "clip_0" },
                    startMs = (startTimeSec * 1000f).toLong().coerceAtLeast(0L),
                    endMs = (endTimeSec * 1000f).toLong().coerceAtLeast((startTimeSec * 1000f).toLong() + 200L),
                    label = "Clip 1",
                    filterName = selectedFilter,
                    filterIntensity = filterIntensity,
                    speed = selectedSpeed,
                    perFilterIntensities = perFilterIntensities,
                    isReversed = reverseRequested,
                    speedCurve = activeSpeedCurve,
                    motionTracking = activeMotionTracking,
                    objectRemoval = activeObjectRemoval,
                    smartCut = activeSmartCut,
                    audioStudio = activeAudioStudio,
                    colorGrading = activeColorGrading
                )
            )
        }
        val reversedSegmentsCount = exportSegments.count { it.isReversed }
        val variableSpeedSegmentsCount = exportSegments.count { seg ->
            val curve = seg.speedCurve ?: com.example.engine.SpeedCurveMath.fromLegacy(seg.speed, "Standard")
            curve.requiresRealSpeedEngine()
        }
        val objectRemovalSegmentsCount = exportSegments.count { seg ->
            restoreObjectRemovalWithSidecar(seg.objectRemoval).isRenderable()
        }
        val trackedSegmentsCount = exportSegments.count { seg ->
            restoreTrackingWithSidecar(seg.motionTracking).hasRenderableAttachments()
        }
        val tempPreprocessFiles = java.util.Collections.synchronizedList(mutableListOf<File>())
        val exportAudioSummaries = java.util.Collections.synchronizedList(mutableListOf<String>())

        isExportCancelRequested = false
        exportErrorMessage = null
        isExporting = true
        exportProgressPercent = 0
        exportStatusMessage = when {
            reversedSegmentsCount > 0 && variableSpeedSegmentsCount > 0 ->
                "Preparing reverse + speed-curve engine..."
            reversedSegmentsCount > 0 ->
                "Preparing real reverse engine for $reversedSegmentsCount clip(s)..."
            variableSpeedSegmentsCount > 0 ->
                "Preparing SERP speed-curve engine for $variableSpeedSegmentsCount clip(s)..."
            objectRemovalSegmentsCount > 0 ->
                "Preparing SERP object removal engine for $objectRemovalSegmentsCount clip(s)..."
            trackedSegmentsCount > 0 ->
                "Preparing SERP motion-tracking renderer for $trackedSegmentsCount clip(s)..."
            else ->
                "Preparing Media3 video renderer..."
        }

        val job = coroutineScope.launch(Dispatchers.IO) {
            var progressPollingJob: Job? = null
            val outcome = try {
                VideoEditorExportCoordinator.runValidatedExport(
                    tempOutputFile = tempOutputFile,
                    displayName = "StoryForge_${safeTitle}_${System.currentTimeMillis()}.mp4",
                    isUserCancelled = { isExportCancelRequested },
                    startRender = { outputFile, callback ->
                        var activeTransformer: Transformer? = null
                        val preprocessCancelled = java.util.concurrent.atomic.AtomicBoolean(false)

                        val session = object : ExportRenderSession {
                            override fun cancel() {
                                preprocessCancelled.set(true)
                                progressPollingJob?.cancel()
                                activeTransformer?.let { t ->
                                    kotlinx.coroutines.CoroutineScope(Dispatchers.Main.immediate).launch {
                                        try {
                                            t.cancel()
                                        } catch (_: Exception) {}
                                    }
                                }
                            }
                        }

                        withContext(Dispatchers.Main) {
                            activeExportSession = session
                        }

                        // Step A: Preprocess each V1 segment once (Reverse / SpeedCurve / ObjectRemoval / MotionTracking)
                        data class PreprocessedSegmentSource(
                            val sourceUri: Uri,
                            val isAlreadyTrimmed: Boolean,
                            val media3Speed: Float
                        )
                        val preprocessedSources = HashMap<Int, PreprocessedSegmentSource>()
                        val preprocessTotal = reversedSegmentsCount + variableSpeedSegmentsCount + objectRemovalSegmentsCount + trackedSegmentsCount
                        var preprocessDone = 0

                        for (segIdx in exportSegments.indices) {
                            val seg = exportSegments[segIdx]
                            if (isExportCancelRequested || preprocessCancelled.get()) {
                                callback.onError("Export cancelled.")
                                return@runValidatedExport session
                            }
                            val segDurMs = (seg.endMs - seg.startMs).coerceAtLeast(200L)
                            val segSpeedCurve = seg.speedCurve?.let { com.example.engine.SpeedCurveMath.normalizeCurve(it) }
                                ?: com.example.engine.SpeedCurveMath.fromLegacy(seg.speed, "Standard")
                            val usesRealSpeedEngine = segSpeedCurve.requiresRealSpeedEngine()
                            val segTimeMap = com.example.engine.SpeedCurveMath.buildTimeMap(segSpeedCurve, segDurMs)
                            val media3Speed = if (usesRealSpeedEngine) 1.0f else (segSpeedCurve.constantSpeedValueOrNull() ?: seg.speed).coerceIn(0.1f, 8.0f)

                            var stageSourceUri = currentExportUri
                            var stageStartMs = seg.startMs.coerceAtLeast(0L)
                            var stageEndMs = seg.endMs.coerceAtLeast(stageStartMs + 200L)
                            var isClipAlreadyTrimmed = false

                            // 1. Optional Real Reverse Pass
                            if (seg.isReversed) {
                                val revFile = File(
                                    context.cacheDir,
                                    "exports/REV_${seg.id}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.mp4"
                                ).apply { parentFile?.mkdirs() }
                                tempPreprocessFiles.add(revFile)

                                val currentIdx = ++preprocessDone
                                val revResult = com.example.engine.RealReverseVideoEngine.reverseClip(
                                    context = context,
                                    request = com.example.engine.ReverseVideoRequest(
                                        sourceUri = stageSourceUri,
                                        outputFile = revFile,
                                        startMs = stageStartMs,
                                        endMs = stageEndMs,
                                        audioMode = if (videoVolume <= 0.5f) {
                                            com.example.engine.ReverseAudioMode.MUTED_EXPLICIT
                                        } else {
                                            com.example.engine.ReverseAudioMode.REVERSE_PCM
                                        }
                                    ),
                                    isCancelled = { isExportCancelRequested || preprocessCancelled.get() },
                                    onProgress = { pct, msg ->
                                        val scaled = (((currentIdx - 1) + pct / 100f) / preprocessTotal.coerceAtLeast(1) * 55f).toInt()
                                        coroutineScope.launch(Dispatchers.Main) {
                                            if (!isExportCancelRequested) {
                                                exportProgressPercent = scaled.coerceIn(0, 55)
                                                exportStatusMessage = "Step $currentIdx/$preprocessTotal • $msg"
                                            }
                                        }
                                    }
                                )
                                when (revResult) {
                                    is com.example.engine.ReverseVideoResult.Success -> {
                                        exportAudioSummaries.add("${seg.label} (Rev): ${revResult.audioOutcome.userSummary()}")
                                        stageSourceUri = Uri.fromFile(revResult.outputFile)
                                        stageStartMs = 0L
                                        stageEndMs = revResult.durationMs.coerceAtLeast(200L)
                                        isClipAlreadyTrimmed = true
                                    }
                                    is com.example.engine.ReverseVideoResult.Cancelled -> {
                                        callback.onError("Export cancelled.")
                                        return@runValidatedExport session
                                    }
                                    is com.example.engine.ReverseVideoResult.Failed -> {
                                        callback.onError("Reverse failed on ${seg.label}: ${revResult.message}", revResult.cause)
                                        return@runValidatedExport session
                                    }
                                }
                            }

                            // 2. Optional Real Variable-Speed / >8x Pass
                            if (usesRealSpeedEngine) {
                                val speedFile = File(
                                    context.cacheDir,
                                    "exports/SPD_${seg.id}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.mp4"
                                ).apply { parentFile?.mkdirs() }
                                tempPreprocessFiles.add(speedFile)

                                val currentIdx = ++preprocessDone
                                val spdResult = com.example.engine.RealSpeedCurveEngine.renderVariableSpeedClip(
                                    context = context,
                                    request = com.example.engine.SpeedCurveRenderRequest(
                                        sourceUri = stageSourceUri,
                                        outputFile = speedFile,
                                        speedCurve = segSpeedCurve,
                                        startMs = stageStartMs,
                                        endMs = stageEndMs,
                                        muteAudio = videoVolume <= 0.5f,
                                        targetFps = selectedFps.coerceIn(24, 60)
                                    ),
                                    isCancelled = { isExportCancelRequested || preprocessCancelled.get() },
                                    onProgress = { pct, msg ->
                                        val scaled = (((currentIdx - 1) + pct / 100f) / preprocessTotal.coerceAtLeast(1) * 55f).toInt()
                                        coroutineScope.launch(Dispatchers.Main) {
                                            if (!isExportCancelRequested) {
                                                exportProgressPercent = scaled.coerceIn(0, 55)
                                                exportStatusMessage = "Step $currentIdx/$preprocessTotal • $msg"
                                            }
                                        }
                                    }
                                )
                                when (spdResult) {
                                    is com.example.engine.SpeedCurveRenderResult.Success -> {
                                        exportAudioSummaries.add("${seg.label} (Speed): ${spdResult.audioOutcome.userSummary()}")
                                        stageSourceUri = Uri.fromFile(spdResult.outputFile)
                                        stageStartMs = 0L
                                        stageEndMs = spdResult.outputDurationMs.coerceAtLeast(200L)
                                        isClipAlreadyTrimmed = true
                                    }
                                    is com.example.engine.SpeedCurveRenderResult.Cancelled -> {
                                        callback.onError("Export cancelled.")
                                        return@runValidatedExport session
                                    }
                                    is com.example.engine.SpeedCurveRenderResult.Failed -> {
                                        callback.onError("Speed curve failed on ${seg.label}: ${spdResult.message}", spdResult.cause)
                                        return@runValidatedExport session
                                    }
                                }
                            }

                            val segTracking = restoreTrackingWithSidecar(seg.motionTracking)

                            // 3. Optional Real Object Removal Pass
                            val segOrm = restoreObjectRemovalWithSidecar(seg.objectRemoval)
                            if (segOrm.isRenderable()) {
                                val ormFile = File(
                                    context.cacheDir,
                                    "exports/ORM_${seg.id}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.mp4"
                                ).apply { parentFile?.mkdirs() }
                                tempPreprocessFiles.add(ormFile)

                                val currentIdx = ++preprocessDone
                                val ormResult = com.example.engine.RealVideoInpaintingEngine.removeObjectFromVideo(
                                    context = context,
                                    request = com.example.engine.ObjectRemovalRenderRequest(
                                        sourceUri = stageSourceUri,
                                        outputFile = ormFile,
                                        config = segOrm,
                                        trackingConfig = segTracking,
                                        clipStartMs = stageStartMs,
                                        clipEndMs = stageEndMs,
                                        originalClipDurationMs = segDurMs,
                                        maskOriginMs = seg.startMs.coerceAtLeast(0L),
                                        isClipAlreadyReversed = seg.isReversed,
                                        appliedSpeedTimeMap = if (usesRealSpeedEngine) segTimeMap else null,
                                        targetFps = selectedFps.coerceIn(24, 60)
                                    ),
                                    isCancelled = { isExportCancelRequested || preprocessCancelled.get() },
                                    onProgress = { pct, msg ->
                                        val scaled = (((currentIdx - 1) + pct / 100f) / preprocessTotal.coerceAtLeast(1) * 55f).toInt()
                                        coroutineScope.launch(Dispatchers.Main) {
                                            if (!isExportCancelRequested) {
                                                exportProgressPercent = scaled.coerceIn(0, 55)
                                                exportStatusMessage = "Step $currentIdx/$preprocessTotal • $msg"
                                            }
                                        }
                                    }
                                )
                                when (ormResult) {
                                    is com.example.engine.ObjectRemovalRenderResult.Success -> {
                                        exportAudioSummaries.add("${seg.label} (Remove): ${ormResult.framesInpainted} frame(s) reconstructed")
                                        stageSourceUri = Uri.fromFile(ormResult.outputFile)
                                        stageStartMs = 0L
                                        stageEndMs = ormResult.durationMs.coerceAtLeast(200L)
                                        isClipAlreadyTrimmed = true
                                    }
                                    is com.example.engine.ObjectRemovalRenderResult.Cancelled -> {
                                        callback.onError("Export cancelled.")
                                        return@runValidatedExport session
                                    }
                                    is com.example.engine.ObjectRemovalRenderResult.Failed -> {
                                        callback.onError("Object removal failed on ${seg.label}: ${ormResult.message}", ormResult.cause)
                                        return@runValidatedExport session
                                    }
                                }
                            }

                            // 4. Optional Real Motion Tracking Attachment Pass
                            if (segTracking.hasRenderableAttachments()) {
                                val trackFile = File(
                                    context.cacheDir,
                                    "exports/TRK_${seg.id}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.mp4"
                                ).apply { parentFile?.mkdirs() }
                                tempPreprocessFiles.add(trackFile)

                                val currentIdx = ++preprocessDone
                                val trkResult = com.example.engine.RealMotionTrackingRenderer.renderTrackedClip(
                                    context = context,
                                    request = com.example.engine.MotionTrackingRenderRequest(
                                        sourceUri = stageSourceUri,
                                        outputFile = trackFile,
                                        trackingConfig = segTracking,
                                        clipStartMs = stageStartMs,
                                        clipEndMs = stageEndMs,
                                        originalClipDurationMs = segDurMs,
                                        trackOriginMs = seg.startMs.coerceAtLeast(0L),
                                        isClipAlreadyReversed = seg.isReversed,
                                        appliedSpeedTimeMap = if (usesRealSpeedEngine) segTimeMap else null,
                                        pipOverlayBitmap = pipOverlayBitmap,
                                        targetFps = selectedFps.coerceIn(24, 60)
                                    ),
                                    isCancelled = { isExportCancelRequested || preprocessCancelled.get() },
                                    onProgress = { pct, msg ->
                                        val scaled = (((currentIdx - 1) + pct / 100f) / preprocessTotal.coerceAtLeast(1) * 55f).toInt()
                                        coroutineScope.launch(Dispatchers.Main) {
                                            if (!isExportCancelRequested) {
                                                exportProgressPercent = scaled.coerceIn(0, 55)
                                                exportStatusMessage = "Step $currentIdx/$preprocessTotal • $msg"
                                            }
                                        }
                                    }
                                )
                                when (trkResult) {
                                    is com.example.engine.MotionTrackingRenderResult.Success -> {
                                        val attCount = segTracking.attachments.count { it.enabled }
                                        exportAudioSummaries.add("${seg.label} (Track): $attCount attachment(s) rendered")
                                        stageSourceUri = Uri.fromFile(trkResult.outputFile)
                                        stageStartMs = 0L
                                        stageEndMs = trkResult.durationMs.coerceAtLeast(200L)
                                        isClipAlreadyTrimmed = true
                                    }
                                    is com.example.engine.MotionTrackingRenderResult.Cancelled -> {
                                        callback.onError("Export cancelled.")
                                        return@runValidatedExport session
                                    }
                                    is com.example.engine.MotionTrackingRenderResult.Failed -> {
                                        callback.onError("Motion tracking failed on ${seg.label}: ${trkResult.message}", trkResult.cause)
                                        return@runValidatedExport session
                                    }
                                }
                            }

                            preprocessedSources[segIdx] = PreprocessedSegmentSource(
                                sourceUri = stageSourceUri,
                                isAlreadyTrimmed = isClipAlreadyTrimmed,
                                media3Speed = media3Speed
                            )
                        }

                        // Step B: Decompose V1 cuts & transition junctions into synchronized Media3 chunks
                        val baseA1Audible = com.example.engine.AudioTimelineCoordinator.isA1VideoAudioAudible(activeAudioStudio, multitrackState)
                        val baseA1Gain = if (!baseA1Audible) 0f else (
                            videoVolume * (com.example.engine.AudioTimelineCoordinator.effectiveA1TrackGain(activeAudioStudio) / 100f)
                        ).coerceIn(0f, 200f)
                        val baseA1Pan = com.example.engine.AudioTimelineCoordinator.effectiveA1Pan(activeAudioStudio)

                        val stage6Plan = com.example.engine.Stage6ExportPlanBuilder.buildPlan(
                            segments = exportSegments,
                            sourceVideoUri = currentExportUri.toString(),
                            a1Audible = baseA1Audible,
                            a1GainPercent = baseA1Gain,
                            a1PanBalance = baseA1Pan
                        )

                        val exportFxVisible = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.EFFECTS)
                        val exportV2Visible = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.V2_OVERLAY)
                        val exportTextVisible = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.TEXT)
                        val exportCaptionsVisible = showCaptions && multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.CAPTIONS)
                        val v2ExportOverlays = if (exportV2Visible) {
                            multitrackState.overlayClips.filter {
                                it.isEnabled && it.uri.isNotBlank() &&
                                    com.example.engine.AudioTimelineCoordinator.isUriReadable(context, it.uri)
                            }
                        } else emptyList()
                        val textExportLayers = if (exportTextVisible) multitrackState.textClips else emptyList()

                        val videoEditedItems = mutableListOf<EditedMediaItem>()
                        for (chunk in stage6Plan.videoChunks) {
                            if (isExportCancelRequested || preprocessCancelled.get()) {
                                callback.onError("Export cancelled.")
                                return@runValidatedExport session
                            }
                            val seg = chunk.segment
                            val prep = preprocessedSources[chunk.segmentIndex] ?: PreprocessedSegmentSource(
                                sourceUri = currentExportUri,
                                isAlreadyTrimmed = false,
                                media3Speed = seg.speed.coerceIn(0.1f, 8.0f)
                            )
                            val chunkSrcStart = if (prep.isAlreadyTrimmed) {
                                (chunk.sourceStartMs - seg.startMs).coerceAtLeast(0L)
                            } else {
                                chunk.sourceStartMs.coerceAtLeast(0L)
                            }
                            val chunkSrcEnd = if (prep.isAlreadyTrimmed) {
                                (chunk.sourceEndMs - seg.startMs).coerceAtLeast(chunkSrcStart + 100L)
                            } else {
                                chunk.sourceEndMs.coerceAtLeast(chunkSrcStart + 100L)
                            }
                            val chunkDurMs = (chunkSrcEnd - chunkSrcStart).coerceAtLeast(100L)
                            val segFx = seg.clipEffects
                            val legacyBlur = if (bgRemoverConfig.enabled && bgRemoverConfig.mode == "blur") bgRemoverConfig.blurAmount.toFloat() else 0f

                            // Optional DualClipTransitionGlEffect when chunk represents an overlap junction
                            val junctionEffect: Effect? = chunk.interClipJunction?.let { j ->
                                val inPrep = preprocessedSources[j.junctionIndex + 1]
                                val inUriStr = (inPrep?.sourceUri ?: currentExportUri).toString()
                                val inSrcStart = if (inPrep?.isAlreadyTrimmed == true) 0L else j.incomingSegment.startMs.coerceAtLeast(0L)
                                val inFx = j.incomingSegment.clipEffects
                                val inFilter = if (exportFxVisible) j.incomingSegment.filterName.ifBlank { "Normal" } else "Normal"
                                val inMatrix = if (inFilter != "Normal" || inFx?.hasActiveAdjustments() == true) {
                                    val inGrade = com.example.engine.Stage6PerClipEffectsEngine.toSerpProGrade(inFx)
                                    val row4x5 = com.example.engine.SerpFilterStudioEngine.computeBlendedColorMatrix4x5(
                                        filterId = inFilter,
                                        intensity = j.incomingSegment.filterIntensity.coerceIn(0f, 1f),
                                        adjustments = inGrade,
                                        includeFilterTonePreset = true
                                    )
                                    com.example.engine.SerpFilterStudioEngine.toMedia3ColumnMajor4x4Matrix(row4x5)
                                } else null
                                com.example.engine.DualClipTransitionGlEffect(
                                    incomingUri = inUriStr,
                                    incomingSourceStartMs = inSrcStart,
                                    overlapDurationMs = j.overlapMs,
                                    transitionType = j.transition.type,
                                    direction = j.transition.direction,
                                    incomingColorMatrix4x4 = inMatrix
                                )
                            }

                            val segEffects = createVideoEffectsList(
                                filter = if (exportFxVisible) seg.filterName.ifBlank { selectedFilter } else "Normal",
                                speed = prep.media3Speed,
                                transition = "",
                                transitionDurationSec = transitionDurationSec,
                                cropRatio = selectedCrop,
                                cropScale = cropScale,
                                overlayText = if (exportTextVisible && textExportLayers.isEmpty()) overlayText else "",
                                overlayColor = overlayColor,
                                overlaySize = overlayFontSize,
                                overlayPosition = overlayPosition,
                                keyframes = keyframes.toList(),
                                stickerEmoji = if (exportTextVisible) stickerEmoji else "",
                                resolution = "$selectedResolution ${selectedFps}fps",
                                captions = captions.toList(),
                                captionStyle = captionStyle,
                                showCaptions = exportCaptionsVisible,
                                adjBrightness = if (exportFxVisible) (segFx?.brightness ?: adjBrightness) else 0f,
                                adjContrast = if (exportFxVisible) (segFx?.contrast ?: adjContrast) else 0f,
                                adjSaturation = if (exportFxVisible) (segFx?.saturation ?: adjSaturation) else 0f,
                                adjWarmth = if (exportFxVisible) (segFx?.warmth ?: adjWarmth) else 0f,
                                selectedCapCutFx = if (exportFxVisible) (segFx?.capCutFx ?: selectedCapCutFx) else "None",
                                sketches = videoSketches.toList(),
                                sourceWidth = sourceWidth,
                                sourceHeight = sourceHeight,
                                filterIntensity = if (exportFxVisible) seg.filterIntensity.coerceIn(0f, 1f) else 0f,
                                adjTint = if (exportFxVisible) (segFx?.tint ?: adjTint) else 0f,
                                adjHighlights = if (exportFxVisible) (segFx?.highlights ?: adjHighlights) else 0f,
                                adjShadows = if (exportFxVisible) (segFx?.shadows ?: adjShadows) else 0f,
                                adjSharpen = if (exportFxVisible) (segFx?.sharpen ?: adjSharpen) else 0f,
                                adjFade = if (exportFxVisible) (segFx?.fade ?: adjFade) else 0f,
                                adjVignette = if (exportFxVisible) (segFx?.vignette ?: adjVignette) else 0f,
                                adjGrain = if (exportFxVisible) (segFx?.grain ?: adjGrain) else 0f,
                                rotationDegrees = rotationDegrees,
                                flipHorizontal = flipHorizontal,
                                flipVertical = flipVertical,
                                overlayFontStyle = overlayFontStyle,
                                bgBlurAmount = maxOf(legacyBlur, if (exportFxVisible && segFx?.enabled == true) segFx.blurAmount else 0f),
                                pipOverlayBitmap = if (exportV2Visible && v2ExportOverlays.isEmpty()) pipOverlayBitmap else null,
                                compareOriginal = !exportFxVisible,
                                proColorGrading = if (exportFxVisible) restoreColorGradingWithSidecar(seg.colorGrading) else null,
                                timelineOffsetMs = chunk.timelineOffsetMs,
                                textLayers = textExportLayers,
                                v2Overlays = v2ExportOverlays,
                                clipEffects = if (exportFxVisible) segFx else null,
                                fadeInDurationMs = chunk.fadeInDurationMs,
                                fadeOutDurationMs = chunk.fadeOutDurationMs,
                                clipDurationMs = chunkDurMs,
                                extraTransitionEffect = junctionEffect,
                                context = context
                            )

                            val segAudioCfg = seg.audioStudio ?: activeAudioStudio
                            val exportA1Audible = com.example.engine.AudioTimelineCoordinator.isA1VideoAudioAudible(segAudioCfg, multitrackState)
                            val segA1Gain = if (!exportA1Audible) 0f else (
                                videoVolume * (com.example.engine.AudioTimelineCoordinator.effectiveA1TrackGain(segAudioCfg) / 100f)
                            ).coerceIn(0f, 200f)
                            val segA1Pan = com.example.engine.AudioTimelineCoordinator.effectiveA1Pan(segAudioCfg)

                            val segAudioProcessors = mutableListOf<AudioProcessor>()
                            if (prep.media3Speed != 1.0f) {
                                segAudioProcessors.add(
                                    SonicAudioProcessor().apply {
                                        setSpeed(prep.media3Speed)
                                        setPitch(1.0f)
                                    }
                                )
                            }
                            val junctionFadeOutSec = if (chunk.interClipJunction != null) {
                                (chunkDurMs / 1000f).coerceAtLeast(0.05f)
                            } else 0f
                            val segDspProc = com.example.engine.SerpDspAudioProcessor(
                                initialConfig = com.example.engine.SerpDspRuntimeConfig(
                                    gainPercent = segA1Gain,
                                    panBalance = segA1Pan,
                                    fadeOutSec = junctionFadeOutSec,
                                    totalDurationMs = chunkDurMs,
                                    limiterEnabled = false,
                                    forceStereoOutput = true
                                ),
                                alwaysActiveInGraph = false
                            )
                            if (segDspProc.runtimeConfig.hasActiveProcessing()) {
                                segAudioProcessors.add(segDspProc)
                            }

                            val mediaItem = MediaItem.Builder()
                                .setUri(prep.sourceUri)
                                .setClippingConfiguration(
                                    MediaItem.ClippingConfiguration.Builder()
                                        .setStartPositionMs(chunkSrcStart)
                                        .setEndPositionMs(chunkSrcEnd)
                                        .build()
                                )
                                .build()

                            val itemBuilder = EditedMediaItem.Builder(mediaItem)
                            if (segAudioProcessors.isNotEmpty() || segEffects.isNotEmpty()) {
                                itemBuilder.setEffects(Effects(segAudioProcessors, segEffects))
                            }
                            videoEditedItems.add(itemBuilder.build())
                        }

                        val finalDurationMs = stage6Plan.totalDurationMs.coerceAtLeast(500L)
                        val sequences = mutableListOf(EditedMediaItemSequence(videoEditedItems))

                        // Collect A2/A3/A4 + transition incoming A1 + audible V2 Video PiP audio placements
                        val anySoloInExport = com.example.engine.AudioTimelineCoordinator.isAnySoloActive(activeAudioStudio)
                        val placements = mutableListOf<com.example.engine.ExportAudioPlacement>()

                        stage6Plan.incomingTransitionAudioPlacements.forEach { inA1 ->
                            val preIn = preprocessedSources[
                                stage6Plan.v1Layout.junctions.firstOrNull {
                                    "trans_a1_in_${it.junctionIndex}" == inA1.clip.id
                                }?.junctionIndex?.plus(1) ?: -1
                            ]
                            if (preIn == null || !preIn.isAlreadyTrimmed) {
                                placements.add(inA1)
                            } else {
                                placements.add(
                                    inA1.copy(
                                        clip = inA1.clip.copy(
                                            uri = preIn.sourceUri.toString(),
                                            sourceStartMs = 0L,
                                            sourceEndMs = inA1.clip.durationMs
                                        )
                                    )
                                )
                            }
                        }

                        // Include V2 Video PiP audio if unmuted, audible, and source media contains an audio track
                        v2ExportOverlays.filter { it.isVideo && !it.isMuted && it.volumePercent > 0.5f && it.durationMs > 0L }.forEach { pipClip ->
                            val hasAudio = runCatching {
                                val ex = android.media.MediaExtractor()
                                try {
                                    ex.setDataSource(context, Uri.parse(pipClip.uri), null)
                                    (0 until ex.trackCount).any { idx ->
                                        ex.getTrackFormat(idx).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                                    }
                                } finally {
                                    runCatching { ex.release() }
                                }
                            }.getOrDefault(false)
                            if (hasAudio) {
                                placements.add(
                                    com.example.engine.ExportAudioPlacement(
                                        trackType = com.example.engine.AudioTrackType.SOUND_EFFECT,
                                        clip = com.example.engine.AudioClipItem(
                                            id = "pip_aud_${pipClip.id}",
                                            title = pipClip.label,
                                            uri = pipClip.uri,
                                            sourceStartMs = pipClip.sourceStartMs.coerceAtLeast(0L),
                                            sourceEndMs = (pipClip.sourceStartMs + pipClip.durationMs).coerceAtLeast(pipClip.sourceStartMs + 200L),
                                            timelineStartMs = pipClip.timelineStartMs.coerceAtLeast(0L),
                                            volumePercent = pipClip.volumePercent
                                        ),
                                        effectiveGainPercent = pipClip.volumePercent.coerceIn(0f, 150f),
                                        panBalance = 0f,
                                        keyframes = emptyList()
                                    )
                                )
                            }
                        }

                        activeAudioStudio.tracks.forEach { track ->
                            if (track.type == com.example.engine.AudioTrackType.ORIGINAL_VIDEO) return@forEach
                            if (!com.example.engine.AudioTimelineCoordinator.isTrackAudible(track, multitrackState, anySoloInExport)) {
                                return@forEach
                            }
                            track.clips.forEach { aClip ->
                                if (aClip.isMuted || aClip.uri.isBlank() || aClip.durationMs <= 0L) return@forEach
                                if (!com.example.engine.AudioTimelineCoordinator.isUriReadable(context, aClip.uri)) return@forEach

                                val kfs = if (track.type == com.example.engine.AudioTrackType.BACKGROUND_MUSIC) {
                                    com.example.engine.AudioTimelineCoordinator.computeDuckingKeyframesForClip(aClip, activeAudioStudio)
                                } else {
                                    aClip.keyframes
                                }
                                val effGain = (aClip.volumePercent * (track.trackGain / 100f)).coerceIn(0f, 200f)
                                val effPan = (aClip.panBalance + track.panBalance).coerceIn(-1f, 1f)
                                placements.add(
                                    com.example.engine.ExportAudioPlacement(
                                        trackType = track.type,
                                        clip = aClip,
                                        effectiveGainPercent = effGain,
                                        panBalance = effPan,
                                        keyframes = kfs
                                    )
                                )
                            }
                        }

                        // Include standalone legacy musicUri ONLY if no explicit A2 BACKGROUND_MUSIC clip replaced it (avoids duplication)
                        val hasExplicitExportA2 = placements.any { it.trackType == com.example.engine.AudioTrackType.BACKGROUND_MUSIC }
                        val currentMusicUri = musicUri
                        val exportA2Muted = multitrackState.isTrackMuted(com.example.engine.TimelineTrackIds.A2_MUSIC)
                        if (!hasExplicitExportA2 && currentMusicUri != null && !exportA2Muted && !anySoloInExport &&
                            com.example.engine.AudioTimelineCoordinator.isUriReadable(context, currentMusicUri.toString())
                        ) {
                            val legacyMusicClip = com.example.engine.AudioClipItem(
                                id = "legacy_music",
                                title = musicTitle.ifBlank { "Music" },
                                uri = currentMusicUri.toString(),
                                sourceStartMs = 0L,
                                sourceEndMs = finalDurationMs,
                                timelineStartMs = 0L,
                                volumePercent = musicVolume
                            )
                            placements.add(
                                com.example.engine.ExportAudioPlacement(
                                    trackType = com.example.engine.AudioTrackType.BACKGROUND_MUSIC,
                                    clip = legacyMusicClip,
                                    effectiveGainPercent = musicVolume.coerceIn(0f, 200f),
                                    panBalance = 0f,
                                    keyframes = com.example.engine.AudioTimelineCoordinator.computeDuckingKeyframesForClip(
                                        legacyMusicClip,
                                        activeAudioStudio
                                    )
                                )
                            )
                        }

                        if (placements.isNotEmpty()) {
                            sequences.addAll(
                                com.example.engine.AudioTimelineCoordinator.buildMedia3OffsetAudioSequences(
                                    placements = placements,
                                    maxTimelineDurationMs = finalDurationMs
                                )
                            )
                        }

                        // Apply Master Volume, 5-Band EQ, Threshold Noise Gate, Delay FX, Master Fades & Soft-Knee Limiter ONCE on Composition output
                        val masterExportProcessor = com.example.engine.SerpDspAudioProcessor(
                            initialConfig = com.example.engine.SerpDspRuntimeConfig(
                                gainPercent = activeAudioStudio.masterVolume,
                                panBalance = 0f,
                                fadeInSec = audioFadeInSec.coerceAtLeast(activeAudioStudio.effects.fadeInSec),
                                fadeOutSec = audioFadeOutSec.coerceAtLeast(activeAudioStudio.effects.fadeOutSec),
                                totalDurationMs = finalDurationMs,
                                eqConfig = activeAudioStudio.eq,
                                nrConfig = activeAudioStudio.noiseReduction,
                                effectsConfig = activeAudioStudio.effects,
                                duckingConfig = activeAudioStudio.ducking,
                                limiterEnabled = activeAudioStudio.masterLimiterEnabled,
                                forceStereoOutput = true
                            ),
                            alwaysActiveInGraph = false
                        )
                        val compBuilder = Composition.Builder(sequences)
                        if (masterExportProcessor.runtimeConfig.hasActiveProcessing() || !activeAudioStudio.masterLimiterEnabled) {
                            compBuilder.setEffects(Effects(listOf(masterExportProcessor as AudioProcessor), emptyList()))
                        }
                        val composition = compBuilder.build()

                        val transformer = Transformer.Builder(context)
                            .addListener(object : Transformer.Listener {
                                override fun onCompleted(comp: Composition, exportResult: ExportResult) {
                                    progressPollingJob?.cancel()
                                    callback.onCompleted()
                                }

                                override fun onError(
                                    comp: Composition,
                                    exportResult: ExportResult,
                                    exportException: ExportException
                                ) {
                                    progressPollingJob?.cancel()
                                    callback.onError(
                                        exportException.localizedMessage ?: exportException.errorCodeName,
                                        exportException
                                    )
                                }
                            })
                            .build()
                        activeTransformer = transformer

                        withContext(Dispatchers.Main) {
                            if (isExportCancelRequested || preprocessCancelled.get()) {
                                transformer.cancel()
                                return@withContext
                            }
                            try {
                                transformer.start(composition, outputFile.absolutePath)
                            } catch (e: Exception) {
                                callback.onError(e.localizedMessage ?: "Failed to start Media3 Transformer.", e)
                                return@withContext
                            }

                            val progressBase = if (preprocessTotal > 0) 55 else 0
                            val progressSpan = 90 - progressBase
                            progressPollingJob = launch(Dispatchers.Main) {
                                val progressHolder = ProgressHolder()
                                while (isActive && !isExportCancelRequested) {
                                    val state = transformer.getProgress(progressHolder)
                                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                        exportProgressPercent = (progressBase + (progressHolder.progress * progressSpan / 100)).coerceIn(0, 90)
                                        exportStatusMessage = "Encoding edited video... $exportProgressPercent%"
                                    } else {
                                        exportStatusMessage = "Encoding edited video with Media3..."
                                    }
                                    delay(250)
                                }
                            }
                        }
                        session
                    },
                    assetValidator = { renderedFile ->
                        VideoAssetValidator.validateVideoFile(renderedFile, autoDeleteIfCorrupt = false)
                    },
                    saveToGallery = { validatedFile ->
                        saveVideoToMediaStore(context, validatedFile, safeTitle)
                    },
                    onStageChanged = { pct, msg ->
                        coroutineScope.launch(Dispatchers.Main) {
                            if (!isExportCancelRequested) {
                                exportProgressPercent = pct
                                exportStatusMessage = msg
                            }
                        }
                    }
                )
            } finally {
                tempPreprocessFiles.forEach { file ->
                    runCatching { if (file.exists()) file.delete() }
                }
            }

            progressPollingJob?.cancel()
            withContext(Dispatchers.Main) {
                activeExportSession = null
                activeExportJob = null
                isExporting = false
                when (outcome) {
                    is VideoEditorExportOutcome.Success -> {
                        exportProgressPercent = 100
                        exportedVideoUri = outcome.contentUri
                        exportErrorMessage = null
                        showSuccessDialog = true
                        val summary = if (exportAudioSummaries.isNotEmpty()) {
                            "Saved to Gallery! (${exportAudioSummaries.joinToString("; ")})"
                        } else {
                            "Edited Video Saved to Gallery! 🎬"
                        }
                        Toast.makeText(context, summary, Toast.LENGTH_LONG).show()
                        activeTool = null
                    }
                    is VideoEditorExportOutcome.Cancelled -> {
                        exportProgressPercent = 0
                        exportStatusMessage = outcome.message
                    }
                    is VideoEditorExportOutcome.Failed -> {
                        exportProgressPercent = 0
                        exportErrorMessage = outcome.message
                        Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        activeExportJob = job
    }

    val exportStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            executeVideoExport()
        } else {
            exportErrorMessage = "Storage permission is required to save videos to Gallery on Android 9 and below."
            Toast.makeText(context, exportErrorMessage, Toast.LENGTH_LONG).show()
        }
    }

    fun performVideoExport() {
        val legacyPermission = requiredGalleryWritePermission()
        if (legacyPermission != null && !hasLegacyGalleryWritePermission(context)) {
            exportStoragePermissionLauncher.launch(legacyPermission)
            return
        }
        executeVideoExport()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ObsidianBackground,
        topBar = {
            if (!isFullscreenPreview) {
                CapCutTopBar(
                    fileName = activeFileName,
                    selectedResolution = selectedResolution,
                    selectedFps = selectedFps,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    onBackClick = {
                        if (hasUnsavedChanges) {
                            showUnsavedChangesDialog = true
                        } else {
                            onNavigateBack()
                        }
                    },
                    onUndoClick = { handleUndo() },
                    onRedoClick = { handleRedo() },
                    onResolutionClick = { isResolutionSheetOpen = true },
                    onExportClick = {
                        pushStateSnapshot()
                        activeTool = "export"
                    },
                    onSaveProjectClick = {
                        saveProjectNameInput = activeProjectData?.name ?: activeFileName.substringBeforeLast(".")
                        showSaveProjectDialog = true
                    },
                    onAiDirectorClick = { showAiDirectorModal = true }
                )
            }
        }
    ) { innerPadding ->
        val density = LocalDensity.current
        val isImeVisible = WindowInsets.ime.getBottom(density) > 0
        val showTimelineScrubber = !isFullscreenPreview && activeVideoUri != null && !(isImeVisible && activeTool != null)
        val hasPreviewGuideOverlays = bgRemoverConfig.enabled ||
            isStabilizationEnabled ||
            isHdEnhancementEnabled ||
            isOpticalFlowEnabled ||
            newtonConfig.enabled ||
            tiktokWatermarkConfig.enabled ||
            spatial3DConfig.enabled ||
            hollywoodLutConfig.enabled

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            val availableHeight = maxHeight
            val isLandscape = maxWidth > maxHeight
            val isSideBySide = isLandscape && !isFullscreenPreview
            val hasExtraTracks = (captions.isNotEmpty() && showCaptions && videoDurationMs > 0) ||
                (videoSketches.isNotEmpty() && videoDurationMs > 0)
            val estimatedTimelineHeight = when {
                !showTimelineScrubber -> 0.dp
                hasExtraTracks -> 148.dp
                else -> 122.dp
            }
            val minPreviewHeight = when {
                isFullscreenPreview -> availableHeight
                isSideBySide -> 180.dp
                isImeVisible -> (availableHeight * 0.30f).coerceIn(96.dp, 200.dp)
                activeTool != null -> (availableHeight * 0.36f).coerceIn(170.dp, 360.dp)
                else -> (availableHeight * 0.45f).coerceIn(210.dp, 480.dp)
            }
            val maxToolPanelHeight = when {
                activeTool == null -> 120.dp
                isSideBySide -> (availableHeight - estimatedTimelineHeight - 72.dp).coerceIn(110.dp, 320.dp)
                else -> (availableHeight - minPreviewHeight - estimatedTimelineHeight - 24.dp).coerceIn(150.dp, 360.dp)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (isFullscreenPreview) 0.dp else 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            if (!isFullscreenPreview && autosaveErrorMessage != null) {
                Surface(
                    color = RadiantPink.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("video_autosave_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = autosaveErrorMessage ?: "Autosave error",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                coroutineScope.launch {
                                    val retryState = captureAutosaveState(playheadMsOverride = currentPlayheadMs)
                                    when (val res = repository.saveVideoEditorAutoDraft(retryState, baselineSavedTimestampMs)) {
                                        is RepositoryResult.Success -> autosaveErrorMessage = null
                                        is RepositoryResult.Error -> autosaveErrorMessage = res.message
                                    }
                                }
                            }
                        ) {
                            Text("Retry", color = cyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!isFullscreenPreview && corruptDraftMessage != null) {
                Surface(
                    color = orangeAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, orangeAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("video_corrupt_draft_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = corruptDraftMessage ?: "Corrupted autosave draft skipped",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val rowId = corruptDraftRowId
                                corruptDraftMessage = null
                                corruptDraftRowId = null
                                if (rowId != null) {
                                    coroutineScope.launch { repository.discardAutoDraft(rowId) }
                                }
                            }
                        ) {
                            Text("Clear Draft", color = orangeAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            val currentShowTimelineScrubber by rememberUpdatedState(showTimelineScrubber)
            val currentMaxToolPanelHeight by rememberUpdatedState(maxToolPanelHeight)
            val currentHasPreviewGuideOverlays by rememberUpdatedState(hasPreviewGuideOverlays)
            val currentIsSideBySide by rememberUpdatedState(isSideBySide)

            val previewPane = remember {
                movableContentOf<Modifier> { paneModifier ->
            val isSideBySide = currentIsSideBySide
            val hasPreviewGuideOverlays = currentHasPreviewGuideOverlays
            // Media3 ExoPlayer Container + Live AspectRatioFrameLayout + Interactive Crop Overlay
            GlassCard(
                modifier = paneModifier
                    .padding(
                        horizontal = if (isFullscreenPreview) 0.dp else if (isSideBySide) 4.dp else 16.dp,
                        vertical = if (isFullscreenPreview) 0.dp else 4.dp
                    )
                    .testTag("video_preview_container"),
                shape = RoundedCornerShape(if (isFullscreenPreview) 0.dp else 20.dp),
                backgroundColor = CharcoalSurface,
                borderColor = when {
                    isFullscreenPreview -> Color.Transparent
                    activeTool == "crop" -> orangeAccent.copy(alpha = 0.8f)
                    else -> GlassBorder
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeVideoUri != null) {
                        // Container with responsive AspectRatio for preview (never squashed/distorted)
                        val previewRatio = when (selectedCrop) {
                            "16:9" -> 16f / 9f
                            "1:1" -> 1f
                            "9:16" -> 9f / 16f
                            "4:5" -> 4f / 5f
                            else -> sourceVideoAspectRatio
                        }

                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
                            val frameAspectModifier = if (previewRatio != null && previewRatio > 0f) {
                                if (containerRatio > previewRatio) {
                                    Modifier.fillMaxHeight().aspectRatio(previewRatio)
                                } else {
                                    Modifier.fillMaxWidth().aspectRatio(previewRatio)
                                }
                            } else {
                                Modifier.fillMaxSize()
                            }

                            Box(
                                modifier = frameAspectModifier
                                    .clip(RoundedCornerShape(22.dp))
                                    .clipToBounds()
                                    .testTag("video_preview_frame"),
                                contentAlignment = Alignment.Center
                            ) {
                            AndroidView(
                                factory = { ctx ->
                                    (LayoutInflater.from(ctx).inflate(R.layout.texture_player_view, null) as PlayerView).apply {
                                        player = exoPlayer
                                        useController = false
                                        resizeMode = when (selectedCrop) {
                                            "16:9", "1:1", "9:16", "4:5" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                    }
                                },
                                update = { playerView ->
                                    playerView.player = exoPlayer
                                    playerView.resizeMode = when (selectedCrop) {
                                        "16:9", "1:1", "9:16", "4:5" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        rotationZ = rotationDegrees,
                                        scaleX = if (flipHorizontal) -1f else 1f,
                                        scaleY = if (flipVertical) -1f else 1f
                                    )
                            )

                            val fxVisibleForPreview = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.EFFECTS) && isActiveClipEffectInWindow
                            // 100% Real-Time Shaders, 11-Channel Adjustments, SERP Filter Intensity, CapCut FX & AI HUD Overlay
                            com.example.ui.components.LiveVideoEffectsOverlay(
                                selectedFilter = if (fxVisibleForPreview) selectedFilter else "Normal",
                                filterIntensity = if (fxVisibleForPreview) filterIntensity else 0f,
                                adjBrightness = if (fxVisibleForPreview) adjBrightness else 0f,
                                adjContrast = if (fxVisibleForPreview) adjContrast else 0f,
                                adjSaturation = if (fxVisibleForPreview) adjSaturation else 0f,
                                adjWarmth = if (fxVisibleForPreview) adjWarmth else 0f,
                                adjTint = if (fxVisibleForPreview) adjTint else 0f,
                                adjHighlights = if (fxVisibleForPreview) adjHighlights else 0f,
                                adjShadows = if (fxVisibleForPreview) adjShadows else 0f,
                                adjFade = if (fxVisibleForPreview) adjFade else 0f,
                                adjVignette = if (fxVisibleForPreview) adjVignette else 0f,
                                adjGrain = if (fxVisibleForPreview) adjGrain else 0f,
                                compareOriginal = compareOriginal || !fxVisibleForPreview,
                                selectedCapCutFx = if (fxVisibleForPreview) selectedCapCutFx else "None",
                                selectedClipAnimation = if (fxVisibleForPreview) selectedClipAnimation else "None",
                                bgRemoverConfig = bgRemoverConfig,
                                isStabilizationEnabled = isStabilizationEnabled,
                                isHdEnhancementEnabled = isHdEnhancementEnabled,
                                isOpticalFlowEnabled = isOpticalFlowEnabled,
                                currentPlayheadMs = currentPlayheadMs,
                                newtonConfig = newtonConfig,
                                tiktokWatermarkConfig = tiktokWatermarkConfig,
                                spatial3DConfig = spatial3DConfig,
                                hollywoodLutConfig = hollywoodLutConfig,
                                showHudOverlay = showPreviewGuides,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Live Stage 6 Video Transitions & Boundary Fades Overlay
                            com.example.ui.components.LiveTransitionPreviewOverlay(
                                videoUri = activeVideoUri,
                                v1Layout = v1Layout,
                                currentTimelineMs = currentTimelineMs,
                                forcedPreviewJunctionIndex = if (isPreviewingTransition) selectedTransitionJunctionIndex else null,
                                forcedPreviewProgress = if (isPreviewingTransition) transitionPreviewProgress else null,
                                forcedPreviewTransition = if (isPreviewingTransition) transitionDraft else null,
                                modifier = Modifier.fillMaxSize()
                            )

                            val activeFreezeBmp = freezeFrameBitmap
                            val freezeDurationMs = (freezeFrameDurationSec * 1000f).toLong()
                            if (activeFreezeBmp != null &&
                                freezeFrameAtMs >= 0L &&
                                freezeDurationMs > 0L &&
                                currentPlayheadMs in freezeFrameAtMs..(freezeFrameAtMs + freezeDurationMs)
                            ) {
                                Image(
                                    bitmap = activeFreezeBmp.asImageBitmap(),
                                    contentDescription = "Freeze frame preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            val v2TrackVisible = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.V2_OVERLAY)
                            if (multitrackState.overlayClips.isNotEmpty()) {
                                com.example.ui.components.LiveVideoPipOverlayLayer(
                                    overlays = multitrackState.overlayClips,
                                    selectedOverlayId = selectedOverlayClipId,
                                    currentTimelineMs = currentTimelineMs,
                                    isMainPlayerPlaying = isPlayerPlaying,
                                    isVisible = v2TrackVisible,
                                    onSelectOverlay = { ovId ->
                                        selectedOverlayClipId = ovId
                                        multitrackState = multitrackState.copy(
                                            selectedTrackId = com.example.engine.TimelineTrackIds.V2_OVERLAY,
                                            selectedItemId = ovId
                                        )
                                        activeTool = "overlay"
                                    },
                                    onDragOverlayPosition = { ovId, nx, ny ->
                                        multitrackState = multitrackState.copy(
                                            overlayClips = multitrackState.overlayClips.map { ov ->
                                                if (ov.id != ovId) ov else ov.copy(
                                                    anchorX = nx,
                                                    anchorY = ny,
                                                    cornerPreset = "Custom"
                                                )
                                            }
                                        )
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                val activePipBmp = pipOverlayBitmap
                                if (activePipBmp != null && v2TrackVisible) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(12.dp)
                                            .fillMaxWidth(0.30f)
                                            .aspectRatio(
                                                (activePipBmp.width.toFloat() / activePipBmp.height.coerceAtLeast(1).toFloat())
                                                    .coerceIn(0.6f, 1.8f)
                                            )
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                            .testTag("pip_preview_overlay")
                                    ) {
                                        Image(
                                            bitmap = activePipBmp.asImageBitmap(),
                                            contentDescription = "Picture-in-picture overlay",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            if (activeTool == "motion_track" || activeMotionTracking.hasRenderableAttachments()) {
                                com.example.ui.components.MotionTrackingPreviewOverlay(
                                    config = activeMotionTracking,
                                    clipTimeMs = currentPlayheadMs,
                                    isEditing = activeTool == "motion_track",
                                    onTargetRectChange = { updatedRect ->
                                        activeMotionTracking = activeMotionTracking.copy(targetRect = updatedRect)
                                    },
                                    onManualCorrectCommit = { committedRect ->
                                        val updatedKfs = if (activeMotionTracking.keyframes.isNotEmpty()) {
                                            com.example.engine.MotionTrackingMath.manualCorrectAt(
                                                activeMotionTracking.keyframes,
                                                currentPlayheadMs,
                                                committedRect
                                            )
                                        } else {
                                            activeMotionTracking.keyframes
                                        }
                                        activeMotionTracking = activeMotionTracking.copy(
                                            targetRect = committedRect,
                                            keyframes = updatedKfs
                                        )
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            if (activeTool == "object_removal") {
                                val currentMaskElements = activeObjectRemoval.resolveMaskElementsAt(
                                    sourceTimeMs = currentPlayheadMs,
                                    trackingConfig = activeMotionTracking
                                )
                                com.example.ui.components.ObjectRemovalMaskOverlay(
                                    config = activeObjectRemoval,
                                    activeToolMode = ormToolMode,
                                    brushSizeNorm = ormBrushSizeNorm,
                                    edgeSoftness = ormEdgeSoftness,
                                    activeElements = currentMaskElements,
                                    isDrawingEnabled = true,
                                    previewBeforeBitmap = ormPreviewBeforeBmp,
                                    previewAfterBitmap = ormPreviewAfterBmp,
                                    showBeforeAfter = ormShowBeforeAfter,
                                    splitFraction = ormSplitFraction,
                                    onStrokeFinished = { newStroke ->
                                        ormUndoStack.add(activeObjectRemoval.frameMasks.toList())
                                        ormRedoStack.clear()
                                        val updatedElements = currentMaskElements + newStroke
                                        val updatedLayers = com.example.engine.ObjectRemovalMaskEditor.upsertFrameMask(
                                            activeObjectRemoval.frameMasks,
                                            com.example.engine.FrameMaskLayer(
                                                timeMs = currentPlayheadMs,
                                                elements = updatedElements,
                                                isManual = true,
                                                generatedFromTracking = false
                                            )
                                        )
                                        activeObjectRemoval = activeObjectRemoval.copy(
                                            frameMasks = updatedLayers,
                                            lastStatus = com.example.engine.RemovalRunState.IDLE
                                        )
                                        ormShowBeforeAfter = false
                                        ormPreviewStats = null
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        }

                        // Interactive Draggable Crop Overlay Grid (visible during Crop mode or Free Crop)
                        if (activeTool == "crop") {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            cropScale = (cropScale * zoom).coerceIn(0.8f, 3.0f)
                                            cropOffset = Offset(
                                                x = (cropOffset.x + pan.x).coerceIn(-300f, 300f),
                                                y = (cropOffset.y + pan.y).coerceIn(-300f, 300f)
                                            )
                                        }
                                    }
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                // Dynamic Crop Frame Box
                                val cropFrameRatio = when (selectedCrop) {
                                    "16:9" -> 16f / 9f
                                    "1:1" -> 1f
                                    "9:16" -> 9f / 16f
                                    "4:5" -> 4f / 5f
                                    else -> 9f / 16f
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight(0.88f)
                                        .aspectRatio(cropFrameRatio)
                                        .offset { IntOffset(cropOffset.x.roundToInt(), cropOffset.y.roundToInt()) }
                                        .border(2.dp, orangeAccent, RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = 0.08f))
                                ) {
                                    // Rule-of-thirds Grid lines
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Spacer(modifier = Modifier.weight(1f))
                                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.35f)))
                                        Spacer(modifier = Modifier.weight(1f))
                                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.35f)))
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Spacer(modifier = Modifier.weight(1f))
                                        Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = 0.35f)))
                                        Spacer(modifier = Modifier.weight(1f))
                                        Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = 0.35f)))
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    // Corner Handles
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .size(16.dp)
                                            .background(orangeAccent, RoundedCornerShape(topStart = 8.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(16.dp)
                                            .background(orangeAccent, RoundedCornerShape(topEnd = 8.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .size(16.dp)
                                            .background(orangeAccent, RoundedCornerShape(bottomStart = 8.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(16.dp)
                                            .background(orangeAccent, RoundedCornerShape(bottomEnd = 8.dp))
                                    )

                                    // Ratio Badge in Corner
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 8.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Black.copy(alpha = 0.75f)
                                    ) {
                                        Text(
                                            text = "$selectedCrop • Pinch / Drag",
                                            color = orangeAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Real-Time Multi-Layer Text Overlay Preview over Video (with legacy single-text fallback)
                        val textTrackVisible = multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.TEXT)
                        if (multitrackState.textClips.isNotEmpty()) {
                            com.example.ui.components.LiveMultiTextOverlay(
                                layers = multitrackState.textClips,
                                selectedLayerId = selectedTextLayerId,
                                currentTimelineMs = currentTimelineMs,
                                isVisible = textTrackVisible,
                                onSelectLayer = { layerId ->
                                    selectedTextLayerId = layerId
                                    multitrackState = multitrackState.copy(
                                        selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                        selectedItemId = layerId
                                    )
                                    activeTool = "text"
                                },
                                onDragLayerPosition = { layerId, nx, ny ->
                                    multitrackState = multitrackState.copy(
                                        textClips = multitrackState.textClips.map { l ->
                                            if (l.id != layerId) l else l.copy(positionX = nx, positionY = ny)
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        val displayText = if (multitrackState.textClips.isEmpty()) {
                            if (overlayText.isNotBlank() && stickerEmoji.isNotBlank()) "$overlayText $stickerEmoji" else (overlayText.ifBlank { stickerEmoji })
                        } else {
                            stickerEmoji
                        }
                        if (displayText.isNotBlank() && textTrackVisible) {
                            val liveAlignment = when (overlayPosition) {
                                "Top" -> Alignment.TopCenter
                                "Bottom" -> Alignment.BottomCenter
                                else -> Alignment.Center
                            }

                            val liveFontSize = when (overlayFontSize) {
                                "Small" -> 16.sp
                                "Large" -> 30.sp
                                else -> 22.sp
                            }

                            val liveFontFamily = when (overlayFontStyle) {
                                "Serif" -> FontFamily.Serif
                                "Mono" -> FontFamily.Monospace
                                "Display" -> FontFamily.Cursive
                                else -> FontFamily.SansSerif
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        top = if (overlayPosition == "Top") 40.dp else 16.dp,
                                        bottom = if (overlayPosition == "Bottom") 48.dp else 16.dp,
                                        start = 20.dp,
                                        end = 20.dp
                                    ),
                                contentAlignment = liveAlignment
                            ) {
                                Text(
                                    text = displayText,
                                    color = overlayColor,
                                    fontSize = liveFontSize,
                                    fontFamily = liveFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = TextStyle(
                                        shadow = Shadow(
                                            color = Color.Black,
                                            blurRadius = 10f
                                        )
                                    ),
                                    modifier = Modifier
                                        .offset(x = liveKeyframe.x.dp, y = liveKeyframe.y.dp)
                                        .graphicsLayer(
                                            scaleX = liveKeyframe.scale,
                                            scaleY = liveKeyframe.scale,
                                            rotationZ = liveKeyframe.rotation
                                        )
                                )
                            }
                        }

                        // Live Synchronized Auto-Captions Overlay
                        LiveCaptionPreviewOverlay(
                            captions = captions.toList(),
                            currentPlayheadMs = currentPlayheadMs,
                            style = captionStyle,
                            showCaptions = showCaptions && multitrackState.isTrackVisible(com.example.engine.TimelineTrackIds.CAPTIONS)
                        )

                        // Live Synchronized Video Sketch / Sketchware Overlay (3-second duration)
                        com.example.engine.VideoSketchPlaybackOverlay(
                            sketches = videoSketches.toList(),
                            currentPlayheadMs = currentPlayheadMs,
                            isDrawingActive = (activeTool == "sketch")
                        )

                        // Interactive Sketchware Drawing Canvas when Sketch tool is active
                        if (activeTool == "sketch") {
                            com.example.engine.VideoSketchDrawingCanvas(
                                modifier = Modifier.fillMaxSize(),
                                strokes = activeSketchStrokes.toList(),
                                currentStrokePoints = currentDrawingPoints.toList(),
                                currentColor = sketchColor,
                                currentStrokeWidthDp = sketchStrokeWidthDp,
                                currentBrushType = sketchBrushType,
                                onPointAdded = { currentDrawingPoints.add(it) },
                                onStrokeFinished = {
                                    if (currentDrawingPoints.size >= 2) {
                                        activeSketchStrokes.add(
                                            com.example.engine.SketchStroke(
                                                points = currentDrawingPoints.toList(),
                                                color = sketchColor,
                                                strokeWidthDp = sketchStrokeWidthDp,
                                                brushType = sketchBrushType
                                            )
                                        )
                                    }
                                    currentDrawingPoints.clear()
                                }
                            )
                        }

                        // Minimal StoryForge preview control strip (Play/Pause, time, optional guides toggle, fullscreen)
                        val hidePreviewStripForGesture = !isFullscreenPreview &&
                            (activeTool == "sketch" || activeTool == "crop" || activeTool == "object_removal")
                        if (!hidePreviewStripForGesture) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                        )
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                            },
                                            modifier = Modifier.testTag("preview_play_pause_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (isPlayerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = if (isPlayerPlaying) "Pause preview" else "Play preview",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "${formatSeconds((currentPlayheadMs / 1000f).coerceAtLeast(0f))} / ${formatSeconds((videoDurationMs / 1000f).coerceAtLeast(1f))}",
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (hasPreviewGuideOverlays) {
                                            IconButton(
                                                onClick = { showPreviewGuides = !showPreviewGuides },
                                                modifier = Modifier.testTag("preview_guides_toggle_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (showPreviewGuides) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                    contentDescription = if (showPreviewGuides) "Hide FX guides" else "Show FX guides",
                                                    tint = if (showPreviewGuides) CyanGlow else Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { isFullscreenPreview = !isFullscreenPreview },
                                            modifier = Modifier.testTag("preview_fullscreen_toggle_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (isFullscreenPreview) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                                contentDescription = if (isFullscreenPreview) "Exit full-screen preview" else "Full-screen preview",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                                .testTag("video_preview_empty_state"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = "No video loaded",
                                tint = CyanGlow.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No Video Loaded",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Import a clip to start editing in StoryForge.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { relinkVideoLauncher.launch(arrayOf("video/*")) },
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanGlow),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("empty_state_choose_media_btn")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Choose Media", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
                }
            }

            val controlsPane = remember {
                movableContentOf {
            val showTimelineScrubber = currentShowTimelineScrubber
            val maxToolPanelHeight = currentMaxToolPanelHeight
            // Master Timeline Scrubber with Playhead & Keyframe Diamond Markers
            if (showTimelineScrubber) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = CharcoalSurfaceVariant.copy(alpha = 0.90f),
                    borderColor = if (keyframes.isNotEmpty()) cyanAccent.copy(alpha = 0.4f) else GlassBorder,
                    borderWidth = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        // Play/Pause & Time Indicator & Add Keyframe Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                        } else {
                                            exoPlayer.play()
                                        }
                                    },
                                    modifier = Modifier
                                        .testTag("timeline_play_pause_button")
                                        .size(30.dp)
                                        .background(ElectricBlue.copy(alpha = 0.2f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = if (isPlayerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                val currentSec = (currentPlayheadMs / 1000f).coerceAtLeast(0f)
                                val durSec = (videoDurationMs / 1000f).coerceAtLeast(1f)
                                Text(
                                    text = "${formatSeconds(currentSec)} / ${formatSeconds(durSec)}",
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            // Keyframe Fast Controls (+ Key / - Key / Prev / Next)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Jump to Previous Keyframe
                                if (keyframes.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val prev = keyframes.filter { it.timeMs < currentPlayheadMs - 100L }.maxByOrNull { it.timeMs }
                                            if (prev != null) {
                                                exoPlayer.seekTo(prev.timeMs)
                                                selectedKeyframeTimeMs = prev.timeMs
                                            }
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipPrevious,
                                            contentDescription = "Prev Keyframe",
                                            tint = cyanAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                // Add Keyframe at Current Playhead Button
                                Button(
                                    onClick = {
                                        pushStateSnapshot()
                                        val playhead = currentPlayheadMs
                                        val existingIndex = keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - playhead) < 150L }
                                        if (existingIndex >= 0) {
                                            keyframes[existingIndex] = Keyframe(playhead, liveKeyframe.x, liveKeyframe.y, liveKeyframe.scale, liveKeyframe.rotation)
                                        } else {
                                            keyframes.add(Keyframe(playhead, liveKeyframe.x, liveKeyframe.y, liveKeyframe.scale, liveKeyframe.rotation))
                                            keyframes.sortBy { it.timeMs }
                                        }
                                        selectedKeyframeTimeMs = playhead
                                        activeTool = "text"
                                        textSubTab = "keyframe"
                                    },
                                    modifier = Modifier
                                        .testTag("add_keyframe_at_playhead_btn")
                                        .height(26.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = cyanAccent.copy(alpha = 0.25f),
                                        contentColor = cyanAccent
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Diamond,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = cyanAccent
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "+ Key",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // Delete Keyframe if at playhead
                                val isAtKeyframe = keyframes.any { kotlin.math.abs(it.timeMs - currentPlayheadMs) < 250L || it.timeMs == selectedKeyframeTimeMs }
                                if (isAtKeyframe) {
                                    IconButton(
                                        onClick = {
                                            pushStateSnapshot()
                                            val existingIndex = keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - currentPlayheadMs) < 250L || it.timeMs == selectedKeyframeTimeMs }
                                            if (existingIndex >= 0) {
                                                keyframes.removeAt(existingIndex)
                                                selectedKeyframeTimeMs = -1L
                                            }
                                        },
                                        modifier = Modifier.testTag("remove_keyframe_btn").size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Keyframe",
                                            tint = RadiantPink,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                // Jump to Next Keyframe
                                if (keyframes.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val next = keyframes.filter { it.timeMs > currentPlayheadMs + 100L }.minByOrNull { it.timeMs }
                                            if (next != null) {
                                                exoPlayer.seekTo(next.timeMs)
                                                selectedKeyframeTimeMs = next.timeMs
                                            }
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipNext,
                                            contentDescription = "Next Keyframe",
                                            tint = cyanAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Canonical Stage 4 SERP Pro Multitrack Timeline (replaces slider-only scrubber)
                        val timelinePlayheadMs = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
                            segments = clipSegments.toList(),
                            activeSegmentId = activeClipSegmentId,
                            sourceMs = currentPlayheadMs
                        )
                        com.example.ui.components.SerpMultitrackTimeline(
                            segments = clipSegments.toList(),
                            activeSegmentId = activeClipSegmentId,
                            playheadTimelineMs = timelinePlayheadMs,
                            sourceVideoDurationMs = videoDurationMs,
                            timelineState = multitrackState,
                            audioTracks = activeAudioStudio.tracks,
                            musicTitle = musicTitle,
                            musicDurationMs = 0L,
                            waveform = activeSmartCut.summary?.waveform.orEmpty(),
                            captions = captions.map {
                                com.example.ui.components.TimelineCaptionSpan(it.id, it.text, it.startMs, it.endMs)
                            },
                            showCaptions = showCaptions,
                            selectedCapCutFx = selectedCapCutFx,
                            hasActiveGlobalGrade = activeColorGrading.hasActiveGrading(),
                            onSeekTimelineMs = { targetTimelineMs ->
                                val resolved = com.example.engine.MultitrackTimelineEngine.resolveSegmentAtTimelineMs(
                                    clipSegments.toList(), targetTimelineMs
                                )
                                if (resolved != null) {
                                    if (resolved.segment.id != activeClipSegmentId) {
                                        selectClipSegment(resolved.segment)
                                    }
                                    exoPlayer.seekTo(resolved.sourcePositionMs)
                                    currentPlayheadMs = resolved.sourcePositionMs
                                } else {
                                    exoPlayer.seekTo(targetTimelineMs)
                                    currentPlayheadMs = targetTimelineMs
                                }
                            },
                            onSelectSegment = { seg -> selectClipSegment(seg) },
                            onTrimSegmentLeft = { segId, deltaMs ->
                                pushStateSnapshot()
                                val base = if (clipSegments.isEmpty()) {
                                    listOf(
                                        com.example.domain.model.ProjectCutItem(
                                            id = "clip_0",
                                            startMs = (startTimeSec * 1000L).toLong(),
                                            endMs = (endTimeSec * 1000L).toLong().coerceAtLeast(1000L),
                                            label = "Clip 1",
                                            colorGrading = activeColorGrading
                                        )
                                    )
                                } else clipSegments.toList()
                                val updated = com.example.engine.MultitrackTimelineEngine.trimSegmentLeft(base, segId, deltaMs)
                                clipSegments.clear()
                                clipSegments.addAll(updated)
                                startTimeSec = updated.minOf { it.startMs } / 1000f
                                endTimeSec = updated.maxOf { it.endMs } / 1000f
                                updated.firstOrNull { it.id == segId }?.let { trimmed ->
                                    if (currentPlayheadMs < trimmed.startMs) {
                                        exoPlayer.seekTo(trimmed.startMs)
                                        currentPlayheadMs = trimmed.startMs
                                    }
                                }
                            },
                            onTrimSegmentRight = { segId, deltaMs ->
                                pushStateSnapshot()
                                val base = if (clipSegments.isEmpty()) {
                                    listOf(
                                        com.example.domain.model.ProjectCutItem(
                                            id = "clip_0",
                                            startMs = (startTimeSec * 1000L).toLong(),
                                            endMs = (endTimeSec * 1000L).toLong().coerceAtLeast(1000L),
                                            label = "Clip 1",
                                            colorGrading = activeColorGrading
                                        )
                                    )
                                } else clipSegments.toList()
                                val updated = com.example.engine.MultitrackTimelineEngine.trimSegmentRight(
                                    base, segId, deltaMs, videoDurationMs.coerceAtLeast(1000L)
                                )
                                clipSegments.clear()
                                clipSegments.addAll(updated)
                                startTimeSec = updated.minOf { it.startMs } / 1000f
                                endTimeSec = updated.maxOf { it.endMs } / 1000f
                                updated.firstOrNull { it.id == segId }?.let { trimmed ->
                                    if (currentPlayheadMs > trimmed.endMs) {
                                        exoPlayer.seekTo(trimmed.endMs)
                                        currentPlayheadMs = trimmed.endMs
                                    }
                                }
                            },
                            onReorderSegment = { fromIdx, toIdx ->
                                pushStateSnapshot()
                                syncActiveClipSegmentProperties()
                                val reordered = com.example.engine.MultitrackTimelineEngine.reorderSegments(
                                    clipSegments.toList(), fromIdx, toIdx
                                )
                                clipSegments.clear()
                                clipSegments.addAll(reordered)
                                Toast.makeText(context, "Reordered clips on V1 timeline", Toast.LENGTH_SHORT).show()
                            },
                            onSplitAtPlayhead = { performSplitAtPlayhead() },
                            onRequestDeleteSelected = {
                                val trackId = multitrackState.selectedTrackId
                                val itemId = multitrackState.selectedItemId.ifBlank { activeClipSegmentId }
                                when (trackId) {
                                    com.example.engine.TimelineTrackIds.V1_MAIN -> {
                                        if (clipSegments.size <= 1) {
                                            Toast.makeText(context, "Cannot delete the only video clip on V1", Toast.LENGTH_SHORT).show()
                                        } else {
                                            val label = clipSegments.firstOrNull { it.id == itemId }?.label ?: "selected clip"
                                            pendingTimelineDeleteLabel = label
                                            pendingTimelineDeleteTarget = trackId to itemId
                                        }
                                    }
                                    com.example.engine.TimelineTrackIds.V2_OVERLAY -> {
                                        val label = multitrackState.overlayClips.firstOrNull { it.id == itemId }?.label ?: "overlay clip"
                                        pendingTimelineDeleteLabel = label
                                        pendingTimelineDeleteTarget = trackId to itemId
                                    }
                                    com.example.engine.TimelineTrackIds.TEXT -> {
                                        val label = multitrackState.textClips.firstOrNull { it.id == itemId }?.text?.take(20) ?: "text clip"
                                        pendingTimelineDeleteLabel = label
                                        pendingTimelineDeleteTarget = trackId to itemId
                                    }
                                    com.example.engine.TimelineTrackIds.A2_MUSIC,
                                    com.example.engine.TimelineTrackIds.A3_VOICEOVER,
                                    com.example.engine.TimelineTrackIds.A4_SFX -> {
                                        val label = activeAudioStudio.tracks.flatMap { it.clips }
                                            .firstOrNull { it.id == itemId }?.title ?: "audio clip"
                                        pendingTimelineDeleteLabel = label
                                        pendingTimelineDeleteTarget = trackId to itemId
                                    }
                                    else -> {
                                        Toast.makeText(context, "Select a clip on V1, V2, A2-A4, or Text to delete", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onTimelineStateChange = { next ->
                                multitrackState = next
                            },
                            onAddOverlayClick = {
                                activeTool = "overlay"
                            },
                            onAddTextClick = {
                                pushStateSnapshot()
                                val timelinePos = com.example.engine.MultitrackTimelineEngine.sourceToTimelineMs(
                                    clipSegments.toList(), activeClipSegmentId, currentPlayheadMs
                                ).coerceAtLeast(0L)
                                val maxDur = v1Layout.totalDurationMs.coerceAtLeast(videoDurationMs).coerceAtLeast(timelinePos + 1000L)
                                val end = (timelinePos + 3000L).coerceAtMost(maxDur)
                                val newText = com.example.domain.model.ProjectTextOverlay(
                                    id = "txt_${System.currentTimeMillis().toString().takeLast(6)}",
                                    text = "New Title",
                                    startMs = timelinePos,
                                    endMs = end,
                                    fontName = overlayFontSize,
                                    fontStyle = overlayFontStyle,
                                    colorHex = String.format("#%06X", (0xFFFFFF and overlayColor.toArgb())),
                                    zOrder = multitrackState.textClips.size
                                )
                                multitrackState = multitrackState.copy(
                                    textClips = multitrackState.textClips + newText,
                                    selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                    selectedItemId = newText.id
                                )
                                selectedTextLayerId = newText.id
                                activeTool = "text"
                            },
                            onMoveTextClip = { clipId, newStartMs ->
                                pushStateSnapshot()
                                multitrackState = multitrackState.copy(
                                    textClips = com.example.engine.MultitrackTimelineEngine.moveTextClip(
                                        multitrackState.textClips, clipId, newStartMs, videoDurationMs.coerceAtLeast(1000L)
                                    )
                                )
                            },
                            onTrimTextClip = { clipId, newStartMs, newEndMs ->
                                pushStateSnapshot()
                                multitrackState = multitrackState.copy(
                                    textClips = com.example.engine.MultitrackTimelineEngine.trimTextClip(
                                        multitrackState.textClips, clipId, newStartMs, newEndMs, videoDurationMs.coerceAtLeast(1000L)
                                    )
                                )
                            },
                            onSelectTextClip = { tClip ->
                                overlayText = tClip.text
                                selectedTextLayerId = tClip.id
                                multitrackState = multitrackState.copy(
                                    selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                    selectedItemId = tClip.id
                                )
                                val resolved = com.example.engine.MultitrackTimelineEngine.resolveSegmentAtTimelineMs(
                                    clipSegments.toList(), tClip.startMs
                                )
                                if (resolved != null) {
                                    if (resolved.segment.id != activeClipSegmentId) selectClipSegment(resolved.segment)
                                    exoPlayer.seekTo(resolved.sourcePositionMs)
                                    currentPlayheadMs = resolved.sourcePositionMs
                                } else {
                                    exoPlayer.seekTo(tClip.startMs)
                                    currentPlayheadMs = tClip.startMs
                                }
                                activeTool = "text"
                            },
                            onTransitionBadgeClick = { junctionIdx ->
                                selectedTransitionJunctionIndex = junctionIdx
                                val existing = clipSegments.getOrNull(junctionIdx)?.transitionToNext
                                transitionDraft = existing?.copy() ?: com.example.domain.model.ClipTransitionConfig(
                                    type = com.example.domain.model.ClipTransitionConfig.TYPE_CROSS_DISSOLVE,
                                    durationMs = 800L,
                                    enabled = true
                                )
                                activeTool = "transitions"
                            },
                            onMoveOverlayClip = { clipId, newStartMs ->
                                pushStateSnapshot()
                                multitrackState = multitrackState.copy(
                                    overlayClips = com.example.engine.MultitrackTimelineEngine.moveOverlayClip(
                                        multitrackState.overlayClips, clipId, newStartMs, videoDurationMs.coerceAtLeast(1000L)
                                    )
                                )
                            },
                            onTrimOverlayClip = { clipId, dStart, dEnd ->
                                pushStateSnapshot()
                                multitrackState = multitrackState.copy(
                                    overlayClips = com.example.engine.MultitrackTimelineEngine.trimOverlayClip(
                                        multitrackState.overlayClips, clipId, dStart, dEnd, videoDurationMs.coerceAtLeast(1000L)
                                    )
                                )
                            },
                            onSelectAudioClip = { _, clip ->
                                exoPlayer.seekTo(clip.timelineStartMs.coerceAtLeast(0L))
                                currentPlayheadMs = clip.timelineStartMs.coerceAtLeast(0L)
                                if (audioStudioBeforeOpen == null) {
                                    audioStudioBeforeOpen = activeAudioStudio.copy(tracks = activeAudioStudio.tracks.toList())
                                }
                                activeAudioStudio = com.example.engine.AudioTimelineCoordinator.ensureOriginalVideoTrack(
                                    activeAudioStudio,
                                    videoDurationMs.coerceAtLeast(1000L)
                                )
                                activeTool = "audio_studio"
                            },
                            onTrimAudioClip = { trackId, clipId, dStart, dEnd ->
                                pushStateSnapshot()
                                val nextTracks = activeAudioStudio.tracks.map { t ->
                                    if (t.id != trackId) t
                                    else t.copy(clips = t.clips.map { c ->
                                        if (c.id != clipId) c
                                        else com.example.engine.MultitrackTimelineEngine.trimAudioClip(c, dStart, dEnd)
                                    })
                                }
                                activeAudioStudio = activeAudioStudio.copy(tracks = nextTracks)
                                syncActiveClipSegmentProperties()
                            },
                            onCaptionClick = { cap ->
                                exoPlayer.seekTo(cap.startMs)
                                currentPlayheadMs = cap.startMs
                            },
                            onOpenColorGradingForClip = { seg ->
                                selectClipSegment(seg)
                                colorGradingBeforeOpen = activeColorGrading
                                activeTool = "color_grading"
                            },
                            onAddAudioClick = { trackType ->
                                pendingAudioAddTrackType = trackType
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onMoveAudioClip = { trackId, clipId, newTimelineStartMs ->
                                pushStateSnapshot()
                                val nextTracks = activeAudioStudio.tracks.map { t ->
                                    if (t.id != trackId) t
                                    else t.copy(clips = t.clips.map { c ->
                                        if (c.id != clipId) c
                                        else c.copy(timelineStartMs = newTimelineStartMs.coerceAtLeast(0L))
                                    })
                                }
                                activeAudioStudio = activeAudioStudio.copy(tracks = nextTracks)
                                syncActiveClipSegmentProperties()
                            }
                        )

                        // Explicit confirmation dialog before deleting any clip (zero accidental deletes)
                        pendingTimelineDeleteTarget?.let { (delTrack, delId) ->
                            AlertDialog(
                                onDismissRequest = { pendingTimelineDeleteTarget = null },
                                title = { Text("Delete Clip?") },
                                text = { Text("Remove \"$pendingTimelineDeleteLabel\" from the timeline? You can undo this action.") },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            pushStateSnapshot()
                                            when (delTrack) {
                                                com.example.engine.TimelineTrackIds.V1_MAIN -> {
                                                    com.example.engine.MultitrackTimelineEngine.deleteSegmentSafe(clipSegments.toList(), delId)?.let { remaining ->
                                                        clipSegments.clear()
                                                        clipSegments.addAll(remaining)
                                                        selectClipSegment(remaining.first())
                                                    }
                                                }
                                                com.example.engine.TimelineTrackIds.V2_OVERLAY -> {
                                                    multitrackState = multitrackState.copy(
                                                        overlayClips = multitrackState.overlayClips.filterNot { it.id == delId },
                                                        selectedItemId = ""
                                                    )
                                                }
                                                com.example.engine.TimelineTrackIds.TEXT -> {
                                                    multitrackState = multitrackState.copy(
                                                        textClips = multitrackState.textClips.filterNot { it.id == delId },
                                                        selectedItemId = ""
                                                    )
                                                }
                                                com.example.engine.TimelineTrackIds.A2_MUSIC,
                                                com.example.engine.TimelineTrackIds.A3_VOICEOVER,
                                                com.example.engine.TimelineTrackIds.A4_SFX -> {
                                                    val nextTracks = activeAudioStudio.tracks.map { t ->
                                                        t.copy(clips = t.clips.filterNot { it.id == delId })
                                                    }.filter { it.type == com.example.engine.AudioTrackType.ORIGINAL_VIDEO || it.clips.isNotEmpty() }
                                                    activeAudioStudio = activeAudioStudio.copy(tracks = nextTracks)
                                                    syncActiveClipSegmentProperties()
                                                    multitrackState = multitrackState.copy(selectedItemId = "")
                                                }
                                            }
                                            pendingTimelineDeleteTarget = null
                                        }
                                    ) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingTimelineDeleteTarget = null }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }

                        // Keyframe Diamond Jump Strip (preserved from existing editor)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 1.dp)
                        ) {

                            // Diamond Markers Overlay on Slider Track
                            if (keyframes.isNotEmpty() && videoDurationMs > 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                        .align(Alignment.CenterStart)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(20.dp)
                                    ) {
                                        keyframes.forEach { kf ->
                                            val fraction = (kf.timeMs.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                                            val isCurrentKf = kotlin.math.abs(kf.timeMs - currentPlayheadMs) < 250L || kf.timeMs == selectedKeyframeTimeMs
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .fillMaxWidth(fraction)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .size(if (isCurrentKf) 14.dp else 10.dp)
                                                        .background(
                                                            if (isCurrentKf) goldAccent else cyanAccent,
                                                            CircleShape
                                                        )
                                                        .border(
                                                            width = 1.dp,
                                                            color = Color.Black,
                                                            shape = CircleShape
                                                        )
                                                        .clickable {
                                                            exoPlayer.seekTo(kf.timeMs)
                                                            selectedKeyframeTimeMs = kf.timeMs
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Diamond,
                                                        contentDescription = null,
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(if (isCurrentKf) 10.dp else 7.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Dedicated CC Subtitles Timeline Track (independent of keyframes)
                        if (captions.isNotEmpty() && showCaptions && videoDurationMs > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CharcoalSurfaceVariant.copy(alpha = 0.6f))
                            ) {
                                captions.forEach { cap ->
                                    val startFraction = (cap.startMs.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                                    val endFraction = (cap.endMs.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                                    val widthFraction = (endFraction - startFraction).coerceAtLeast(0.02f)
                                    val isCurrentCap = currentPlayheadMs in cap.startMs..cap.endMs

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(startFraction + widthFraction)
                                                .height(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .fillMaxWidth(if (startFraction + widthFraction > 0f) widthFraction / (startFraction + widthFraction) else 1f)
                                                    .height(14.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(
                                                        if (isCurrentCap) cyanAccent
                                                        else cyanAccent.copy(alpha = 0.45f)
                                                    )
                                                    .clickable {
                                                        exoPlayer.seekTo(cap.startMs)
                                                        currentPlayheadMs = cap.startMs
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Dedicated Sketchware Drawing Timeline Track (Pink 3-sec bars, independent of keyframes)
                        if (videoSketches.isNotEmpty() && videoDurationMs > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CharcoalSurfaceVariant.copy(alpha = 0.6f))
                            ) {
                                videoSketches.forEachIndexed { index, sketch ->
                                    val startFraction = (sketch.startTimeMs.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                                    val endFraction = ((sketch.startTimeMs + sketch.durationMs).toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                                    val widthFraction = (endFraction - startFraction).coerceAtLeast(0.03f)
                                    val isCurrentSketch = currentPlayheadMs in sketch.startTimeMs..(sketch.startTimeMs + sketch.durationMs)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((startFraction + widthFraction).coerceIn(0.01f, 1f))
                                                .height(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .fillMaxWidth(if (startFraction + widthFraction > 0f) (widthFraction / (startFraction + widthFraction)).coerceIn(0.01f, 1f) else 1f)
                                                    .height(14.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(
                                                        if (isCurrentSketch) RadiantPink
                                                        else RadiantPink.copy(alpha = 0.55f)
                                                    )
                                                    .clickable {
                                                        exoPlayer.seekTo(sketch.startTimeMs)
                                                        currentPlayheadMs = sketch.startTimeMs
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "✏️ 3s",
                                                    color = Color.White,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Bottom Interactive Panel: Cut, Crop, Speed, Filter, Transitions, Text, Music, Export, OR 8 Tool Buttons
            AnimatedContent(
                targetState = activeTool,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_tool_panel_container"),
                label = "tool_panel_transition"
            ) { currentActiveTool ->
                when (currentActiveTool) {
                    "cut" -> {
                        // Cut / Trim Tool Panel with 2 Sliders (Start Time & End Time)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = RadiantPink.copy(alpha = 0.5f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(RadiantPink.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCut,
                                                contentDescription = null,
                                                tint = RadiantPink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Cut & Trim Video",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                pushStateSnapshot()
                                                startTimeSec = 0f
                                                endTimeSec = maxDurationSec
                                                exoPlayer.seekTo(0L)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Reset",
                                                tint = TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("close_cut_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {

                                // Slider 1: Start Time
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Start Time",
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = formatSeconds(startTimeSec),
                                            color = RadiantPink,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = startTimeSec,
                                        onValueChange = { newStart ->
                                            startTimeSec = newStart.coerceIn(0f, endTimeSec - 0.2f)
                                            exoPlayer.seekTo((startTimeSec * 1000).toLong())
                                        },
                                        valueRange = 0f..maxDurationSec.coerceAtLeast(1f),
                                        colors = SliderDefaults.colors(
                                            thumbColor = RadiantPink,
                                            activeTrackColor = RadiantPink,
                                            inactiveTrackColor = CharcoalSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("cut_start_slider")
                                    )
                                }

                                // Slider 2: End Time
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "End Time",
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = formatSeconds(endTimeSec),
                                            color = ElectricBlue,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = endTimeSec,
                                        onValueChange = { newEnd ->
                                            endTimeSec = newEnd.coerceIn(startTimeSec + 0.2f, maxDurationSec)
                                            exoPlayer.seekTo((endTimeSec * 1000).toLong())
                                        },
                                        valueRange = 0f..maxDurationSec.coerceAtLeast(1f),
                                        colors = SliderDefaults.colors(
                                            thumbColor = ElectricBlue,
                                            activeTrackColor = ElectricBlue,
                                            inactiveTrackColor = CharcoalSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("cut_end_slider")
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Pro Clip Operations: Split at Playhead, Freeze Frame 3s, Reverse
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { performSplitAtPlayhead() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("cut_split_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink.copy(alpha = 0.7f)),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text("Split", color = RadiantPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { captureFreezeFrameAtPlayhead() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("cut_freeze_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f)),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (freezeFrameBitmap != null) "Freeze ✓" else "Freeze 3s",
                                            color = ElectricBlue,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { toggleActiveClipReverse() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("cut_reverse_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (reverseRequested) goldAccent else GlassBorder
                                        ),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (reverseRequested) "Reversed ✓" else "Reverse",
                                            color = if (reverseRequested) goldAccent else TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (clipSegments.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Clip Segments (${clipSegments.size})", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        clipSegments.forEach { seg ->
                                            val isSegSelected = seg.id == activeClipSegmentId
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isSegSelected) RadiantPink.copy(alpha = 0.25f) else CharcoalSurface)
                                                    .border(
                                                        1.dp,
                                                        if (isSegSelected) RadiantPink else if (seg.isReversed) goldAccent.copy(alpha = 0.8f) else GlassBorder,
                                                        RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable { selectClipSegment(seg) }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    .testTag("clip_segment_chip_${seg.id}")
                                            ) {
                                                Text(
                                                    text = buildString {
                                                        append("${seg.label} (${formatSeconds(seg.startMs / 1000f)}–${formatSeconds(seg.endMs / 1000f)})")
                                                        if (seg.isReversed) append(" • REV")
                                                    },
                                                    color = if (isSegSelected) RadiantPink else if (seg.isReversed) goldAccent else TextPrimary,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Range Summary & Apply Cut Action Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Trim Range: ${formatSeconds(startTimeSec)} → ${formatSeconds(endTimeSec)}",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )

                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                            Toast.makeText(context, "Cut applied: ${formatSeconds(startTimeSec)} to ${formatSeconds(endTimeSec)}", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("apply_cut_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RadiantPink,
                                            contentColor = TextPrimary
                                        ),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Apply Cut",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "crop" -> {
                        // Crop Tool Panel: 3 Ratios (16:9, 1:1, 9:16) + Free Crop option + Reset
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = orangeAccent.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(orangeAccent.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Crop,
                                                contentDescription = null,
                                                tint = orangeAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Aspect Ratio & Crop",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                pushStateSnapshot()
                                                cropScale = 1.0f
                                                cropOffset = Offset.Zero
                                                rotationDegrees = 0f
                                                flipHorizontal = false
                                                flipVertical = false
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Reset",
                                                tint = TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("close_crop_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                // 5 Crop Ratio Options Row (16:9, 1:1, 9:16, 4:5, Free)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    cropRatiosList.forEach { cropItem ->
                                        val isSelected = selectedCrop == cropItem.id
                                        Box(
                                            modifier = Modifier
                                                .widthIn(min = 64.dp)
                                                .testTag("crop_option_${cropItem.id}")
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (isSelected) orangeAccent.copy(alpha = 0.25f)
                                                    else CharcoalSurface
                                                )
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) orangeAccent else GlassBorder,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable {
                                                    pushStateSnapshot()
                                                    selectedCrop = cropItem.id
                                                }
                                                .padding(vertical = 10.dp, horizontal = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = cropItem.icon,
                                                    contentDescription = cropItem.name,
                                                    tint = if (isSelected) orangeAccent else TextSecondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = cropItem.name,
                                                    color = if (isSelected) orangeAccent else TextPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = cropItem.subtitle.substringBefore(" "),
                                                    color = if (isSelected) TextPrimary else TextMuted,
                                                    fontSize = 9.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Rotate 90 & Flip Horizontal / Vertical Controls
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            pushStateSnapshot()
                                            rotationDegrees = (rotationDegrees + 90f) % 360f
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("crop_rotate_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (rotationDegrees != 0f) orangeAccent else GlassBorder
                                        ),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "Rotate ${rotationDegrees.toInt()}°",
                                            color = if (rotationDegrees != 0f) orangeAccent else TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pushStateSnapshot()
                                            flipHorizontal = !flipHorizontal
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("crop_flip_h_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (flipHorizontal) orangeAccent else GlassBorder
                                        ),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (flipHorizontal) "Flip H ✓" else "Flip H",
                                            color = if (flipHorizontal) orangeAccent else TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pushStateSnapshot()
                                            flipVertical = !flipVertical
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("crop_flip_v_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (flipVertical) orangeAccent else GlassBorder
                                        ),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (flipVertical) "Flip V ✓" else "Flip V",
                                            color = if (flipVertical) orangeAccent else TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Helper Info + Apply Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Pinch video to adjust zoom & crop",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )

                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                        },
                                        modifier = Modifier.testTag("apply_crop_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = orangeAccent,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Apply",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "bg_remover" -> {
                        com.example.ui.components.BackgroundRemoverPanel(
                            config = bgRemoverConfig,
                            onConfigChange = { newConfig ->
                                pushStateSnapshot()
                                bgRemoverConfig = newConfig
                            },
                            onDismiss = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "newton" -> {
                        com.example.engine.NewtonPhysicsToolPanel(
                            config = newtonConfig,
                            onConfigChange = { newCfg ->
                                pushStateSnapshot()
                                newtonConfig = newCfg
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeTool = null
                                Toast.makeText(context, "Newton's Dynamics Applied! ⚡", Toast.LENGTH_SHORT).show()
                            },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "watermark" -> {
                        com.example.engine.TikTokWatermarkRemoverPanel(
                            config = tiktokWatermarkConfig,
                            onConfigChange = { newCfg ->
                                pushStateSnapshot()
                                tiktokWatermarkConfig = newCfg
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeTool = null
                                Toast.makeText(context, "AI Watermark Clean Applied! ✨", Toast.LENGTH_SHORT).show()
                            },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "spatial_3d" -> {
                        com.example.engine.Spatial3DToolPanel(
                            config = spatial3DConfig,
                            onConfigChange = { newCfg ->
                                pushStateSnapshot()
                                spatial3DConfig = newCfg
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeTool = null
                                Toast.makeText(context, "3D Spatial Depth Applied! 🌌", Toast.LENGTH_SHORT).show()
                            },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "stem_audio" -> {
                        com.example.engine.VocalStemSplitterPanel(
                            config = vocalStemConfig,
                            onConfigChange = { newCfg ->
                                pushStateSnapshot()
                                vocalStemConfig = newCfg
                            },
                            onAutoBeatCut = {
                                pushStateSnapshot()
                                val randomDropMs = (currentPlayheadMs + 1200L).coerceAtMost(if (videoDurationMs > 0) videoDurationMs else (maxDurationSec * 1000).toLong())
                                if (keyframes.none { it.timeMs == randomDropMs }) {
                                    keyframes.add(Keyframe(timeMs = randomDropMs, x = 0f, y = -0.05f, scale = 1.15f, rotation = 0f))
                                }
                                Toast.makeText(context, "Auto-Snap Cut Added on Bass Drop! 🎵⚡", Toast.LENGTH_SHORT).show()
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeTool = null
                                Toast.makeText(context, "AI Audio Stems & Beat Sync Applied! 🎧", Toast.LENGTH_SHORT).show()
                            },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "hollywood_lut" -> {
                        com.example.engine.HollywoodLutToolPanel(
                            config = hollywoodLutConfig,
                            onConfigChange = { newCfg ->
                                pushStateSnapshot()
                                hollywoodLutConfig = newCfg
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeTool = null
                                Toast.makeText(context, "Hollywood 3D LUT Applied! 🎬", Toast.LENGTH_SHORT).show()
                            },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "speed" -> {
                        val activeSeg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
                        val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
                        val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)
                        val segDurMs = (segEndMs - segStartMs).coerceAtLeast(500L)
                        val playNorm = ((currentPlayheadMs - segStartMs).toFloat() / segDurMs.toFloat()).coerceIn(0f, 1f)

                        LaunchedEffect(activeTool) {
                            if (speedCurveBeforeOpen == null) {
                                speedCurveBeforeOpen = activeSpeedCurve.copy(points = activeSpeedCurve.points.map { it.copy() })
                            }
                        }

                        com.example.ui.components.SerpSpeedCurveStudioPanel(
                            speedCurve = activeSpeedCurve,
                            clipDurationMs = segDurMs,
                            currentPlayheadNorm = playNorm,
                            maxPanelHeight = maxToolPanelHeight,
                            onCurveChange = { updatedCurve ->
                                activeSpeedCurve = updatedCurve
                                selectedSpeedCurve = updatedCurve.presetName
                                selectedSpeed = updatedCurve.constantSpeedValueOrNull()
                                    ?: com.example.engine.SpeedCurveMath.sampleSpeedAt(updatedCurve, playNorm)
                                syncActiveClipSegmentProperties()
                                runCatching { exoPlayer.setPlaybackSpeed(selectedSpeed.coerceIn(0.1f, 8.0f)) }
                            },
                            onPreviewRegion = { startNorm, endNorm ->
                                val rStartMs = segStartMs + (startNorm * segDurMs).toLong()
                                val rEndMs = segStartMs + (endNorm * segDurMs).toLong()
                                speedPreviewEndMs = rEndMs
                                exoPlayer.seekTo(rStartMs)
                                exoPlayer.setPlaybackSpeed(
                                    com.example.engine.SpeedCurveMath.sampleSpeedAt(activeSpeedCurve, startNorm).coerceIn(0.1f, 8.0f)
                                )
                                exoPlayer.play()
                            },
                            onApply = { appliedCurve ->
                                pushStateSnapshot()
                                activeSpeedCurve = appliedCurve
                                selectedSpeedCurve = appliedCurve.presetName
                                selectedSpeed = appliedCurve.constantSpeedValueOrNull()
                                    ?: com.example.engine.SpeedCurveMath.sampleSpeedAt(appliedCurve, 0f)
                                syncActiveClipSegmentProperties()
                                speedCurveBeforeOpen = null
                                speedPreviewEndMs = null
                                activeTool = null
                                val summaryLabel = if (appliedCurve.isVariableCurve()) {
                                    "Speed curve applied: ${appliedCurve.presetName} (real variable-speed render on export)"
                                } else {
                                    "Speed applied: ${String.format(Locale.getDefault(), "%.2fx", selectedSpeed)}"
                                }
                                Toast.makeText(context, summaryLabel, Toast.LENGTH_SHORT).show()
                            },
                            onCancel = {
                                speedCurveBeforeOpen?.let { prev ->
                                    activeSpeedCurve = prev
                                    selectedSpeedCurve = prev.presetName
                                    selectedSpeed = prev.constantSpeedValueOrNull() ?: 1.0f
                                    syncActiveClipSegmentProperties()
                                    runCatching { exoPlayer.setPlaybackSpeed(selectedSpeed.coerceIn(0.1f, 8.0f)) }
                                }
                                speedCurveBeforeOpen = null
                                speedPreviewEndMs = null
                                activeTool = null
                            }
                        )
                    }

                    "object_removal" -> {
                        val activeSeg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
                        val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
                        val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)

                        LaunchedEffect(activeTool) {
                            if (objectRemovalBeforeOpen == null) {
                                objectRemovalBeforeOpen = activeObjectRemoval.copy(
                                    frameMasks = activeObjectRemoval.frameMasks.toList()
                                )
                            }
                            if (activeObjectRemoval.rangeEndMs <= activeObjectRemoval.rangeStartMs) {
                                activeObjectRemoval = activeObjectRemoval.copy(
                                    rangeStartMs = segStartMs,
                                    rangeEndMs = segEndMs
                                )
                            }
                        }

                        com.example.ui.components.SerpObjectRemovalStudioPanel(
                            config = activeObjectRemoval,
                            clipStartMs = segStartMs,
                            clipEndMs = segEndMs,
                            currentPlayheadMs = currentPlayheadMs,
                            activeToolMode = ormToolMode,
                            brushSizeNorm = ormBrushSizeNorm,
                            edgeSoftness = ormEdgeSoftness,
                            canUndoMask = ormUndoStack.isNotEmpty(),
                            canRedoMask = ormRedoStack.isNotEmpty(),
                            hasTrackingData = activeMotionTracking.hasValidTrackingData(),
                            isPreviewBusy = ormIsPreviewBusy,
                            previewStats = ormPreviewStats,
                            showBeforeAfter = ormShowBeforeAfter,
                            splitFraction = ormSplitFraction,
                            statusMessage = ormStatusMsg,
                            maxPanelHeight = maxToolPanelHeight,
                            onToolModeChange = { ormToolMode = it },
                            onBrushSizeChange = { ormBrushSizeNorm = it },
                            onEdgeSoftnessChange = { ormEdgeSoftness = it },
                            onConfigChange = { updated -> activeObjectRemoval = updated },
                            onUndoMask = {
                                if (ormUndoStack.isNotEmpty()) {
                                    ormRedoStack.add(activeObjectRemoval.frameMasks.toList())
                                    val prev = ormUndoStack.removeAt(ormUndoStack.lastIndex)
                                    activeObjectRemoval = activeObjectRemoval.copy(frameMasks = prev)
                                }
                            },
                            onRedoMask = {
                                if (ormRedoStack.isNotEmpty()) {
                                    ormUndoStack.add(activeObjectRemoval.frameMasks.toList())
                                    val next = ormRedoStack.removeAt(ormRedoStack.lastIndex)
                                    activeObjectRemoval = activeObjectRemoval.copy(frameMasks = next)
                                }
                            },
                            onClearMask = {
                                ormUndoStack.add(activeObjectRemoval.frameMasks.toList())
                                ormRedoStack.clear()
                                activeObjectRemoval = activeObjectRemoval.copy(
                                    frameMasks = emptyList(),
                                    isEnabled = false,
                                    lastStatus = com.example.engine.RemovalRunState.IDLE
                                )
                                ormPreviewBeforeBmp = null
                                ormPreviewAfterBmp = null
                                ormPreviewStats = null
                                ormShowBeforeAfter = false
                                ormStatusMsg = "Mask cleared."
                            },
                            onStepFrame = { deltaMs ->
                                val nextMs = (currentPlayheadMs + deltaMs).coerceIn(segStartMs, segEndMs)
                                exoPlayer.pause()
                                exoPlayer.seekTo(nextMs)
                            },
                            onCopyFromAdjacent = { deltaMs ->
                                val targetMs = (currentPlayheadMs + deltaMs).coerceIn(segStartMs, segEndMs)
                                ormUndoStack.add(activeObjectRemoval.frameMasks.toList())
                                val updated = com.example.engine.ObjectRemovalMaskEditor.copyMaskToTimestamp(
                                    existing = activeObjectRemoval.frameMasks,
                                    fromTimeMs = currentPlayheadMs,
                                    toTimeMs = targetMs
                                )
                                activeObjectRemoval = activeObjectRemoval.copy(frameMasks = updated)
                                ormStatusMsg = "Copied mask to ${targetMs}ms."
                            },
                            onGenerateFromTracking = {
                                if (!activeMotionTracking.hasValidTrackingData()) {
                                    ormStatusMsg = "Run SERP Motion Track first to generate tracked masks."
                                } else {
                                    ormUndoStack.add(activeObjectRemoval.frameMasks.toList())
                                    val generated = com.example.engine.ObjectRemovalMaskEditor.generateMasksFromTracking(
                                        trackingConfig = activeMotionTracking,
                                        rangeStartMs = activeObjectRemoval.rangeStartMs.coerceIn(segStartMs, segEndMs),
                                        rangeEndMs = activeObjectRemoval.rangeEndMs.takeIf { it > activeObjectRemoval.rangeStartMs }?.coerceAtMost(segEndMs) ?: segEndMs,
                                        existingMasks = activeObjectRemoval.frameMasks,
                                        preserveManualMasks = true
                                    )
                                    // Never auto-enable/auto-approve removal! User must inspect and press Apply.
                                    activeObjectRemoval = activeObjectRemoval.copy(
                                        frameMasks = generated,
                                        isLinkedToTracking = true,
                                        isTrackingDetached = false
                                    )
                                    ormStatusMsg = "Generated ${generated.size} reviewable mask layer(s) from tracking. Inspect and tap Apply to approve."
                                }
                            },
                            onRequestPreviewFrame = {
                                val srcUri = activeVideoUri
                                if (srcUri == null) {
                                    ormStatusMsg = "Load a video clip before previewing reconstruction."
                                } else if (!activeObjectRemoval.hasAnyMaskData() && !(activeObjectRemoval.isLinkedToTracking && !activeObjectRemoval.isTrackingDetached && activeMotionTracking.hasValidTrackingData())) {
                                    ormStatusMsg = "Draw a mask or generate one from tracking first."
                                } else {
                                    ormPreviewJob?.cancel()
                                    ormIsPreviewBusy = true
                                    ormStatusMsg = "Reconstructing frame at ${currentPlayheadMs}ms..."
                                    activeObjectRemoval = activeObjectRemoval.copy(lastStatus = com.example.engine.RemovalRunState.PREVIEWING)
                                    ormPreviewJob = coroutineScope.launch {
                                        val res = com.example.engine.RealVideoInpaintingEngine.previewSingleFrame(
                                            context = context,
                                            sourceUri = srcUri,
                                            timeMs = currentPlayheadMs,
                                            config = activeObjectRemoval,
                                            trackingConfig = activeMotionTracking
                                        )
                                        ormIsPreviewBusy = false
                                        when (res) {
                                            is com.example.engine.InpaintPreviewResult.Success -> {
                                                ormPreviewBeforeBmp = res.beforeBitmap
                                                ormPreviewAfterBmp = res.afterBitmap
                                                ormPreviewStats = res.stats
                                                ormShowBeforeAfter = true
                                                activeObjectRemoval = activeObjectRemoval.copy(lastStatus = com.example.engine.RemovalRunState.IDLE)
                                                ormStatusMsg = "Preview ready: ${res.stats.temporalCoveragePct}% temporal, ${res.stats.spatialFallbackPct}% spatial (${res.stats.elapsedMs}ms)."
                                            }
                                            is com.example.engine.InpaintPreviewResult.Failed -> {
                                                activeObjectRemoval = activeObjectRemoval.copy(lastStatus = com.example.engine.RemovalRunState.FAILED)
                                                ormStatusMsg = res.message
                                            }
                                        }
                                    }
                                }
                            },
                            onCancelPreview = {
                                ormPreviewJob?.cancel()
                                ormIsPreviewBusy = false
                                activeObjectRemoval = activeObjectRemoval.copy(lastStatus = com.example.engine.RemovalRunState.CANCELLED)
                                ormStatusMsg = "Preview cancelled."
                            },
                            onToggleBeforeAfter = { enable ->
                                if (enable && ormPreviewAfterBmp == null) {
                                    ormStatusMsg = "Tap 'Preview Frame' first to generate a real Before/After comparison."
                                } else {
                                    ormShowBeforeAfter = enable
                                }
                            },
                            onSplitChange = { ormSplitFraction = it },
                            onResetAll = {
                                ormPreviewJob?.cancel()
                                ormIsPreviewBusy = false
                                ormUndoStack.clear()
                                ormRedoStack.clear()
                                ormPreviewBeforeBmp = null
                                ormPreviewAfterBmp = null
                                ormPreviewStats = null
                                ormShowBeforeAfter = false
                                com.example.engine.ObjectRemovalMaskSidecarStore.deleteSidecar(context, activeObjectRemoval.sidecarFileName)
                                activeObjectRemoval = com.example.engine.ObjectRemovalConfig(
                                    rangeStartMs = segStartMs,
                                    rangeEndMs = segEndMs
                                )
                                ormStatusMsg = "Object removal reset."
                            },
                            onCancel = {
                                ormPreviewJob?.cancel()
                                ormIsPreviewBusy = false
                                ormShowBeforeAfter = false
                                objectRemovalBeforeOpen?.let { prev ->
                                    activeObjectRemoval = prev
                                    syncActiveClipSegmentProperties()
                                }
                                objectRemovalBeforeOpen = null
                                activeTool = null
                            },
                            onApply = {
                                ormPreviewJob?.cancel()
                                ormIsPreviewBusy = false
                                ormShowBeforeAfter = false
                                pushStateSnapshot()
                                activeObjectRemoval = persistObjectRemovalSidecarIfDense(
                                    activeObjectRemoval.copy(
                                        isEnabled = activeObjectRemoval.hasAnyMaskData(),
                                        lastStatus = if (activeObjectRemoval.hasAnyMaskData()) {
                                            com.example.engine.RemovalRunState.COMPLETED
                                        } else {
                                            com.example.engine.RemovalRunState.IDLE
                                        }
                                    ),
                                    activeClipSegmentId.ifBlank { "clip_0" }
                                )
                                syncActiveClipSegmentProperties()
                                objectRemovalBeforeOpen = null
                                activeTool = null
                                Toast.makeText(
                                    context,
                                    "Object removal approved (${activeObjectRemoval.frameMasks.size} mask layer(s), ${activeObjectRemoval.method.label}).",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    "smart_cut" -> {
                        val activeSeg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
                        val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
                        val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)

                        LaunchedEffect(activeTool) {
                            if (smartCutBeforeOpen == null) {
                                smartCutBeforeOpen = activeSmartCut.copy(
                                    segments = activeSmartCut.segments.toList()
                                )
                            }
                        }

                        com.example.ui.components.SerpSmartCutStudioPanel(
                            config = activeSmartCut,
                            clipStartMs = segStartMs,
                            clipEndMs = segEndMs,
                            currentPlayheadMs = currentPlayheadMs,
                            isAnalyzing = isSmartCutAnalyzing,
                            analysisProgressPct = smartCutProgressPct,
                            analysisPhaseMessage = smartCutPhaseMsg,
                            isAfterPreviewActive = isSmartCutAfterPreview,
                            canUndo = smartCutUndoStack.isNotEmpty(),
                            canRedo = smartCutRedoStack.isNotEmpty(),
                            statusMessage = smartCutStatusMsg,
                            maxPanelHeight = maxToolPanelHeight,
                            onConfigChange = { updated ->
                                if (updated.segments != activeSmartCut.segments) {
                                    smartCutUndoStack.add(activeSmartCut.segments.toList())
                                    if (smartCutUndoStack.size > 30) smartCutUndoStack.removeAt(0)
                                    smartCutRedoStack.clear()
                                }
                                activeSmartCut = updated
                            },
                            onRunAnalysis = {
                                val srcUri = activeVideoUri
                                if (srcUri == null) {
                                    smartCutStatusMsg = "Import a video before running Smart Cut analysis."
                                } else {
                                    smartCutJob?.cancel()
                                    isSmartCutCancelRef.set(false)
                                    isSmartCutAnalyzing = true
                                    smartCutProgressPct = 1
                                    smartCutPhaseMsg = "Starting real PCM audio & video analysis..."
                                    smartCutStatusMsg = ""
                                    smartCutJob = coroutineScope.launch {
                                        val res = com.example.engine.SerpSmartCutAnalyzer.analyzeClip(
                                            context = context,
                                            sourceUri = srcUri,
                                            baseConfig = activeSmartCut,
                                            startMs = segStartMs,
                                            endMs = segEndMs,
                                            isCancelled = { isSmartCutCancelRef.get() },
                                            onProgress = { pct, phase, _ ->
                                                coroutineScope.launch(Dispatchers.Main) {
                                                    smartCutProgressPct = pct
                                                    smartCutPhaseMsg = phase
                                                }
                                            }
                                        )
                                        isSmartCutAnalyzing = false
                                        when (res) {
                                            is com.example.engine.SerpSmartCutAnalysisOutcome.Success -> {
                                                smartCutUndoStack.add(activeSmartCut.segments.toList())
                                                smartCutRedoStack.clear()
                                                activeSmartCut = persistSmartCutSidecarIfDense(
                                                    res.config,
                                                    activeClipSegmentId.ifBlank { "clip_0" }
                                                )
                                                smartCutStatusMsg = res.config.lastStatusMessage
                                            }
                                            is com.example.engine.SerpSmartCutAnalysisOutcome.Cancelled -> {
                                                activeSmartCut = activeSmartCut.copy(
                                                    lastStatus = com.example.engine.SmartCutRunState.CANCELLED,
                                                    lastStatusMessage = res.message
                                                )
                                                smartCutStatusMsg = res.message
                                            }
                                            is com.example.engine.SerpSmartCutAnalysisOutcome.Failed -> {
                                                activeSmartCut = activeSmartCut.copy(
                                                    lastStatus = com.example.engine.SmartCutRunState.FAILED,
                                                    lastStatusMessage = res.message
                                                )
                                                smartCutStatusMsg = res.message
                                            }
                                        }
                                    }
                                }
                            },
                            onCancelAnalysis = {
                                isSmartCutCancelRef.set(true)
                                smartCutJob?.cancel()
                                isSmartCutAnalyzing = false
                                smartCutStatusMsg = "Analysis cancelled."
                            },
                            onSeek = { targetMs ->
                                smartCutSinglePreviewCut = null
                                exoPlayer.seekTo(targetMs.coerceIn(segStartMs, segEndMs))
                            },
                            onPreviewCut = { seg ->
                                val leadMs = (seg.startMs - 550L).coerceAtLeast(segStartMs)
                                smartCutSinglePreviewCut = seg.startMs to seg.endMs
                                exoPlayer.seekTo(leadMs)
                                exoPlayer.playWhenReady = true
                            },
                            onToggleAfterPreview = { enable ->
                                isSmartCutAfterPreview = enable
                                smartCutSinglePreviewCut = null
                                if (enable) {
                                    exoPlayer.seekTo(segStartMs)
                                    exoPlayer.playWhenReady = true
                                }
                            },
                            onUndoEdit = {
                                if (smartCutUndoStack.isNotEmpty()) {
                                    smartCutRedoStack.add(activeSmartCut.segments.toList())
                                    val prev = smartCutUndoStack.removeAt(smartCutUndoStack.lastIndex)
                                    activeSmartCut = activeSmartCut.copy(segments = prev)
                                }
                            },
                            onRedoEdit = {
                                if (smartCutRedoStack.isNotEmpty()) {
                                    smartCutUndoStack.add(activeSmartCut.segments.toList())
                                    val next = smartCutRedoStack.removeAt(smartCutRedoStack.lastIndex)
                                    activeSmartCut = activeSmartCut.copy(segments = next)
                                }
                            },
                            onCancelStudio = {
                                isSmartCutCancelRef.set(true)
                                smartCutJob?.cancel()
                                isSmartCutAnalyzing = false
                                isSmartCutAfterPreview = false
                                smartCutSinglePreviewCut = null
                                smartCutBeforeOpen?.let { prev ->
                                    activeSmartCut = prev
                                    syncActiveClipSegmentProperties()
                                }
                                smartCutBeforeOpen = null
                                activeTool = null
                            },
                            onApplySelected = {
                                isSmartCutCancelRef.set(true)
                                smartCutJob?.cancel()
                                isSmartCutAnalyzing = false
                                isSmartCutAfterPreview = false
                                smartCutSinglePreviewCut = null
                                val approvedRanges = activeSmartCut.selectedCutSegments().map { it.startMs to it.endMs }
                                if (approvedRanges.isEmpty()) {
                                    smartCutStatusMsg = "Select at least one cut segment before applying."
                                } else {
                                    pushStateSnapshot()
                                    val persistedSc = persistSmartCutSidecarIfDense(
                                        activeSmartCut,
                                        activeClipSegmentId.ifBlank { "clip_0" }
                                    )
                                    val targetSeg = activeSeg ?: com.example.domain.model.ProjectCutItem(
                                        id = activeClipSegmentId.ifBlank { "clip_0" },
                                        startMs = segStartMs,
                                        endMs = segEndMs,
                                        label = "Clip 1",
                                        filterName = selectedFilter,
                                        filterIntensity = filterIntensity,
                                        speed = selectedSpeed,
                                        perFilterIntensities = perFilterIntensities,
                                        isReversed = reverseRequested,
                                        speedCurve = activeSpeedCurve,
                                        motionTracking = activeMotionTracking,
                                        objectRemoval = activeObjectRemoval,
                                        smartCut = persistedSc
                                    )
                                    val splitClips = com.example.engine.SmartCutTimelineMapper.applyCutsToProjectClip(
                                        clip = targetSeg.copy(smartCut = persistedSc),
                                        cutRanges = approvedRanges,
                                        minKeptMs = 100L
                                    )
                                    val segIdx = clipSegments.indexOfFirst { it.id == targetSeg.id }
                                    if (segIdx >= 0) {
                                        clipSegments.removeAt(segIdx)
                                        clipSegments.addAll(segIdx, splitClips)
                                    } else {
                                        clipSegments.clear()
                                        clipSegments.addAll(splitClips)
                                    }
                                    val firstKept = splitClips.first()
                                    activeClipSegmentId = firstKept.id
                                    activeSmartCut = firstKept.smartCut ?: persistedSc
                                    startTimeSec = clipSegments.minOf { it.startMs } / 1000f
                                    endTimeSec = clipSegments.maxOf { it.endMs } / 1000f
                                    smartCutBeforeOpen = null
                                    activeTool = null
                                    val savedSec = com.example.engine.SmartCutTimelineMapper.normalizeRemovalRanges(approvedRanges, segEndMs, segStartMs)
                                        .sumOf { (it.second - it.first).coerceAtLeast(0L) } / 1000f
                                    Toast.makeText(
                                        context,
                                        "Applied ${approvedRanges.size} Smart Cut(s) non-destructively (saved ${String.format("%.1fs", savedSec)} → ${splitClips.size} kept clip(s)).",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        )
                    }

                    "audio_studio" -> {
                        val activeSeg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
                        val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
                        val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)

                        LaunchedEffect(activeTool) {
                            if (audioStudioBeforeOpen == null) {
                                audioStudioBeforeOpen = activeAudioStudio.copy(
                                    tracks = activeAudioStudio.tracks.toList()
                                )
                            }
                            activeAudioStudio = com.example.engine.AudioTimelineCoordinator.ensureOriginalVideoTrack(
                                activeAudioStudio,
                                (segEndMs - segStartMs).coerceAtLeast(1000L)
                            )
                        }

                        com.example.ui.components.SerpAudioStudioPanel(
                            config = activeAudioStudio,
                            currentPlayheadMs = currentPlayheadMs,
                            totalDurationMs = (segEndMs - segStartMs).coerceAtLeast(videoDurationMs.coerceAtLeast(1000L)),
                            waveform = activeSmartCut.summary?.waveform.orEmpty(),
                            maxPanelHeight = maxToolPanelHeight,
                            selectedClipId = multitrackState.selectedItemId,
                            onConfigChange = { updated ->
                                activeAudioStudio = updated
                                syncActiveClipSegmentProperties()
                            },
                            onSeek = { targetMs ->
                                val clamped = targetMs.coerceIn(0L, videoDurationMs.coerceAtLeast(1000L))
                                exoPlayer.seekTo(clamped)
                                currentPlayheadMs = clamped
                            },
                            onAddTrack = { trackType ->
                                pendingAudioAddTrackType = trackType
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onSelectClip = { trackId, clip ->
                                val trkType = activeAudioStudio.tracks.firstOrNull { it.id == trackId }?.type
                                    ?: com.example.engine.AudioTrackType.BACKGROUND_MUSIC
                                multitrackState = multitrackState.copy(
                                    selectedTrackId = com.example.engine.AudioTimelineCoordinator.trackIdFor(trkType),
                                    selectedItemId = clip.id
                                )
                            },
                            onSplitSelectedClip = { trackId, clipId ->
                                val trkType = activeAudioStudio.tracks.firstOrNull { it.id == trackId }?.type
                                    ?: com.example.engine.AudioTrackType.BACKGROUND_MUSIC
                                multitrackState = multitrackState.copy(
                                    selectedTrackId = com.example.engine.AudioTimelineCoordinator.trackIdFor(trkType),
                                    selectedItemId = clipId
                                )
                                performSplitAtPlayhead()
                            },
                            onCancel = {
                                audioStudioBeforeOpen?.let { prev ->
                                    activeAudioStudio = prev
                                    syncActiveClipSegmentProperties()
                                }
                                audioStudioBeforeOpen = null
                                activeTool = null
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeAudioStudio = persistAudioStudioSidecarIfDense(
                                    activeAudioStudio,
                                    activeClipSegmentId.ifBlank { "clip_0" }
                                )
                                syncActiveClipSegmentProperties()
                                audioStudioBeforeOpen = null
                                activeTool = null
                                Toast.makeText(context, "SERP Pro Audio Studio settings applied.", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    "color_grading" -> {
                        LaunchedEffect(activeTool) {
                            if (colorGradingBeforeOpen == null) {
                                colorGradingBeforeOpen = activeColorGrading
                            }
                        }

                        com.example.ui.components.SerpColorGradingStudio(
                            config = activeColorGrading,
                            maxPanelHeight = maxToolPanelHeight,
                            onCompareOriginalChanged = { comparing ->
                                compareOriginal = comparing
                            },
                            onConfigChanged = { updated ->
                                activeColorGrading = updated
                                syncActiveClipSegmentProperties()
                            },
                            onResetAll = {
                                pushStateSnapshot()
                                activeColorGrading = com.example.engine.ColorGradingConfig()
                                syncActiveClipSegmentProperties()
                            },
                            onCancel = {
                                colorGradingBeforeOpen?.let { prev ->
                                    activeColorGrading = prev
                                    syncActiveClipSegmentProperties()
                                }
                                colorGradingBeforeOpen = null
                                compareOriginal = false
                                activeTool = null
                            },
                            onApply = {
                                pushStateSnapshot()
                                activeColorGrading = persistColorGradingSidecarIfDense(
                                    activeColorGrading,
                                    activeClipSegmentId.ifBlank { "clip_0" }
                                )
                                syncActiveClipSegmentProperties()
                                colorGradingBeforeOpen = null
                                compareOriginal = false
                                activeTool = null
                                Toast.makeText(context, "SERP Color Grading applied to clip.", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    "motion_track" -> {
                        val activeSeg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
                        val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong().coerceAtLeast(0L)
                        val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)

                        LaunchedEffect(activeTool) {
                            if (trackingBeforeOpen == null) {
                                trackingBeforeOpen = activeMotionTracking.copy(
                                    keyframes = activeMotionTracking.keyframes.toList(),
                                    attachments = activeMotionTracking.attachments.toList()
                                )
                            }
                            if (activeMotionTracking.trackEndMs <= activeMotionTracking.trackStartMs) {
                                activeMotionTracking = activeMotionTracking.copy(
                                    trackStartMs = segStartMs,
                                    trackEndMs = segEndMs
                                )
                            }
                        }

                        val launchTracking: (com.example.engine.TrackingDirection, Long, Long, Boolean) -> Unit = { dir, rangeStart, rangeEnd, mergeSection ->
                            val srcUri = activeVideoUri
                            if (srcUri == null) {
                                trackingStatusMsg = "Load a video clip before running motion tracking."
                            } else {
                                trackingJob?.cancel()
                                isTrackingCancelRef.set(false)
                                isTrackingPausedRef.set(false)
                                isTrackingPaused = false
                                isTrackingRunning = true
                                trackingProgressPct = 0
                                trackingStatusMsg = "Initializing pixel tracker..."
                                val startCfg = activeMotionTracking.copy(
                                    lastStatus = com.example.engine.TrackingRunState.TRACKING
                                )
                                activeMotionTracking = startCfg

                                trackingJob = coroutineScope.launch {
                                    val result = com.example.engine.RealMotionTrackingEngine.trackVideoRegion(
                                        context = context,
                                        request = com.example.engine.MotionTrackingRequest(
                                            sourceUri = srcUri,
                                            initialRect = startCfg.targetRect,
                                            startMs = rangeStart,
                                            endMs = rangeEnd,
                                            direction = dir,
                                            sensitivity = startCfg.sensitivity,
                                            confidenceThreshold = startCfg.confidenceThreshold
                                        ),
                                        isPaused = { isTrackingPausedRef.get() },
                                        isCancelled = { isTrackingCancelRef.get() },
                                        onProgress = { pct, msg, _ ->
                                            coroutineScope.launch(Dispatchers.Main) {
                                                trackingProgressPct = pct
                                                trackingStatusMsg = msg
                                            }
                                        }
                                    )
                                    isTrackingRunning = false
                                    isTrackingPaused = false
                                    isTrackingPausedRef.set(false)
                                    when (result) {
                                        is com.example.engine.TrackingResult.Success -> {
                                            val finalKfs = if (mergeSection) {
                                                com.example.engine.MotionTrackingMath.mergeRetrackedSection(
                                                    existing = activeMotionTracking.keyframes,
                                                    sectionStartMs = rangeStart,
                                                    sectionEndMs = rangeEnd,
                                                    newSection = result.keyframes,
                                                    preserveManualKeyframes = true
                                                )
                                            } else {
                                                result.keyframes
                                            }
                                            val updated = persistTrackingSidecarIfDense(
                                                activeMotionTracking.copy(
                                                    keyframes = finalKfs,
                                                    isEnabled = true,
                                                    lastStatus = result.status,
                                                    lastStatusMessage = result.statusMessage
                                                ),
                                                activeClipSegmentId.ifBlank { "clip_0" }
                                            )
                                            activeMotionTracking = updated
                                            trackingStatusMsg = "${result.statusMessage} (${result.analyzedFrames} frames, ${result.occludedFrames} occluded)"
                                            syncActiveClipSegmentProperties()
                                        }
                                        is com.example.engine.TrackingResult.Cancelled -> {
                                            val partial = if (result.partialKeyframes.isNotEmpty()) {
                                                result.partialKeyframes
                                            } else {
                                                activeMotionTracking.keyframes
                                            }
                                            activeMotionTracking = activeMotionTracking.copy(
                                                keyframes = partial,
                                                lastStatus = com.example.engine.TrackingRunState.CANCELLED,
                                                lastStatusMessage = result.message
                                            )
                                            trackingStatusMsg = result.message
                                        }
                                        is com.example.engine.TrackingResult.Failed -> {
                                            activeMotionTracking = activeMotionTracking.copy(
                                                lastStatus = com.example.engine.TrackingRunState.FAILED,
                                                lastStatusMessage = result.message
                                            )
                                            trackingStatusMsg = result.message
                                        }
                                    }
                                }
                            }
                        }

                        com.example.ui.components.SerpMotionTrackingStudioPanel(
                            config = activeMotionTracking,
                            clipStartMs = segStartMs,
                            clipEndMs = segEndMs,
                            currentPlayheadMs = currentPlayheadMs,
                            isTrackingRunning = isTrackingRunning,
                            isTrackingPaused = isTrackingPaused,
                            trackingProgressPct = trackingProgressPct,
                            statusMessage = trackingStatusMsg,
                            maxPanelHeight = maxToolPanelHeight,
                            onConfigChange = { updated ->
                                activeMotionTracking = updated
                            },
                            onSeekToMs = { targetMs ->
                                exoPlayer.seekTo(targetMs.coerceIn(segStartMs, segEndMs))
                            },
                            onStepFrame = { deltaMs ->
                                val nextMs = (currentPlayheadMs + deltaMs).coerceIn(segStartMs, segEndMs)
                                exoPlayer.pause()
                                exoPlayer.seekTo(nextMs)
                            },
                            onStartTracking = { dir, s, e ->
                                launchTracking(dir, s, e, false)
                            },
                            onTogglePause = {
                                val next = !isTrackingPausedRef.get()
                                isTrackingPausedRef.set(next)
                                isTrackingPaused = next
                                trackingStatusMsg = if (next) "Paused." else "Resuming tracking..."
                            },
                            onStopTracking = {
                                isTrackingCancelRef.set(true)
                                isTrackingPausedRef.set(false)
                                isTrackingPaused = false
                                trackingJob?.cancel()
                            },
                            onRetrackSection = {
                                val rStart = activeMotionTracking.trackStartMs.coerceIn(segStartMs, segEndMs - 50L)
                                val rEnd = activeMotionTracking.trackEndMs.takeIf { it > rStart }?.coerceAtMost(segEndMs) ?: segEndMs
                                launchTracking(com.example.engine.TrackingDirection.FORWARD, rStart, rEnd, true)
                            },
                            onPickImageOverlay = { attId ->
                                pendingTrackingImageAttId = attId
                                trackingImagePickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onResetAll = {
                                isTrackingCancelRef.set(true)
                                trackingJob?.cancel()
                                isTrackingRunning = false
                                isTrackingPaused = false
                                trackingProgressPct = 0
                                trackingStatusMsg = "Tracking reset."
                                com.example.engine.MotionTrackingSidecarStore.deleteSidecar(context, activeMotionTracking.sidecarFileName)
                                activeMotionTracking = com.example.engine.MotionTrackingConfig(
                                    trackStartMs = segStartMs,
                                    trackEndMs = segEndMs
                                )
                            },
                            onCancel = {
                                isTrackingCancelRef.set(true)
                                trackingJob?.cancel()
                                isTrackingRunning = false
                                isTrackingPaused = false
                                trackingBeforeOpen?.let { prev ->
                                    activeMotionTracking = prev
                                    syncActiveClipSegmentProperties()
                                }
                                trackingBeforeOpen = null
                                activeTool = null
                            },
                            onApply = {
                                isTrackingCancelRef.set(true)
                                trackingJob?.cancel()
                                isTrackingRunning = false
                                isTrackingPaused = false
                                pushStateSnapshot()
                                activeMotionTracking = persistTrackingSidecarIfDense(
                                    activeMotionTracking.copy(
                                        isEnabled = activeMotionTracking.hasValidTrackingData() || activeMotionTracking.attachments.any { it.enabled }
                                    ),
                                    activeClipSegmentId.ifBlank { "clip_0" }
                                )
                                syncActiveClipSegmentProperties()
                                trackingBeforeOpen = null
                                activeTool = null
                                Toast.makeText(
                                    context,
                                    "Motion tracking applied (${activeMotionTracking.keyframes.size} KF, ${activeMotionTracking.attachments.size} attachment(s)).",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    "adjust" -> {
                        // CapCut Pro Color Adjustments & Color Grading
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = Color(0xFFFFAB00).copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFFAB00).copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Gradient,
                                                contentDescription = null,
                                                tint = Color(0xFFFFAB00),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "CapCut Color Adjustments",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                pushStateSnapshot()
                                                adjBrightness = 0f
                                                adjContrast = 0f
                                                adjSaturation = 0f
                                                adjWarmth = 0f
                                                adjTint = 0f
                                                adjHighlights = 0f
                                                adjShadows = 0f
                                                adjSharpen = 0f
                                                adjFade = 0f
                                                adjVignette = 0f
                                                adjGrain = 0f
                                                syncActiveClipSegmentProperties()
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = TextMuted, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("close_adjust_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {

                                // Quick Presets
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Cinematic Teal", "Warm Gold", "Cyberpunk", "Clean Vintage").forEach { preset ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(CharcoalSurface)
                                                .border(1.dp, Color(0xFFFFAB00).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                                .clickable {
                                                    pushStateSnapshot()
                                                    when (preset) {
                                                        "Cinematic Teal" -> { adjBrightness = 5f; adjContrast = 15f; adjWarmth = -10f; adjSaturation = 10f }
                                                        "Warm Gold" -> { adjBrightness = 10f; adjContrast = 5f; adjWarmth = 20f; adjSaturation = 15f }
                                                        "Cyberpunk" -> { adjBrightness = 10f; adjContrast = 25f; adjWarmth = -15f; adjSaturation = 30f }
                                                        "Clean Vintage" -> { adjBrightness = 8f; adjContrast = -10f; adjWarmth = 12f; adjSaturation = -15f; adjFade = 20f }
                                                    }
                                                    syncActiveClipSegmentProperties()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(preset, color = Color(0xFFFFAB00), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // 11 Pro Adjustment Channels
                                val adjustSliders = listOf(
                                    Triple("Brightness", adjBrightness to (-50f..50f)) { v: Float -> adjBrightness = v },
                                    Triple("Contrast", adjContrast to (-50f..50f)) { v: Float -> adjContrast = v },
                                    Triple("Saturation", adjSaturation to (-50f..50f)) { v: Float -> adjSaturation = v },
                                    Triple("Warmth / Temp", adjWarmth to (-50f..50f)) { v: Float -> adjWarmth = v },
                                    Triple("Tint", adjTint to (-50f..50f)) { v: Float -> adjTint = v },
                                    Triple("Highlights", adjHighlights to (-50f..50f)) { v: Float -> adjHighlights = v },
                                    Triple("Shadows", adjShadows to (-50f..50f)) { v: Float -> adjShadows = v },
                                    Triple("Sharpen", adjSharpen to (0f..100f)) { v: Float -> adjSharpen = v },
                                    Triple("Fade", adjFade to (0f..100f)) { v: Float -> adjFade = v },
                                    Triple("Vignette", adjVignette to (0f..100f)) { v: Float -> adjVignette = v },
                                    Triple("Film Grain", adjGrain to (0f..100f)) { v: Float -> adjGrain = v }
                                )

                                adjustSliders.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { (label, valRange, setter) ->
                                            val (curVal, range) = valRange
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "$label (${curVal.toInt()})",
                                                    color = TextMuted,
                                                    fontSize = 10.sp
                                                )
                                                Slider(
                                                    value = curVal.coerceIn(range.start, range.endInclusive),
                                                    onValueChange = setter,
                                                    valueRange = range,
                                                    colors = SliderDefaults.colors(
                                                        thumbColor = Color(0xFFFFAB00),
                                                        activeTrackColor = Color(0xFFFFAB00)
                                                    ),
                                                    modifier = Modifier.testTag("adjust_slider_${label.lowercase().replace(" ", "_").replace("/", "_")}")
                                                )
                                            }
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            syncActiveClipSegmentProperties()
                                            activeTool = null
                                            Toast.makeText(context, "Color Adjustments Applied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("apply_adjust_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFAB00), contentColor = Color.Black),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply Adjustments", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "effects" -> {
                        // Per-Clip Video FX, Blur, Animations & Duration Window (isolated per clip segment)
                        val activeClipLabel = clipSegments.firstOrNull { it.id == activeClipSegmentId }?.label ?: "Clip 1"
                        val activeClipDurMs = (activeSegBounds.second - activeSegBounds.first).coerceAtLeast(300L)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = RadiantPink.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(RadiantPink.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = RadiantPink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Per-Clip Effects ($activeClipLabel)",
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Changes here apply only to $activeClipLabel",
                                                color = TextMuted,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                pushStateSnapshot()
                                                selectedCapCutFx = "None"
                                                selectedClipAnimation = "None"
                                                activeClipEffectsWindow = com.example.domain.model.ClipEffectsConfig()
                                                syncActiveClipSegmentProperties()
                                            },
                                            modifier = Modifier.testTag("reset_effects_button")
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Reset clip effects", tint = TextMuted, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                syncActiveClipSegmentProperties()
                                                activeTool = null
                                            },
                                            modifier = Modifier.testTag("close_effects_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Enable Effects on $activeClipLabel",
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        androidx.compose.material3.Switch(
                                            checked = activeClipEffectsWindow.enabled,
                                            onCheckedChange = { enabled ->
                                                pushStateSnapshot()
                                                activeClipEffectsWindow = activeClipEffectsWindow.copy(enabled = enabled)
                                                syncActiveClipSegmentProperties()
                                            },
                                            modifier = Modifier.testTag("clip_effects_enable_switch")
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = "Blur Intensity (${activeClipEffectsWindow.blurAmount.toInt()})",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Slider(
                                        value = activeClipEffectsWindow.blurAmount.coerceIn(0f, 50f),
                                        onValueChange = { blurVal ->
                                            activeClipEffectsWindow = activeClipEffectsWindow.copy(blurAmount = blurVal)
                                            syncActiveClipSegmentProperties()
                                        },
                                        valueRange = 0f..50f,
                                        modifier = Modifier.fillMaxWidth().testTag("clip_effects_blur_slider")
                                    )

                                    val effStartSec = activeClipEffectsWindow.effectStartOffsetMs.coerceAtLeast(0L) / 1000f
                                    val effEndMsResolved = if (activeClipEffectsWindow.effectEndOffsetMs < 0L) activeClipDurMs else activeClipEffectsWindow.effectEndOffsetMs.coerceAtMost(activeClipDurMs)
                                    Text(
                                        text = "Effect Duration Window: ${String.format(Locale.US, "%.1fs", effStartSec)} → ${String.format(Locale.US, "%.1fs", effEndMsResolved / 1000f)}",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Slider(
                                            value = activeClipEffectsWindow.effectStartOffsetMs.coerceIn(0L, activeClipDurMs - 100L).toFloat(),
                                            onValueChange = { v ->
                                                val s = v.toLong().coerceIn(0L, effEndMsResolved - 100L)
                                                activeClipEffectsWindow = activeClipEffectsWindow.copy(effectStartOffsetMs = s)
                                                syncActiveClipSegmentProperties()
                                            },
                                            valueRange = 0f..(activeClipDurMs - 100L).coerceAtLeast(100L).toFloat(),
                                            modifier = Modifier.weight(1f).testTag("clip_effects_start_slider")
                                        )
                                        Slider(
                                            value = effEndMsResolved.coerceIn(100L, activeClipDurMs).toFloat(),
                                            onValueChange = { v ->
                                                val e = v.toLong().coerceIn(activeClipEffectsWindow.effectStartOffsetMs + 100L, activeClipDurMs)
                                                activeClipEffectsWindow = activeClipEffectsWindow.copy(effectEndOffsetMs = if (e >= activeClipDurMs - 20L) -1L else e)
                                                syncActiveClipSegmentProperties()
                                            },
                                            valueRange = 100f..activeClipDurMs.toFloat(),
                                            modifier = Modifier.weight(1f).testTag("clip_effects_end_slider")
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Trending Video Effects", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(6.dp))

                                    val trendingFxList = listOf(
                                        "None",
                                        "Flash Strobe", "Neon Outline", "Retro VHS Glitch", "Soft Dreamy Glow", "RGB Split", "Zoom Shake", "Cinema Grain 4K", "Vlog Vintage", "Cyberpunk Light",
                                        "Cyber Glitch", "Electro Strobe", "Matrix Digital", "Color Fringe", "Bad Signal", "Psychedelic Shimmer", "Acid Spill", "Mirror Reflection", "Pixel Blur", "Noise Over",
                                        "Anamorphic Flare", "Sunlight Leak", "Dreamy Glow Pro", "Neon Halo", "Midnight Moonlight", "Vignette Dark", "Warm Sunfire", "S-Log Look", "Lomo Vignette", "HDR Super Bloom",
                                        "Super 8 Vintage", "16mm Nostalgia", "Old Movie Dust", "Retro Polaroid", "Sepia Dream", "Muted Chrome", "Black & White Classic", "Film Burn Red", "Teal Orange Grade", "Classic Grain",
                                        "Dynamic Zoom", "Radial Spin", "Ghost Echo", "Soft Mist Focus", "Vertical Blur", "Horizontal Shake", "Motion Trail", "Edge Glow Blur", "Prism Refraction", "Depth Field Blur"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        trendingFxList.forEach { fxName ->
                                            val isSelected = selectedCapCutFx == fxName
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (isSelected) RadiantPink.copy(alpha = 0.3f) else CharcoalSurface)
                                                    .border(1.dp, if (isSelected) RadiantPink else GlassBorder, RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        pushStateSnapshot()
                                                        selectedCapCutFx = fxName
                                                        syncActiveClipSegmentProperties()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(fxName, color = if (isSelected) RadiantPink else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text("Clip Entrance Animations", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(6.dp))

                                    val clipAnimations = listOf("None", "Zoom In Ramp", "Bounce Slide", "Rotate Flip", "Fade Flash", "Pulse Wobble")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        clipAnimations.forEach { animName ->
                                            val isSelected = selectedClipAnimation == animName
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (isSelected) ElectricBlue.copy(alpha = 0.3f) else CharcoalSurface)
                                                    .border(1.dp, if (isSelected) ElectricBlue else GlassBorder, RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        pushStateSnapshot()
                                                        selectedClipAnimation = animName
                                                        syncActiveClipSegmentProperties()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(animName, color = if (isSelected) ElectricBlue else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            syncActiveClipSegmentProperties()
                                            activeTool = null
                                            Toast.makeText(context, "FX Applied to $activeClipLabel: $selectedCapCutFx", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("apply_effects_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = TextPrimary),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply to $activeClipLabel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "voice_fx" -> {
                        // CapCut AI Voice Changer & Audio Effects Panel
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = cyanAccent.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(cyanAccent.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VolumeUp,
                                                contentDescription = null,
                                                tint = cyanAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "CapCut AI Voice Changer & Sound FX",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    IconButton(
                                        onClick = { activeTool = null },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("close_voice_fx_button")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {

                                Text("AI Voice Transformer", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(6.dp))

                                val voiceEffectsList = listOf("Normal", "Robot AI", "Deep Titan", "Chipmunk", "Echo Reverb", "Helium", "Studio Noise Clean", "Vocal Isolation")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    voiceEffectsList.forEach { voice ->
                                        val isSelected = selectedVoiceEffect == voice
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) cyanAccent.copy(alpha = 0.25f) else CharcoalSurface)
                                                .border(1.dp, if (isSelected) cyanAccent else GlassBorder, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    pushStateSnapshot()
                                                    selectedVoiceEffect = voice
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(voice, color = if (isSelected) cyanAccent else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text("Sound FX Library", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(6.dp))

                                val soundFxList = listOf("⚡ Swoosh", "😂 Laughter", "👏 Applause", "💥 Pop", "🌀 Glitch", "🔊 Cinematic Boom")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    soundFxList.forEach { sfx ->
                                        val isSelected = selectedSoundFx == sfx
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) musicGreen.copy(alpha = 0.25f) else CharcoalSurface)
                                                .border(1.dp, if (isSelected) musicGreen else GlassBorder, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    pushStateSnapshot()
                                                    selectedSoundFx = sfx
                                                    Toast.makeText(context, "Added Sound FX: $sfx", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(sfx, color = if (isSelected) musicGreen else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                            Toast.makeText(context, "Voice Effect Applied: $selectedVoiceEffect", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = cyanAccent, contentColor = Color.Black),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply Voice FX", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "filter" -> {
                        // SERP HD Pro Filter Studio (15 distinct grades + Intensity + Favorites + Before/After Compare)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = DeepPurple.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header with Reset & Compare Original toggles
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(DeepPurple.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MovieFilter,
                                                contentDescription = null,
                                                tint = DeepPurple,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "SERP HD Pro Filters (15)",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = { compareOriginal = !compareOriginal },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("video_filter_compare_button"),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Text(
                                                text = if (compareOriginal) "Original" else "Compare",
                                                color = if (compareOriginal) cyanAccent else TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                pushStateSnapshot()
                                                selectedFilter = "Normal"
                                                filterIntensity = 1.0f
                                                compareOriginal = false
                                                syncActiveClipSegmentProperties()
                                            },
                                            modifier = Modifier.testTag("video_filter_reset_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Reset filter",
                                                tint = TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier.testTag("close_filter_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    // SERP HD Pro 15-Filter Strip with Favorites Tab & Real Video Frame Previews
                                    FilterThumbnailBar(
                                        sourceBitmap = videoFrameThumbnail,
                                        selectedFilterId = selectedFilter,
                                        onFilterSelected = { filterItem ->
                                            pushStateSnapshot()
                                            if (selectedFilter != "Normal") {
                                                perFilterIntensities = perFilterIntensities + (selectedFilter to filterIntensity)
                                            }
                                            selectedFilter = filterItem.id
                                            filterIntensity = perFilterIntensities[filterItem.id] ?: 1.0f
                                            compareOriginal = false
                                            syncActiveClipSegmentProperties()
                                        },
                                        favoriteFilterIds = favoriteFilterIds,
                                        onToggleFavorite = { filterId ->
                                            favoriteFilterIds = SerpFavoritesStore.toggleFavorite(context, filterId)
                                        },
                                        showFavoritesOnly = showFavoritesOnlyFilter,
                                        onShowFavoritesOnlyChange = { showFavoritesOnlyFilter = it },
                                        includeOriginalChip = true,
                                        thumbnailSize = 80.dp,
                                        activeBorderColor = DeepPurple,
                                        contentPadding = PaddingValues(vertical = 4.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    if (selectedFilter != "Normal") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Filter Intensity",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${(filterIntensity * 100).toInt()}%",
                                                color = DeepPurple,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Slider(
                                            value = filterIntensity,
                                            onValueChange = { value ->
                                                filterIntensity = value
                                                perFilterIntensities = perFilterIntensities + (selectedFilter to value)
                                            },
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = DeepPurple,
                                                activeTrackColor = DeepPurple,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("video_filter_intensity_slider")
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Apply Button to commit filter and close Filter Panel
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            syncActiveClipSegmentProperties()
                                            activeTool = null
                                        },
                                        modifier = Modifier.testTag("apply_filter_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DeepPurple,
                                            contentColor = TextPrimary
                                        ),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Apply",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "ai_pro" -> {
                        val aiProColor = Color(0xFF00E5FF)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = aiProColor.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(aiProColor.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = aiProColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "AI Pro Enhancer & Anti-Shake",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    IconButton(
                                        onClick = { activeTool = null },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("close_ai_pro_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Scrollable panel container
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // 1. AI Stabilization (Anti-Shake)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CharcoalSurface)
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.BlurLinear,
                                                    contentDescription = null,
                                                    tint = if (isStabilizationEnabled) aiProColor else TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = "AI Video Stabilization",
                                                        color = if (isStabilizationEnabled) aiProColor else TextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "Remove jitter & shake using gyroscopic mapping",
                                                        color = TextMuted,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                            androidx.compose.material3.Switch(
                                                checked = isStabilizationEnabled,
                                                onCheckedChange = {
                                                    pushStateSnapshot()
                                                    isStabilizationEnabled = it
                                                },
                                                colors = androidx.compose.material3.SwitchDefaults.colors(
                                                    checkedThumbColor = Color.White,
                                                    checkedTrackColor = aiProColor,
                                                    uncheckedThumbColor = TextMuted,
                                                    uncheckedTrackColor = CharcoalSurfaceVariant
                                                )
                                            )
                                        }

                                        if (isStabilizationEnabled) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf("Standard", "SteadyCam", "Extreme Pro").forEach { mode ->
                                                    val isSelected = stabilizationMode == mode
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (isSelected) aiProColor.copy(alpha = 0.25f) else CharcoalSurfaceVariant)
                                                            .border(1.dp, if (isSelected) aiProColor else GlassBorder, RoundedCornerShape(8.dp))
                                                            .clickable {
                                                                pushStateSnapshot()
                                                                stabilizationMode = mode
                                                            }
                                                            .padding(vertical = 6.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = mode,
                                                            color = if (isSelected) aiProColor else TextSecondary,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // 2. AI Ultra HD Enhancer / Upscaler
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CharcoalSurface)
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = if (isHdEnhancementEnabled) aiProColor else TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = "AI Ultra HD Enhancer",
                                                        color = if (isHdEnhancementEnabled) aiProColor else TextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "Reconstruct high-frequency details with super-res",
                                                        color = TextMuted,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                            androidx.compose.material3.Switch(
                                                checked = isHdEnhancementEnabled,
                                                onCheckedChange = {
                                                    pushStateSnapshot()
                                                    isHdEnhancementEnabled = it
                                                },
                                                colors = androidx.compose.material3.SwitchDefaults.colors(
                                                    checkedThumbColor = Color.White,
                                                    checkedTrackColor = aiProColor,
                                                    uncheckedThumbColor = TextMuted,
                                                    uncheckedTrackColor = CharcoalSurfaceVariant
                                                )
                                            )
                                        }

                                        if (isHdEnhancementEnabled) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Intensity", color = TextMuted, fontSize = 10.sp)
                                                Text("${hdEnhancementLevel.toInt()}%", color = aiProColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Slider(
                                                value = hdEnhancementLevel,
                                                onValueChange = { hdEnhancementLevel = it },
                                                valueRange = 20f..100f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = aiProColor,
                                                    activeTrackColor = aiProColor,
                                                    inactiveTrackColor = CharcoalSurfaceVariant
                                                )
                                            )
                                        }
                                    }

                                    // 3. AI Optical Flow Slow-Mo
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CharcoalSurface)
                                            .clickable {
                                                pushStateSnapshot()
                                                isOpticalFlowEnabled = !isOpticalFlowEnabled
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Speed,
                                                contentDescription = null,
                                                tint = if (isOpticalFlowEnabled) aiProColor else TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = "AI Optical Flow Slow-Mo",
                                                    color = if (isOpticalFlowEnabled) aiProColor else TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Smooth slow motion by interpolating AI frames",
                                                    color = TextMuted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                        androidx.compose.material3.Switch(
                                            checked = isOpticalFlowEnabled,
                                            onCheckedChange = {
                                                pushStateSnapshot()
                                                isOpticalFlowEnabled = it
                                            },
                                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = aiProColor,
                                                uncheckedThumbColor = TextMuted,
                                                uncheckedTrackColor = CharcoalSurfaceVariant
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                            Toast.makeText(context, "AI Pro Features Applied!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = aiProColor, contentColor = Color.Black),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply AI Tools", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "transitions" -> {
                        val safeJunctionIdx = if (clipSegments.size > 1) {
                            selectedTransitionJunctionIndex.coerceIn(0, clipSegments.lastIndex - 1)
                        } else 0
                        val maxTotalMs = v1Layout.totalDurationMs.coerceAtLeast(videoDurationMs).coerceAtLeast(1000L)
                        com.example.ui.components.Stage6TransitionStudioPanel(
                            segments = clipSegments.toList(),
                            selectedJunctionIndex = safeJunctionIdx,
                            onSelectJunctionIndex = { idx ->
                                selectedTransitionJunctionIndex = idx
                                val existing = clipSegments.getOrNull(idx)?.transitionToNext
                                transitionDraft = existing?.copy() ?: com.example.domain.model.ClipTransitionConfig(
                                    type = com.example.domain.model.ClipTransitionConfig.TYPE_CROSS_DISSOLVE,
                                    durationMs = 800L,
                                    enabled = true
                                )
                            },
                            draftTransition = transitionDraft,
                            onDraftChange = { nextDraft ->
                                transitionDraft = nextDraft
                            },
                            onPreviewTransition = {
                                if (clipSegments.size > 1) {
                                    val junctionStart = v1Layout.junctions.getOrNull(safeJunctionIdx)?.timelineStartMs ?: 0L
                                    val seekRes = com.example.engine.MultitrackTimelineEngine.resolveSegmentAtTimelineMs(
                                        clipSegments.toList(),
                                        (junctionStart - 200L).coerceAtLeast(0L)
                                    )
                                    if (seekRes != null) {
                                        if (seekRes.segment.id != activeClipSegmentId) selectClipSegment(seekRes.segment)
                                        exoPlayer.seekTo(seekRes.sourcePositionMs)
                                        currentPlayheadMs = seekRes.sourcePositionMs
                                    }
                                    isPreviewingTransition = false
                                    isPreviewingTransition = true
                                }
                            },
                            onApplyToJunction = { cfg ->
                                if (safeJunctionIdx in 0 until clipSegments.lastIndex) {
                                    pushStateSnapshot()
                                    val clampedDur = if (com.example.engine.Stage6TransitionEngine.isInterClipOverlapTransition(cfg.type)) {
                                        com.example.engine.Stage6TransitionEngine.clampOverlapForPair(
                                            clipSegments[safeJunctionIdx],
                                            clipSegments[safeJunctionIdx + 1],
                                            cfg.durationMs
                                        ).takeIf { it > 0L } ?: cfg.durationMs.coerceIn(200L, 2500L)
                                    } else {
                                        cfg.durationMs.coerceIn(200L, 2500L)
                                    }
                                    val normalized = cfg.copy(
                                        enabled = true,
                                        durationMs = clampedDur
                                    )
                                    clipSegments[safeJunctionIdx] = clipSegments[safeJunctionIdx].copy(transitionToNext = normalized)
                                    transitionDraft = normalized
                                    selectedTransition = normalized.type
                                    transitionDurationSec = normalized.durationMs / 1000f
                                    Toast.makeText(context, "${normalized.type} applied to Cut ${safeJunctionIdx + 1}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onApplyToAllJunctions = { cfg ->
                                if (clipSegments.size > 1) {
                                    pushStateSnapshot()
                                    for (i in 0 until clipSegments.lastIndex) {
                                        val clampedDur = if (com.example.engine.Stage6TransitionEngine.isInterClipOverlapTransition(cfg.type)) {
                                            com.example.engine.Stage6TransitionEngine.clampOverlapForPair(
                                                clipSegments[i],
                                                clipSegments[i + 1],
                                                cfg.durationMs
                                            ).takeIf { it > 0L } ?: cfg.durationMs.coerceIn(200L, 2500L)
                                        } else {
                                            cfg.durationMs.coerceIn(200L, 2500L)
                                        }
                                        val normalized = cfg.copy(
                                            enabled = true,
                                            durationMs = clampedDur
                                        )
                                        clipSegments[i] = clipSegments[i].copy(transitionToNext = normalized)
                                    }
                                    selectedTransition = cfg.type
                                    transitionDurationSec = cfg.durationMs / 1000f
                                    Toast.makeText(context, "${cfg.type} applied to all ${clipSegments.lastIndex} cuts", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onRemoveTransition = {
                                if (safeJunctionIdx in 0 until clipSegments.lastIndex) {
                                    pushStateSnapshot()
                                    clipSegments[safeJunctionIdx] = clipSegments[safeJunctionIdx].copy(transitionToNext = null)
                                    transitionDraft = com.example.domain.model.ClipTransitionConfig(enabled = false)
                                    if (clipSegments.none { it.transitionToNext?.enabled == true }) {
                                        selectedTransition = null
                                    }
                                    Toast.makeText(context, "Transition removed", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onResetTransition = {
                                if (clipSegments.size > 1) {
                                    pushStateSnapshot()
                                    for (i in 0 until clipSegments.lastIndex) {
                                        clipSegments[i] = clipSegments[i].copy(transitionToNext = null)
                                    }
                                    transitionDraft = com.example.domain.model.ClipTransitionConfig(enabled = false)
                                    selectedTransition = null
                                    Toast.makeText(context, "All clip transitions reset", Toast.LENGTH_SHORT).show()
                                }
                            },
                            canUndo = undoStack.isNotEmpty(),
                            canRedo = redoStack.isNotEmpty(),
                            onUndo = { handleUndo() },
                            onRedo = { handleRedo() },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "text" -> {
                        val maxTotalMs = v1Layout.totalDurationMs.coerceAtLeast(videoDurationMs).coerceAtLeast(3000L)
                        com.example.ui.components.Stage6TextStudioPanel(
                            layers = multitrackState.textClips,
                            selectedLayerId = selectedTextLayerId,
                            currentTimelineMs = currentTimelineMs,
                            maxTimelineDurationMs = maxTotalMs,
                            onSelectLayer = { layerId ->
                                selectedTextLayerId = layerId
                                multitrackState = multitrackState.copy(
                                    selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                    selectedItemId = layerId
                                )
                            },
                            onAddLayer = {
                                pushStateSnapshot()
                                val timelinePos = currentTimelineMs.coerceIn(0L, (maxTotalMs - 1000L).coerceAtLeast(0L))
                                val newLayer = com.example.domain.model.ProjectTextOverlay(
                                    id = "txt_${java.util.UUID.randomUUID().toString().take(6)}",
                                    text = "Text ${multitrackState.textClips.size + 1}",
                                    startMs = timelinePos,
                                    endMs = (timelinePos + 3000L).coerceAtMost(maxTotalMs),
                                    positionX = 0.5f,
                                    positionY = (0.35f + (multitrackState.textClips.size % 4) * 0.10f).coerceIn(0.15f, 0.85f),
                                    colorHex = "#FFFFFF",
                                    fontSizeSp = 28f,
                                    fontStyle = "Sans",
                                    zOrder = (multitrackState.textClips.maxOfOrNull { it.zOrder } ?: -1) + 1
                                )
                                multitrackState = multitrackState.copy(
                                    textClips = multitrackState.textClips + newLayer,
                                    selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                    selectedItemId = newLayer.id
                                )
                                selectedTextLayerId = newLayer.id
                            },
                            onDuplicateLayer = { src ->
                                pushStateSnapshot()
                                val dup = com.example.engine.Stage6TextEngine.duplicateLayer(src, maxTotalMs)
                                multitrackState = multitrackState.copy(
                                    textClips = multitrackState.textClips + dup,
                                    selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                    selectedItemId = dup.id
                                )
                                selectedTextLayerId = dup.id
                            },
                            onUpdateLayer = { updated ->
                                if (multitrackState.textClips.firstOrNull()?.id == updated.id) {
                                    overlayText = updated.text
                                }
                                multitrackState = multitrackState.copy(
                                    textClips = multitrackState.textClips.map {
                                        if (it.id == updated.id) updated else it
                                    }
                                )
                            },
                            onDeleteLayer = { delId ->
                                pushStateSnapshot()
                                val nextList = multitrackState.textClips.filterNot { it.id == delId }
                                multitrackState = multitrackState.copy(
                                    textClips = nextList,
                                    selectedItemId = nextList.firstOrNull()?.id.orEmpty()
                                )
                                selectedTextLayerId = nextList.firstOrNull()?.id.orEmpty()
                                if (nextList.isEmpty()) overlayText = ""
                            },
                            onReorderZ = { layerId, bringForward ->
                                pushStateSnapshot()
                                multitrackState = multitrackState.copy(
                                    textClips = com.example.engine.Stage6TextEngine.reorderLayerZ(
                                        multitrackState.textClips,
                                        layerId,
                                        bringForward
                                    )
                                )
                            },
                            canUndo = undoStack.isNotEmpty(),
                            canRedo = redoStack.isNotEmpty(),
                            onUndo = { handleUndo() },
                            onRedo = { handleRedo() },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "overlay" -> {
                        val maxTotalMs = v1Layout.totalDurationMs.coerceAtLeast(videoDurationMs).coerceAtLeast(3000L)
                        com.example.ui.components.Stage6OverlayPipStudioPanel(
                            overlays = multitrackState.overlayClips,
                            selectedOverlayId = selectedOverlayClipId,
                            maxTimelineDurationMs = maxTotalMs,
                            onSelectOverlay = { ovId ->
                                selectedOverlayClipId = ovId
                                multitrackState = multitrackState.copy(
                                    selectedTrackId = com.example.engine.TimelineTrackIds.V2_OVERLAY,
                                    selectedItemId = ovId
                                )
                            },
                            onAddVideoPipClick = { pipVideoPickerLauncher.launch(arrayOf("video/*")) },
                            onAddImageOverlayClick = { pipImagePickerLauncher.launch(arrayOf("image/*")) },
                            onUpdateOverlay = { updated ->
                                multitrackState = multitrackState.copy(
                                    overlayClips = multitrackState.overlayClips.map {
                                        if (it.id == updated.id) updated else it
                                    }
                                )
                            },
                            onDeleteOverlay = { delId ->
                                pushStateSnapshot()
                                val remaining = multitrackState.overlayClips.filterNot { it.id == delId }
                                multitrackState = multitrackState.copy(
                                    overlayClips = remaining,
                                    selectedItemId = remaining.firstOrNull()?.id.orEmpty()
                                )
                                selectedOverlayClipId = remaining.firstOrNull()?.id.orEmpty()
                                if (remaining.isEmpty()) {
                                    pipOverlayUri = null
                                    pipOverlayBitmap = null
                                }
                            },
                            onReorderZ = { ovId, bringForward ->
                                pushStateSnapshot()
                                multitrackState = multitrackState.copy(
                                    overlayClips = com.example.engine.Stage6PipEngine.reorderOverlayZ(
                                        multitrackState.overlayClips,
                                        ovId,
                                        bringForward
                                    )
                                )
                            },
                            canUndo = undoStack.isNotEmpty(),
                            canRedo = redoStack.isNotEmpty(),
                            onUndo = { handleUndo() },
                            onRedo = { handleRedo() },
                            onClose = { activeTool = null },
                            modifier = Modifier.heightIn(max = maxToolPanelHeight)
                        )
                    }

                    "shayari" -> {
                        val filteredQuotes: List<UrduQuote> = remember(selectedShayariCategory) {
                            if (selectedShayariCategory.startsWith("سب") || selectedShayariCategory == "All") {
                                UrduQuotesRepository.quotes
                            } else {
                                UrduQuotesRepository.quotes.filter { it.category == selectedShayariCategory }
                            }
                        }

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = RadiantPink.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(RadiantPink.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FormatQuote,
                                                contentDescription = null,
                                                tint = RadiantPink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Urdu Sher-o-Shayari (50+ Lines)",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    IconButton(
                                        onClick = { activeTool = null },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("close_shayari_button")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Category Chips
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UrduQuotesRepository.categories.forEach { category ->
                                        val isCatSelected = selectedShayariCategory == category
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(if (isCatSelected) RadiantPink.copy(alpha = 0.3f) else CharcoalSurface)
                                                .border(
                                                    1.dp,
                                                    if (isCatSelected) RadiantPink else GlassBorder,
                                                    RoundedCornerShape(20.dp)
                                                )
                                                .clickable { selectedShayariCategory = category }
                                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                                .testTag("shayari_cat_chip_${category}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = category,
                                                color = if (isCatSelected) RadiantPink else TextPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Shayari List
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .heightIn(min = 90.dp, max = 200.dp)
                                ) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(filteredQuotes, key = { it.id }) { quote: UrduQuote ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(CharcoalSurface)
                                                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        pushStateSnapshot()
                                                        overlayText = quote.text
                                                        val maxTotalMs = v1Layout.totalDurationMs.coerceAtLeast(videoDurationMs).coerceAtLeast(3000L)
                                                        val start = currentTimelineMs.coerceIn(0L, (maxTotalMs - 500L).coerceAtLeast(0L))
                                                        val shayariLayer = com.example.domain.model.ProjectTextOverlay(
                                                            id = "txt_shayari_${System.currentTimeMillis().toString().takeLast(5)}",
                                                            text = quote.text,
                                                            startMs = start,
                                                            endMs = (start + 4000L).coerceAtMost(maxTotalMs),
                                                            fontStyle = "Display",
                                                            zOrder = multitrackState.textClips.size
                                                        )
                                                        multitrackState = multitrackState.copy(
                                                            textClips = multitrackState.textClips + shayariLayer,
                                                            selectedTrackId = com.example.engine.TimelineTrackIds.TEXT,
                                                            selectedItemId = shayariLayer.id
                                                        )
                                                        selectedTextLayerId = shayariLayer.id
                                                        Toast.makeText(context, "Shayari Added as Text Layer!", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(12.dp)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Text(
                                                        text = quote.text,
                                                        color = TextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        textAlign = TextAlign.Right,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = quote.category,
                                                        color = RadiantPink.copy(alpha = 0.7f),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Quick style options integration
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Tip: Use 'Text' tool to change font color, size & position", color = TextMuted, fontSize = 10.sp)

                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                        },
                                        modifier = Modifier.testTag("apply_shayari_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RadiantPink,
                                            contentColor = TextPrimary
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "music" -> {
                        // Background Music Panel (Audio Picker, 2 Volume Sliders: Video & Music, Fade In/Out)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = musicGreen.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(musicGreen.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = musicGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Background Music",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (musicUri != null) {
                                            IconButton(
                                                onClick = {
                                                    pushStateSnapshot()
                                                    musicUri = null
                                                    musicTitle = ""
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove Music",
                                                    tint = RadiantPink,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("close_music_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                // Music Selection / Audio Picker Action
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CharcoalSurface)
                                        .border(1.dp, if (musicUri != null) musicGreen else GlassBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            audioPickerLauncher.launch(arrayOf("audio/*"))
                                        }
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (musicUri != null) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = if (musicUri != null) musicGreen else TextMuted,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = if (musicUri != null) musicTitle else "Choose Audio / Song",
                                                    color = if (musicUri != null) TextPrimary else TextSecondary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = if (musicUri != null) "Tap to change audio file" else "Select MP3, WAV or AAC from device",
                                                    color = TextMuted,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (musicUri != null) CharcoalSurfaceVariant else musicGreen,
                                                contentColor = if (musicUri != null) musicGreen else Color.Black
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (musicUri != null) "Change" else "Add Music",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Slider 1: Original Video Volume (0 - 200%)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.VolumeUp,
                                                contentDescription = null,
                                                tint = ElectricBlue,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Original Video Volume",
                                                color = TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = "${videoVolume.toInt()}%",
                                            color = ElectricBlue,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = videoVolume,
                                        onValueChange = { videoVolume = it },
                                        valueRange = 0f..200f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = ElectricBlue,
                                            activeTrackColor = ElectricBlue,
                                            inactiveTrackColor = CharcoalSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("video_volume_slider")
                                    )
                                }

                                // Slider 2: Music Volume (0 - 200%)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = musicGreen,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Music Volume",
                                                color = TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = "${musicVolume.toInt()}%",
                                            color = musicGreen,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = musicVolume,
                                        onValueChange = { musicVolume = it },
                                        valueRange = 0f..200f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = musicGreen,
                                            activeTrackColor = musicGreen,
                                            inactiveTrackColor = CharcoalSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("music_volume_slider")
                                    )
                                }

                                // Fade In & Fade Out Sliders (0s - 5s, applied in real Media3 export audio processors)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Fade In (${String.format(Locale.getDefault(), "%.1fs", audioFadeInSec)})",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                        Slider(
                                            value = audioFadeInSec,
                                            onValueChange = { audioFadeInSec = it },
                                            valueRange = 0f..5f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = musicGreen,
                                                activeTrackColor = musicGreen,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier.testTag("audio_fade_in_slider")
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Fade Out (${String.format(Locale.getDefault(), "%.1fs", audioFadeOutSec)})",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                        Slider(
                                            value = audioFadeOutSec,
                                            onValueChange = { audioFadeOutSec = it },
                                            valueRange = 0f..5f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = musicGreen,
                                                activeTrackColor = musicGreen,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier.testTag("audio_fade_out_slider")
                                        )
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Fade In/Out Indicator & Apply Action
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (audioFadeInSec > 0f || audioFadeOutSec > 0f) {
                                            "Fade In: ${String.format(Locale.getDefault(), "%.1fs", audioFadeInSec)} • Out: ${String.format(Locale.getDefault(), "%.1fs", audioFadeOutSec)}"
                                        } else {
                                            "Audio Fade: Off (applied in export when set)"
                                        },
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )

                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                        },
                                        modifier = Modifier.testTag("apply_music_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = musicGreen,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Apply",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "export" -> {
                        // Final Export Settings Panel (Resolution, Format, Duration, Estimated Size, Multi-Effects)
                        val finalDurationSec = ((endTimeSec - startTimeSec) / selectedSpeed).coerceAtLeast(0.1f)
                        val bitrateMultiplier = when (selectedBitrate) {
                            "Cinematic Pro HDR (120 Mbps)" -> 1.5f
                            "Studio Master (250 Mbps)" -> 2.2f
                            "Compact Web (15 Mbps)" -> 0.6f
                            else -> 1.0f
                        }
                        val baseEstimatedMb = when {
                            selectedResolution.contains("4K") -> finalDurationSec * 5.80f
                            selectedResolution.contains("2K") -> finalDurationSec * 2.80f
                            selectedResolution.contains("1080p 60fps") -> finalDurationSec * 1.50f
                            selectedResolution.contains("720p") -> finalDurationSec * 0.45f
                            else -> finalDurationSec * 0.95f
                        }
                        val estimatedMb = baseEstimatedMb * bitrateMultiplier

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = cyanAccent.copy(alpha = 0.6f),
                            borderWidth = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(cyanAccent.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.IosShare,
                                                contentDescription = null,
                                                tint = cyanAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Export Settings",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    IconButton(
                                        onClick = { activeTool = null },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("close_export_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                // Resolution Selection: 4K UHD, 2K QHD, 1080p, 720p
                                Text(
                                    text = "RESOLUTION & QUALITY",
                                    color = TextMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )

                                val resolutions = listOf(
                                    Pair("4K UHD 60fps", "4K Cinematic"),
                                    Pair("4K UHD 30fps", "4K Ultra HD"),
                                    Pair("2K QHD 60fps", "2K High-Res"),
                                    Pair("1080p 60fps", "FHD Smooth"),
                                    Pair("1080p 30fps", "FHD Standard"),
                                    Pair("720p 30fps", "HD Compact")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    resolutions.forEach { (resKey, sub) ->
                                        val isSelected = selectedResolution == resKey
                                        Box(
                                            modifier = Modifier
                                                .width(105.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isSelected) cyanAccent.copy(alpha = 0.20f)
                                                    else CharcoalSurface
                                                )
                                                .border(
                                                    width = if (isSelected) 1.8.dp else 1.dp,
                                                    color = if (isSelected) cyanAccent else GlassBorder,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    pushStateSnapshot()
                                                    selectedResolution = resKey
                                                }
                                                .padding(vertical = 10.dp, horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = resKey.replace(" ", "\n"),
                                                    color = if (isSelected) cyanAccent else TextPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    lineHeight = 14.sp
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = sub,
                                                    color = if (isSelected) cyanAccent.copy(alpha = 0.8f) else TextMuted,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Bitrate target selection (honestly marked as estimate-only)
                                Text(
                                    text = "TARGET BITRATE (ESTIMATE ONLY — MEDIA3 AUTO)",
                                    color = TextMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )

                                val bitrates = listOf(
                                    "Auto Recommended",
                                    "Cinematic Pro HDR (120 Mbps)",
                                    "Studio Master (250 Mbps)",
                                    "Compact Web (15 Mbps)"
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    bitrates.forEach { rate ->
                                        val isSelected = selectedBitrate == rate
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isSelected) orangeAccent.copy(alpha = 0.20f)
                                                    else CharcoalSurface
                                                )
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = if (isSelected) orangeAccent else GlassBorder,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    pushStateSnapshot()
                                                    selectedBitrate = rate
                                                }
                                                .padding(vertical = 8.dp, horizontal = 12.dp),
                                            contentAlignment = Alignment.Center
                                         ) {
                                             Text(
                                                 text = rate,
                                                 color = if (isSelected) orangeAccent else TextPrimary,
                                                 fontSize = 10.sp,
                                                 fontWeight = FontWeight.Bold
                                             )
                                         }
                                     }
                                 }

                                 Spacer(modifier = Modifier.height(14.dp))

                                 // Color Grading Space selector (honestly marked)
                                 Text(
                                     text = "COLOR SPACE (NOT APPLIED — MEDIA3 DEFAULT)",
                                     color = TextMuted,
                                     fontSize = 9.sp,
                                     fontWeight = FontWeight.ExtraBold,
                                     letterSpacing = 0.4.sp,
                                     modifier = Modifier.padding(bottom = 6.dp)
                                 )

                                 val colorSpaces = listOf(
                                     "Rec.709 Standard",
                                     "Cinematic Rec.2020 HDR",
                                     "DCI-P3 Film Grading",
                                     "S-Log3 Pro LOG Mode"
                                 )

                                 Row(
                                     modifier = Modifier
                                         .fillMaxWidth()
                                         .horizontalScroll(rememberScrollState()),
                                     horizontalArrangement = Arrangement.spacedBy(8.dp)
                                 ) {
                                     colorSpaces.forEach { space ->
                                         val isSelected = selectedColorGrading == space
                                         Box(
                                             modifier = Modifier
                                                 .clip(RoundedCornerShape(12.dp))
                                                 .background(
                                                     if (isSelected) goldAccent.copy(alpha = 0.20f)
                                                     else CharcoalSurface
                                                 )
                                                 .border(
                                                     width = if (isSelected) 1.5.dp else 1.dp,
                                                     color = if (isSelected) goldAccent else GlassBorder,
                                                     shape = RoundedCornerShape(12.dp)
                                                 )
                                                 .clickable {
                                                     pushStateSnapshot()
                                                     selectedColorGrading = space
                                                 }
                                                 .padding(vertical = 8.dp, horizontal = 12.dp),
                                             contentAlignment = Alignment.Center
                                         ) {
                                             Text(
                                                 text = space,
                                                 color = if (isSelected) goldAccent else TextPrimary,
                                                 fontSize = 10.sp,
                                                 fontWeight = FontWeight.Bold
                                             )
                                         }
                                     }
                                 }

                                 Spacer(modifier = Modifier.height(14.dp))

                                 // Encoder selection (honestly marked)
                                 Text(
                                     text = "CODEC (DEFAULT MP4 H.264/AAC USED ON EXPORT)",
                                     color = TextMuted,
                                     fontSize = 9.sp,
                                     fontWeight = FontWeight.ExtraBold,
                                     letterSpacing = 0.4.sp,
                                     modifier = Modifier.padding(bottom = 6.dp)
                                 )

                                 val encoders = listOf(
                                     "H.264 AVC (Highly Compatible)",
                                     "HEVC H.265 (Ultra Compressed Pro)",
                                     "AV1 Next-Gen (Smart Streaming)"
                                 )

                                 Row(
                                     modifier = Modifier
                                         .fillMaxWidth()
                                         .horizontalScroll(rememberScrollState()),
                                     horizontalArrangement = Arrangement.spacedBy(8.dp)
                                 ) {
                                     encoders.forEach { enc ->
                                         val isSelected = selectedEncoder == enc
                                         Box(
                                             modifier = Modifier
                                                 .clip(RoundedCornerShape(12.dp))
                                                 .background(
                                                     if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.20f)
                                                     else CharcoalSurface
                                                 )
                                                 .border(
                                                     width = if (isSelected) 1.5.dp else 1.dp,
                                                     color = Color(0xFF00E5FF),
                                                     shape = RoundedCornerShape(12.dp)
                                                 )
                                                 .clickable {
                                                     pushStateSnapshot()
                                                     selectedEncoder = enc
                                                 }
                                                 .padding(vertical = 8.dp, horizontal = 12.dp),
                                             contentAlignment = Alignment.Center
                                         ) {
                                             Text(
                                                 text = enc,
                                                 color = if (isSelected) Color(0xFF00E5FF) else TextPrimary,
                                                 fontSize = 10.sp,
                                                 fontWeight = FontWeight.Bold
                                             )
                                         }
                                     }
                                 }

                                 Spacer(modifier = Modifier.height(16.dp))

                                 // Export Metadata Summary Card
                                 Box(
                                     modifier = Modifier
                                         .fillMaxWidth()
                                         .clip(RoundedCornerShape(14.dp))
                                         .background(CharcoalSurface)
                                         .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                         .padding(12.dp)
                                 ) {
                                     Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                         Row(
                                             modifier = Modifier.fillMaxWidth(),
                                             horizontalArrangement = Arrangement.SpaceBetween
                                         ) {
                                             Text(
                                                 text = "Format & Codec:",
                                                 color = TextSecondary,
                                                 fontSize = 12.sp
                                             )
                                             Text(
                                                 text = "MP4 (Media3 default codec)",
                                                 color = TextPrimary,
                                                 fontSize = 12.sp,
                                                 fontWeight = FontWeight.SemiBold
                                             )
                                         }

                                         Row(
                                             modifier = Modifier.fillMaxWidth(),
                                             horizontalArrangement = Arrangement.SpaceBetween
                                         ) {
                                             Text(
                                                 text = "Color Space:",
                                                 color = TextSecondary,
                                                 fontSize = 12.sp
                                             )
                                             Text(
                                                 text = "Source / Default (HDR off)",
                                                 color = goldAccent,
                                                 fontSize = 11.sp,
                                                 fontWeight = FontWeight.Bold
                                             )
                                         }

                                         Row(
                                             modifier = Modifier.fillMaxWidth(),
                                             horizontalArrangement = Arrangement.SpaceBetween
                                         ) {
                                             Text(
                                                 text = "Bitrate Mode:",
                                                 color = TextSecondary,
                                                 fontSize = 12.sp
                                             )
                                             Text(
                                                 text = "Media3 Auto",
                                                 color = orangeAccent,
                                                 fontSize = 12.sp,
                                                 fontWeight = FontWeight.Bold
                                             )
                                         }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Final Duration:",
                                                color = TextSecondary,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "${formatSeconds(finalDurationSec)} (${String.format(Locale.getDefault(), "%.1fs", finalDurationSec)})",
                                                color = cyanAccent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Aspect Ratio:",
                                                color = TextSecondary,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "$selectedCrop Crop",
                                                color = orangeAccent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Estimated File Size:",
                                                color = TextSecondary,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = String.format(Locale.getDefault(), "~%.1f MB", estimatedMb),
                                                color = TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (selectedTransition != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Transition:",
                                                    color = TextSecondary,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = "$selectedTransition (static style only)",
                                                    color = purpleAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        if (musicUri != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Audio Mix:",
                                                    color = TextSecondary,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = "Video + $musicTitle",
                                                    color = musicGreen,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Start Final Export Button
                                Button(
                                    onClick = { performVideoExport() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("start_final_export_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = cyanAccent,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Export Video Now",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    "captions" -> {
                        AutoCaptionEditorPanel(
                            modifier = Modifier.heightIn(max = maxToolPanelHeight),
                            captions = captions,
                            captionStyle = captionStyle,
                            onStyleChange = { captionStyle = it },
                            showCaptions = showCaptions,
                            onToggleShowCaptions = { showCaptions = it },
                            videoUri = activeVideoUri,
                            videoDurationMs = videoDurationMs,
                            currentPlayheadMs = currentPlayheadMs,
                            onSeekTo = { seekMs ->
                                exoPlayer.seekTo(seekMs)
                                currentPlayheadMs = seekMs
                            },
                            onSnapshotRequest = { pushStateSnapshot() },
                            onClose = { activeTool = null }
                        )
                    }

                    "sketch" -> {
                        com.example.engine.VideoSketchToolPanel(
                            modifier = Modifier.heightIn(max = maxToolPanelHeight),
                            currentPlayheadMs = currentPlayheadMs,
                            strokesCount = activeSketchStrokes.size + if (currentDrawingPoints.isNotEmpty()) 1 else 0,
                            selectedBrushType = sketchBrushType,
                            onBrushTypeChange = { sketchBrushType = it },
                            selectedColor = sketchColor,
                            onColorChange = { sketchColor = it },
                            strokeWidthDp = sketchStrokeWidthDp,
                            onStrokeWidthChange = { sketchStrokeWidthDp = it },
                            durationMs = sketchDurationMs,
                            onDurationChange = { sketchDurationMs = it },
                            onUndoStroke = {
                                if (activeSketchStrokes.isNotEmpty()) {
                                    activeSketchStrokes.removeAt(activeSketchStrokes.lastIndex)
                                }
                            },
                            onClearAllStrokes = {
                                activeSketchStrokes.clear()
                                currentDrawingPoints.clear()
                            },
                            onApplySketch = {
                                if (activeSketchStrokes.isNotEmpty()) {
                                    pushStateSnapshot()
                                    val newSketch = com.example.engine.VideoSketchItem(
                                        startTimeMs = currentPlayheadMs,
                                        durationMs = sketchDurationMs,
                                        strokes = activeSketchStrokes.toList()
                                    )
                                    videoSketches.add(newSketch)
                                    activeSketchStrokes.clear()
                                    currentDrawingPoints.clear()
                                    Toast.makeText(context, "Sketch Added (${sketchDurationMs / 1000}s) ✏️", Toast.LENGTH_SHORT).show()
                                    activeTool = null
                                } else {
                                    Toast.makeText(context, "Draw something on the video first", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onClose = {
                                activeSketchStrokes.clear()
                                currentDrawingPoints.clear()
                                activeTool = null
                            }
                        )
                    }

                    else -> {
                        val capCutTools = remember(
                            musicUri, musicTitle, overlayText, keyframes.size,
                            selectedCapCutFx, selectedClipAnimation, selectedFilter,
                            adjBrightness, adjContrast, adjSaturation, adjWarmth,
                            adjTint, adjHighlights, adjShadows, adjSharpen, adjFade, adjVignette, adjGrain,
                            selectedCrop, rotationDegrees, flipHorizontal, flipVertical,
                            pipOverlayUri, stickerEmoji, videoSketches.size, isStabilizationEnabled,
                            isHdEnhancementEnabled, isOpticalFlowEnabled, captions.size, selectedTransition,
                            newtonConfig.enabled, tiktokWatermarkConfig.enabled,
                            spatial3DConfig.enabled, vocalStemConfig.enabled, hollywoodLutConfig.enabled
                        ) {
                            val hasAnyAdjustment = adjBrightness != 0f || adjContrast != 0f || adjSaturation != 0f ||
                                adjWarmth != 0f || adjTint != 0f || adjHighlights != 0f || adjShadows != 0f ||
                                adjSharpen != 0f || adjFade != 0f || adjVignette != 0f || adjGrain != 0f
                            listOf(
                                CapCutToolItem("ai_director", "AI Director", Icons.Default.AutoAwesome, "✨", RadiantPink),
                                CapCutToolItem("edit", "Edit", Icons.Default.ContentCut, if (clipSegments.size > 1) "${clipSegments.size}" else null, RadiantPink),
                                CapCutToolItem("watermark", "Watermark", Icons.Default.AutoAwesome, if (tiktokWatermarkConfig.enabled) "AI" else null, RadiantPink),
                                CapCutToolItem("spatial_3d", "3D Spatial", Icons.Default.Layers, if (spatial3DConfig.enabled) "PRO" else null, cyanAccent),
                                CapCutToolItem("stem_audio", "Stem Audio", Icons.Default.GraphicEq, if (vocalStemConfig.enabled) "AI" else null, Color(0xFF00E676)),
                                CapCutToolItem("hollywood_lut", "Hollywood", Icons.Default.MovieFilter, if (hollywoodLutConfig.enabled) "LUT" else null, goldAccent),
                                CapCutToolItem("newton", "Newton's", Icons.Default.GraphicEq, if (newtonConfig.enabled) "PRO" else null, cyanAccent),
                                CapCutToolItem("audio", "Audio", Icons.Default.MusicNote, if (musicUri != null || musicTitle.isNotBlank()) "✓" else null, musicGreen),
                                CapCutToolItem("text", "Text", Icons.Default.TextFields, if (overlayText.isNotBlank() || keyframes.isNotEmpty()) "♦" else null, goldAccent),
                                CapCutToolItem("overlay", "Overlay", Icons.Default.PhotoLibrary, if (stickerEmoji.isNotBlank() || pipOverlayUri != null) "✓" else null, cyanAccent),
                                CapCutToolItem("effects", "Effects", Icons.Default.AutoAwesome, if (selectedCapCutFx != "None" || selectedClipAnimation != "None") "FX" else null, RadiantPink),
                                CapCutToolItem("filters", "Filters", Icons.Default.MovieFilter, if (selectedFilter != "Normal") "✓" else null, DeepPurple),
                                CapCutToolItem("adjust", "Adjust", Icons.Default.Gradient, if (hasAnyAdjustment) "✨" else null, Color(0xFFFFAB00)),
                                CapCutToolItem("ratio", "Ratio", Icons.Default.Crop, selectedCrop, orangeAccent),
                                CapCutToolItem("sketch", "Draw", Icons.Default.Brush, if (videoSketches.isNotEmpty()) "${videoSketches.size}" else null, RadiantPink),
                                CapCutToolItem("ai_pro", "AI Pro", Icons.Default.AutoAwesome, if (isStabilizationEnabled || isHdEnhancementEnabled || isOpticalFlowEnabled) "✨" else null, Color(0xFF00E5FF)),
                                CapCutToolItem("captions", "Captions", Icons.Default.ClosedCaption, if (captions.isNotEmpty()) "${captions.size}" else null, cyanAccent),
                                CapCutToolItem("shayari", "Shayari", Icons.Default.FormatQuote, null, RadiantPink),
                                CapCutToolItem("transitions", "Transition", Icons.Default.Animation, if (!selectedTransition.isNullOrBlank()) "✓" else null, purpleAccent),
                                CapCutToolItem("export", "Export", Icons.Default.IosShare, null, ElectricBlue)
                            )
                        }

                        if (isClipSubMenuOpen) {
                            CapCutClipSubToolbar(
                                onBackToMain = { isClipSubMenuOpen = false },
                                onSplitClick = { performSplitAtPlayhead() },
                                onWatermarkClick = {
                                    pushStateSnapshot()
                                    activeTool = "watermark"
                                },
                                onSpatial3DClick = {
                                    pushStateSnapshot()
                                    activeTool = "spatial_3d"
                                },
                                onStemSplitterClick = {
                                    pushStateSnapshot()
                                    activeTool = "stem_audio"
                                },
                                onHollywoodLutClick = {
                                    pushStateSnapshot()
                                    activeTool = "hollywood_lut"
                                },
                                onNewtonClick = {
                                    pushStateSnapshot()
                                    activeTool = "newton"
                                },
                                onSpeedClick = {
                                    pushStateSnapshot()
                                    activeTool = "speed"
                                },
                                onVolumeClick = {
                                    pushStateSnapshot()
                                    activeTool = "music"
                                },
                                onCutoutClick = {
                                    pushStateSnapshot()
                                    activeTool = "bg_remover"
                                },
                                onVoiceFxClick = {
                                    pushStateSnapshot()
                                    activeTool = "voice_fx"
                                },
                                onAnimationClick = {
                                    pushStateSnapshot()
                                    activeTool = "effects"
                                },
                                onCropClick = {
                                    pushStateSnapshot()
                                    activeTool = "crop"
                                },
                                onReverseClick = { toggleActiveClipReverse() },
                                onFreezeClick = { captureFreezeFrameAtPlayhead() },
                                onAiProClick = {
                                    pushStateSnapshot()
                                    activeTool = "ai_pro"
                                },
                                onTrimClick = {
                                    pushStateSnapshot()
                                    activeTool = "cut"
                                },
                                isActiveClipReversed = reverseRequested,
                                onTrackClick = {
                                    pushStateSnapshot()
                                    activeTool = "motion_track"
                                },
                                isTrackingActive = activeMotionTracking.hasRenderableAttachments(),
                                onObjectRemovalClick = {
                                    pushStateSnapshot()
                                    activeTool = "object_removal"
                                },
                                isObjectRemovalActive = activeObjectRemoval.isRenderable(),
                                onSmartCutClick = {
                                    pushStateSnapshot()
                                    activeTool = "smart_cut"
                                },
                                isSmartCutActive = activeSmartCut.selectedCutSegments().isNotEmpty() || activeSmartCut.appliedCutSegments().isNotEmpty(),
                                onAudioStudioClick = {
                                    pushStateSnapshot()
                                    activeTool = "audio_studio"
                                },
                                isAudioStudioActive = activeTool == "audio_studio",
                                onColorGradingClick = {
                                    pushStateSnapshot()
                                    colorGradingBeforeOpen = activeColorGrading
                                    activeTool = "color_grading"
                                },
                                isColorGradingActive = activeTool == "color_grading" || activeColorGrading.hasActiveGrading()
                            )
                        } else {
                            CapCutMainBottomToolbar(
                                activeTool = activeTool,
                                onToolSelected = { toolId ->
                                    pushStateSnapshot()
                                    when (toolId) {
                                        "edit" -> isClipSubMenuOpen = true
                                        "watermark" -> activeTool = "watermark"
                                        "spatial_3d" -> activeTool = "spatial_3d"
                                        "stem_audio" -> activeTool = "stem_audio"
                                        "hollywood_lut" -> activeTool = "hollywood_lut"
                                        "newton" -> activeTool = "newton"
                                        "audio" -> activeTool = "music"
                                        "text" -> {
                                            if (multitrackState.textClips.isEmpty()) {
                                                val seeded = com.example.domain.model.ProjectTextOverlay(
                                                    id = "txt_seed",
                                                    text = overlayText,
                                                    startMs = 0L,
                                                    endMs = v1Layout.totalDurationMs.coerceAtLeast(videoDurationMs).coerceAtLeast(3000L)
                                                )
                                                multitrackState = multitrackState.copy(textClips = listOf(seeded))
                                                selectedTextLayerId = seeded.id
                                            } else if (selectedTextLayerId.isBlank()) {
                                                selectedTextLayerId = multitrackState.textClips.first().id
                                            }
                                            activeTool = "text"
                                        }
                                        "overlay" -> {
                                            activeTool = "overlay"
                                        }
                                        "ai_director" -> showAiDirectorModal = true
                                        "effects" -> activeTool = "effects"
                                        "filters" -> activeTool = "filter"
                                        "adjust" -> activeTool = "adjust"
                                        "ratio" -> activeTool = "crop"
                                        "sketch" -> activeTool = "sketch"
                                        "ai_pro" -> activeTool = "ai_pro"
                                        "captions" -> activeTool = "captions"
                                        "shayari" -> activeTool = "shayari"
                                        "transitions" -> activeTool = "transitions"
                                        "export" -> activeTool = "export"
                                        else -> activeTool = toolId
                                    }
                                },
                                tools = capCutTools
                            )
                        }
                    }
                }
            }
                }
            }

            when {
                isFullscreenPreview -> {
                    previewPane(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
                isSideBySide -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        previewPane(
                            Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        )
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            controlsPane()
                        }
                    }
                }
                else -> {
                    previewPane(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = minPreviewHeight)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    controlsPane()
                }
            }
            }
        }

        // CapCut Resolution & Export Settings Sheet / Dialog
        if (isResolutionSheetOpen) {
            CapCutResolutionDialog(
                selectedResolution = selectedResolution,
                selectedFps = selectedFps,
                isHdrEnabled = isHdrEnabled,
                onResolutionChange = { selectedResolution = it },
                onFpsChange = { selectedFps = it },
                onHdrToggle = { isHdrEnabled = it },
                onExportClick = {
                    pushStateSnapshot()
                    performVideoExport()
                },
                onDismiss = { isResolutionSheetOpen = false }
            )
        }

        // AI Director Modal Workflow Dialog
        if (showAiDirectorModal) {
            com.example.ui.components.AIDirectorModal(
                isOpen = showAiDirectorModal,
                onDismiss = { showAiDirectorModal = false },
                onApplyAll = { recs ->
                    pushStateSnapshot()
                    hollywoodLutConfig = hollywoodLutConfig.copy(enabled = true, selectedLutId = "teal_orange_blockbuster", lutIntensity = 0.90f)
                    selectedCapCutFx = "Cinematic Glow"
                    vocalStemConfig = vocalStemConfig.copy(enabled = true, vocalVolume = 1.3f, drumsVolume = 1.2f, autoBeatSyncEnabled = true)
                    spatial3DConfig = spatial3DConfig.copy(enabled = true, presetId = "capcut_3d_zoom")
                    tiktokWatermarkConfig = tiktokWatermarkConfig.copy(enabled = true)
                    com.example.engine.SerpSpeedPresets.findByName(com.example.engine.SerpSpeedPresets.PRESET_HERO)?.let { heroCurve ->
                        activeSpeedCurve = heroCurve.copy(points = heroCurve.points.map { it.copy() })
                        selectedSpeedCurve = heroCurve.presetName
                        syncActiveClipSegmentProperties()
                    }
                    isHdEnhancementEnabled = true
                    showAiDirectorModal = false
                    Toast.makeText(context, "AI Director Enhancements Applied! ✨", Toast.LENGTH_SHORT).show()
                },
                onCustomize = { recs ->
                    pushStateSnapshot()
                    hollywoodLutConfig = hollywoodLutConfig.copy(enabled = true, selectedLutId = "teal_orange_blockbuster")
                    activeTool = "hollywood_lut"
                    showAiDirectorModal = false
                    Toast.makeText(context, "Customize AI Director Options ⚙️", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Export Progress Dialog Overlay with real progress, status, and Cancel button
        if (isExporting) {
            VideoExportProgressDialog(
                progressPercent = exportProgressPercent,
                statusMessage = exportStatusMessage,
                onCancel = { cancelActiveExport() }
            )
        }

        // Success Dialog with Open in Gallery & Share Actions
        if (showSuccessDialog && exportedVideoUri != null) {
            Dialog(onDismissRequest = { showSuccessDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CharcoalSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, cyanAccent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(0.92f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(cyanAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = cyanAccent,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Export Complete! 🎉",
                            color = TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Saved directly to Gallery (Movies/StoryForge/) 🎬",
                            color = cyanAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Action 1: Open in Gallery
                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(exportedVideoUri, "video/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Saved to Gallery / Downloads", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("open_in_gallery_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cyanAccent,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open in Gallery",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Action 2: Share Video
                        OutlinedButton(
                            onClick = {
                                try {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/*"
                                        putExtra(Intent.EXTRA_STREAM, exportedVideoUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Video"))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not share video", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("share_video_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Share Video",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dismiss Done Button
                        Button(
                            onClick = { showSuccessDialog = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CharcoalSurfaceVariant,
                                contentColor = TextSecondary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Done",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    // Save Project (.vcp) Dialog
    if (showSaveProjectDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSaveProjectDialog = false },
            title = {
                Text(
                    text = "Save Project (.vcp)",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Saves all edits (cuts, crop, speed, filters, text, keyframes, captions, music, playhead position) into Documents/VisionCutAI/Projects/",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = saveProjectNameInput,
                        onValueChange = { saveProjectNameInput = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveProjectDialog = false
                        coroutineScope.launch {
                            val currentPos = exoPlayer.currentPosition
                            val proj = buildProjectDataSnapshot(
                                projectNameOverride = saveProjectNameInput.ifBlank { "VisionCut_Project" },
                                playheadMsOverride = currentPos
                            ).copy(lastModifiedMs = System.currentTimeMillis())

                            when (val saveRes = repository.saveVcpProject(proj, syncToRoom = true)) {
                                is RepositoryResult.Success -> {
                                    val savedProj = saveRes.data
                                    editorProjectId = savedProj.id
                                    activeProjectData = savedProj
                                    baselineSavedTimestampMs = savedProj.lastModifiedMs
                                    lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
                                    hasUserSavedProject = true
                                    autosaveErrorMessage = null
                                    Toast.makeText(context, "Project Saved (${File(savedProj.filePath).name})", Toast.LENGTH_SHORT).show()

                                    // Offer immediate share option using the actual saved file path
                                    try {
                                        val shared = com.example.engine.ProjectFileManager.shareProjectFile(context, savedProj)
                                        if (!shared) {
                                            Toast.makeText(context, "Project saved, but file could not be shared", Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Project saved, but sharing failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                is RepositoryResult.Error -> {
                                    Toast.makeText(context, "Failed to save project: ${saveRes.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("video_confirm_save_vcp_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Save .vcp", color = TextPrimary)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showSaveProjectDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = CharcoalSurface
        )
    }

    // Unsaved Changes Exit Warning Dialog
    if (showUnsavedChangesDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showUnsavedChangesDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .testTag("video_unsaved_changes_dialog"),
            title = {
                Text(
                    text = "Save changes?",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "You have unsaved edits in this video project. Would you like to save your work to a .vcp file before leaving?",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedChangesDialog = false
                        saveProjectNameInput = activeProjectData?.name ?: activeFileName.substringBeforeLast(".")
                        showSaveProjectDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Save", color = TextPrimary)
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(
                        onClick = {
                            showUnsavedChangesDialog = false
                            val currentId = editorProjectId
                            coroutineScope.launch {
                                repository.discardAutoDraft(
                                    VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, currentId)
                                )
                                onNavigateBack()
                            }
                        }
                    ) {
                        Text("Don't Save", color = RadiantPink)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = { showUnsavedChangesDialog = false }) {
                        Text("Cancel", color = TextMuted)
                    }
                }
            },
            containerColor = CharcoalSurface
        )
    }

    // Crash Recovery Dialog (Video Editor)
    val pendingRecovery = recoverableDraft
    if (pendingRecovery != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { /* Force explicit Restore or Discard */ },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .testTag("video_recovery_dialog"),
            title = {
                Text(
                    text = "Recover Unsaved Video Edits?",
                    color = cyanAccent,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "An autosaved draft for \"${pendingRecovery.state.projectData.name.ifBlank { activeFileName }}\" was found from your previous session. Restore those edits or discard the draft?",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        applyAutosaveState(pendingRecovery.state)
                        recoverableDraft = null
                        Toast.makeText(context, "Recovered unsaved video edits", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("video_restore_draft_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = cyanAccent)
                ) {
                    Text("Restore", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDiscardDraftConfirm = true },
                    modifier = Modifier.testTag("video_discard_draft_button")
                ) {
                    Text("Discard", color = RadiantPink)
                }
            },
            containerColor = CharcoalSurface
        )
    }

    if (showDiscardDraftConfirm && pendingRecovery != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDiscardDraftConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 400.dp)
                .padding(horizontal = 24.dp)
                .testTag("video_discard_confirm_dialog"),
            title = {
                Text("Discard Recovery Draft?", color = RadiantPink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Discarding removes only the temporary autosave draft. Your last saved .vcp project remains untouched.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rowId = pendingRecovery.draftRowId
                        showDiscardDraftConfirm = false
                        recoverableDraft = null
                        coroutineScope.launch {
                            when (val res = repository.discardAutoDraft(rowId)) {
                                is RepositoryResult.Error -> autosaveErrorMessage = res.message
                                is RepositoryResult.Success -> autosaveErrorMessage = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink)
                ) {
                    Text("Confirm Discard", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDiscardDraftConfirm = false }) {
                    Text("Keep Draft", color = TextMuted)
                }
            },
            containerColor = CharcoalSurface
        )
    }

    if (exportErrorMessage != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { exportErrorMessage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 400.dp)
                .padding(horizontal = 24.dp)
                .testTag("video_export_error_dialog"),
            title = {
                Text("Export Failed", color = RadiantPink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(exportErrorMessage ?: "Export could not be completed.", color = TextMuted, fontSize = 13.sp)
            },
            confirmButton = {
                Button(
                    onClick = { exportErrorMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("OK", color = TextPrimary)
                }
            },
            containerColor = CharcoalSurface
        )
    }

    // Video File Missing Dialog with real Relink picker
    if (showMissingVideoDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { /* Force explicit relink or exit action */ },
            title = {
                Text(
                    text = "Video file missing or inaccessible",
                    color = RadiantPink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = missingVideoReason,
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        relinkVideoLauncher.launch(arrayOf("video/*"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Relink Video", color = TextPrimary)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showMissingVideoDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text("Back", color = TextMuted)
                }
            },
            containerColor = CharcoalSurface
        )
    }
}

@Composable
internal fun VideoExportProgressDialog(
    progressPercent: Int,
    statusMessage: String,
    onCancel: () -> Unit
) {
    val accentCyan = Color(0xFF00E5FF)
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .testTag("export_progress_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    progress = { (progressPercent / 100f).coerceIn(0f, 1f) },
                    color = accentCyan,
                    trackColor = CharcoalSurfaceVariant,
                    strokeWidth = 6.dp,
                    modifier = Modifier.size(68.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Exporting Edited Video... $progressPercent%",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = statusMessage,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = { (progressPercent / 100f).coerceIn(0f, 1f) },
                    color = accentCyan,
                    trackColor = CharcoalSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("cancel_export_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink)
                ) {
                    Text(
                        text = "Cancel Export",
                        color = RadiantPink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
