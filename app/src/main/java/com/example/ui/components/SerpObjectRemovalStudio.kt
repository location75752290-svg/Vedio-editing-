package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.ui.theme.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val RemovePink = Color(0xFFFF4081)
private val RemoveCyan = Color(0xFF00E5FF)
private val RemoveGreen = Color(0xFF00E676)
private val RemoveRed = Color(0xFFFF5252)
private val RemoveAmber = Color(0xFFFFD54F)

/**
 * Interactive mask drawing & Before/After split-comparison overlay placed directly over `video_preview_frame`.
 */
@Composable
fun ObjectRemovalMaskOverlay(
    config: ObjectRemovalConfig,
    activeToolMode: MaskToolMode,
    brushSizeNorm: Float,
    edgeSoftness: Float,
    activeElements: List<MaskStrokeElement>,
    isDrawingEnabled: Boolean,
    previewBeforeBitmap: Bitmap? = null,
    previewAfterBitmap: Bitmap? = null,
    showBeforeAfter: Boolean = false,
    splitFraction: Float = 0.5f,
    onStrokeFinished: (MaskStrokeElement) -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var livePoints by remember { mutableStateOf<List<MaskPoint>>(emptyList()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .testTag("object_removal_mask_overlay")
    ) {
        // Optional Before / After real frame comparison wipe
        if (showBeforeAfter && previewBeforeBitmap != null && previewAfterBitmap != null) {
            Image(
                bitmap = previewAfterBitmap.asImageBitmap(),
                contentDescription = "Inpainted after preview",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            val safeSplit = splitFraction.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(safeSplit)
                    .fillMaxHeight()
                    .align(Alignment.CenterStart)
                    .clipToBounds()
            ) {
                Image(
                    bitmap = previewBeforeBitmap.asImageBitmap(),
                    contentDescription = "Original before preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = size.width * safeSplit
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(color = Color(0xAA000000), shape = RoundedCornerShape(4.dp)) {
                    Text("BEFORE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
                Surface(color = RemoveGreen.copy(alpha = 0.85f), shape = RoundedCornerShape(4.dp)) {
                    Text("AFTER", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
            }
        }

        // Mask overlay drawing & rendering canvas
        if (config.showMaskOverlay || isDrawingEnabled) {
            val drawModifier = if (isDrawingEnabled && !showBeforeAfter) {
                Modifier.pointerInput(activeToolMode, brushSizeNorm, edgeSoftness, boxSize) {
                    detectDragGestures(
                        onDragStart = { start ->
                            if (boxSize.width > 0 && boxSize.height > 0) {
                                livePoints = listOf(
                                    MaskPoint(
                                        (start.x / boxSize.width.toFloat()).coerceIn(0f, 1f),
                                        (start.y / boxSize.height.toFloat()).coerceIn(0f, 1f)
                                    )
                                )
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (boxSize.width > 0 && boxSize.height > 0) {
                                val nextPt = MaskPoint(
                                    (change.position.x / boxSize.width.toFloat()).coerceIn(0f, 1f),
                                    (change.position.y / boxSize.height.toFloat()).coerceIn(0f, 1f)
                                )
                                livePoints = if (activeToolMode == MaskToolMode.RECTANGLE && livePoints.size >= 2) {
                                    listOf(livePoints.first(), nextPt)
                                } else {
                                    livePoints + nextPt
                                }
                            }
                        },
                        onDragEnd = {
                            if (livePoints.isNotEmpty()) {
                                onStrokeFinished(
                                    MaskStrokeElement(
                                        mode = activeToolMode,
                                        points = livePoints,
                                        brushSizeNorm = brushSizeNorm,
                                        edgeSoftness = edgeSoftness
                                    )
                                )
                            }
                            livePoints = emptyList()
                        },
                        onDragCancel = {
                            livePoints = emptyList()
                        }
                    )
                }
            } else Modifier

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .then(drawModifier)
            ) {
                val allElements = if (livePoints.isNotEmpty()) {
                    activeElements + MaskStrokeElement(
                        mode = activeToolMode,
                        points = livePoints,
                        brushSizeNorm = brushSizeNorm,
                        edgeSoftness = edgeSoftness
                    )
                } else {
                    activeElements
                }

                val overlayColor = RemovePink.copy(alpha = config.maskOpacity.coerceIn(0.1f, 0.85f))
                val minDim = min(size.width, size.height)

                for (el in allElements) {
                    if (el.points.isEmpty()) continue
                    val isErase = el.mode == MaskToolMode.ERASER
                    val blend = if (isErase) BlendMode.Clear else BlendMode.SrcOver
                    val paintColor = if (isErase) Color.Transparent else overlayColor

                    when (el.mode) {
                        MaskToolMode.BRUSH, MaskToolMode.ERASER -> {
                            val strokeW = max(4f, el.brushSizeNorm.coerceIn(0.01f, 0.35f) * minDim)
                            if (el.points.size == 1) {
                                drawCircle(
                                    color = paintColor,
                                    radius = strokeW * 0.5f,
                                    center = Offset(el.points[0].x * size.width, el.points[0].y * size.height),
                                    blendMode = blend
                                )
                            } else {
                                val path = Path().apply {
                                    moveTo(el.points[0].x * size.width, el.points[0].y * size.height)
                                    for (i in 1 until el.points.size) {
                                        lineTo(el.points[i].x * size.width, el.points[i].y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = paintColor,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    blendMode = blend
                                )
                            }
                        }
                        MaskToolMode.RECTANGLE -> {
                            val p0 = el.points.first()
                            val p1 = el.points.last()
                            val left = min(p0.x, p1.x) * size.width
                            val top = min(p0.y, p1.y) * size.height
                            val rw = max(4f, max(p0.x, p1.x) * size.width - left)
                            val rh = max(4f, max(p0.y, p1.y) * size.height - top)
                            drawRect(overlayColor, topLeft = Offset(left, top), size = Size(rw, rh))
                            drawRect(Color.White.copy(alpha = 0.85f), topLeft = Offset(left, top), size = Size(rw, rh), style = Stroke(width = 2f))
                        }
                        MaskToolMode.FREEHAND -> {
                            val path = Path().apply {
                                moveTo(el.points[0].x * size.width, el.points[0].y * size.height)
                                for (i in 1 until el.points.size) {
                                    lineTo(el.points[i].x * size.width, el.points[i].y * size.height)
                                }
                                if (el.points.size >= 3) close()
                            }
                            if (el.points.size >= 3) {
                                drawPath(path, overlayColor)
                            }
                            drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(width = 2f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact-phone-safe SERP Object Removal Pro Studio Panel.
 * Zero fake AI claims, real offline pixel reconstruction controls, full Motion Tracking Pro integration.
 */
@Composable
fun SerpObjectRemovalStudioPanel(
    config: ObjectRemovalConfig,
    clipStartMs: Long,
    clipEndMs: Long,
    currentPlayheadMs: Long,
    activeToolMode: MaskToolMode,
    brushSizeNorm: Float,
    edgeSoftness: Float,
    canUndoMask: Boolean,
    canRedoMask: Boolean,
    hasTrackingData: Boolean,
    isPreviewBusy: Boolean,
    previewStats: InpaintFrameStats?,
    showBeforeAfter: Boolean,
    splitFraction: Float,
    statusMessage: String,
    maxPanelHeight: Dp,
    onToolModeChange: (MaskToolMode) -> Unit,
    onBrushSizeChange: (Float) -> Unit,
    onEdgeSoftnessChange: (Float) -> Unit,
    onConfigChange: (ObjectRemovalConfig) -> Unit,
    onUndoMask: () -> Unit,
    onRedoMask: () -> Unit,
    onClearMask: () -> Unit,
    onStepFrame: (deltaMs: Long) -> Unit,
    onCopyFromAdjacent: (deltaMs: Long) -> Unit,
    onGenerateFromTracking: () -> Unit,
    onRequestPreviewFrame: () -> Unit,
    onCancelPreview: () -> Unit,
    onToggleBeforeAfter: (Boolean) -> Unit,
    onSplitChange: (Float) -> Unit,
    onResetAll: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) } // 0=Mask, 1=Engine, 2=Preview
    val safeClipDurMs = (clipEndMs - clipStartMs).coerceAtLeast(200L)
    val effectiveStartMs = config.rangeStartMs.coerceIn(clipStartMs, clipEndMs - 50L)
    val effectiveEndMs = if (config.rangeEndMs > effectiveStartMs) config.rangeEndMs.coerceAtMost(clipEndMs) else clipEndMs

    val statusColor = when (config.lastStatus) {
        RemovalRunState.PREVIEWING, RemovalRunState.PROCESSING -> RemoveCyan
        RemovalRunState.COMPLETED -> RemoveGreen
        RemovalRunState.FAILED -> RemoveRed
        RemovalRunState.CANCELLED -> TextSecondary
        RemovalRunState.IDLE -> RemovePink
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxPanelHeight)
            .padding(horizontal = 12.dp)
            .testTag("object_removal_panel"),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = CharcoalSurfaceVariant,
        borderColor = RemovePink.copy(alpha = 0.55f),
        borderWidth = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Header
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
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = "SERP Object Removal Pro",
                        tint = RemovePink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SERP Object Removal",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = statusColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("object_removal_status_badge")
                    ) {
                        Text(
                            text = if (isPreviewBusy) "Working..." else config.lastStatus.label,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("close_object_removal_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Object Removal", tint = TextSecondary)
                }
            }

            if (statusMessage.isNotBlank()) {
                Text(
                    text = statusMessage,
                    color = if (config.lastStatus == RemovalRunState.FAILED) RemoveRed else TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            // 3 Tabs (48dp touch target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Mask (${config.frameMasks.size})", fontSize = 11.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("object_removal_tab_mask")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Engine", fontSize = 11.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("object_removal_tab_engine")
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("Preview", fontSize = 11.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("object_removal_tab_preview")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Scrollable body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        // Tool modes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple(MaskToolMode.BRUSH, "Brush", "orm_tool_brush"),
                                Triple(MaskToolMode.ERASER, "Eraser", "orm_tool_eraser"),
                                Triple(MaskToolMode.RECTANGLE, "Rect", "orm_tool_rect"),
                                Triple(MaskToolMode.FREEHAND, "Freehand", "orm_tool_freehand")
                            ).forEach { (mode, label, tag) ->
                                FilterChip(
                                    selected = activeToolMode == mode,
                                    onClick = { onToolModeChange(mode) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag(tag)
                                )
                            }
                        }

                        // Mask actions: Undo, Redo, Clear, Visibility
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onUndoMask,
                                enabled = canUndoMask,
                                modifier = Modifier.testTag("orm_mask_undo_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo mask stroke", tint = if (canUndoMask) TextPrimary else TextSecondary)
                            }
                            IconButton(
                                onClick = onRedoMask,
                                enabled = canRedoMask,
                                modifier = Modifier.testTag("orm_mask_redo_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo mask stroke", tint = if (canRedoMask) TextPrimary else TextSecondary)
                            }
                            OutlinedButton(
                                onClick = onClearMask,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("orm_mask_clear_btn")
                            ) {
                                Text("Clear", fontSize = 11.sp)
                            }
                            FilterChip(
                                selected = config.showMaskOverlay,
                                onClick = { onConfigChange(config.copy(showMaskOverlay = !config.showMaskOverlay)) },
                                label = { Text(if (config.showMaskOverlay) "Mask On" else "Hidden", fontSize = 11.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("orm_mask_visibility_toggle")
                            )
                        }

                        // Frame step & copy mask to adjacent frames
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onStepFrame(-33L) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("◀ -1f", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { onStepFrame(33L) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("▶ +1f", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { onCopyFromAdjacent(-100L) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Copy ←", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { onCopyFromAdjacent(100L) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Copy →", fontSize = 11.sp) }
                        }

                        // Motion Tracking Pro integration (never auto-approves removal!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onGenerateFromTracking,
                                enabled = hasTrackingData,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("orm_from_tracking_btn")
                            ) {
                                Icon(Icons.Default.TrackChanges, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (hasTrackingData) "Mask from Track" else "No Track Yet", fontSize = 11.sp)
                            }
                            FilterChip(
                                selected = config.isLinkedToTracking && !config.isTrackingDetached,
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            isLinkedToTracking = true,
                                            isTrackingDetached = !config.isTrackingDetached
                                        )
                                    )
                                },
                                label = {
                                    Text(
                                        if (config.isLinkedToTracking && !config.isTrackingDetached) "Linked" else "Detached",
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("orm_tracking_detach_toggle")
                            )
                        }

                        // Brush & mask refinement sliders
                        RemovalSliderRow("Brush Size", "${(brushSizeNorm * 100).roundToInt()}%", brushSizeNorm, 0.02f..0.28f, onBrushSizeChange)
                        RemovalSliderRow("Edge Softness", "${(edgeSoftness * 100).roundToInt()}%", edgeSoftness, 0f..1f, onEdgeSoftnessChange)
                        RemovalSliderRow(
                            "Expand / Contract",
                            "${if (config.expandPx > 0) "+" else ""}${config.expandPx}px",
                            config.expandPx.toFloat(),
                            -16f..24f
                        ) { onConfigChange(config.copy(expandPx = it.roundToInt())) }
                        RemovalSliderRow(
                            "Mask Feather",
                            "${config.featherPx}px",
                            config.featherPx.toFloat(),
                            0f..24f
                        ) { onConfigChange(config.copy(featherPx = it.roundToInt())) }
                        RemovalSliderRow(
                            "Mask Opacity",
                            "${(config.maskOpacity * 100).roundToInt()}%",
                            config.maskOpacity,
                            0.15f..0.85f
                        ) { onConfigChange(config.copy(maskOpacity = it)) }
                        RemovalSliderRow(
                            "Range Start",
                            formatOrmMs(effectiveStartMs),
                            ((effectiveStartMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 0.95f),
                            0f..0.95f
                        ) { frac ->
                            val s = clipStartMs + (frac * safeClipDurMs).toLong()
                            onConfigChange(config.copy(rangeStartMs = s, rangeEndMs = effectiveEndMs.coerceAtLeast(s + 100L)))
                        }
                        RemovalSliderRow(
                            "Range End",
                            formatOrmMs(effectiveEndMs),
                            ((effectiveEndMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0.05f, 1f),
                            0.05f..1f
                        ) { frac ->
                            val e = clipStartMs + (frac * safeClipDurMs).toLong()
                            onConfigChange(config.copy(rangeEndMs = e, rangeStartMs = effectiveStartMs.coerceAtMost(e - 100L)))
                        }
                    }

                    1 -> {
                        // Reconstruction method selection
                        Text("Reconstruction Method", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InpaintingMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = config.method == method,
                                    onClick = { onConfigChange(config.copy(method = method)) },
                                    label = { Text(method.label, fontSize = 11.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("orm_method_${method.name.lowercase()}")
                                )
                            }
                        }
                        Text(config.method.shortDesc, color = RemoveCyan, fontSize = 10.sp)

                        // Quality
                        Text("Processing Quality", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RemovalQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = config.quality == q,
                                    onClick = { onConfigChange(config.copy(quality = q)) },
                                    label = { Text(q.label, fontSize = 11.sp) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                )
                            }
                        }

                        RemovalSliderRow("Removal Strength", "${(config.removalStrength * 100).roundToInt()}%", config.removalStrength, 0.1f..1.0f) {
                            onConfigChange(config.copy(removalStrength = it))
                        }
                        RemovalSliderRow("Edge Blending", "${(config.edgeBlending * 100).roundToInt()}%", config.edgeBlending, 0f..1f) {
                            onConfigChange(config.copy(edgeBlending = it))
                        }
                        RemovalSliderRow("Temporal Neighbors", "${config.temporalRadiusFrames} frames", config.temporalRadiusFrames.toFloat(), 1f..6f) {
                            onConfigChange(config.copy(temporalRadiusFrames = it.roundToInt()))
                        }
                        RemovalSliderRow("Neighbor Step", "${config.neighborStepMs}ms", config.neighborStepMs.toFloat(), 66f..500f) {
                            onConfigChange(config.copy(neighborStepMs = it.roundToInt().toLong()))
                        }
                        RemovalSliderRow("Anti-Flicker Consistency", "${(config.temporalConsistency * 100).roundToInt()}%", config.temporalConsistency, 0f..0.75f) {
                            onConfigChange(config.copy(temporalConsistency = it))
                        }

                        Surface(
                            color = ObsidianBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Honest offline reconstruction: uses neighbor-frame sampling, SSD texture patch cloning, and harmonic boundary diffusion. No generative AI model is bundled; complex unseen details behind static objects cannot be hallucinated.",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onRequestPreviewFrame,
                                enabled = !isPreviewBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RemoveCyan, contentColor = Color.Black),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("orm_preview_frame_btn")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preview Frame", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (isPreviewBusy) {
                                OutlinedButton(
                                    onClick = onCancelPreview,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RemoveRed),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Cancel", fontSize = 12.sp)
                                }
                            } else {
                                FilterChip(
                                    selected = showBeforeAfter,
                                    onClick = { onToggleBeforeAfter(!showBeforeAfter) },
                                    label = { Text(if (showBeforeAfter) "Compare On" else "Before/After", fontSize = 11.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("orm_before_after_toggle")
                                )
                            }
                        }

                        if (showBeforeAfter) {
                            RemovalSliderRow(
                                "Before / After Split",
                                "${(splitFraction * 100).roundToInt()}%",
                                splitFraction,
                                0.05f..0.95f,
                                onSplitChange
                            )
                        }

                        if (previewStats != null) {
                            Surface(
                                color = ObsidianBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, RemoveGreen.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Measured Frame Reconstruction", color = RemoveGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Masked pixels: ${previewStats.maskedPixels}", color = TextPrimary, fontSize = 11.sp)
                                    Text("Temporal neighbor recovery: ${previewStats.temporalCoveragePct}% (${previewStats.neighborsAccepted} neighbors)", color = TextSecondary, fontSize = 11.sp)
                                    Text("Spatial / exemplar fill: ${previewStats.spatialFallbackPct}%", color = TextSecondary, fontSize = 11.sp)
                                    Text("Elapsed: ${previewStats.elapsedMs}ms at ${formatOrmMs(currentPlayheadMs)}", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        } else {
                            Text(
                                "Tap 'Preview Frame' to run real pixel reconstruction on the current frame and inspect Before/After before applying removal to export.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onResetAll,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("object_removal_reset_btn")
                ) { Text("Reset", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("object_removal_cancel_btn")
                ) { Text("Cancel", fontSize = 12.sp) }
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(containerColor = RemovePink, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("apply_object_removal_button")
                ) { Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun RemovalSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TextSecondary, fontSize = 11.sp)
            Text(valueText, color = RemovePink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = RemovePink, activeTrackColor = RemovePink),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
    }
}

private fun formatOrmMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val sec = safe / 1000L
    val tenths = (safe % 1000L) / 100L
    return "${sec}.${tenths}s"
}
