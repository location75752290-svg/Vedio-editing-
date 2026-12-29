package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.domain.model.ClipTransitionConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import com.example.engine.Stage6PipEngine
import com.example.engine.Stage6TextEngine
import com.example.engine.Stage6TransitionEngine
import com.example.engine.TimelineOverlayClip
import com.example.engine.V1TimelineLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Live preview compositor for active V1 clip boundary fades & inter-clip transitions.
 * Renders real extracted outgoing/incoming frame bitmaps with exact geometric parity
 * to Media3's [com.example.engine.DualClipTransitionGlEffect] & [com.example.engine.ClipBoundaryFadeGlEffect].
 */
@Composable
fun LiveTransitionPreviewOverlay(
    videoUri: Uri?,
    v1Layout: V1TimelineLayout,
    currentTimelineMs: Long,
    forcedPreviewJunctionIndex: Int? = null,
    forcedPreviewProgress: Float? = null,
    forcedPreviewTransition: ClipTransitionConfig? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // 1. Check boundary Fade In / Fade Out visibility even if there's no junction
    val boundaryFadeVisibility = remember(v1Layout, currentTimelineMs, forcedPreviewTransition) {
        if (forcedPreviewProgress != null && forcedPreviewTransition != null &&
            (forcedPreviewTransition.type == ClipTransitionConfig.TYPE_FADE_IN ||
                forcedPreviewTransition.type == ClipTransitionConfig.TYPE_FADE_OUT)
        ) {
            val ev = Stage6TransitionEngine.evaluateTransitionTransforms(
                forcedPreviewTransition.type,
                forcedPreviewTransition.direction,
                forcedPreviewProgress
            )
            (1f - ev.fadeToBlackDipAlpha).coerceIn(0f, 1f)
        } else {
            Stage6TransitionEngine.evaluateBoundaryFadeVisibility(v1Layout, currentTimelineMs)
        }
    }

    if (boundaryFadeVisibility < 0.995f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (1f - boundaryFadeVisibility).coerceIn(0f, 1f)))
                .testTag("live_boundary_fade_overlay")
        )
    }

    // 2. Resolve active inter-clip junction (either scrubbed playhead or forced Studio Preview)
    val forcedJunction = remember(v1Layout, forcedPreviewJunctionIndex) {
        forcedPreviewJunctionIndex?.let { idx -> v1Layout.junctions.firstOrNull { it.junctionIndex == idx } }
    }
    val playheadJunctionMatch = remember(v1Layout, currentTimelineMs) {
        Stage6TransitionEngine.findJunctionAtTimelineMs(v1Layout, currentTimelineMs)
    }

    val activeOutSeg: ProjectCutItem?
    val activeInSeg: ProjectCutItem?
    val transitionType: String
    val transitionDirection: String
    val rawProgress: Float

    if (forcedPreviewProgress != null && forcedPreviewTransition != null &&
        Stage6TransitionEngine.isInterClipOverlapTransition(forcedPreviewTransition.type)
    ) {
        val outIdx = forcedPreviewJunctionIndex ?: 0
        val itemOut = v1Layout.items.getOrNull(outIdx)
        val itemIn = v1Layout.items.getOrNull(outIdx + 1) ?: itemOut
        activeOutSeg = itemOut?.segment
        activeInSeg = itemIn?.segment
        transitionType = forcedPreviewTransition.type
        transitionDirection = forcedPreviewTransition.direction
        rawProgress = forcedPreviewProgress.coerceIn(0f, 1f)
    } else if (forcedJunction != null && forcedPreviewProgress != null) {
        activeOutSeg = forcedJunction.outgoingSegment
        activeInSeg = forcedJunction.incomingSegment
        transitionType = forcedJunction.transition.type
        transitionDirection = forcedJunction.transition.direction
        rawProgress = forcedPreviewProgress.coerceIn(0f, 1f)
    } else if (playheadJunctionMatch != null) {
        val (j, prog) = playheadJunctionMatch
        activeOutSeg = j.outgoingSegment
        activeInSeg = j.incomingSegment
        transitionType = j.transition.type
        transitionDirection = j.transition.direction
        rawProgress = prog
    } else {
        return
    }

    if (videoUri == null || activeOutSeg == null || activeInSeg == null) return

    // Extract real outgoing tail & incoming head bitmaps once per junction pair
    val outSourceMs = activeOutSeg.endMs.coerceAtLeast(activeOutSeg.startMs)
    val inSourceMs = activeInSeg.startMs.coerceAtLeast(0L)
    var outFrame by remember(videoUri, activeOutSeg.id, outSourceMs) { mutableStateOf<ImageBitmap?>(null) }
    var inFrame by remember(videoUri, activeInSeg.id, inSourceMs) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(videoUri, activeOutSeg.id, activeInSeg.id, outSourceMs, inSourceMs) {
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, videoUri)
                val bOut = retriever.getFrameAtTime(outSourceMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                val bIn = retriever.getFrameAtTime(inSourceMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                outFrame = bOut?.asImageBitmap()
                inFrame = bIn?.asImageBitmap()
            }
            runCatching { retriever.release() }
        }
    }

    val oImg = outFrame ?: return
    val iImg = inFrame ?: return
    val eval = Stage6TransitionEngine.evaluateTransitionTransforms(
        type = transitionType,
        direction = transitionDirection,
        rawProgress = rawProgress
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("live_transition_canvas")
    ) {
        val w = size.width.roundToInt().coerceAtLeast(1)
        val h = size.height.roundToInt().coerceAtLeast(1)
        val fullSize = IntSize(w, h)

        when (transitionType) {
            ClipTransitionConfig.TYPE_WIPE_LEFT -> {
                drawImage(oImg, dstSize = fullSize)
                val revW = (w * eval.wipeProgress).roundToInt().coerceIn(0, w)
                if (revW > 0) {
                    val leftX = w - revW
                    val srcLeft = ((1f - eval.wipeProgress) * iImg.width).roundToInt().coerceIn(0, iImg.width - 1)
                    val srcW = (iImg.width - srcLeft).coerceAtLeast(1)
                    drawImage(
                        image = iImg,
                        srcOffset = IntOffset(srcLeft, 0),
                        srcSize = IntSize(srcW, iImg.height),
                        dstOffset = IntOffset(leftX, 0),
                        dstSize = IntSize(revW, h)
                    )
                }
            }
            ClipTransitionConfig.TYPE_WIPE_RIGHT -> {
                drawImage(oImg, dstSize = fullSize)
                val revW = (w * eval.wipeProgress).roundToInt().coerceIn(0, w)
                if (revW > 0) {
                    val srcW = (eval.wipeProgress * iImg.width).roundToInt().coerceIn(1, iImg.width)
                    drawImage(
                        image = iImg,
                        srcOffset = IntOffset(0, 0),
                        srcSize = IntSize(srcW, iImg.height),
                        dstOffset = IntOffset(0, 0),
                        dstSize = IntSize(revW, h)
                    )
                }
            }
            ClipTransitionConfig.TYPE_WIPE_UP -> {
                drawImage(oImg, dstSize = fullSize)
                val revH = (h * eval.wipeProgress).roundToInt().coerceIn(0, h)
                if (revH > 0) {
                    val topY = h - revH
                    val srcTop = ((1f - eval.wipeProgress) * iImg.height).roundToInt().coerceIn(0, iImg.height - 1)
                    val srcH = (iImg.height - srcTop).coerceAtLeast(1)
                    drawImage(
                        image = iImg,
                        srcOffset = IntOffset(0, srcTop),
                        srcSize = IntSize(iImg.width, srcH),
                        dstOffset = IntOffset(0, topY),
                        dstSize = IntSize(w, revH)
                    )
                }
            }
            ClipTransitionConfig.TYPE_WIPE_DOWN -> {
                drawImage(oImg, dstSize = fullSize)
                val revH = (h * eval.wipeProgress).roundToInt().coerceIn(0, h)
                if (revH > 0) {
                    val srcH = (eval.wipeProgress * iImg.height).roundToInt().coerceIn(1, iImg.height)
                    drawImage(
                        image = iImg,
                        srcOffset = IntOffset(0, 0),
                        srcSize = IntSize(iImg.width, srcH),
                        dstOffset = IntOffset(0, 0),
                        dstSize = IntSize(w, revH)
                    )
                }
            }
            ClipTransitionConfig.TYPE_SLIDE_LEFT, ClipTransitionConfig.TYPE_SLIDE_RIGHT -> {
                val outX = (eval.outgoingOffsetXFraction * w).roundToInt()
                val inX = (eval.incomingOffsetXFraction * w).roundToInt()
                drawImage(oImg, dstOffset = IntOffset(outX, 0), dstSize = fullSize)
                drawImage(iImg, dstOffset = IntOffset(inX, 0), dstSize = fullSize)
            }
            ClipTransitionConfig.TYPE_ZOOM -> {
                val outW = (w * eval.outgoingScale).roundToInt().coerceAtLeast(1)
                val outH = (h * eval.outgoingScale).roundToInt().coerceAtLeast(1)
                drawImage(
                    image = oImg,
                    dstOffset = IntOffset((w - outW) / 2, (h - outH) / 2),
                    dstSize = IntSize(outW, outH),
                    alpha = eval.outgoingAlpha
                )
                val inW = (w * eval.incomingScale).roundToInt().coerceAtLeast(1)
                val inH = (h * eval.incomingScale).roundToInt().coerceAtLeast(1)
                drawImage(
                    image = iImg,
                    dstOffset = IntOffset((w - inW) / 2, (h - inH) / 2),
                    dstSize = IntSize(inW, inH),
                    alpha = eval.incomingAlpha
                )
            }
            else -> { // Cross Dissolve
                drawImage(oImg, dstSize = fullSize, alpha = eval.outgoingAlpha)
                drawImage(iImg, dstSize = fullSize, alpha = eval.incomingAlpha)
            }
        }
    }
}

