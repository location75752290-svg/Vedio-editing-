package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val TrackCyan = Color(0xFF00E5FF)
private val TrackGold = Color(0xFFFFD54F)
private val TrackOrange = Color(0xFFFF9800)
private val TrackRed = Color(0xFFFF5252)
private val TrackGreen = Color(0xFF00E676)

/**
 * Interactive preview overlay drawn directly over `video_preview_frame`.
 * - When [isEditing] is true, shows the draggable & resizable target boundary box so the user
 *   can select a tracking region or manually correct a frame's box position.
 * - Renders live preview indicators for every enabled attachment following the resolved tracking path.
 */
@Composable
fun MotionTrackingPreviewOverlay(
    config: MotionTrackingConfig,
    clipTimeMs: Long,
    isEditing: Boolean,
    onTargetRectChange: (TrackingRegionRect) -> Unit,
    onManualCorrectCommit: (TrackingRegionRect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val currentKf = remember(config.keyframes, clipTimeMs) {
        MotionTrackingMath.interpolateAt(config.keyframes, clipTimeMs)
    }

    val displayRect = remember(isEditing, currentKf, config.targetRect) {
        if (currentKf != null && !currentKf.isLost && !currentKf.isSceneCut) {
            TrackingRegionRect(currentKf.centerX, currentKf.centerY, currentKf.width, currentKf.height).normalized()
        } else {
            config.targetRect.normalized()
        }
    }

    val boxStrokeColor = when {
        currentKf?.isSceneCut == true || currentKf?.isLost == true -> TrackRed
        currentKf?.isOccluded == true -> TrackOrange
        currentKf?.isManual == true -> TrackGold
        else -> TrackCyan
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .testTag("motion_track_preview_overlay")
    ) {
        // 1. Live preview rendering of enabled attachments
        if (config.isEnabled && boxSize.width > 0 && boxSize.height > 0) {
            val wPx = boxSize.width.toFloat()
            val hPx = boxSize.height.toFloat()
            for (att in config.attachments) {
                if (!att.enabled) continue
                val tx = MotionTrackingMath.resolveAttachmentTransform(att, config, clipTimeMs)
                if (!tx.visible || tx.opacity <= 0.01f) continue

                val attW = (tx.widthNorm * wPx).coerceAtLeast(18f)
                val attH = (tx.heightNorm * hPx).coerceAtLeast(18f)
                val leftPx = (tx.centerX * wPx - attW * 0.5f).roundToInt()
                val topPx = (tx.centerY * hPx - attH * 0.5f).roundToInt()

                when (att.kind) {
                    TrackedAttachmentKind.BLUR_REGION -> {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { attW.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { attH.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = tx.rotationDeg
                                    alpha = tx.opacity
                                }
                                .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                                .border(1.5.dp, TrackCyan.copy(alpha = 0.85f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("BLUR", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    TrackedAttachmentKind.PIXELATION_REGION -> {
                        Canvas(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { attW.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { attH.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = tx.rotationDeg
                                    alpha = tx.opacity
                                }
                        ) {
                            val cols = 5
                            val rows = 4
                            val cw = size.width / cols
                            val ch = size.height / rows
                            for (r in 0 until rows) {
                                for (c in 0 until cols) {
                                    val shade = if ((r + c) % 2 == 0) 0.52f else 0.28f
                                    drawRect(
                                        color = Color(shade, shade, shade, 0.78f),
                                        topLeft = Offset(c * cw, r * ch),
                                        size = Size(cw, ch)
                                    )
                                }
                            }
                            drawRect(TrackGold.copy(alpha = 0.8f), style = Stroke(width = 2f))
                        }
                    }
                    TrackedAttachmentKind.TEXT -> {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { attW.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { attH.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = tx.rotationDeg
                                    alpha = tx.opacity
                                }
                                .background(Color(0x880C0E14), RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = att.textContent.ifBlank { att.label },
                                color = parseHexComposeColor(att.colorHex, Color.White),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TrackedAttachmentKind.STICKER -> {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { attW.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { attH.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = tx.rotationDeg
                                    alpha = tx.opacity
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(att.stickerEmoji.ifBlank { "🎯" }, fontSize = 24.sp)
                        }
                    }
                    TrackedAttachmentKind.SHAPE_OVERLAY -> {
                        Canvas(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { attW.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { attH.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = tx.rotationDeg
                                    alpha = tx.opacity
                                }
                        ) {
                            val strokeColor = parseHexComposeColor(att.colorHex, TrackCyan)
                            val stroke = Stroke(width = 4f)
                            when (att.shapeKind) {
                                TrackedShapeKind.RECTANGLE -> drawRoundRect(strokeColor, cornerRadius = CornerRadius(8f, 8f), style = stroke)
                                TrackedShapeKind.CIRCLE -> drawOval(strokeColor, style = stroke)
                                TrackedShapeKind.CALLOUT -> {
                                    drawRoundRect(strokeColor.copy(alpha = 0.25f), cornerRadius = CornerRadius(12f, 12f))
                                    drawRoundRect(strokeColor, cornerRadius = CornerRadius(12f, 12f), style = stroke)
                                }
                                TrackedShapeKind.ARROW -> {
                                    val path = Path().apply {
                                        moveTo(size.width * 0.1f, size.height * 0.5f)
                                        lineTo(size.width * 0.85f, size.height * 0.5f)
                                        lineTo(size.width * 0.62f, size.height * 0.2f)
                                        moveTo(size.width * 0.85f, size.height * 0.5f)
                                        lineTo(size.width * 0.62f, size.height * 0.8f)
                                    }
                                    drawPath(path, strokeColor, style = stroke)
                                }
                            }
                        }
                    }
                    TrackedAttachmentKind.IMAGE_OVERLAY,
                    TrackedAttachmentKind.PIP_OVERLAY -> {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(leftPx, topPx) }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { attW.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { attH.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = tx.rotationDeg
                                    alpha = tx.opacity
                                }
                                .background(ElectricBlue.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                .border(1.5.dp, ElectricBlue, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (att.kind == TrackedAttachmentKind.PIP_OVERLAY) "PiP" else "IMG",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Interactive target selection & manual correction box (only while editing)
        if (isEditing && boxSize.width > 0 && boxSize.height > 0) {
            var dragRect by remember(displayRect) { mutableStateOf(displayRect) }
            val wPx = boxSize.width.toFloat()
            val hPx = boxSize.height.toFloat()
            val density = androidx.compose.ui.platform.LocalDensity.current

            val boxW = (dragRect.width * wPx).coerceAtLeast(36f)
            val boxH = (dragRect.height * hPx).coerceAtLeast(36f)
            val leftPx = (dragRect.centerX * wPx - boxW * 0.5f).roundToInt()
            val topPx = (dragRect.centerY * hPx - boxH * 0.5f).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(leftPx, topPx) }
                    .size(
                        width = with(density) { boxW.toDp() },
                        height = with(density) { boxH.toDp() }
                    )
                    .border(2.dp, boxStrokeColor, RoundedCornerShape(8.dp))
                    .background(boxStrokeColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .pointerInput(boxSize) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val next = dragRect.copy(
                                    centerX = dragRect.centerX + dragAmount.x / wPx,
                                    centerY = dragRect.centerY + dragAmount.y / hPx
                                ).normalized()
                                dragRect = next
                                onTargetRectChange(next)
                            },
                            onDragEnd = {
                                onManualCorrectCommit(dragRect)
                            }
                        )
                    }
            ) {
                // Center crosshair
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    drawLine(boxStrokeColor, Offset(cx - 8f, cy), Offset(cx + 8f, cy), strokeWidth = 2f)
                    drawLine(boxStrokeColor, Offset(cx, cy - 8f), Offset(cx, cy + 8f), strokeWidth = 2f)
                }

                // Confidence tag
                val tagLabel = when {
                    currentKf?.isSceneCut == true -> "SCENE CUT"
                    currentKf?.isLost == true -> "LOST"
                    currentKf?.isOccluded == true -> "OCCLUDED"
                    currentKf?.isManual == true -> "MANUAL"
                    currentKf != null -> "${(currentKf.confidence * 100).roundToInt()}%"
                    else -> "TARGET"
                }
                Surface(
                    color = boxStrokeColor,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                ) {
                    Text(
                        text = tagLabel,
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                // Bottom-right resize handle (48dp touch area via padding)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .pointerInput(boxSize) {
                            detectDragGestures(
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = dragRect.copy(
                                        width = (dragRect.width + dragAmount.x / wPx * 1.6f),
                                        height = (dragRect.height + dragAmount.y / hPx * 1.6f)
                                    ).normalized()
                                    dragRect = next
                                    onTargetRectChange(next)
                                },
                                onDragEnd = {
                                    onManualCorrectCommit(dragRect)
                                }
                            )
                        },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(boxStrokeColor, CircleShape)
                            .border(1.dp, Color.Black, CircleShape)
                    )
                }
            }
        }
    }
}

/**
 * Full-featured SERP Motion Tracking Pro studio panel sized responsively for compact phones.
 */
@Composable
fun SerpMotionTrackingStudioPanel(
    config: MotionTrackingConfig,
    clipStartMs: Long,
    clipEndMs: Long,
    currentPlayheadMs: Long,
    isTrackingRunning: Boolean,
    isTrackingPaused: Boolean,
    trackingProgressPct: Int,
    statusMessage: String,
    maxPanelHeight: Dp,
    onConfigChange: (MotionTrackingConfig) -> Unit,
    onSeekToMs: (Long) -> Unit,
    onStepFrame: (deltaMs: Long) -> Unit,
    onStartTracking: (direction: TrackingDirection, startMs: Long, endMs: Long) -> Unit,
    onTogglePause: () -> Unit,
    onStopTracking: () -> Unit,
    onRetrackSection: () -> Unit,
    onPickImageOverlay: (attachmentId: String) -> Unit,
    onResetAll: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Track, 1 = Attachments
    var timelineZoom by remember { mutableStateOf(1) } // 1x, 2x, 3x
    var selectedAttachmentId by remember(config.attachments) {
        mutableStateOf(config.attachments.firstOrNull()?.id)
    }

    val safeClipDurMs = (clipEndMs - clipStartMs).coerceAtLeast(200L)
    val effectiveStartMs = config.trackStartMs.coerceIn(clipStartMs, clipEndMs - 50L)
    val effectiveEndMs = if (config.trackEndMs > effectiveStartMs) {
        config.trackEndMs.coerceAtMost(clipEndMs)
    } else {
        clipEndMs
    }

    val statusColor = when (config.lastStatus) {
        TrackingRunState.TRACKING -> TrackCyan
        TrackingRunState.PAUSED -> TrackOrange
        TrackingRunState.COMPLETED -> TrackGreen
        TrackingRunState.LOST, TrackingRunState.FAILED -> TrackRed
        TrackingRunState.CANCELLED -> TextSecondary
        TrackingRunState.IDLE -> ElectricBlue
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxPanelHeight)
            .padding(horizontal = 12.dp)
            .testTag("motion_track_panel"),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = CharcoalSurfaceVariant,
        borderColor = TrackCyan.copy(alpha = 0.55f),
        borderWidth = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Header row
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
                        imageVector = Icons.Default.TrackChanges,
                        contentDescription = "SERP Motion Tracking Pro",
                        tint = TrackCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SERP Motion Track",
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
                        modifier = Modifier.testTag("motion_track_status_badge")
                    ) {
                        Text(
                            text = if (isTrackingRunning && isTrackingPaused) "Paused"
                            else if (isTrackingRunning) "${trackingProgressPct}%"
                            else config.lastStatus.label,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("close_motion_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Motion Tracking",
                        tint = TextSecondary
                    )
                }
            }

            if (isTrackingRunning || statusMessage.isNotBlank()) {
                if (isTrackingRunning) {
                    LinearProgressIndicator(
                        progress = { (trackingProgressPct / 100f).coerceIn(0f, 1f) },
                        color = TrackCyan,
                        trackColor = ObsidianBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = statusMessage,
                    color = if (config.lastStatus == TrackingRunState.LOST || config.lastStatus == TrackingRunState.FAILED) TrackRed else TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Tab selector (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Track (${config.keyframes.size} KF)", fontSize = 12.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("motion_track_tab_track")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Attachments (${config.attachments.size})", fontSize = 12.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("motion_track_tab_attachments")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Scrollable body content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedTab == 0) {
                    // Primary tracking transport buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { onStartTracking(TrackingDirection.FORWARD, effectiveStartMs, effectiveEndMs) },
                            enabled = !isTrackingRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = TrackCyan, contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("motion_track_fwd_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Track Fwd", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onStartTracking(TrackingDirection.BACKWARD, effectiveStartMs, effectiveEndMs) },
                            enabled = !isTrackingRunning,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("motion_track_bwd_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Track Bwd", fontSize = 12.sp)
                        }
                        if (isTrackingRunning) {
                            OutlinedButton(
                                onClick = onTogglePause,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("motion_track_pause_btn")
                            ) {
                                Text(if (isTrackingPaused) "Resume" else "Pause", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onStopTracking,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TrackRed),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("motion_track_stop_btn")
                            ) {
                                Text("Stop", fontSize = 12.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onRetrackSection,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("motion_track_retrack_btn")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Re-track", fontSize = 12.sp)
                            }
                        }
                    }

                    // Frame-by-frame & keyframe controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                            onClick = {
                                val updatedKfs = MotionTrackingMath.manualCorrectAt(
                                    config.keyframes,
                                    currentPlayheadMs,
                                    config.targetRect
                                )
                                onConfigChange(config.copy(keyframes = updatedKfs, isEnabled = true))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("motion_track_add_kf_btn")
                        ) {
                            Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add KF", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val updatedKfs = MotionTrackingMath.deleteKeyframe(config.keyframes, currentPlayheadMs, toleranceMs = 60L)
                                onConfigChange(config.copy(keyframes = updatedKfs))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("motion_track_del_kf_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Del KF", fontSize = 11.sp)
                        }
                    }

                    // Zoomable Keyframe Timeline
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Keyframe Timeline (${formatMsShort(currentPlayheadMs)})",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1, 2, 3).forEach { z ->
                                Surface(
                                    color = if (timelineZoom == z) TrackCyan.copy(alpha = 0.25f) else ObsidianBackground,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, if (timelineZoom == z) TrackCyan else GlassBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { timelineZoom = z }
                                        .testTag("motion_track_zoom_${z}x")
                                ) {
                                    Text(
                                        "${z}x",
                                        color = if (timelineZoom == z) TrackCyan else TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    val timelineScroll = rememberScrollState()
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianBackground)
                            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                    ) {
                        val contentWidth = maxWidth * timelineZoom
                        Box(
                            modifier = Modifier
                                .horizontalScroll(timelineScroll)
                                .width(contentWidth)
                                .fillMaxHeight()
                                .pointerInput(clipStartMs, safeClipDurMs, contentWidth) {
                                    detectTapGestures { offset ->
                                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        onSeekToMs(clipStartMs + (frac * safeClipDurMs).toLong())
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                // Track range highlight
                                val sFrac = ((effectiveStartMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 1f)
                                val eFrac = ((effectiveEndMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 1f)
                                drawRect(
                                    color = TrackCyan.copy(alpha = 0.14f),
                                    topLeft = Offset(sFrac * size.width, 0f),
                                    size = Size(((eFrac - sFrac) * size.width).coerceAtLeast(2f), size.height)
                                )
                                // Baseline
                                drawLine(
                                    color = GlassBorder,
                                    start = Offset(0f, size.height * 0.5f),
                                    end = Offset(size.width, size.height * 0.5f),
                                    strokeWidth = 2f
                                )
                                // Keyframe dots
                                for (kf in config.keyframes) {
                                    val x = (((kf.timeMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 1f)) * size.width
                                    val color = when {
                                        kf.isLost || kf.isSceneCut -> TrackRed
                                        kf.isOccluded -> TrackOrange
                                        kf.isManual -> TrackGold
                                        else -> TrackCyan
                                    }
                                    drawCircle(color = color, radius = if (kf.isManual) 7f else 5f, center = Offset(x, size.height * 0.5f))
                                }
                                // Playhead line
                                val phX = (((currentPlayheadMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 1f)) * size.width
                                drawLine(Color.White, Offset(phX, 0f), Offset(phX, size.height), strokeWidth = 3f)
                            }
                        }
                    }

                    // Range & precision sliders
                    CompactSliderRow(
                        label = "Start Range",
                        valueText = formatMsShort(effectiveStartMs),
                        value = ((effectiveStartMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 0.95f),
                        valueRange = 0f..0.95f,
                        onValueChange = { frac ->
                            val newStart = clipStartMs + (frac * safeClipDurMs).toLong()
                            val safeEnd = effectiveEndMs.coerceAtLeast(newStart + 100L).coerceAtMost(clipEndMs)
                            onConfigChange(config.copy(trackStartMs = newStart, trackEndMs = safeEnd))
                        }
                    )
                    CompactSliderRow(
                        label = "End Range",
                        valueText = formatMsShort(effectiveEndMs),
                        value = ((effectiveEndMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0.05f, 1f),
                        valueRange = 0.05f..1f,
                        onValueChange = { frac ->
                            val newEnd = clipStartMs + (frac * safeClipDurMs).toLong()
                            val safeStart = effectiveStartMs.coerceAtMost(newEnd - 100L).coerceAtLeast(clipStartMs)
                            onConfigChange(config.copy(trackStartMs = safeStart, trackEndMs = newEnd))
                        }
                    )
                    CompactSliderRow(
                        label = "Sensitivity",
                        valueText = "${(config.sensitivity * 100).roundToInt()}%",
                        value = config.sensitivity.coerceIn(0.1f, 1f),
                        valueRange = 0.1f..1f,
                        onValueChange = { onConfigChange(config.copy(sensitivity = it)) }
                    )
                    CompactSliderRow(
                        label = "Confidence Threshold",
                        valueText = "${(config.confidenceThreshold * 100).roundToInt()}%",
                        value = config.confidenceThreshold.coerceIn(0.15f, 0.90f),
                        valueRange = 0.15f..0.90f,
                        onValueChange = { onConfigChange(config.copy(confidenceThreshold = it)) }
                    )
                    Text(
                        text = "Tip: Drag or resize the box on the video preview to lock a target or manually fix a frame.",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                } else {
                    // ATTACHMENTS TAB
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val addConfigs = listOf(
                            Triple(TrackedAttachmentKind.TEXT, "Text", "motion_track_add_text_btn"),
                            Triple(TrackedAttachmentKind.STICKER, "Sticker", "motion_track_add_sticker_btn"),
                            Triple(TrackedAttachmentKind.IMAGE_OVERLAY, "Image", "motion_track_add_image_btn"),
                            Triple(TrackedAttachmentKind.BLUR_REGION, "Blur", "motion_track_add_blur_btn"),
                            Triple(TrackedAttachmentKind.PIXELATION_REGION, "Pixelate", "motion_track_add_pixelate_btn"),
                            Triple(TrackedAttachmentKind.SHAPE_OVERLAY, "Shape", "motion_track_add_shape_btn"),
                            Triple(TrackedAttachmentKind.PIP_OVERLAY, "PiP", "motion_track_add_pip_btn")
                        )
                        addConfigs.forEach { (kind, label, tag) ->
                            OutlinedButton(
                                onClick = {
                                    val newItem = TrackedAttachmentItem(
                                        kind = kind,
                                        label = "$label ${config.attachments.size + 1}",
                                        textContent = "TRACKED",
                                        offsetY = if (kind == TrackedAttachmentKind.BLUR_REGION || kind == TrackedAttachmentKind.PIXELATION_REGION) 0f else -0.10f,
                                        startMs = effectiveStartMs,
                                        endMs = effectiveEndMs
                                    )
                                    val updated = config.attachments + newItem
                                    selectedAttachmentId = newItem.id
                                    onConfigChange(config.copy(attachments = updated, isEnabled = true))
                                    if (kind == TrackedAttachmentKind.IMAGE_OVERLAY) {
                                        onPickImageOverlay(newItem.id)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(tag)
                            ) {
                                Text("+ $label", fontSize = 11.sp)
                            }
                        }
                    }

                    if (config.attachments.isEmpty()) {
                        Text(
                            "No tracked attachments added yet. Tap any type above to lock text, sticker, image, blur, pixelation, shape, or PiP to this object.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            config.attachments.forEach { att ->
                                val isSel = att.id == selectedAttachmentId
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedAttachmentId = att.id },
                                    label = {
                                        Text(
                                            "${if (att.enabled) "" else "Off • "}${att.label}",
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        val activeAtt = config.attachments.firstOrNull { it.id == selectedAttachmentId }
                            ?: config.attachments.first()

                        val updateAtt: (TrackedAttachmentItem) -> Unit = { updated ->
                            onConfigChange(
                                config.copy(
                                    attachments = config.attachments.map { if (it.id == updated.id) updated else it }
                                )
                            )
                        }

                        // Toggle row: Enable, Attach/Detach, Delete
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = activeAtt.enabled,
                                onClick = { updateAtt(activeAtt.copy(enabled = !activeAtt.enabled)) },
                                label = { Text(if (activeAtt.enabled) "Enabled" else "Hidden", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = activeAtt.isAttached,
                                onClick = { updateAtt(activeAtt.copy(isAttached = !activeAtt.isAttached)) },
                                label = { Text(if (activeAtt.isAttached) "Attached" else "Detached", fontSize = 11.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("motion_track_detach_toggle")
                            )
                            IconButton(
                                onClick = {
                                    val remaining = config.attachments.filterNot { it.id == activeAtt.id }
                                    selectedAttachmentId = remaining.firstOrNull()?.id
                                    onConfigChange(config.copy(attachments = remaining))
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete attachment", tint = TrackRed)
                            }
                        }

                        // Kind-specific controls
                        when (activeAtt.kind) {
                            TrackedAttachmentKind.TEXT -> {
                                OutlinedTextField(
                                    value = activeAtt.textContent,
                                    onValueChange = { updateAtt(activeAtt.copy(textContent = it.take(40))) },
                                    label = { Text("Tracked Text", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            TrackedAttachmentKind.STICKER -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    listOf("🎯", "🔥", "⭐", "💎", "👀", "👑", "🚀", "❤️").forEach { emoji ->
                                        Surface(
                                            color = if (activeAtt.stickerEmoji == emoji) TrackCyan.copy(alpha = 0.25f) else ObsidianBackground,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable { updateAtt(activeAtt.copy(stickerEmoji = emoji)) }
                                        ) {
                                            Text(emoji, fontSize = 20.sp, modifier = Modifier.padding(8.dp))
                                        }
                                    }
                                }
                            }
                            TrackedAttachmentKind.SHAPE_OVERLAY -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TrackedShapeKind.entries.forEach { sk ->
                                        FilterChip(
                                            selected = activeAtt.shapeKind == sk,
                                            onClick = { updateAtt(activeAtt.copy(shapeKind = sk)) },
                                            label = { Text(sk.label, fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                            TrackedAttachmentKind.BLUR_REGION -> {
                                CompactSliderRow(
                                    label = "Blur Strength",
                                    valueText = "${activeAtt.blurStrength}",
                                    value = activeAtt.blurStrength.toFloat(),
                                    valueRange = 2f..32f,
                                    onValueChange = { updateAtt(activeAtt.copy(blurStrength = it.roundToInt())) }
                                )
                            }
                            TrackedAttachmentKind.PIXELATION_REGION -> {
                                CompactSliderRow(
                                    label = "Pixel Block Size",
                                    valueText = "${activeAtt.pixelBlockSize}px",
                                    value = activeAtt.pixelBlockSize.toFloat(),
                                    valueRange = 4f..48f,
                                    onValueChange = { updateAtt(activeAtt.copy(pixelBlockSize = it.roundToInt())) }
                                )
                            }
                            TrackedAttachmentKind.IMAGE_OVERLAY -> {
                                OutlinedButton(
                                    onClick = { onPickImageOverlay(activeAtt.id) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (activeAtt.imageUri.isBlank()) "Pick Image" else "Change Image", fontSize = 12.sp)
                                }
                            }
                            TrackedAttachmentKind.PIP_OVERLAY -> {
                                Text(
                                    "Uses your active PiP overlay image (or pick a custom image inside Image mode).",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        // Common transform controls
                        CompactSliderRow(
                            label = "Offset X",
                            valueText = String.format(Locale.US, "%+.2f", activeAtt.offsetX),
                            value = activeAtt.offsetX,
                            valueRange = -0.5f..0.5f,
                            onValueChange = { updateAtt(activeAtt.copy(offsetX = it)) }
                        )
                        CompactSliderRow(
                            label = "Offset Y",
                            valueText = String.format(Locale.US, "%+.2f", activeAtt.offsetY),
                            value = activeAtt.offsetY,
                            valueRange = -0.5f..0.5f,
                            onValueChange = { updateAtt(activeAtt.copy(offsetY = it)) }
                        )
                        CompactSliderRow(
                            label = "Width",
                            valueText = "${(activeAtt.widthNorm * 100).roundToInt()}%",
                            value = activeAtt.widthNorm,
                            valueRange = 0.05f..0.90f,
                            onValueChange = { updateAtt(activeAtt.copy(widthNorm = it)) }
                        )
                        CompactSliderRow(
                            label = "Height",
                            valueText = "${(activeAtt.heightNorm * 100).roundToInt()}%",
                            value = activeAtt.heightNorm,
                            valueRange = 0.05f..0.90f,
                            onValueChange = { updateAtt(activeAtt.copy(heightNorm = it)) }
                        )
                        CompactSliderRow(
                            label = "Scale",
                            valueText = String.format(Locale.US, "%.2fx", activeAtt.scale),
                            value = activeAtt.scale,
                            valueRange = 0.3f..3.0f,
                            onValueChange = { updateAtt(activeAtt.copy(scale = it)) }
                        )
                        CompactSliderRow(
                            label = "Rotation",
                            valueText = "${activeAtt.rotationDeg.roundToInt()}°",
                            value = activeAtt.rotationDeg,
                            valueRange = -180f..180f,
                            onValueChange = { updateAtt(activeAtt.copy(rotationDeg = it)) }
                        )
                        CompactSliderRow(
                            label = "Opacity",
                            valueText = "${(activeAtt.opacity * 100).roundToInt()}%",
                            value = activeAtt.opacity,
                            valueRange = 0.1f..1.0f,
                            onValueChange = { updateAtt(activeAtt.copy(opacity = it)) }
                        )
                        CompactSliderRow(
                            label = "Time Offset",
                            valueText = "${activeAtt.timeOffsetMs}ms",
                            value = activeAtt.timeOffsetMs.toFloat(),
                            valueRange = -1000f..1000f,
                            onValueChange = { updateAtt(activeAtt.copy(timeOffsetMs = it.roundToInt().toLong())) }
                        )
                        CompactSliderRow(
                            label = "Visible Start",
                            valueText = formatMsShort(activeAtt.startMs.coerceIn(clipStartMs, clipEndMs)),
                            value = ((activeAtt.startMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0f, 0.98f),
                            valueRange = 0f..0.98f,
                            onValueChange = { f ->
                                val s = clipStartMs + (f * safeClipDurMs).toLong()
                                updateAtt(activeAtt.copy(startMs = s, endMs = activeAtt.endMs.coerceAtLeast(s + 50L)))
                            }
                        )
                        CompactSliderRow(
                            label = "Visible End",
                            valueText = formatMsShort(activeAtt.endMs.coerceIn(clipStartMs, clipEndMs)),
                            value = ((activeAtt.endMs - clipStartMs).toFloat() / safeClipDurMs).coerceIn(0.02f, 1f),
                            valueRange = 0.02f..1f,
                            onValueChange = { f ->
                                val e = clipStartMs + (f * safeClipDurMs).toLong()
                                updateAtt(activeAtt.copy(endMs = e, startMs = activeAtt.startMs.coerceAtMost(e - 50L)))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Footer actions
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
                        .testTag("motion_track_reset_btn")
                ) {
                    Text("Reset", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("motion_track_cancel_btn")
                ) {
                    Text("Cancel", fontSize = 12.sp)
                }
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(containerColor = TrackCyan, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("apply_motion_track_button")
                ) {
                    Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = TextSecondary, fontSize = 11.sp)
            Text(valueText, color = TrackCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = TrackCyan, activeTrackColor = TrackCyan),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
    }
}

private fun formatMsShort(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val sec = safe / 1000L
    val tenths = (safe % 1000L) / 100L
    return "${sec}.${tenths}s"
}

private fun parseHexComposeColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
