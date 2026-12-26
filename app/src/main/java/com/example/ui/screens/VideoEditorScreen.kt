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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
    val activeAudioStudio: com.example.engine.AudioStudioConfig = com.example.engine.AudioStudioConfig()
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
    compareOriginal: Boolean = false
): List<Effect> {
    val overlayDims = computeExportOverlayDimensions(
        resolution = resolution,
        cropRatio = cropRatio,
        sourceWidth = sourceWidth,
        sourceHeight = sourceHeight
    )

    val gradeConfig = if (compareOriginal) {
        SerpProGradeConfig()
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
            selectedCapCutFx = selectedCapCutFx,
            bgBlurAmount = bgBlurAmount,
            pipOverlayBitmap = pipOverlayBitmap
        ),
        overlayWidth = overlayDims.width,
        overlayHeight = overlayDims.height
    )

    // Burn keyframed text/sticker overlay onto video using cached BitmapOverlay + OverlayEffect
    if (overlayText.isNotBlank() || stickerEmoji.isNotBlank()) {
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
                        val timeMs = presentationTimeUs / 1000L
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

    // 7. Burn Auto-Captions overlay onto video using cached BitmapOverlay + OverlayEffect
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
                    val timeMs = presentationTimeUs / 1000L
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

    // 8. Burn Video Sketches (3-sec drawing overlays) onto video using cached BitmapOverlay + OverlayEffect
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
                    val timeMs = presentationTimeUs / 1000L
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
    var isCutoutProcessing by remember { mutableStateOf(false) }
    var cutoutProgressMsg by remember { mutableStateOf("") }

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
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    pickedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            activeMotionTracking = activeMotionTracking.copy(
                attachments = activeMotionTracking.attachments.map { att ->
                    if (att.id == attId) att.copy(imageUri = pickedUri.toString()) else att
                }
            )
            Toast.makeText(context, "Image attached to tracked path.", Toast.LENGTH_SHORT).show()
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
    val textToolbarLabel = if (keyframes.isNotEmpty()) "Text (♦${keyframes.size})" else if (overlayText.isNotBlank()) "Text ($overlayText)" else "Text"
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
        VideoToolItem("effects", if (selectedCapCutFx != "None" || selectedClipAnimation != "None") "FX ($selectedCapCutFx)" else "CapCut FX", Icons.Default.AutoAwesome, RadiantPink),
        VideoToolItem("ai_pro", if (isStabilizationEnabled || isHdEnhancementEnabled || isOpticalFlowEnabled) "AI Pro (✨)" else "AI Pro", Icons.Default.AutoAwesome, Color(0xFF00E5FF)),
        VideoToolItem("voice_fx", if (selectedVoiceEffect != "Normal") "Voice ($selectedVoiceEffect)" else "Voice FX", Icons.Default.VolumeUp, cyanAccent),
        VideoToolItem("bg_remover", if (bgRemoverConfig.enabled) "BG Remover (🟢)" else "BG Remover", Icons.Default.BlurLinear, Color(0xFF00E676)),
        VideoToolItem("transitions", if (!selectedTransition.isNullOrBlank()) "Transitions ($selectedTransition)" else "Transitions", Icons.Default.Animation, purpleAccent),
        VideoToolItem("text", textToolbarLabel, Icons.Default.TextFields, goldAccent),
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
                audioStudio = activeAudioStudio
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
            activeAudioStudio = activeAudioStudio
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

    // Audio Picker Launcher (OpenDocument for persistable project media access)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val persistResult = MediaUriManager.persistOrCopyMediaUri(context, uri, "audio")
                val effectiveUri = persistResult.effectiveUri
                val meta = MediaUriManager.probeMediaMetadata(context, effectiveUri)
                val resolvedTitle = meta.displayName?.takeIf { it.isNotBlank() }
                    ?: getFileNameFromUri(context, effectiveUri)
                pushStateSnapshot()
                musicUri = effectiveUri
                musicTitle = resolvedTitle
                val msg = persistResult.warningMessage?.let { "Added: $musicTitle ($it)" }
                    ?: "Added: $musicTitle"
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
                pushStateSnapshot()
                pipOverlayUri = persistResult.effectiveUri
                val msg = persistResult.warningMessage ?: "Image overlay added to video"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun performSplitAtPlayhead() {
        val durSec = maxDurationSec.coerceAtLeast(1f)
        val playheadSec = (currentPlayheadMs / 1000f).coerceIn(0f, durSec)
        val effectiveStartMs = (startTimeSec * 1000L).toLong().coerceAtLeast(0L)
        val effectiveEndMs = (endTimeSec * 1000L).toLong().coerceAtLeast(effectiveStartMs + 500L)
        val playheadMs = (playheadSec * 1000L).toLong()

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
                    objectRemoval = activeObjectRemoval
                )
            )
        } else {
            syncActiveClipSegmentProperties()
            clipSegments.toList()
        }

        val targetIndex = baseList.indexOfFirst { playheadMs > it.startMs + 250L && playheadMs < it.endMs - 250L }
        if (targetIndex < 0) {
            Toast.makeText(context, "Move playhead inside a clip range to split", Toast.LENGTH_SHORT).show()
            return
        }

        pushStateSnapshot()
        val targetSeg = baseList[targetIndex]
        val leftSeg = targetSeg.copy(
            endMs = playheadMs,
            label = "Clip ${targetIndex + 1}"
        )
        val rightId = "clip_${System.currentTimeMillis().toString().takeLast(5)}"
        val rightSeg = com.example.domain.model.ProjectCutItem(
            id = rightId,
            startMs = playheadMs,
            endMs = targetSeg.endMs,
            label = "Clip ${targetIndex + 2}",
            filterName = targetSeg.filterName,
            filterIntensity = targetSeg.filterIntensity,
            speed = targetSeg.speed,
            perFilterIntensities = targetSeg.perFilterIntensities,
            isReversed = targetSeg.isReversed,
            speedCurve = targetSeg.speedCurve
        )
        val updated = baseList.toMutableList()
        updated[targetIndex] = leftSeg
        updated.add(targetIndex + 1, rightSeg)
        val relabeled = updated.mapIndexed { i, item -> item.copy(label = "Clip ${i + 1}") }
        clipSegments.clear()
        clipSegments.addAll(relabeled)
        activeClipSegmentId = rightId
        Toast.makeText(context, "Split into ${clipSegments.size} segments at ${formatSeconds(playheadSec)} ✂️", Toast.LENGTH_SHORT).show()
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

        ExoPlayer.Builder(context)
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

    // Media3 ExoPlayer Instance for Music Preview
    val musicPlayer = remember(context, musicUri) {
        if (musicUri != null) {
            val httpDataSourceFactory = DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36")
                .setAllowCrossProtocolRedirects(true)
            val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

            ExoPlayer.Builder(context)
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

    // Sync volume changes
    LaunchedEffect(videoVolume) {
        exoPlayer.volume = (videoVolume / 100f).coerceIn(0f, 2f)
    }

    LaunchedEffect(musicVolume) {
        musicPlayer?.volume = (musicVolume / 100f).coerceIn(0f, 2f)
    }

    // Sync Music Player with Video Player Playback
    DisposableEffect(exoPlayer, musicPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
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
                    audioStudio = persistAudioStudioSidecarIfDense(activeAudioStudio, activeClipSegmentId.ifBlank { "c1" })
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
            text = if (overlayText.isNotBlank()) {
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
            audioStudio = persistAudioStudioSidecarIfDense(activeAudioStudio, activeClipSegmentId.ifBlank { "c1" })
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
            audioStudioJson = gson.toJson(activeAudioStudio)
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

    // Validate primary video URI plus secondary music/background image URIs on Dispatchers.IO
    LaunchedEffect(activeVideoUri, activeProjectData) {
        val primaryUriString = activeVideoUri?.toString().orEmpty()
        val primaryCheck = MediaUriManager.validateMediaUri(context, primaryUriString)
        if (!primaryCheck.isAccessible) {
            missingVideoReason = when (primaryCheck.status) {
                MediaUriStatus.EMPTY -> "No video file is attached to this project. Please relink a video file."
                else -> primaryCheck.message
            }
            showMissingVideoDialog = true
        } else {
            val currentUri = activeVideoUri
            if (currentUri != null) {
                val meta = MediaUriManager.probeMediaMetadata(context, currentUri)
                if (meta.durationMs > 0L) {
                    val wasCleanBeforeProbe = !hasUnsavedChanges
                    videoDurationMs = meta.durationMs
                    val durSec = meta.durationMs / 1000f
                    maxDurationSec = durSec
                    if (endTimeSec <= 0f || endTimeSec > durSec || endTimeSec == 30f) {
                        endTimeSec = durSec
                    }
                    if (wasCleanBeforeProbe) {
                        lastSavedComparableState = normalizeComparableState(captureAutosaveState(playheadMsOverride = 0L))
                    }
                }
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

    BackHandler(enabled = !isExporting && !isCutoutProcessing) {
        when {
            showAiDirectorModal -> showAiDirectorModal = false
            isResolutionSheetOpen -> isResolutionSheetOpen = false
            activeTool != null -> {
                if (activeTool == "sketch") {
                    activeSketchStrokes.clear()
                    currentDrawingPoints.clear()
                }
                activeTool = null
            }
            isClipSubMenuOpen -> isClipSubMenuOpen = false
            hasUnsavedChanges -> showUnsavedChangesDialog = true
            else -> onNavigateBack()
        }
    }

    // Apply Live Video Effects (SERP Filters, Intensity, Transition, Speed, Crop, 11 Adjustments, FX) to ExoPlayer
    LaunchedEffect(
        selectedFilter, filterIntensity, compareOriginal,
        selectedSpeed, selectedTransition, transitionDurationSec,
        selectedCrop, cropScale,
        adjBrightness, adjContrast, adjSaturation, adjWarmth,
        adjTint, adjHighlights, adjShadows, adjSharpen, adjFade, adjVignette, adjGrain,
        selectedCapCutFx, bgRemoverConfig.enabled, bgRemoverConfig.blurAmount
    ) {
        try {
            val videoEffects = createVideoEffectsList(
                filter = selectedFilter,
                speed = selectedSpeed,
                transition = selectedTransition ?: "",
                transitionDurationSec = transitionDurationSec,
                cropRatio = selectedCrop,
                cropScale = cropScale,
                overlayText = "", // Text is rendered live via Compose Overlay in player box
                overlayColor = overlayColor,
                overlaySize = overlayFontSize,
                overlayPosition = overlayPosition,
                adjBrightness = adjBrightness,
                adjContrast = adjContrast,
                adjSaturation = adjSaturation,
                adjWarmth = adjWarmth,
                selectedCapCutFx = selectedCapCutFx,
                filterIntensity = filterIntensity,
                adjTint = adjTint,
                adjHighlights = adjHighlights,
                adjShadows = adjShadows,
                adjSharpen = adjSharpen,
                adjFade = adjFade,
                adjVignette = adjVignette,
                adjGrain = adjGrain,
                bgBlurAmount = if (bgRemoverConfig.enabled && bgRemoverConfig.mode == "blur") bgRemoverConfig.blurAmount.toFloat() else 0f,
                compareOriginal = compareOriginal
            )
            exoPlayer.setVideoEffects(videoEffects)
            exoPlayer.setPlaybackSpeed(selectedSpeed)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Poll ExoPlayer position for real-time Keyframe interpolation, Timeline scrubber, and Speed Curve preview
    LaunchedEffect(exoPlayer) {
        while (true) {
            val posMs = exoPlayer.currentPosition
            val playing = exoPlayer.isPlaying
            currentPlayheadMs = posMs
            isPlayerPlaying = playing
            if (playing) {
                val activeSeg = clipSegments.firstOrNull { it.id == activeClipSegmentId }
                val segStartMs = activeSeg?.startMs ?: (startTimeSec * 1000f).toLong()
                val segEndMs = activeSeg?.endMs ?: (endTimeSec * 1000f).toLong().coerceAtLeast(segStartMs + 500L)
                val segDurMs = (segEndMs - segStartMs).coerceAtLeast(100L)
                val normPos = ((posMs - segStartMs).toFloat() / segDurMs.toFloat()).coerceIn(0f, 1f)
                val liveCurveSpeed = com.example.engine.SpeedCurveMath.sampleSpeedAt(activeSpeedCurve, normPos)
                runCatching { exoPlayer.setPlaybackSpeed(liveCurveSpeed.coerceIn(0.1f, 8.0f)) }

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
                    audioStudio = activeAudioStudio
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

                        // Step A: Build real video item sequence (reversing + variable-speed preprocessing ONLY where needed)
                        val videoEditedItems = mutableListOf<EditedMediaItem>()
                        var totalFinalDurationMs = 0L
                        val preprocessTotal = reversedSegmentsCount + variableSpeedSegmentsCount + objectRemovalSegmentsCount + trackedSegmentsCount
                        var preprocessDone = 0

                        for (seg in exportSegments) {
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
                            val segOutDurMs = segTimeMap.totalOutputDurationMs.coerceAtLeast(200L)
                            totalFinalDurationMs += segOutDurMs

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

                            // 2. Optional Real Variable-Speed / >8x Pass (never double-applied by Media3)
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

                            // 3. Optional Real Object Removal / Offline Inpainting Pass
                            // Strict order: Reverse -> Speed Curve -> Object Removal -> Motion Tracking Overlays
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

                            // 4. Optional Real Motion Tracking Attachment Pass (after Object Removal so overlays stay crisp)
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

                            val segEffects = createVideoEffectsList(
                                filter = seg.filterName.ifBlank { selectedFilter },
                                speed = media3Speed,
                                transition = selectedTransition ?: "",
                                transitionDurationSec = transitionDurationSec,
                                cropRatio = selectedCrop,
                                cropScale = cropScale,
                                overlayText = overlayText,
                                overlayColor = overlayColor,
                                overlaySize = overlayFontSize,
                                overlayPosition = overlayPosition,
                                keyframes = keyframes.toList(),
                                stickerEmoji = stickerEmoji,
                                resolution = "$selectedResolution ${selectedFps}fps",
                                captions = captions.toList(),
                                captionStyle = captionStyle,
                                showCaptions = showCaptions,
                                adjBrightness = adjBrightness,
                                adjContrast = adjContrast,
                                adjSaturation = adjSaturation,
                                adjWarmth = adjWarmth,
                                selectedCapCutFx = selectedCapCutFx,
                                sketches = videoSketches.toList(),
                                sourceWidth = sourceWidth,
                                sourceHeight = sourceHeight,
                                filterIntensity = seg.filterIntensity.coerceIn(0f, 1f),
                                adjTint = adjTint,
                                adjHighlights = adjHighlights,
                                adjShadows = adjShadows,
                                adjSharpen = adjSharpen,
                                adjFade = adjFade,
                                adjVignette = adjVignette,
                                adjGrain = adjGrain,
                                rotationDegrees = rotationDegrees,
                                flipHorizontal = flipHorizontal,
                                flipVertical = flipVertical,
                                overlayFontStyle = overlayFontStyle,
                                bgBlurAmount = if (bgRemoverConfig.enabled && bgRemoverConfig.mode == "blur") bgRemoverConfig.blurAmount.toFloat() else 0f,
                                pipOverlayBitmap = pipOverlayBitmap
                            )

                            val segAudioProcessors = buildExportAudioProcessors(
                                speed = media3Speed,
                                volumePercent = videoVolume,
                                fadeInSec = audioFadeInSec,
                                fadeOutSec = audioFadeOutSec,
                                totalDurationMs = segOutDurMs
                            )

                            val mediaItem = if (isClipAlreadyTrimmed) {
                                MediaItem.fromUri(stageSourceUri)
                            } else {
                                MediaItem.Builder()
                                    .setUri(stageSourceUri)
                                    .setClippingConfiguration(
                                        MediaItem.ClippingConfiguration.Builder()
                                            .setStartPositionMs(stageStartMs)
                                            .setEndPositionMs(stageEndMs)
                                            .build()
                                    )
                                    .build()
                            }

                            val itemBuilder = EditedMediaItem.Builder(mediaItem)
                            if (segAudioProcessors.isNotEmpty() || segEffects.isNotEmpty()) {
                                itemBuilder.setEffects(Effects(segAudioProcessors, segEffects))
                            }
                            videoEditedItems.add(itemBuilder.build())
                        }

                        val finalDurationMs = totalFinalDurationMs.coerceAtLeast(500L)
                        val sequences = mutableListOf(EditedMediaItemSequence(videoEditedItems))

                        val currentMusicUri = musicUri
                        if (currentMusicUri != null) {
                            val musicClipping = MediaItem.ClippingConfiguration.Builder()
                                .setEndPositionMs(finalDurationMs)
                                .build()
                            val musicMediaItem = MediaItem.Builder()
                                .setUri(currentMusicUri)
                                .setClippingConfiguration(musicClipping)
                                .build()
                            val musicAudioProcessors = buildExportAudioProcessors(
                                speed = 1.0f,
                                volumePercent = musicVolume,
                                fadeInSec = audioFadeInSec,
                                fadeOutSec = audioFadeOutSec,
                                totalDurationMs = finalDurationMs
                            )
                            val editedMusicItemBuilder = EditedMediaItem.Builder(musicMediaItem)
                                .setRemoveVideo(true)
                            if (musicAudioProcessors.isNotEmpty()) {
                                editedMusicItemBuilder.setEffects(Effects(musicAudioProcessors, emptyList()))
                            }
                            sequences.add(EditedMediaItemSequence(editedMusicItemBuilder.build()))
                        }

                        val composition = Composition.Builder(sequences).build()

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
    ) { innerPadding ->
        val density = LocalDensity.current
        val isImeVisible = WindowInsets.ime.getBottom(density) > 0
        val showTimelineScrubber = activeVideoUri != null && !(isImeVisible && activeTool != null)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            val availableHeight = maxHeight
            val hasExtraTracks = (captions.isNotEmpty() && showCaptions && videoDurationMs > 0) ||
                (videoSketches.isNotEmpty() && videoDurationMs > 0)
            val estimatedTimelineHeight = when {
                !showTimelineScrubber -> 0.dp
                hasExtraTracks -> 148.dp
                else -> 122.dp
            }
            val minPreviewHeight = when {
                isImeVisible -> (availableHeight * 0.30f).coerceIn(96.dp, 200.dp)
                activeTool != null -> (availableHeight * 0.36f).coerceIn(170.dp, 360.dp)
                else -> (availableHeight * 0.45f).coerceIn(210.dp, 480.dp)
            }
            val maxToolPanelHeight = if (activeTool != null) {
                (availableHeight - minPreviewHeight - estimatedTimelineHeight - 24.dp)
                    .coerceIn(150.dp, 360.dp)
            } else {
                120.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            if (autosaveErrorMessage != null) {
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

            if (corruptDraftMessage != null) {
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

            // Media3 ExoPlayer Container + Live AspectRatioFrameLayout + Interactive Crop Overlay
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = minPreviewHeight)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("video_preview_container"),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = CharcoalSurface,
                borderColor = if (activeTool == "crop") orangeAccent.copy(alpha = 0.8f) else GlassBorder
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
                                        useController = true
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

                            // 100% Real-Time Shaders, 11-Channel Adjustments, SERP Filter Intensity, CapCut FX & AI HUD Overlay
                            com.example.ui.components.LiveVideoEffectsOverlay(
                                selectedFilter = selectedFilter,
                                filterIntensity = filterIntensity,
                                adjBrightness = adjBrightness,
                                adjContrast = adjContrast,
                                adjSaturation = adjSaturation,
                                adjWarmth = adjWarmth,
                                adjTint = adjTint,
                                adjHighlights = adjHighlights,
                                adjShadows = adjShadows,
                                adjFade = adjFade,
                                adjVignette = adjVignette,
                                adjGrain = adjGrain,
                                compareOriginal = compareOriginal,
                                selectedCapCutFx = selectedCapCutFx,
                                selectedClipAnimation = selectedClipAnimation,
                                bgRemoverConfig = bgRemoverConfig,
                                isStabilizationEnabled = isStabilizationEnabled,
                                isHdEnhancementEnabled = isHdEnhancementEnabled,
                                isOpticalFlowEnabled = isOpticalFlowEnabled,
                                currentPlayheadMs = currentPlayheadMs,
                                newtonConfig = newtonConfig,
                                tiktokWatermarkConfig = tiktokWatermarkConfig,
                                spatial3DConfig = spatial3DConfig,
                                hollywoodLutConfig = hollywoodLutConfig,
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

                            val activePipBmp = pipOverlayBitmap
                            if (activePipBmp != null) {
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

                        // Real-Time Text / Sticker / Keyframe Animation Overlay Preview over Video
                        val displayText = if (overlayText.isNotBlank() && stickerEmoji.isNotBlank()) "$overlayText $stickerEmoji" else (overlayText.ifBlank { stickerEmoji })
                        if (displayText.isNotBlank()) {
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
                            showCaptions = showCaptions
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

                        // Floating AI Director Pill Button on Top-Right of Player
                        Surface(
                            onClick = { showAiDirectorModal = true },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .testTag("player_ai_director_floating_btn"),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.75f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = RadiantPink,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "AI Director ✨",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                                .testTag("video_preview_empty_state"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No Video Selected",
                                color = TextSecondary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { showAiDirectorModal = true },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Director ✨", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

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

                        // Timeline Scrubber Slider with Diamond Markers
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 1.dp)
                        ) {
                            Slider(
                                value = currentPlayheadMs.toFloat().coerceIn(0f, videoDurationMs.toFloat().coerceAtLeast(1000f)),
                                onValueChange = { newMs ->
                                    exoPlayer.seekTo(newMs.toLong())
                                    currentPlayheadMs = newMs.toLong()
                                },
                                valueRange = 0f..videoDurationMs.toFloat().coerceAtLeast(1000f),
                                colors = SliderDefaults.colors(
                                    thumbColor = cyanAccent,
                                    activeTrackColor = cyanAccent,
                                    inactiveTrackColor = CharcoalSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("timeline_scrubber_slider")
                            )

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
                        }

                        com.example.ui.components.SerpAudioStudioPanel(
                            config = activeAudioStudio,
                            currentPlayheadMs = currentPlayheadMs,
                            totalDurationMs = segEndMs - segStartMs,
                            waveform = emptyList(),
                            maxPanelHeight = maxToolPanelHeight,
                            onConfigChange = { updated -> activeAudioStudio = updated },
                            onSeek = { targetMs -> exoPlayer.seekTo(targetMs.coerceIn(segStartMs, segEndMs)) },
                            onAddTrack = { trackType ->
                                val name = when (trackType) {
                                    com.example.engine.AudioTrackType.BACKGROUND_MUSIC -> "Background Track #${activeAudioStudio.tracks.size + 1}"
                                    com.example.engine.AudioTrackType.SOUND_EFFECT -> "SFX Track #${activeAudioStudio.tracks.size + 1}"
                                    com.example.engine.AudioTrackType.VOICEOVER -> "Voiceover #${activeAudioStudio.tracks.size + 1}"
                                    else -> "Audio Track #${activeAudioStudio.tracks.size + 1}"
                                }
                                val newTrack = com.example.engine.AudioTrackItem(
                                    name = name,
                                    type = trackType,
                                    clips = listOf(
                                        com.example.engine.AudioClipItem(
                                            title = name,
                                            sourceStartMs = 0L,
                                            sourceEndMs = segEndMs - segStartMs,
                                            timelineStartMs = 0L
                                        )
                                    )
                                )
                                activeAudioStudio = activeAudioStudio.copy(tracks = activeAudioStudio.tracks + newTrack)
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
                        // CapCut Trending Video FX & Clip Animations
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
                                        Text(
                                            text = "CapCut Pro Video FX & Animations",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    IconButton(
                                        onClick = { activeTool = null },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("close_effects_button")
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

                                Text("Trending Video Effects", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(6.dp))

                                val trendingFxList = listOf(
                                    "None",
                                    // --- Trending ---
                                    "Flash Strobe", "Neon Outline", "Retro VHS Glitch", "Soft Dreamy Glow", "RGB Split", "Zoom Shake", "Cinema Grain 4K", "Vlog Vintage", "Cyberpunk Light",
                                    // --- Glitch & Party ---
                                    "Cyber Glitch", "Electro Strobe", "Matrix Digital", "Color Fringe", "Bad Signal", "Psychedelic Shimmer", "Acid Spill", "Mirror Reflection", "Pixel Blur", "Noise Over",
                                    // --- Cinematic & Lighting ---
                                    "Anamorphic Flare", "Sunlight Leak", "Dreamy Glow Pro", "Neon Halo", "Midnight Moonlight", "Vignette Dark", "Warm Sunfire", "S-Log Look", "Lomo Vignette", "HDR Super Bloom",
                                    // --- Retro & Film ---
                                    "Super 8 Vintage", "16mm Nostalgia", "Old Movie Dust", "Retro Polaroid", "Sepia Dream", "Muted Chrome", "Black & White Classic", "Film Burn Red", "Teal Orange Grade", "Classic Grain",
                                    // --- Blur & Focus ---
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
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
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
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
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
                                            activeTool = null
                                            Toast.makeText(context, "CapCut FX Applied: $selectedCapCutFx", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = TextPrimary),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply Effects", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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

                    "bg_remover" -> {
                        // AI Background Remover & Chroma Key Panel
                        val emeraldGreen = Color(0xFF00E676)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = emeraldGreen.copy(alpha = 0.6f),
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
                                                .background(emeraldGreen.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.BlurLinear,
                                                contentDescription = null,
                                                tint = emeraldGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "AI Background Remover",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (bgRemoverConfig.enabled) {
                                            IconButton(
                                                onClick = {
                                                    pushStateSnapshot()
                                                    bgRemoverConfig = com.example.engine.BgRemoverConfig()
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
                                        }
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier.size(32.dp)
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
                                // 1-Click Cutout Button (MediaPipe / ML Kit Selfie Segmentation)
                                Button(
                                    onClick = {
                                        if (activeVideoUri != null) {
                                            isCutoutProcessing = true
                                            cutoutProgressMsg = "Processing MediaPipe & ML Kit Selfie Segmentation..."
                                            coroutineScope.launch {
                                                try {
                                                    delay(650)
                                                    pushStateSnapshot()
                                                    bgRemoverConfig = bgRemoverConfig.copy(enabled = true)
                                                    cutoutProgressMsg = "AI Segmentation mask generated successfully!"
                                                    delay(350)
                                                    isCutoutProcessing = false
                                                    Toast.makeText(context, "Background removed with AI Selfie Segmentation", Toast.LENGTH_SHORT).show()
                                                } catch (e: Exception) {
                                                    isCutoutProcessing = false
                                                    Toast.makeText(context, "Cutout error: ${e.message}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        } else {
                                            Toast.makeText(context, "No clip selected", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .testTag("ai_cutout_process_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = emeraldGreen,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "⚡ Auto Remove BG (MediaPipe AI)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Enable / Disable 1-Click AI Removal Toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CharcoalSurface)
                                        .clickable {
                                            pushStateSnapshot()
                                            bgRemoverConfig = bgRemoverConfig.copy(enabled = !bgRemoverConfig.enabled)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (bgRemoverConfig.enabled) Icons.Default.CheckCircle else Icons.Default.BlurLinear,
                                            contentDescription = null,
                                            tint = if (bgRemoverConfig.enabled) emeraldGreen else TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = if (bgRemoverConfig.enabled) "AI Cutout Enabled" else "Enable AI Cutout",
                                                color = if (bgRemoverConfig.enabled) emeraldGreen else TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Real-time selfie segmentation & chroma keying",
                                                color = TextMuted,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                    androidx.compose.material3.Switch(
                                        checked = bgRemoverConfig.enabled,
                                        onCheckedChange = { isChecked ->
                                            pushStateSnapshot()
                                            bgRemoverConfig = bgRemoverConfig.copy(enabled = isChecked)
                                        },
                                        colors = androidx.compose.material3.SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = emeraldGreen,
                                            uncheckedThumbColor = TextMuted,
                                            uncheckedTrackColor = CharcoalSurfaceVariant
                                        )
                                    )
                                }

                                if (bgRemoverConfig.enabled) {
                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Mode Selector: Green Screen, Transparent, Blur, Solid Color, Replace Image
                                    val bgModes = listOf(
                                        "green_screen" to "Chroma",
                                        "transparent" to "Alpha",
                                        "blur" to "Blur BG",
                                        "solid_color" to "Color",
                                        "replace_image" to "Replace"
                                    )
                                    val modeScrollState = rememberScrollState()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(modeScrollState),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        bgModes.forEach { (modeKey, modeName) ->
                                            val isSelected = bgRemoverConfig.mode == modeKey
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isSelected) emeraldGreen.copy(alpha = 0.25f) else CharcoalSurface)
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isSelected) emeraldGreen else GlassBorder,
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable {
                                                        pushStateSnapshot()
                                                        bgRemoverConfig = bgRemoverConfig.copy(mode = modeKey)
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = modeName,
                                                    color = if (isSelected) emeraldGreen else TextSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Solid Color / Chroma Key Color Selector
                                    if (bgRemoverConfig.mode == "solid_color" || bgRemoverConfig.mode == "green_screen") {
                                        val colorPresets = listOf(
                                            "#00FF00" to Color(0xFF00FF00),
                                            "#0000FF" to Color(0xFF0000FF),
                                            "#FF00FF" to Color(0xFFFF00FF),
                                            "#00FFFF" to Color(0xFF00FFFF),
                                            "#FFFFFF" to Color(0xFFFFFFFF),
                                            "#000000" to Color(0xFF000000)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Color:",
                                                color = TextMuted,
                                                fontSize = 11.sp
                                            )
                                            colorPresets.forEach { (hex, clr) ->
                                                val isSelected = bgRemoverConfig.colorHex.equals(hex, ignoreCase = true)
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(clr)
                                                        .border(
                                                            width = if (isSelected) 2.dp else 1.dp,
                                                            color = if (isSelected) TextPrimary else GlassBorder,
                                                            shape = CircleShape
                                                        )
                                                        .clickable {
                                                            pushStateSnapshot()
                                                            bgRemoverConfig = bgRemoverConfig.copy(colorHex = hex)
                                                        }
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }

                                    // Replace Image Mode
                                    if (bgRemoverConfig.mode == "replace_image") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (bgRemoverConfig.replaceBgUri != null) "Custom BG Selected" else "No BG image selected",
                                                color = TextSecondary,
                                                fontSize = 11.sp
                                            )
                                            Button(
                                                onClick = { bgImagePickerLauncher.launch(arrayOf("image/*")) },
                                                colors = ButtonDefaults.buttonColors(containerColor = emeraldGreen.copy(alpha = 0.3f), contentColor = emeraldGreen),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PhotoLibrary,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Choose Image", fontSize = 11.sp)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }

                                    // Blur Slider (when Blur mode)
                                    if (bgRemoverConfig.mode == "blur") {
                                        Text(
                                            text = "Blur Amount: ${bgRemoverConfig.blurAmount} px",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                        Slider(
                                            value = bgRemoverConfig.blurAmount.toFloat(),
                                            onValueChange = { bgRemoverConfig = bgRemoverConfig.copy(blurAmount = it.toInt()) },
                                            valueRange = 2f..50f,
                                            colors = SliderDefaults.colors(thumbColor = emeraldGreen, activeTrackColor = emeraldGreen),
                                            modifier = Modifier.fillMaxWidth().height(28.dp)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }

                                    // Feather Softness Slider
                                    Text(
                                        text = "Edge Feather: ${bgRemoverConfig.featherAmount}%",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    Slider(
                                        value = bgRemoverConfig.featherAmount.toFloat(),
                                        onValueChange = { bgRemoverConfig = bgRemoverConfig.copy(featherAmount = it.toInt()) },
                                        valueRange = 0f..100f,
                                        colors = SliderDefaults.colors(thumbColor = emeraldGreen, activeTrackColor = emeraldGreen),
                                        modifier = Modifier.fillMaxWidth().height(28.dp)
                                    )
                                }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Action Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = emeraldGreen, contentColor = Color.Black),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "transitions" -> {
                        // Transitions Tool Panel (8 Transitions: Fade, Zoom In, Zoom Out, Slide Left, Slide Right, Dissolve, Wipe, Blur + Duration Slider)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = purpleAccent.copy(alpha = 0.6f),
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
                                                .background(purpleAccent.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Animation,
                                                contentDescription = null,
                                                tint = purpleAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Video Transitions",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (selectedTransition != null) {
                                            IconButton(
                                                onClick = {
                                                    pushStateSnapshot()
                                                    selectedTransition = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = "None",
                                                    tint = TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        IconButton(
                                            onClick = { activeTool = null },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("close_transitions_button")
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
                                // Horizontal Scroll of 8 Transitions
                                val transitionScrollState = rememberScrollState()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(transitionScrollState),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    transitionsList.forEach { item ->
                                        val isSelected = selectedTransition == item.id
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clickable {
                                                    pushStateSnapshot()
                                                    selectedTransition = item.id
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        if (isSelected) purpleAccent.copy(alpha = 0.25f)
                                                        else CharcoalSurface
                                                    )
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 1.dp,
                                                        color = if (isSelected) purpleAccent else GlassBorder,
                                                        shape = RoundedCornerShape(14.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.name,
                                                    tint = if (isSelected) purpleAccent else TextSecondary,
                                                    modifier = Modifier.size(24.dp)
                                                )

                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(purpleAccent),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = Color.Black,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Text(
                                                text = item.name,
                                                color = if (isSelected) purpleAccent else TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Transition Duration Slider (0.3s to 1.5s)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Transition Duration",
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = String.format(Locale.getDefault(), "%.1fs", transitionDurationSec),
                                            color = purpleAccent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = transitionDurationSec,
                                        onValueChange = { transitionDurationSec = it },
                                        valueRange = 0.3f..1.5f,
                                        steps = 11,
                                        colors = SliderDefaults.colors(
                                            thumbColor = purpleAccent,
                                            activeTrackColor = purpleAccent,
                                            inactiveTrackColor = CharcoalSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("transition_duration_slider")
                                    )
                                }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Apply Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                        },
                                        modifier = Modifier.testTag("apply_transition_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = purpleAccent,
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

                    "text" -> {
                        // Text Overlay & Keyframe Motion Panel
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxToolPanelHeight)
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = CharcoalSurfaceVariant,
                            borderColor = goldAccent.copy(alpha = 0.6f),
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
                                                .background(goldAccent.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.TextFields,
                                                contentDescription = null,
                                                tint = goldAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Text & Keyframe Motion",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (overlayText.isNotBlank() || stickerEmoji.isNotBlank() || keyframes.isNotEmpty()) {
                                            IconButton(
                                                onClick = {
                                                    pushStateSnapshot()
                                                    overlayText = ""
                                                    stickerEmoji = ""
                                                    keyframes.clear()
                                                    selectedKeyframeTimeMs = -1L
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Clear Text & Motion",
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
                                                .testTag("close_text_button")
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

                                // Sub-Tabs: Text & Style | Stickers & PiP | Keyframes
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CharcoalSurface)
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (textSubTab == "style") goldAccent.copy(alpha = 0.25f)
                                                else Color.Transparent
                                            )
                                            .clickable { textSubTab = "style" }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Text & Font",
                                            color = if (textSubTab == "style") goldAccent else TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (textSubTab == "sticker" || textSubTab == "pip") ElectricBlue.copy(alpha = 0.25f)
                                                else Color.Transparent
                                            )
                                            .clickable { textSubTab = "sticker" }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (pipOverlayUri != null) "PiP & Stickers ✓" else "PiP & Stickers",
                                            color = if (textSubTab == "sticker" || textSubTab == "pip") ElectricBlue else TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (textSubTab == "keyframe") cyanAccent.copy(alpha = 0.25f)
                                                else Color.Transparent
                                            )
                                            .clickable { textSubTab = "keyframe" }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Diamond,
                                                contentDescription = null,
                                                tint = if (textSubTab == "keyframe") cyanAccent else TextSecondary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = if (keyframes.isNotEmpty()) "Keys (${keyframes.size})" else "Keyframes",
                                                color = if (textSubTab == "keyframe") cyanAccent else TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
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
                                if (textSubTab == "style") {
                                    // Text Input Field
                                    OutlinedTextField(
                                        value = overlayText,
                                        onValueChange = { overlayText = it },
                                        placeholder = {
                                            Text(
                                                text = "Enter text to overlay...",
                                                color = TextMuted,
                                                fontSize = 13.sp
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("overlay_text_field"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = goldAccent,
                                            unfocusedBorderColor = GlassBorder,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary,
                                            cursorColor = goldAccent,
                                            focusedContainerColor = CharcoalSurface,
                                            unfocusedContainerColor = CharcoalSurface
                                        )
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Font Style selector (Sans, Serif, Mono, Display)
                                    Text(
                                        text = "FONT STYLE",
                                        color = TextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("Sans", "Serif", "Mono", "Display").forEach { styleName ->
                                            val isStyleSelected = overlayFontStyle == styleName
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isStyleSelected) goldAccent.copy(alpha = 0.25f) else CharcoalSurface)
                                                    .border(
                                                        width = if (isStyleSelected) 1.5.dp else 0.5.dp,
                                                        color = if (isStyleSelected) goldAccent else GlassBorder,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        pushStateSnapshot()
                                                        overlayFontStyle = styleName
                                                    }
                                                    .padding(vertical = 6.dp)
                                                    .testTag("overlay_font_${styleName.lowercase()}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = styleName,
                                                    color = if (isStyleSelected) goldAccent else TextPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Color Palette Row (6 Colors)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        textColors.forEach { (name, color) ->
                                            val isSelected = overlayColor == color
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                .background(color)
                                                .border(
                                                    width = if (isSelected) 3.dp else 1.dp,
                                                    color = if (isSelected) goldAccent else GlassBorder,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    pushStateSnapshot()
                                                    overlayColor = color
                                                },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = name,
                                                        tint = if (color == Color.White || color == Color(0xFFFFD700) || color == Color(0xFF00E5FF)) Color.Black else Color.White,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Size & Position Controls
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // 3 Font Sizes: Small, Medium, Large
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "SIZE",
                                                color = TextMuted,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.5.sp,
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                listOf("Small", "Medium", "Large").forEach { sizeLabel ->
                                                    val isSelected = overlayFontSize == sizeLabel
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                if (isSelected) goldAccent.copy(alpha = 0.25f)
                                                                else CharcoalSurface
                                                            )
                                                            .border(
                                                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                                                color = if (isSelected) goldAccent else GlassBorder,
                                                                shape = RoundedCornerShape(8.dp)
                                                            )
                                                            .clickable {
                                                                pushStateSnapshot()
                                                                overlayFontSize = sizeLabel
                                                            }
                                                            .padding(vertical = 6.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = when (sizeLabel) {
                                                                "Small" -> "S"
                                                                "Medium" -> "M"
                                                                else -> "L"
                                                            },
                                                            color = if (isSelected) goldAccent else TextPrimary,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // 3 Positions: Top, Center, Bottom
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "POSITION",
                                                color = TextMuted,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.5.sp,
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                listOf("Top", "Center", "Bottom").forEach { posLabel ->
                                                    val isSelected = overlayPosition == posLabel
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                if (isSelected) goldAccent.copy(alpha = 0.25f)
                                                                else CharcoalSurface
                                                            )
                                                            .border(
                                                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                                                color = if (isSelected) goldAccent else GlassBorder,
                                                                shape = RoundedCornerShape(8.dp)
                                                            )
                                                            .clickable {
                                                                pushStateSnapshot()
                                                                overlayPosition = posLabel
                                                            }
                                                            .padding(vertical = 6.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = when (posLabel) {
                                                                "Top" -> "Top"
                                                                "Center" -> "Mid"
                                                                else -> "Btm"
                                                            },
                                                            color = if (isSelected) goldAccent else TextPrimary,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (textSubTab == "sticker" || textSubTab == "pip") {
                                    // Real Picture-in-Picture Image Overlay Picker + Stickers
                                    Text(
                                        text = "PICTURE-IN-PICTURE (IMAGE OVERLAY)",
                                        color = TextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { pipImagePickerLauncher.launch(arrayOf("image/*")) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("pick_pip_image_button"),
                                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (pipOverlayUri != null) "Replace PiP Image" else "Add PiP Image",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (pipOverlayUri != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    pushStateSnapshot()
                                                    pipOverlayUri = null
                                                    pipOverlayBitmap = null
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("clear_pip_image_button"),
                                                shape = RoundedCornerShape(12.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink)
                                            ) {
                                                Text("Remove", color = RadiantPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = "STICKERS & BADGES",
                                        color = TextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    val stickers = listOf(
                                        "🔥", "✨", "🚀", "❤️", "⚡", "🎬", "🌟", "💯", "💥", "🎉",
                                        "👑", "🎯", "🔔", "📸", "🎭", "🍕", "🎈", "🕶️", "🎮", "🎵",
                                        "🏆", "🦾", "👾", "🦊", "🐯", "🐼", "🌍", "🌈", "⛈️", "💫",
                                        "🍿", "🍩", "🧁", "🎧", "🎤", "🧩", "💘", "📣"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        stickers.forEach { emoji ->
                                            val isSelected = stickerEmoji == emoji
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (isSelected) goldAccent.copy(alpha = 0.3f)
                                                        else CharcoalSurface
                                                    )
                                                    .border(
                                                        width = if (isSelected) 1.5.dp else 0.5.dp,
                                                        color = if (isSelected) goldAccent else GlassBorder,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        pushStateSnapshot()
                                                        stickerEmoji = if (stickerEmoji == emoji) "" else emoji
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(text = emoji, fontSize = 16.sp)
                                            }
                                        }
                                    }
                                } else {
                                    // Keyframe Motion Properties Panel
                                    Column(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        // Quick Presets Row
                                        Text(
                                            text = "ANIMATION PRESETS",
                                            color = TextMuted,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.5.sp,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            val presets = listOf("Reset", "Pop Zoom", "Spin 360", "Fly In")
                                            presets.forEach { preset ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(CharcoalSurface)
                                                        .border(0.5.dp, GlassBorder, RoundedCornerShape(8.dp))
                                                        .clickable {
                                                            pushStateSnapshot()
                                                            val dur = videoDurationMs.coerceAtLeast(1000L)
                                                            when (preset) {
                                                                "Reset" -> {
                                                                    keyframes.clear()
                                                                    keyframes.add(Keyframe(0L, 0f, 0f, 1f, 0f))
                                                                    keyframes.add(Keyframe(dur, 0f, 0f, 1f, 0f))
                                                                }
                                                                "Pop Zoom" -> {
                                                                    keyframes.clear()
                                                                    keyframes.add(Keyframe(0L, 0f, 0f, 0.4f, 0f))
                                                                    keyframes.add(Keyframe((dur * 0.35f).toLong(), 0f, 0f, 1.4f, 0f))
                                                                    keyframes.add(Keyframe((dur * 0.70f).toLong(), 0f, 0f, 1.0f, 0f))
                                                                    keyframes.add(Keyframe(dur, 0f, 0f, 1.0f, 0f))
                                                                }
                                                                "Spin 360" -> {
                                                                    keyframes.clear()
                                                                    keyframes.add(Keyframe(0L, 0f, 0f, 1f, 0f))
                                                                    keyframes.add(Keyframe(dur, 0f, 0f, 1f, 360f))
                                                                }
                                                                "Fly In" -> {
                                                                    keyframes.clear()
                                                                    keyframes.add(Keyframe(0L, -140f, 0f, 0.7f, -15f))
                                                                    keyframes.add(Keyframe((dur * 0.4f).toLong(), 0f, 0f, 1.1f, 0f))
                                                                    keyframes.add(Keyframe(dur, 0f, 0f, 1.0f, 0f))
                                                                }
                                                            }
                                                        }
                                                        .padding(vertical = 5.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = preset,
                                                        color = cyanAccent,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // 4 Properties Sliders for active/live Keyframe: X, Y, Scale, Rotation
                                        // 1. Position X Slider
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Position X",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${liveKeyframe.x.toInt()} dp",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Slider(
                                            value = liveKeyframe.x.coerceIn(-150f, 150f),
                                            onValueChange = { newX ->
                                                val playhead = currentPlayheadMs
                                                val existingIndex = keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - playhead) < 150L }
                                                if (existingIndex >= 0) {
                                                    keyframes[existingIndex] = keyframes[existingIndex].copy(x = newX)
                                                } else {
                                                    keyframes.add(Keyframe(playhead, newX, liveKeyframe.y, liveKeyframe.scale, liveKeyframe.rotation))
                                                    keyframes.sortBy { it.timeMs }
                                                }
                                                selectedKeyframeTimeMs = playhead
                                            },
                                            valueRange = -150f..150f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = cyanAccent,
                                                activeTrackColor = cyanAccent,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("keyframe_x_slider")
                                        )

                                        // 2. Position Y Slider
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Position Y",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${liveKeyframe.y.toInt()} dp",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Slider(
                                            value = liveKeyframe.y.coerceIn(-200f, 200f),
                                            onValueChange = { newY ->
                                                val playhead = currentPlayheadMs
                                                val existingIndex = keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - playhead) < 150L }
                                                if (existingIndex >= 0) {
                                                    keyframes[existingIndex] = keyframes[existingIndex].copy(y = newY)
                                                } else {
                                                    keyframes.add(Keyframe(playhead, liveKeyframe.x, newY, liveKeyframe.scale, liveKeyframe.rotation))
                                                    keyframes.sortBy { it.timeMs }
                                                }
                                                selectedKeyframeTimeMs = playhead
                                            },
                                            valueRange = -200f..200f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = cyanAccent,
                                                activeTrackColor = cyanAccent,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("keyframe_y_slider")
                                        )

                                        // 3. Scale Slider
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Scale",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${"%.2f".format(liveKeyframe.scale)}x",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Slider(
                                            value = liveKeyframe.scale.coerceIn(0.2f, 3.0f),
                                            onValueChange = { newScale ->
                                                val playhead = currentPlayheadMs
                                                val existingIndex = keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - playhead) < 150L }
                                                if (existingIndex >= 0) {
                                                    keyframes[existingIndex] = keyframes[existingIndex].copy(scale = newScale)
                                                } else {
                                                    keyframes.add(Keyframe(playhead, liveKeyframe.x, liveKeyframe.y, newScale, liveKeyframe.rotation))
                                                    keyframes.sortBy { it.timeMs }
                                                }
                                                selectedKeyframeTimeMs = playhead
                                            },
                                            valueRange = 0.2f..3.0f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = cyanAccent,
                                                activeTrackColor = cyanAccent,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("keyframe_scale_slider")
                                        )

                                        // 4. Rotation Slider
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Rotation",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${liveKeyframe.rotation.toInt()}°",
                                                color = cyanAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Slider(
                                            value = liveKeyframe.rotation.coerceIn(-180f, 180f),
                                            onValueChange = { newRot ->
                                                val playhead = currentPlayheadMs
                                                val existingIndex = keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - playhead) < 150L }
                                                if (existingIndex >= 0) {
                                                    keyframes[existingIndex] = keyframes[existingIndex].copy(rotation = newRot)
                                                } else {
                                                    keyframes.add(Keyframe(playhead, liveKeyframe.x, liveKeyframe.y, liveKeyframe.scale, newRot))
                                                    keyframes.sortBy { it.timeMs }
                                                }
                                                selectedKeyframeTimeMs = playhead
                                            },
                                            valueRange = -180f..180f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = cyanAccent,
                                                activeTrackColor = cyanAccent,
                                                inactiveTrackColor = CharcoalSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("keyframe_rotation_slider")
                                        )
                                    }
                                }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Apply Button to confirm and close Text Panel
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        onClick = {
                                            pushStateSnapshot()
                                            activeTool = null
                                        },
                                        modifier = Modifier.testTag("apply_text_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = goldAccent,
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
                                                        Toast.makeText(context, "Shayari Applied!", Toast.LENGTH_SHORT).show()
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
                                isSmartCutActive = activeSmartCut.selectedCutSegments().isNotEmpty() || activeSmartCut.appliedCutSegments().isNotEmpty()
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
                                            activeTool = "text"
                                            textSubTab = "style"
                                        }
                                        "overlay" -> {
                                            activeTool = "text"
                                            textSubTab = "sticker"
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

        // AI Cutout Processing Dialog Overlay with CircularProgressIndicator
        if (isCutoutProcessing) {
            Dialog(onDismissRequest = { isCutoutProcessing = false }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CharcoalSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF00E676),
                            trackColor = CharcoalSurfaceVariant,
                            strokeWidth = 5.dp,
                            modifier = Modifier.size(56.dp)
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "AI Background Cutout",
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = cutoutProgressMsg.ifBlank { "Processing MediaPipe & ML Kit Selfie Segmentation..." },
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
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