/**
 * Multi-layer draggable interactive Text overlay rendered directly inside the Player Box.
 * Renders every visible active [ProjectTextOverlay] sorted by zOrder without mutating siblings.
 */
@Composable
fun LiveMultiTextOverlay(
    layers: List<ProjectTextOverlay>,
    selectedLayerId: String,
    currentTimelineMs: Long,
    isVisible: Boolean,
    onSelectLayer: (String) -> Unit,
    onDragLayerPosition: (id: String, newX: Float, newY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible || layers.isEmpty()) return
    val activeStates = Stage6TextEngine.activeLayersAtMs(layers, currentTimelineMs)
    if (activeStates.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val boxW = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val boxH = constraints.maxHeight.coerceAtLeast(1).toFloat()

        activeStates.forEach { st ->
            val layer = st.layer
            val isSel = layer.id == selectedLayerId
            val fontFamily = when (layer.fontStyle) {
                "Serif" -> FontFamily.Serif
                "Mono" -> FontFamily.Monospace
                else -> FontFamily.SansSerif
            }
            val textColor = Color(Stage6TextEngine.parseHexColorArgb(layer.colorHex, 0xFFFFFFFF.toInt()))
            val bgArgb = Stage6TextEngine.parseHexColorArgb(layer.backgroundColorHex, 0)
            val bgColor = Color(bgArgb)
            val strokeColor = Color(Stage6TextEngine.parseHexColorArgb(layer.strokeColorHex, 0xFF000000.toInt()))
            val textAlign = when (layer.alignment) {
                "Left" -> TextAlign.Start
                "Right" -> TextAlign.End
                else -> TextAlign.Center
            }
            val cx = (layer.positionX.coerceIn(0.05f, 0.95f) * boxW)
            val cy = ((layer.positionY + st.offsetYNorm).coerceIn(0.05f, 0.95f) * boxH)

            Box(
                modifier = Modifier
                    .offset { IntOffset((cx - boxW * 0.25f).roundToInt(), (cy - 28).roundToInt()) }
                    .widthIn(min = 48.dp, max = 260.dp)
                    .graphicsLayer {
                        alpha = st.effectiveAlpha
                        scaleX = st.effectiveScale
                        scaleY = st.effectiveScale
                        rotationZ = layer.rotationDegrees
                    }
                    .then(
                        if (isSel) {
                            Modifier.border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        } else Modifier
                    )
                    .then(
                        if ((bgArgb ushr 24) > 0) {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(bgColor)
                        } else Modifier
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable { onSelectLayer(layer.id) }
                    .pointerInput(layer.id, boxW, boxH) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (layer.positionX + dragAmount.x / boxW).coerceIn(0.08f, 0.92f)
                            val ny = (layer.positionY + dragAmount.y / boxH).coerceIn(0.08f, 0.92f)
                            onDragLayerPosition(layer.id, nx, ny)
                        }
                    }
                    .testTag("preview_text_layer_${layer.id}")
            ) {
                if (layer.strokeWidth > 0.2f) {
                    Text(
                        text = st.visibleText,
                        color = strokeColor,
                        fontSize = layer.fontSizeSp.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        textAlign = textAlign,
                        style = TextStyle(drawStyle = Stroke(width = layer.strokeWidth * 2f))
                    )
                }
                Text(
                    text = st.visibleText,
                    color = textColor,
                    fontSize = layer.fontSizeSp.sp,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    textAlign = textAlign,
                    style = if (layer.shadowEnabled) {
                        TextStyle(shadow = Shadow(color = Color.Black, blurRadius = 8f, offset = Offset(0f, 3f)))
                    } else {
                        TextStyle.Default
                    }
                )
            }
        }
    }
}

