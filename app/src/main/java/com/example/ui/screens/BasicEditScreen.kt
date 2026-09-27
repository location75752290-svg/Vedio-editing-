package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.domain.engine.BasicEditHistoryManager
import com.example.domain.model.*
import com.example.engine.ExportMaster
import com.example.engine.ProFilterPipeline
import com.example.ui.components.basic_editor.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicEditScreen(
    videoUri: Uri?,
    videoFileName: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler {
        onNavigateBack()
    }

    // Default source clip setup
    val initialClip = remember(videoUri) {
        BasicClipModel(
            id = "clip_1",
            mediaUri = videoUri?.toString() ?: "",
            title = videoFileName.ifBlank { "Sample Video" },
            sourceDurationMs = 12000L,
            trimStartMs = 0L,
            trimEndMs = 12000L,
            timelineStartMs = 0L,
            width = 1920,
            height = 1080
        )
    }

    // Project & History State
    var project by remember {
        mutableStateOf(
            BasicTimelineProject(
                id = UUID.randomUUID().toString().take(8),
                name = videoFileName.substringBeforeLast(".").ifBlank { "New Edit Project" },
                videoClips = listOf(initialClip),
                audioClips = emptyList(),
                textLayers = emptyList(),
                stickerLayers = emptyList(),
                currentPlayheadMs = 0L
            )
        )
    }

    val historyManager = remember { BasicEditHistoryManager().apply { recordState(project) } }
    var canUndo by remember { mutableStateOf(false) }
    var canRedo by remember { mutableStateOf(false) }

    fun updateProjectState(newProject: BasicTimelineProject) {
        project = newProject
        historyManager.recordState(newProject)
        canUndo = historyManager.canUndo()
        canRedo = historyManager.canRedo()
    }

    // Active Selection & Active Tool
    var selectedClipId by remember { mutableStateOf<String?>(initialClip.id) }
    var selectedTextId by remember { mutableStateOf<String?>(null) }
    var selectedStickerId by remember { mutableStateOf<String?>(null) }
    var activeTool by remember { mutableStateOf(BasicActiveTool.NONE) }

    // Playback State
    var isPlaying by remember { mutableStateOf(false) }
    var currentPlayheadMs by remember { mutableLongStateOf(0L) }
    var timelineZoom by remember { mutableFloatStateOf(1.0f) }

    // Export State
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportStatusText by remember { mutableStateOf("") }
    var exportedSuccessDialog by remember { mutableStateOf(false) }
    var savedGalleryUri by remember { mutableStateOf<Uri?>(null) }
    var exportErrorText by remember { mutableStateOf<String?>(null) }

    val selectedClip = project.videoClips.find { it.id == selectedClipId } ?: project.videoClips.firstOrNull()

    // ExoPlayer initialization
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(videoUri) {
        if (videoUri != null) {
            val mediaItem = MediaItem.fromUri(videoUri)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
        }
        onDispose {
            exoPlayer.release()
        }
    }

    // Playhead ticker coroutine
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val currentPos = exoPlayer.currentPosition
            currentPlayheadMs = currentPos
            if (currentPos >= project.totalDurationMs) {
                isPlaying = false
                exoPlayer.pause()
                exoPlayer.seekTo(0)
                currentPlayheadMs = 0L
            }
            delay(33L)
        }
    }

    // Update player parameters when selected clip audio/speed changes
    LaunchedEffect(selectedClip?.speed, selectedClip?.volume, selectedClip?.isMuted) {
        selectedClip?.let { clip ->
            exoPlayer.playbackParameters = PlaybackParameters(clip.speed, if (clip.keepPitch) 1.0f else clip.speed)
            exoPlayer.volume = if (clip.isMuted) 0f else clip.volume
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Dark Obsidian Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(ObsidianBackground)
                    .border(1.dp, GlassBorder)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("basic_editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Column {
                        Text(
                            text = project.name,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Basic Editing Toolkit",
                            color = ElectricBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        )
                    }
                }

                // Header Action Buttons
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Undo
                    IconButton(
                        onClick = {
                            val undone = historyManager.undo(project)
                            if (undone != null) {
                                project = undone
                                canUndo = historyManager.canUndo()
                                canRedo = historyManager.canRedo()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Action undone") }
                            }
                        },
                        enabled = canUndo,
                        modifier = Modifier.testTag("top_bar_undo")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) ElectricBlue else TextMuted.copy(alpha = 0.3f)
                        )
                    }

                    // Redo
                    IconButton(
                        onClick = {
                            val redone = historyManager.redo(project)
                            if (redone != null) {
                                project = redone
                                canUndo = historyManager.canUndo()
                                canRedo = historyManager.canRedo()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Action redone") }
                            }
                        },
                        enabled = canRedo,
                        modifier = Modifier.testTag("top_bar_redo")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) RadiantPink else TextMuted.copy(alpha = 0.3f)
                        )
                    }

                    // Clip Details Inspector Trigger
                    IconButton(
                        onClick = {
                            activeTool = if (activeTool == BasicActiveTool.INSPECTOR) BasicActiveTool.NONE else BasicActiveTool.INSPECTOR
                        },
                        modifier = Modifier.testTag("top_bar_inspector")
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "Clip Details",
                            tint = if (activeTool == BasicActiveTool.INSPECTOR) ElectricBlue else TextSecondary
                        )
                    }

                    // Export Master Button
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            isExporting = true
                            exportProgress = 0.05f
                            exportStatusText = "Initiating export pipeline..."
                            savedGalleryUri = null
                            exportErrorText = null

                            coroutineScope.launch {
                                val exportMaster = ExportMaster.getInstance(context)
                                val filterOrEffectsDesc = if (selectedClip?.effects?.isNotEmpty() == true) {
                                    selectedClip.effects.filter { it.isEnabled }.joinToString(", ") { it.type.displayName }
                                } else {
                                    selectedClip?.filterPreset?.displayName ?: "Original"
                                }
                                val result = exportMaster.exportAndSaveToGallery(
                                    projectTitle = project.name,
                                    inputUriString = videoUri?.toString() ?: "",
                                    resolution = "1080p Full HD",
                                    framerate = "60fps (Smooth)",
                                    codec = "H.264 (AVC)",
                                    filterName = filterOrEffectsDesc
                                ) { progress, status ->
                                    exportProgress = progress
                                    exportStatusText = status
                                }

                                isExporting = false
                                if (result.success && result.contentUri != null) {
                                    savedGalleryUri = result.contentUri
                                    exportedSuccessDialog = true
                                    snackbarHostState.showSnackbar("Video saved to Gallery: Movies/VisionCut AI/")
                                } else {
                                    val err = result.errorMessage ?: "Export failed unexpectedly"
                                    exportErrorText = err
                                    snackbarHostState.showSnackbar("Export failed: $err")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("basic_export_button")
                    ) {
                        Icon(Icons.Default.IosShare, contentDescription = "Export", tint = Color.Black, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        },
        containerColor = ObsidianBackground,
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 1. TOP: VIDEO PREVIEW CANVAS
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f)
                    .background(Color.Black)
                    .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Video Surface with Transformations & 50 Pro Effects
                selectedClip?.let { clip ->
                    val timeInClipMs = (currentPlayheadMs - clip.timelineStartMs).coerceAtLeast(0L)
                    val evaluatedEffects = remember(clip.effects, timeInClipMs) {
                        ProFilterPipeline.evaluateEffectStack(clip.effects, timeInClipMs, clip.sourceDurationMs)
                    }

                    val colorMatrix = remember(clip.filterPreset, clip.filterIntensity, clip.adjustments, evaluatedEffects.colorMatrix) {
                        val basicMat = buildBasicColorMatrix(clip.filterPreset, clip.filterIntensity, clip.adjustments)
                        val proMat = evaluatedEffects.colorMatrix
                        if (basicMat != null && proMat != null) {
                            multiplyColorMatrices4x5(basicMat, proMat)
                        } else basicMat ?: proMat
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = clip.rotationDegrees.toFloat() + evaluatedEffects.rotationZ
                                scaleX = (if (clip.flipHorizontal) -1f else 1f) * evaluatedEffects.scaleX
                                scaleY = (if (clip.flipVertical) -1f else 1f) * evaluatedEffects.scaleY
                                translationX = evaluatedEffects.translationX
                                translationY = evaluatedEffects.translationY
                                alpha = evaluatedEffects.alpha
                            }
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("video_player_surface")
                        )

                        // Real-time Color Filter & Pro Grade Overlay
                        if (colorMatrix != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(
                                    color = Color.Transparent,
                                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(colorMatrix))
                                )
                            }
                        }

                        // Real-time Pro Effects Canvas Overlays (VHS, Glitch, Scanlines, Light Leaks, Halftone, etc.)
                        if (evaluatedEffects.activeOverlays.isNotEmpty()) {
                            ProEffectsCanvasOverlay(
                                overlays = evaluatedEffects.activeOverlays,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Crop Preset Frame Overlay
                    if (clip.cropPreset != CropAspectRatioPreset.ORIGINAL) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.5.dp, ElectricBlue.copy(alpha = 0.6f))
                        )
                    }
                }

                // Active Text Layers Overlay
                project.textLayers.filter { currentPlayheadMs in it.startTimeMs..it.endTimeMs }.forEach { textLayer ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(
                                    x = ((textLayer.positionX - 0.5f) * 400).toInt(),
                                    y = ((textLayer.positionY - 0.5f) * 400).toInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = textLayer.scale
                                scaleY = textLayer.scale
                                rotationZ = textLayer.rotation
                                alpha = textLayer.opacity
                            }
                            .clip(RoundedCornerShape(textLayer.bgRadiusDp.dp))
                            .background(
                                if (textLayer.hasBackground) parseHexColor(textLayer.bgColorHex) else Color.Transparent
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickable {
                                selectedTextId = textLayer.id
                                activeTool = BasicActiveTool.TEXT
                            }
                    ) {
                        Text(
                            text = textLayer.text,
                            color = parseHexColor(textLayer.textColorHex),
                            fontSize = textLayer.fontSizeSp.sp,
                            fontWeight = if (textLayer.fontFamily == "Bold") FontWeight.Bold else FontWeight.Normal,
                            textAlign = when (textLayer.alignment) {
                                BasicTextAlignment.LEFT -> TextAlign.Left
                                BasicTextAlignment.CENTER -> TextAlign.Center
                                BasicTextAlignment.RIGHT -> TextAlign.Right
                            }
                        )
                    }
                }

                // Active Sticker Layers Overlay
                project.stickerLayers.filter { currentPlayheadMs in it.startTimeMs..it.endTimeMs }.forEach { sticker ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(
                                    x = ((sticker.positionX - 0.5f) * 350).toInt(),
                                    y = ((sticker.positionY - 0.5f) * 350).toInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = sticker.scale
                                scaleY = sticker.scale
                                rotationZ = sticker.rotation
                                alpha = sticker.opacity
                            }
                            .clickable {
                                selectedStickerId = sticker.id
                                activeTool = BasicActiveTool.STICKER
                            }
                    ) {
                        Text(
                            text = sticker.content,
                            fontSize = 36.sp
                        )
                    }
                }

                // Transport Overlay (Playhead timer + Play/Pause button)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Timecode
                    Text(
                        text = "${formatTimeMs(currentPlayheadMs)} / ${formatTimeMs(project.totalDurationMs)}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    // Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val newPos = (currentPlayheadMs - 1000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(newPos)
                                currentPlayheadMs = newPos
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.FastRewind, contentDescription = "-1s", tint = Color.White, modifier = Modifier.size(18.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ElectricBlue)
                                .clickable {
                                    if (isPlaying) {
                                        exoPlayer.pause()
                                        isPlaying = false
                                    } else {
                                        exoPlayer.play()
                                        isPlaying = true
                                    }
                                }
                                .testTag("play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val newPos = (currentPlayheadMs + 1000L).coerceAtMost(project.totalDurationMs)
                                exoPlayer.seekTo(newPos)
                                currentPlayheadMs = newPos
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = "+1s", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Quick Zoom Controls
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { timelineZoom = (timelineZoom - 0.25f).coerceAtLeast(0.5f) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { timelineZoom = (timelineZoom + 0.25f).coerceAtMost(2.5f) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Export Progress Banner
            if (isExporting) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CharcoalSurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(exportStatusText, color = ElectricBlue, fontSize = 11.sp)
                        Text("${(exportProgress * 100).toInt()}%", color = RadiantPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { exportProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = ElectricBlue,
                        trackColor = CharcoalSurfaceVariant
                    )
                }
            }

            // 2. MIDDLE: MULTI-TRACK TIMELINE
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.30f)
                    .background(CharcoalSurface)
                    .border(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Time Ruler
                    TimeRuler(
                        totalDurationMs = project.totalDurationMs,
                        zoom = timelineZoom,
                        currentPlayheadMs = currentPlayheadMs,
                        onSeek = { seekMs ->
                            currentPlayheadMs = seekMs
                            exoPlayer.seekTo(seekMs)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    )

                    // Multi-track Container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    ) {
                        val pxPerSec = 50.dp * timelineZoom
                        val timelineWidthDp = (project.totalDurationMs / 1000f) * pxPerSec.value

                        Column(
                            modifier = Modifier
                                .width(timelineWidthDp.coerceAtLeast(360f).dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Track 1: Video Clips Track
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(CharcoalSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                project.videoClips.forEach { clip ->
                                    val isSelected = clip.id == selectedClipId
                                    val clipWidthDp = (clip.trimmedDurationMs / 1000f) * pxPerSec.value

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp.coerceAtLeast(48f).dp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isSelected) ElectricBlue.copy(alpha = 0.35f) else NeonIndigo.copy(alpha = 0.25f)
                                            )
                                            .border(
                                                if (isSelected) 2.dp else 1.dp,
                                                if (isSelected) ElectricBlue else GlassBorder,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .clickable {
                                                selectedClipId = clip.id
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = clip.title,
                                                color = if (isSelected) ElectricBlue else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                            if (clip.speed != 1.0f) {
                                                Text("${clip.speed}x", color = RadiantPink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            // Track 2: Audio Track
                            if (project.audioClips.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Audio Track: 100%", color = TextSecondary, fontSize = 10.sp)
                                }
                            }

                            // Track 3: Text Layers
                            if (project.textLayers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    project.textLayers.forEach { textLayer ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(NeonIndigo)
                                                .clickable {
                                                    selectedTextId = textLayer.id
                                                    activeTool = BasicActiveTool.TEXT
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("T: ${textLayer.text.take(10)}", color = Color.White, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }

                            // Track 4: Sticker Layers
                            if (project.stickerLayers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    project.stickerLayers.forEach { sticker ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(RadiantPink)
                                                .clickable {
                                                    selectedStickerId = sticker.id
                                                    activeTool = BasicActiveTool.STICKER
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("★ ${sticker.content.take(6)}", color = Color.White, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Playhead Vertical Line Indicator
                        val playheadFraction = (currentPlayheadMs.toFloat() / project.totalDurationMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val playheadOffsetDp = playheadFraction * timelineWidthDp

                        Box(
                            modifier = Modifier
                                .offset(x = playheadOffsetDp.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(ElectricBlue)
                        )
                    }
                }
            }

            // 3. BOTTOM: ACTIVE TOOL PANEL OR TOOLBAR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.28f)
                    .background(CharcoalSurface)
            ) {
                when (activeTool) {
                    BasicActiveTool.TRIM -> {
                        selectedClip?.let { clip ->
                            BasicTrimTool(
                                clip = clip,
                                onApplyTrim = { startMs, endMs ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(trimStartMs = startMs, trimEndMs = endMs) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Trim applied non-destructively") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE },
                                onSeekPreview = { previewMs ->
                                    exoPlayer.seekTo(previewMs)
                                    currentPlayheadMs = previewMs
                                }
                            )
                        }
                    }

                    BasicActiveTool.SPLIT -> {
                        selectedClip?.let { clip ->
                            BasicSplitTool(
                                clip = clip,
                                currentPlayheadMs = currentPlayheadMs,
                                onSplitConfirmed = { partA, partB ->
                                    val updatedClips = mutableListOf<BasicClipModel>()
                                    project.videoClips.forEach { item ->
                                        if (item.id == clip.id) {
                                            updatedClips.add(partA)
                                            updatedClips.add(partB)
                                        } else {
                                            updatedClips.add(item)
                                        }
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    selectedClipId = partB.id
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Clip split into two independent parts") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.CROP -> {
                        selectedClip?.let { clip ->
                            BasicCropTool(
                                clip = clip,
                                onApplyCrop = { preset, rect ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(cropPreset = preset, cropRect = rect) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Crop preset applied: ${preset.label}") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.ROTATE -> {
                        selectedClip?.let { clip ->
                            BasicRotateFlipTool(
                                clip = clip,
                                onApplyRotateFlip = { deg, flipH, flipV ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(rotationDegrees = deg, flipHorizontal = flipH, flipVertical = flipV) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Transform updated ($deg°)") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.SPEED -> {
                        selectedClip?.let { clip ->
                            BasicSpeedTool(
                                clip = clip,
                                onApplySpeed = { speed, keepPitch ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(speed = speed, keepPitch = keepPitch) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Speed set to ${speed}x") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.AUDIO -> {
                        selectedClip?.let { clip ->
                            BasicAudioTool(
                                clip = clip,
                                onApplyAudio = { volume, isMuted, fadeInMs, fadeOutMs ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(
                                            volume = volume,
                                            isMuted = isMuted,
                                            fadeInDurationMs = fadeInMs,
                                            fadeOutDurationMs = fadeOutMs
                                        ) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Audio properties saved") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.FILTER -> {
                        selectedClip?.let { clip ->
                            BasicFilterTool(
                                clip = clip,
                                onApplyFilter = { preset, intensity ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(filterPreset = preset, filterIntensity = intensity) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Filter applied: ${preset.displayName}") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.ADJUST -> {
                        selectedClip?.let { clip ->
                            BasicAdjustTool(
                                clip = clip,
                                onApplyAdjustments = { adjustments ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(adjustments = adjustments) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Color adjustments saved") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.EFFECTS -> {
                        selectedClip?.let { clip ->
                            BasicEffectsTool(
                                clip = clip,
                                onApplyEffects = { effectsList ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(effects = effectsList) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Updated ${effectsList.size} Pro effects") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.TEXT -> {
                        val layerToEdit = project.textLayers.find { it.id == selectedTextId }
                        BasicTextTool(
                            existingLayer = layerToEdit,
                            currentPlayheadMs = currentPlayheadMs,
                            totalTimelineDurationMs = project.totalDurationMs,
                            onSaveTextLayer = { newLayer ->
                                val updatedLayers = project.textLayers.filter { it.id != newLayer.id } + newLayer
                                updateProjectState(project.copy(textLayers = updatedLayers))
                                activeTool = BasicActiveTool.NONE
                                coroutineScope.launch { snackbarHostState.showSnackbar("Text layer added to timeline") }
                            },
                            onCancel = { activeTool = BasicActiveTool.NONE }
                        )
                    }

                    BasicActiveTool.STICKER -> {
                        val stickerToEdit = project.stickerLayers.find { it.id == selectedStickerId }
                        BasicStickerTool(
                            existingSticker = stickerToEdit,
                            currentPlayheadMs = currentPlayheadMs,
                            totalTimelineDurationMs = project.totalDurationMs,
                            onSaveStickerLayer = { newSticker ->
                                val updatedStickers = project.stickerLayers.filter { it.id != newSticker.id } + newSticker
                                updateProjectState(project.copy(stickerLayers = updatedStickers))
                                activeTool = BasicActiveTool.NONE
                                coroutineScope.launch { snackbarHostState.showSnackbar("Sticker added to timeline") }
                            },
                            onCancel = { activeTool = BasicActiveTool.NONE }
                        )
                    }

                    BasicActiveTool.TRANSITION -> {
                        selectedClip?.let { clip ->
                            BasicTransitionTool(
                                clip = clip,
                                onApplyTransition = { type, durMs ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(transitionIn = type, transitionInDurationMs = durMs) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Transition applied: ${type.displayName}") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.INSPECTOR -> {
                        selectedClip?.let { clip ->
                            BasicClipInspector(
                                clip = clip,
                                onEditClip = { activeTool = BasicActiveTool.TRIM },
                                onDuplicateClip = {
                                    val duplicate = clip.copy(
                                        id = UUID.randomUUID().toString().take(8),
                                        title = "${clip.title} (Copy)",
                                        timelineStartMs = clip.timelineStartMs + clip.trimmedDurationMs
                                    )
                                    val updatedClips = project.videoClips + duplicate
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Clip duplicated") }
                                },
                                onDeleteClip = {
                                    if (project.videoClips.size > 1) {
                                        val updatedClips = project.videoClips.filter { it.id != clip.id }
                                        updateProjectState(project.copy(videoClips = updatedClips))
                                        selectedClipId = updatedClips.first().id
                                        activeTool = BasicActiveTool.NONE
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Clip removed from timeline (Non-destructive)") }
                                    } else {
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Cannot delete the only remaining clip") }
                                    }
                                },
                                onResetClipEdits = {
                                    val reset = clip.copy(
                                        trimStartMs = 0L,
                                        trimEndMs = clip.sourceDurationMs,
                                        speed = 1.0f,
                                        keepPitch = true,
                                        volume = 1.0f,
                                        isMuted = false,
                                        fadeInDurationMs = 0L,
                                        fadeOutDurationMs = 0L,
                                        rotationDegrees = 0,
                                        flipHorizontal = false,
                                        flipVertical = false,
                                        cropPreset = CropAspectRatioPreset.ORIGINAL,
                                        cropRect = CropNormalizedRect(),
                                        filterPreset = BasicFilterPreset.ORIGINAL,
                                        filterIntensity = 1.0f,
                                        adjustments = BasicAdjustments(),
                                        transitionIn = BasicTransitionType.NONE,
                                        effects = emptyList()
                                    )
                                    val updatedClips = project.videoClips.map { if (it.id == clip.id) reset else it }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Non-destructive edits reset") }
                                },
                                onClose = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.NONE -> {
                        // Main Horizontally Scrollable Basic Editing Toolbar
                        BasicEditorToolbar(
                            activeTool = activeTool,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            onSelectTool = { tool -> activeTool = tool },
                            onQuickSplit = {
                                activeTool = BasicActiveTool.SPLIT
                            },
                            onQuickDuplicate = {
                                selectedClip?.let { clip ->
                                    val duplicate = clip.copy(
                                        id = UUID.randomUUID().toString().take(8),
                                        title = "${clip.title} (Copy)",
                                        timelineStartMs = clip.timelineStartMs + clip.trimmedDurationMs
                                    )
                                    val updatedClips = project.videoClips + duplicate
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Duplicated '${clip.title}'") }
                                }
                            },
                            onQuickDelete = {
                                selectedClip?.let { clip ->
                                    if (project.videoClips.size > 1) {
                                        val updatedClips = project.videoClips.filter { it.id != clip.id }
                                        updateProjectState(project.copy(videoClips = updatedClips))
                                        selectedClipId = updatedClips.first().id
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Clip deleted (Undo available)") }
                                    } else {
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Cannot delete the only video clip") }
                                    }
                                }
                            },
                            onQuickToggleMute = {
                                selectedClip?.let { clip ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(isMuted = !it.isMuted) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(if (!clip.isMuted) "Muted clip" else "Unmuted clip")
                                    }
                                }
                            },
                            onQuickFlip = {
                                selectedClip?.let { clip ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(flipHorizontal = !it.flipHorizontal) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                }
                            },
                            onUndo = {
                                val undone = historyManager.undo(project)
                                if (undone != null) {
                                    project = undone
                                    canUndo = historyManager.canUndo()
                                    canRedo = historyManager.canRedo()
                                }
                            },
                            onRedo = {
                                val redone = historyManager.redo(project)
                                if (redone != null) {
                                    project = redone
                                    canUndo = historyManager.canUndo()
                                    canRedo = historyManager.canRedo()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Gallery Save Success Dialog with Open Video & Share buttons
    if (exportedSuccessDialog && savedGalleryUri != null) {
        val uri = savedGalleryUri!!
        AlertDialog(
            onDismissRequest = { exportedSuccessDialog = false },
            containerColor = ObsidianCard,
            icon = {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(44.dp))
            },
            title = {
                Text("Video Saved to Gallery ✅", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Your exported MP4 video has been physically written and verified with Android MediaStore.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CharcoalSurface, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Location:", color = TextMuted, fontSize = 11.sp)
                            Text("Movies / VisionCut AI", color = ElectricBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("URI: $uri", color = TextMuted, fontSize = 10.sp, maxLines = 2)
                            Text("Status: IS_PENDING = 0 (Ready in Gallery & Photos)", color = EmeraldGreen, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        exportedSuccessDialog = false
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "video/mp4")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(Intent.createChooser(viewIntent, "Open Video with..."))
                        } catch (e: Exception) {
                            Toast.makeText(context, "Cannot open video player: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.testTag("dialog_open_saved_video")
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Black)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Open Video", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            try {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Video via..."))
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot share video: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = RadiantPink)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share", color = RadiantPink, fontSize = 12.sp)
                    }
                    TextButton(onClick = { exportedSuccessDialog = false }) {
                        Text("Done", color = TextSecondary)
                    }
                }
            }
        )
    }

    // Export Error Dialog
    if (exportErrorText != null) {
        AlertDialog(
            onDismissRequest = { exportErrorText = null },
            containerColor = ObsidianCard,
            title = {
                Text("Gallery Save Failed ❌", color = RadiantPink, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "An error occurred while rendering or verifying the MediaStore record:",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CharcoalSurface, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(exportErrorText ?: "Unknown error", color = RadiantPink, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { exportErrorText = null },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink)
                ) {
                    Text("Dismiss", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun TimeRuler(
    totalDurationMs: Long,
    zoom: Float,
    currentPlayheadMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSec = (totalDurationMs / 1000f).coerceAtLeast(1f)

    Box(
        modifier = modifier
            .background(ObsidianBackground)
            .pointerInput(totalDurationMs) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val targetMs = (fraction * totalDurationMs).toLong()
                    onSeek(targetMs)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            val stepCount = 10
            for (i in 0..stepCount) {
                val x = (i.toFloat() / stepCount.toFloat()) * width
                drawLine(
                    color = Color.Gray.copy(alpha = 0.5f),
                    start = Offset(x, height * 0.4f),
                    end = Offset(x, height),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

private fun buildBasicColorMatrix(
    filter: BasicFilterPreset,
    intensity: Float,
    adjustments: BasicAdjustments
): FloatArray? {
    if (filter == BasicFilterPreset.ORIGINAL && adjustments.isDefault) {
        return null
    }

    val b = adjustments.brightness
    val c = 1.0f + (adjustments.contrast / 100f)
    val s = 1.0f + (adjustments.saturation / 100f)
    val t = adjustments.temperature / 100f

    // Base identity with adjustments
    val matrix = floatArrayOf(
        c * (1f + t * 0.2f), 0f, 0f, 0f, b + (t * 10f),
        0f, c, 0f, 0f, b,
        0f, 0f, c * (1f - t * 0.2f), 0f, b - (t * 10f),
        0f, 0f, 0f, 1f, 0f
    )

    when (filter) {
        BasicFilterPreset.WARM -> {
            matrix[0] += 0.2f * intensity
            matrix[4] += 10f * intensity
            matrix[10] -= 0.1f * intensity
        }
        BasicFilterPreset.COOL -> {
            matrix[0] -= 0.1f * intensity
            matrix[10] += 0.25f * intensity
            matrix[14] += 12f * intensity
        }
        BasicFilterPreset.BRIGHT -> {
            matrix[4] += 25f * intensity
            matrix[9] += 25f * intensity
            matrix[14] += 25f * intensity
        }
        BasicFilterPreset.CONTRAST -> {
            matrix[0] *= (1f + 0.3f * intensity)
            matrix[6] *= (1f + 0.3f * intensity)
            matrix[12] *= (1f + 0.3f * intensity)
        }
        BasicFilterPreset.VINTAGE -> {
            matrix[0] += 0.15f * intensity
            matrix[6] += 0.05f * intensity
            matrix[12] -= 0.15f * intensity
            matrix[4] += 8f * intensity
        }
        BasicFilterPreset.BLACK_AND_WHITE -> {
            // Luminance monochrome
            val r = 0.299f * intensity
            val g = 0.587f * intensity
            val bl = 0.114f * intensity
            val inv = 1f - intensity
            return floatArrayOf(
                inv + r, g, bl, 0f, 0f,
                r, inv + g, bl, 0f, 0f,
                r, g, inv + bl, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        }
        BasicFilterPreset.FADE -> {
            matrix[4] += 15f * intensity
            matrix[9] += 15f * intensity
            matrix[14] += 15f * intensity
            matrix[0] *= (1f - 0.1f * intensity)
            matrix[6] *= (1f - 0.1f * intensity)
            matrix[12] *= (1f - 0.1f * intensity)
        }
        BasicFilterPreset.VIVID -> {
            matrix[0] *= (1f + 0.4f * intensity)
            matrix[6] *= (1f + 0.4f * intensity)
            matrix[12] *= (1f + 0.4f * intensity)
        }
        BasicFilterPreset.SOFT -> {
            matrix[4] += 10f * intensity
            matrix[9] += 8f * intensity
            matrix[14] += 12f * intensity
        }
        BasicFilterPreset.ORIGINAL -> {}
    }

    return matrix
}

private fun multiplyColorMatrices4x5(m1: FloatArray, m2: FloatArray): FloatArray {
    val result = FloatArray(20)
    for (row in 0..3) {
        for (col in 0..3) {
            var sum = 0f
            for (k in 0..3) {
                sum += m1[row * 5 + k] * m2[k * 5 + col]
            }
            result[row * 5 + col] = sum
        }
        result[row * 5 + 4] = m1[row * 5 + 4] + m2[row * 5 + 4]
    }
    return result
}

@Composable
private fun ProEffectsCanvasOverlay(
    overlays: List<ProOverlayEffect>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        for (overlay in overlays) {
            when (overlay) {
                is ProOverlayEffect.Scanlines -> {
                    val lineSpacing = (4.dp.toPx() / overlay.density).coerceAtLeast(2f)
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = Color.Black.copy(alpha = overlay.alpha * 0.4f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                        y += lineSpacing
                    }
                }
                is ProOverlayEffect.VhsNoise -> {
                    // Top / Bottom VHS Tracking Bars & Noise
                    val trackingY = ((overlay.trackingOffset / 100f) * h).coerceIn(0f, h)
                    drawRect(
                        color = Color.White.copy(alpha = overlay.alpha * 0.25f),
                        topLeft = Offset(0f, trackingY),
                        size = Size(w, 8.dp.toPx())
                    )
                    drawRect(
                        color = Color.Cyan.copy(alpha = overlay.alpha * 0.15f),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, 4.dp.toPx())
                    )
                }
                is ProOverlayEffect.GlitchBands -> {
                    val sliceHeight = h / overlay.sliceCount.coerceAtLeast(1)
                    for (i in 0 until overlay.sliceCount) {
                        if ((i + (overlay.seed.toInt())) % 2 == 0) {
                            val offsetY = i * sliceHeight
                            drawRect(
                                color = if (i % 3 == 0) Color.Red.copy(alpha = overlay.intensity * 0.2f)
                                else Color.Cyan.copy(alpha = overlay.intensity * 0.2f),
                                topLeft = Offset(0f, offsetY),
                                size = Size(w, sliceHeight * 0.4f)
                            )
                        }
                    }
                }
                is ProOverlayEffect.LightLeak -> {
                    val gradient = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF9800).copy(alpha = overlay.intensity * 0.45f),
                            Color(0xFFFF5722).copy(alpha = overlay.intensity * 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.85f, h * 0.15f),
                        radius = w * 0.7f
                    )
                    drawRect(brush = gradient)
                }
                is ProOverlayEffect.LensFlare -> {
                    val cx = overlay.positionX * w
                    val cy = overlay.positionY * h
                    // Horizontal anamorphic optical streak
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = overlay.intensity * 0.6f),
                        start = Offset(0f, cy),
                        end = Offset(w, cy),
                        strokeWidth = 3.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = overlay.intensity * 0.7f),
                        radius = 16.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
                is ProOverlayEffect.HalftoneDots -> {
                    val step = (overlay.dotSize * 3f).coerceAtLeast(8f)
                    var x = step / 2f
                    while (x < w) {
                        var y = step / 2f
                        while (y < h) {
                            drawCircle(
                                color = Color.Black.copy(alpha = overlay.alpha * 0.22f),
                                radius = overlay.dotSize * 0.5f,
                                center = Offset(x, y)
                            )
                            y += step
                        }
                        x += step
                    }
                }
                is ProOverlayEffect.SketchGrain -> {
                    // Cross-hatch diagonal graphite lines
                    val step = 12.dp.toPx()
                    var x = 0f
                    while (x < w + h) {
                        drawLine(
                            color = Color(0xFF1E1E24).copy(alpha = overlay.alpha * 0.2f),
                            start = Offset(x, 0f),
                            end = Offset(x - h, h),
                            strokeWidth = 1.dp.toPx()
                        )
                        x += step
                    }
                }
                is ProOverlayEffect.Vignette -> {
                    val vignetteGradient = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = overlay.darkness)),
                        center = Offset(w / 2f, h / 2f),
                        radius = (w / 2f) / overlay.radius
                    )
                    drawRect(brush = vignetteGradient)
                }
                is ProOverlayEffect.DreamBloom -> {
                    val bloomBrush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = overlay.alpha * 0.35f),
                            Color(0xFFFFE0B2).copy(alpha = overlay.alpha * 0.15f),
                            Color.Transparent
                        ),
                        center = Offset(w / 2f, h / 2f),
                        radius = w * 0.6f * overlay.dispersion
                    )
                    drawRect(brush = bloomBrush)
                }
                is ProOverlayEffect.PixelGrid -> {
                    val sizePx = overlay.pixelSizeDp.dp.toPx()
                    var x = 0f
                    while (x < w) {
                        drawLine(
                            color = Color.Black.copy(alpha = overlay.alpha * 0.25f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1f
                        )
                        x += sizePx
                    }
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = Color.Black.copy(alpha = overlay.alpha * 0.25f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                        y += sizePx
                    }
                }
                is ProOverlayEffect.MirrorReflection -> {
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = 0.4f),
                        start = Offset(w * overlay.splitPos, 0f),
                        end = Offset(w * overlay.splitPos, h),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                is ProOverlayEffect.KaleidoscopeSymmetry -> {
                    for (i in 0 until overlay.segments) {
                        val angle = (i * (360f / overlay.segments) + overlay.rotation) * (Math.PI / 180f)
                        val ex = (w / 2f) + (cos(angle) * w).toFloat()
                        val ey = (h / 2f) + (sin(angle) * h).toFloat()
                        drawLine(
                            color = Color(0xFFEC4899).copy(alpha = 0.25f),
                            start = Offset(w / 2f, h / 2f),
                            end = Offset(ex, ey),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