/**
 * Renders ALL active V2 Video PiP & Image Overlays synced to [currentTimelineMs].
 * Video PiP clips decode actual video frames simultaneously via secondary TextureView-backed ExoPlayer.
 */
@OptIn(UnstableApi::class)
@Composable
fun LiveVideoPipOverlayLayer(
    overlays: List<TimelineOverlayClip>,
    selectedOverlayId: String,
    currentTimelineMs: Long,
    isMainPlayerPlaying: Boolean,
    isVisible: Boolean,
    onSelectOverlay: (String) -> Unit,
    onDragOverlayPosition: (id: String, newAnchorX: Float, newAnchorY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible || overlays.isEmpty()) return
    val activeClips = Stage6PipEngine.activeOverlaysAtMs(overlays, currentTimelineMs)
    if (activeClips.isEmpty()) return

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val boxW = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val boxH = constraints.maxHeight.coerceAtLeast(1).toFloat()

        activeClips.forEach { clip ->
            val isSel = clip.id == selectedOverlayId
            val itemW = with(density) { (boxW * clip.scale.coerceIn(0.12f, 0.95f)).toDp() }
            val shape = when (clip.cropMode) {
                "Circle" -> CircleShape
                "1:1", "16:9", "Fill" -> RoundedCornerShape(8.dp)
                else -> RoundedCornerShape(8.dp)
            }
            val aspectMod = when (clip.cropMode) {
                "Circle", "1:1" -> Modifier.aspectRatio(1f)
                "16:9" -> Modifier.aspectRatio(16f / 9f)
                else -> Modifier.aspectRatio(1f)
            }
            val centerPxX = clip.anchorX.coerceIn(0.05f, 0.95f) * boxW
            val centerPxY = clip.anchorY.coerceIn(0.05f, 0.95f) * boxH
            val halfPx = (boxW * clip.scale.coerceIn(0.12f, 0.95f)) / 2f

            Box(
                modifier = Modifier
                    .offset { IntOffset((centerPxX - halfPx).roundToInt(), (centerPxY - halfPx).roundToInt()) }
                    .size(itemW)
                    .then(aspectMod)
                    .graphicsLayer {
                        alpha = clip.opacity.coerceIn(0f, 1f)
                        rotationZ = clip.rotationDegrees
                    }
                    .clip(shape)
                    .border(
                        width = if (isSel) 2.dp else 1.dp,
                        color = if (isSel) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.55f),
                        shape = shape
                    )
                    .clickable { onSelectOverlay(clip.id) }
                    .pointerInput(clip.id, boxW, boxH) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (clip.anchorX + dragAmount.x / boxW).coerceIn(0.08f, 0.92f)
                            val ny = (clip.anchorY + dragAmount.y / boxH).coerceIn(0.08f, 0.92f)
                            onDragOverlayPosition(clip.id, nx, ny)
                        }
                    }
                    .testTag("preview_pip_layer_${clip.id}")
            ) {
                if (clip.isVideo) {
                    SyncedVideoPipPlayerItem(
                        clip = clip,
                        currentTimelineMs = currentTimelineMs,
                        isMainPlaying = isMainPlayerPlaying
                    )
                } else {
                    StaticImagePipItem(uriString = clip.uri, cropMode = clip.cropMode)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SyncedVideoPipPlayerItem(
    clip: TimelineOverlayClip,
    currentTimelineMs: Long,
    isMainPlaying: Boolean
) {
    val context = LocalContext.current
    val pipPlayer = remember(clip.id, clip.uri) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setMediaItem(MediaItem.fromUri(Uri.parse(clip.uri)))
            prepare()
        }
    }

    DisposableEffect(pipPlayer) {
        onDispose {
            runCatching { pipPlayer.release() }
        }
    }

    LaunchedEffect(clip.isMuted, clip.volumePercent) {
        pipPlayer.volume = if (clip.isMuted) 0f else (clip.volumePercent / 100f).coerceIn(0f, 1f)
    }

    LaunchedEffect(isMainPlaying, currentTimelineMs, clip.sourceStartMs, clip.timelineStartMs) {
        val desiredSourceMs = (clip.sourceStartMs + (currentTimelineMs - clip.timelineStartMs).coerceAtLeast(0L))
            .coerceAtLeast(0L)
        if (kotlin.math.abs(pipPlayer.currentPosition - desiredSourceMs) > 200L || !isMainPlaying) {
            pipPlayer.seekTo(desiredSourceMs)
        }
        if (isMainPlaying && !pipPlayer.isPlaying) {
            pipPlayer.playWhenReady = true
            pipPlayer.play()
        } else if (!isMainPlaying && pipPlayer.isPlaying) {
            pipPlayer.pause()
        }
    }

    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.texture_player_view, null) as PlayerView).apply {
                player = pipPlayer
                useController = false
                resizeMode = if (clip.cropMode == "Fit") {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            }
        },
        update = { pv ->
            pv.resizeMode = if (clip.cropMode == "Fit") {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            } else {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun StaticImagePipItem(uriString: String, cropMode: String) {
    val context = LocalContext.current
    var bmp by remember(uriString) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uriString) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    BitmapFactory.decodeStream(it)
                }
            }.getOrNull()
        }
    }
    val loaded = bmp
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = "Overlay image",
            contentScale = if (cropMode == "Fit") ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        )
    }
}
