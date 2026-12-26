package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val ScGreen = Color(0xFF00E676)
private val ScCyan = Color(0xFF00E5FF)
private val ScRose = Color(0xFFFF4081)
private val ScAmber = Color(0xFFFFD54F)
private val ScPurple = Color(0xFFD500F9)

/**
 * Interactive zoomed & horizontally scrollable timeline strip showing:
 * - Real decoded audio waveform (when available)
 * - Measured silence / pause / low-volume regions
 * - Detected scene transition markers
 * - Draggable start/end cut boundaries for the active segment
 * - Tap-to-seek playhead
 */
@Composable
fun SmartCutTimelineStrip(
    clipStartMs: Long,
    clipEndMs: Long,
    currentPlayheadMs: Long,
    waveform: List<WaveformSample>,
    segments: List<SmartCutSegment>,
    focusedSegmentId: String?,
    zoomLevel: Float,
    onSeek: (Long) -> Unit,
    onSelectSegment: (String) -> Unit,
    onBoundaryDrag: (id: String, newStartMs: Long, newEndMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spanMs = (clipEndMs - clipStartMs).coerceAtLeast(100L)
    val hScroll = rememberScrollState()
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var dragMode by remember { mutableStateOf(0) } // 0=none, 1=startHandle, 2=endHandle
    val density = androidx.compose.ui.platform.LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF101319))
            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
    ) {
        val baseWidth = maxWidth.coerceAtLeast(240.dp)
        val contentWidth = baseWidth * zoomLevel.coerceIn(1f, 8f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll)
        ) {
            val focusedSeg = segments.firstOrNull { it.id == focusedSegmentId && !it.isApplied }
            val currentSegments by rememberUpdatedState(segments)
            val currentFocused by rememberUpdatedState(focusedSeg)
            val currentOnSeek by rememberUpdatedState(onSeek)
            val currentOnSelect by rememberUpdatedState(onSelectSegment)
            val currentOnDrag by rememberUpdatedState(onBoundaryDrag)

            Canvas(
                modifier = Modifier
                    .width(contentWidth)
                    .height(92.dp)
                    .onSizeChanged { boxSize = it }
                    .pointerInput(clipStartMs, clipEndMs, spanMs) {
                        detectTapGestures { offset ->
                            if (boxSize.width > 0) {
                                val frac = (offset.x / boxSize.width.toFloat()).coerceIn(0f, 1f)
                                val tappedMs = clipStartMs + (frac * spanMs).toLong()
                                val hitSeg = currentSegments.firstOrNull {
                                    it.category != SmartCutCategory.SCENE_TRANSITION &&
                                        !it.isApplied &&
                                        tappedMs in (it.startMs - 80L)..(it.endMs + 80L)
                                }
                                if (hitSeg != null) {
                                    currentOnSelect(hitSeg.id)
                                }
                                currentOnSeek(tappedMs)
                            }
                        }
                    }
                    .pointerInput(clipStartMs, clipEndMs, spanMs) {
                        val handleHitPx = with(density) { 22.dp.toPx() }
                        detectHorizontalDragGestures(
                            onDragStart = { start ->
                                dragMode = 0
                                val seg = currentFocused ?: return@detectHorizontalDragGestures
                                if (boxSize.width <= 0 || seg.category == SmartCutCategory.SCENE_TRANSITION) return@detectHorizontalDragGestures
                                val sx = ((seg.startMs - clipStartMs).toFloat() / spanMs) * boxSize.width
                                val ex = ((seg.endMs - clipStartMs).toFloat() / spanMs) * boxSize.width
                                dragMode = when {
                                    abs(start.x - sx) <= handleHitPx -> 1
                                    abs(start.x - ex) <= handleHitPx -> 2
                                    else -> 0
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                val seg = currentFocused ?: return@detectHorizontalDragGestures
                                if (dragMode == 0 || boxSize.width <= 0) return@detectHorizontalDragGestures
                                change.consume()
                                val frac = (change.position.x / boxSize.width.toFloat()).coerceIn(0f, 1f)
                                val posMs = clipStartMs + (frac * spanMs).toLong()
                                if (dragMode == 1) {
                                    currentOnDrag(seg.id, posMs.coerceAtMost(seg.endMs - 50L), seg.endMs)
                                } else if (dragMode == 2) {
                                    currentOnDrag(seg.id, seg.startMs, posMs.coerceAtLeast(seg.startMs + 50L))
                                }
                            },
                            onDragEnd = { dragMode = 0 },
                            onDragCancel = { dragMode = 0 }
                        )
                    }
                    .testTag("smart_cut_timeline_canvas")
            ) {
                val w = size.width
                val h = size.height
                val midY = h * 0.56f

                // Subtle center baseline
                drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)

                // Silence / pause / low-volume / custom region overlays
                segments.forEach { seg ->
                    if (seg.category == SmartCutCategory.SCENE_TRANSITION) return@forEach
                    val x0 = (((seg.startMs - clipStartMs).toFloat() / spanMs).coerceIn(0f, 1f)) * w
                    val x1 = (((seg.endMs - clipStartMs).toFloat() / spanMs).coerceIn(0f, 1f)) * w
                    val rw = max(2f, x1 - x0)
                    val color = when {
                        seg.isApplied -> Color(0xFF455A64).copy(alpha = 0.45f)
                        seg.isSelectedForCut -> ScRose.copy(alpha = 0.38f)
                        seg.category == SmartCutCategory.REPEATED_PAUSE_SUGGESTION -> ScPurple.copy(alpha = 0.25f)
                        seg.category == SmartCutCategory.LOW_VOLUME -> ScAmber.copy(alpha = 0.22f)
                        else -> ScCyan.copy(alpha = 0.20f)
                    }
                    drawRect(color = color, topLeft = Offset(x0, 0f), size = Size(rw, h))
                    if (seg.id == focusedSegmentId && !seg.isApplied) {
                        // Draggable boundary handles
                        drawRect(ScRose, Offset(x0 - 2f, 0f), Size(4f, h))
                        drawRect(ScRose, Offset(x1 - 2f, 0f), Size(4f, h))
                        drawCircle(Color.White, radius = 7f, center = Offset(x0, h * 0.18f))
                        drawCircle(ScRose, radius = 4.5f, center = Offset(x0, h * 0.18f))
                        drawCircle(Color.White, radius = 7f, center = Offset(x1, h * 0.82f))
                        drawCircle(ScRose, radius = 4.5f, center = Offset(x1, h * 0.82f))
                    }
                }

                // Real measured audio waveform
                if (waveform.isNotEmpty()) {
                    val maxAmp = (h * 0.36f)
                    waveform.forEach { sample ->
                        val frac = ((sample.timeMs - clipStartMs).toFloat() / spanMs)
                        if (frac < 0f || frac > 1f) return@forEach
                        val x = frac * w
                        val barH = max(2f, sample.peakNorm.coerceIn(0f, 1f) * maxAmp)
                        val rmsH = max(1f, sample.rmsNorm.coerceIn(0f, 1f) * maxAmp)
                        drawLine(ScGreen.copy(alpha = 0.35f), Offset(x, midY - barH), Offset(x, midY + barH), strokeWidth = 2f)
                        drawLine(ScGreen, Offset(x, midY - rmsH), Offset(x, midY + rmsH), strokeWidth = 1.5f)
                    }
                }

                // Scene transition markers (top diamonds + vertical guide line)
                segments.filter { it.category == SmartCutCategory.SCENE_TRANSITION }.forEach { sc ->
                    val x = (((sc.startMs - clipStartMs).toFloat() / spanMs).coerceIn(0f, 1f)) * w
                    drawLine(ScAmber.copy(alpha = 0.75f), Offset(x, 0f), Offset(x, h), strokeWidth = 2f)
                    val diamond = Path().apply {
                        moveTo(x, 3f)
                        lineTo(x + 7f, 11f)
                        lineTo(x, 19f)
                        lineTo(x - 7f, 11f)
                        close()
                    }
                    drawPath(diamond, ScAmber)
                }

                // Playhead needle
                val px = (((currentPlayheadMs - clipStartMs).toFloat() / spanMs).coerceIn(0f, 1f)) * w
                drawLine(Color.White, Offset(px, 0f), Offset(px, h), strokeWidth = 2.5f)
                drawCircle(Color.White, radius = 5f, center = Offset(px, 6f))
            }
        }

        if (waveform.isEmpty()) {
            Text(
                text = "Tap Analyze to decode real audio waveform & scene markers",
                color = TextMuted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xBB0D1015), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Full compact-phone-safe SERP AI Smart Cut Pro Studio panel.
 * Every control maps to a real engine parameter or edit operation.
 */
@Composable
fun SerpSmartCutStudioPanel(
    config: SmartCutConfig,
    clipStartMs: Long,
    clipEndMs: Long,
    currentPlayheadMs: Long,
    isAnalyzing: Boolean,
    analysisProgressPct: Int,
    analysisPhaseMessage: String,
    isAfterPreviewActive: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    statusMessage: String,
    maxPanelHeight: Dp,
    onConfigChange: (SmartCutConfig) -> Unit,
    onRunAnalysis: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onSeek: (Long) -> Unit,
    onPreviewCut: (SmartCutSegment) -> Unit,
    onToggleAfterPreview: (Boolean) -> Unit,
    onUndoEdit: () -> Unit,
    onRedoEdit: () -> Unit,
    onCancelStudio: () -> Unit,
    onApplySelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Timeline, 1=Segments, 2=Settings
    var zoomLevel by remember { mutableFloatStateOf(1f) }
    var focusedSegmentId by remember { mutableStateOf<String?>(null) }

    val totalDurMs = (clipEndMs - clipStartMs).coerceAtLeast(100L)
    val selectedCuts = remember(config.segments) { config.selectedCutSegments() }
    val appliedCuts = remember(config.segments) { config.appliedCutSegments() }
    val sceneCount = remember(config.segments) {
        config.segments.count { it.category == SmartCutCategory.SCENE_TRANSITION }
    }
    val estSavedMs = remember(config.segments, totalDurMs) {
        SmartCutTimelineMapper.normalizeRemovalRanges(
            selectedCuts.map { it.startMs to it.endMs },
            clipEndMs,
            clipStartMs
        ).sumOf { (it.second - it.first).coerceAtLeast(0L) }
    }
    val estKeptMs = (totalDurMs - estSavedMs).coerceAtLeast(0L)
    val editableCutSegs = remember(config.segments) {
        config.segments.filter { it.category != SmartCutCategory.SCENE_TRANSITION && !it.isApplied }
    }

    Surface(
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxPanelHeight)
            .testTag("serp_smart_cut_studio_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ScGreen, modifier = Modifier.size(18.dp))
                    Text(
                        text = "SERP Smart Cut Pro",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = ScGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "REAL PCM",
                            color = ScGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onUndoEdit,
                        enabled = canUndo && !isAnalyzing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("smart_cut_undo_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo Smart Cut Edit",
                            tint = if (canUndo && !isAnalyzing) Color.White else TextMuted
                        )
                    }
                    IconButton(
                        onClick = onRedoEdit,
                        enabled = canRedo && !isAnalyzing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("smart_cut_redo_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo Smart Cut Edit",
                            tint = if (canRedo && !isAnalyzing) Color.White else TextMuted
                        )
                    }
                }
            }

            // Progress Banner when analyzing
            if (isAnalyzing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = analysisPhaseMessage.ifBlank { "Analyzing source media..." },
                            color = ScCyan,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${analysisProgressPct.coerceIn(0, 100)}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { analysisProgressPct.coerceIn(0, 100) / 100f },
                        color = ScGreen,
                        trackColor = CharcoalSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            // Tabs: Timeline | Segments | Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Timeline", "Segments (${config.segments.size})", "Settings").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Surface(
                        onClick = { activeTab = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ScGreen.copy(alpha = 0.22f) else CharcoalSurfaceVariant,
                        border = BorderStroke(1.dp, if (selected) ScGreen else GlassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_cut_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = label,
                                color = if (selected) ScGreen else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Scrollable Tab Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        // Compact Stats Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CharcoalSurfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SmartCutStatPill("Kept", formatSmartCutMs(estKeptMs), ScGreen)
                            SmartCutStatPill("Cut (${selectedCuts.size})", formatSmartCutMs(estSavedMs), ScRose)
                            SmartCutStatPill("Scenes", "$sceneCount", ScAmber)
                            SmartCutStatPill(
                                "Floor",
                                config.summary?.let { if (it.hasAudioTrack) "${it.noiseFloorDb.roundToInt()}dB" else "No Audio" } ?: "--",
                                ScCyan
                            )
                        }

                        // Interactive Waveform + Marker Timeline Strip
                        SmartCutTimelineStrip(
                            clipStartMs = clipStartMs,
                            clipEndMs = clipEndMs,
                            currentPlayheadMs = currentPlayheadMs,
                            waveform = config.summary?.waveform ?: emptyList(),
                            segments = config.segments,
                            focusedSegmentId = focusedSegmentId,
                            zoomLevel = zoomLevel,
                            onSeek = onSeek,
                            onSelectSegment = { focusedSegmentId = it },
                            onBoundaryDrag = { id, ns, ne ->
                                val updated = SmartCutEditor.updateSegmentBounds(config.segments, id, ns, ne, clipEndMs)
                                onConfigChange(config.copy(segments = updated))
                            }
                        )

                        // Timeline Controls Row (Zoom, Add Cut, Before/After Preview)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SmartCutChipButton(
                                label = "Zoom -",
                                icon = Icons.Default.ZoomOut,
                                active = false,
                                tag = "smart_cut_zoom_out",
                                onClick = { zoomLevel = (zoomLevel / 1.5f).coerceIn(1f, 8f) }
                            )
                            Text("${String.format("%.1fx", zoomLevel)}", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            SmartCutChipButton(
                                label = "Zoom +",
                                icon = Icons.Default.ZoomIn,
                                active = false,
                                tag = "smart_cut_zoom_in",
                                onClick = { zoomLevel = (zoomLevel * 1.5f).coerceIn(1f, 8f) }
                            )
                            SmartCutChipButton(
                                label = "+ Cut Here",
                                icon = Icons.Default.ContentCut,
                                active = false,
                                accent = ScRose,
                                tag = "smart_cut_add_manual_btn",
                                onClick = {
                                    val updated = SmartCutEditor.addManualCutPoint(
                                        segments = config.segments,
                                        timeMs = currentPlayheadMs.coerceIn(clipStartMs, clipEndMs),
                                        totalDurationMs = clipEndMs
                                    )
                                    val newId = updated.firstOrNull { it.isManual && it.startMs <= currentPlayheadMs && it.endMs >= currentPlayheadMs }?.id
                                    focusedSegmentId = newId
                                    onConfigChange(config.copy(segments = updated))
                                }
                            )
                            SmartCutChipButton(
                                label = if (isAfterPreviewActive) "After (Skip Cuts)" else "Before (Full)",
                                icon = if (isAfterPreviewActive) Icons.Default.FastForward else Icons.Default.PlayArrow,
                                active = isAfterPreviewActive,
                                accent = ScCyan,
                                tag = "smart_cut_before_after_toggle",
                                onClick = { onToggleAfterPreview(!isAfterPreviewActive) }
                            )
                        }

                        // Summary warnings & flash rejections
                        config.summary?.let { s ->
                            val rejectedText = if (s.flashFramesRejected > 0) " • ${s.flashFramesRejected} flash spike(s) rejected" else ""
                            Text(
                                text = "Analyzed ${s.audioChunksAnalyzed} audio chunks (${if (s.hasAudioTrack) "${s.audioSampleRate}Hz ${s.audioChannels}ch" else "no audio"}), ${s.framesAnalyzed} video frames$rejectedText.",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                            s.warnings.forEach { warn ->
                                Text(text = "• $warn", color = ScAmber, fontSize = 10.sp)
                            }
                        }
                        if (statusMessage.isNotBlank()) {
                            Text(statusMessage, color = ScCyan, fontSize = 11.sp)
                        }
                    }

                    1 -> {
                        // Bulk selection & restore toolbar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SmartCutChipButton(
                                label = "Select Silences",
                                icon = Icons.Default.SelectAll,
                                active = false,
                                accent = ScRose,
                                tag = "smart_cut_select_silences_btn",
                                onClick = {
                                    var updated = SmartCutEditor.selectAllCutCandidates(config.segments, true, SmartCutCategory.LONG_SILENCE)
                                    updated = SmartCutEditor.selectAllCutCandidates(updated, true, SmartCutCategory.SHORT_PAUSE)
                                    onConfigChange(config.copy(segments = updated))
                                }
                            )
                            SmartCutChipButton(
                                label = "Clear Selection",
                                icon = Icons.Default.ClearAll,
                                active = false,
                                tag = "smart_cut_clear_selection_btn",
                                onClick = {
                                    onConfigChange(config.copy(segments = SmartCutEditor.selectAllCutCandidates(config.segments, false)))
                                }
                            )
                            if (appliedCuts.isNotEmpty()) {
                                SmartCutChipButton(
                                    label = "Restore All (${appliedCuts.size})",
                                    icon = Icons.Default.Restore,
                                    active = false,
                                    accent = ScGreen,
                                    tag = "smart_cut_restore_all_btn",
                                    onClick = {
                                        onConfigChange(config.copy(segments = SmartCutEditor.restoreAllRemovedSegments(config.segments)))
                                    }
                                )
                            }
                        }

                        if (config.segments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No segments yet. Tap Analyze to scan audio & video, or '+ Cut Here' on Timeline.",
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            config.segments.forEachIndexed { idx, seg ->
                                val isScene = seg.category == SmartCutCategory.SCENE_TRANSITION
                                val nextMergeCandidate = if (!isScene && !seg.isApplied) {
                                    editableCutSegs.firstOrNull { it.startMs > seg.startMs }
                                } else null
                                val badgeColor = when (seg.basis) {
                                    SmartCutBasis.MEASURED_SILENCE -> ScRose
                                    SmartCutBasis.MEASURED_LOW_VOLUME -> ScAmber
                                    SmartCutBasis.DETECTED_SCENE_CHANGE -> ScCyan
                                    SmartCutBasis.HEURISTIC_SUGGESTION -> ScPurple
                                    SmartCutBasis.USER_MANUAL -> ScGreen
                                }
                                Surface(
                                    color = if (focusedSegmentId == seg.id) CharcoalSurfaceVariant.copy(alpha = 0.95f) else Color(0xFF171B22),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            seg.isSelectedForCut -> ScRose.copy(alpha = 0.7f)
                                            focusedSegmentId == seg.id -> ScGreen.copy(alpha = 0.6f)
                                            else -> GlassBorder
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusedSegmentId = seg.id
                                            onSeek(seg.startMs)
                                        }
                                        .testTag("smart_cut_segment_row_$idx")
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!isScene && !seg.isApplied) {
                                                Checkbox(
                                                    checked = seg.isSelectedForCut,
                                                    onCheckedChange = {
                                                        onConfigChange(config.copy(segments = SmartCutEditor.toggleSelectSegment(config.segments, seg.id)))
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = ScRose),
                                                    modifier = Modifier.testTag("smart_cut_seg_check_$idx")
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        text = seg.label,
                                                        color = if (seg.isApplied) TextMuted else Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Surface(color = badgeColor.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                                                        Text(
                                                            text = if (seg.isApplied) "REMOVED" else seg.basis.label,
                                                            color = if (seg.isApplied) TextMuted else badgeColor,
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "${formatSmartCutMs(seg.startMs)}–${formatSmartCutMs(seg.endMs)} • Conf ${(seg.confidence * 100).roundToInt()}%",
                                                    color = TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                                if (seg.detail.isNotBlank()) {
                                                    Text(seg.detail, color = TextMuted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            IconButton(
                                                onClick = { onPreviewCut(seg) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("smart_cut_seg_preview_$idx")
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = "Preview segment", tint = ScCyan)
                                            }
                                        }

                                        if (seg.isApplied) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                SmartCutChipButton(
                                                    label = "Restore Segment",
                                                    icon = Icons.Default.Restore,
                                                    active = false,
                                                    accent = ScGreen,
                                                    tag = "smart_cut_seg_restore_$idx",
                                                    onClick = {
                                                        onConfigChange(config.copy(segments = SmartCutEditor.restoreRemovedSegment(config.segments, seg.id)))
                                                    }
                                                )
                                            }
                                        } else if (!isScene) {
                                            // Inline boundary trim + merge + remove proposal controls
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("S:", color = TextMuted, fontSize = 10.sp)
                                                MiniStepBtn("−", "trim start earlier") {
                                                    onConfigChange(config.copy(segments = SmartCutEditor.updateSegmentBounds(config.segments, seg.id, seg.startMs - 100L, seg.endMs, clipEndMs)))
                                                }
                                                MiniStepBtn("+", "trim start later") {
                                                    onConfigChange(config.copy(segments = SmartCutEditor.updateSegmentBounds(config.segments, seg.id, seg.startMs + 100L, seg.endMs, clipEndMs)))
                                                }
                                                Spacer(Modifier.width(4.dp))
                                                Text("E:", color = TextMuted, fontSize = 10.sp)
                                                MiniStepBtn("−", "trim end earlier") {
                                                    onConfigChange(config.copy(segments = SmartCutEditor.updateSegmentBounds(config.segments, seg.id, seg.startMs, seg.endMs - 100L, clipEndMs)))
                                                }
                                                MiniStepBtn("+", "trim end later") {
                                                    onConfigChange(config.copy(segments = SmartCutEditor.updateSegmentBounds(config.segments, seg.id, seg.startMs, seg.endMs + 100L, clipEndMs)))
                                                }
                                                if (nextMergeCandidate != null) {
                                                    SmartCutChipButton(
                                                        label = "Merge Next",
                                                        icon = Icons.Default.MergeType,
                                                        active = false,
                                                        accent = ScAmber,
                                                        tag = "smart_cut_seg_merge_$idx",
                                                        onClick = {
                                                            onConfigChange(config.copy(segments = SmartCutEditor.mergeAdjacentSegments(config.segments, seg.id, nextMergeCandidate.id, clipEndMs)))
                                                        }
                                                    )
                                                }
                                                MiniStepBtn("✕", "Remove proposal") {
                                                    onConfigChange(config.copy(segments = SmartCutEditor.deleteSegment(config.segments, seg.id)))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Silence Detection Settings
                        val sil = config.silenceConfig
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Silence Detection (PCM Audio)", color = ScGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Switch(
                                checked = sil.enabled,
                                onCheckedChange = { onConfigChange(config.copy(silenceConfig = sil.copy(enabled = it))) },
                                modifier = Modifier.testTag("smart_cut_silence_toggle")
                            )
                        }
                        if (sil.enabled) {
                            SettingSlider("Threshold", "${sil.thresholdDb.roundToInt()} dBFS", sil.thresholdDb, -70f..-10f) {
                                onConfigChange(config.copy(silenceConfig = sil.copy(thresholdDb = it)))
                            }
                            SettingSlider("Sensitivity (Hysteresis)", "${(sil.sensitivity * 100).roundToInt()}%", sil.sensitivity, 0f..1f) {
                                onConfigChange(config.copy(silenceConfig = sil.copy(sensitivity = it)))
                            }
                            SettingSlider("Min Silence Duration", "${sil.minSilenceDurationMs} ms", sil.minSilenceDurationMs.toFloat(), 150f..4000f) {
                                onConfigChange(config.copy(silenceConfig = sil.copy(minSilenceDurationMs = it.toLong())))
                            }
                            SettingSlider("Analysis Window", "${sil.windowSizeMs} ms", sil.windowSizeMs.toFloat(), 10f..150f) {
                                onConfigChange(config.copy(silenceConfig = sil.copy(windowSizeMs = it.toLong())))
                            }
                            SettingSlider("Pre-Cut Padding (keep)", "${sil.prePaddingMs} ms", sil.prePaddingMs.toFloat(), 0f..500f) {
                                onConfigChange(config.copy(silenceConfig = sil.copy(prePaddingMs = it.toLong())))
                            }
                            SettingSlider("Post-Cut Padding (keep)", "${sil.postPaddingMs} ms", sil.postPaddingMs.toFloat(), 0f..500f) {
                                onConfigChange(config.copy(silenceConfig = sil.copy(postPaddingMs = it.toLong())))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = sil.detectShortPauses,
                                    onClick = { onConfigChange(config.copy(silenceConfig = sil.copy(detectShortPauses = !sil.detectShortPauses))) },
                                    label = { Text("Short Pauses", fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                                FilterChip(
                                    selected = sil.detectLowVolume,
                                    onClick = { onConfigChange(config.copy(silenceConfig = sil.copy(detectLowVolume = !sil.detectLowVolume))) },
                                    label = { Text("Low Volume", fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = GlassBorder)

                        // Scene Detection Settings
                        val scn = config.sceneConfig
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Scene Change Detection (Frames)", color = ScAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Switch(
                                checked = scn.enabled,
                                onCheckedChange = { onConfigChange(config.copy(sceneConfig = scn.copy(enabled = it))) },
                                modifier = Modifier.testTag("smart_cut_scene_toggle")
                            )
                        }
                        if (scn.enabled) {
                            SettingSlider("Scene Sensitivity", "${(scn.sensitivity * 100).roundToInt()}%", scn.sensitivity, 0f..1f) {
                                onConfigChange(config.copy(sceneConfig = scn.copy(sensitivity = it)))
                            }
                            SettingSlider("Min Scene Duration", "${scn.minSceneDurationMs} ms", scn.minSceneDurationMs.toFloat(), 250f..5000f) {
                                onConfigChange(config.copy(sceneConfig = scn.copy(minSceneDurationMs = it.toLong())))
                            }
                            SettingSlider("Frame Sample Step", "${scn.sampleIntervalMs} ms", scn.sampleIntervalMs.toFloat(), 50f..500f) {
                                onConfigChange(config.copy(sceneConfig = scn.copy(sampleIntervalMs = it.toLong())))
                            }
                            SettingSlider("Flash-Frame Guard", "${scn.flashFrameMaxMs} ms", scn.flashFrameMaxMs.toFloat(), 0f..600f) {
                                onConfigChange(config.copy(sceneConfig = scn.copy(flashFrameMaxMs = it.toLong())))
                            }
                            FilterChip(
                                selected = scn.detectGradualTransitions,
                                onClick = { onConfigChange(config.copy(sceneConfig = scn.copy(detectGradualTransitions = !scn.detectGradualTransitions))) },
                                label = { Text("Gradual Dissolves / Fades", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }

                        Surface(
                            color = Color(0xFF1A2029),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Honest analysis note: Smart Cut measures real PCM loudness (RMS/peak dBFS) and video histogram/pixel differences only. It does NOT claim speech recognition, filler-word detection, or semantic understanding.",
                                color = TextMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Pinned Action Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBackground)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCancelStudio,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_cut_cancel_btn"),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Text("Cancel", color = Color.White, fontSize = 12.sp)
                }

                if (isAnalyzing) {
                    Button(
                        onClick = onCancelAnalysis,
                        colors = ButtonDefaults.buttonColors(containerColor = ScRose, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_cut_stop_scan_btn")
                    ) {
                        Text("Stop Scan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onRunAnalysis,
                        border = BorderStroke(1.dp, ScCyan),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_cut_analyze_btn")
                    ) {
                        Text("Analyze", color = ScCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = onApplySelected,
                        enabled = selectedCuts.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = ScGreen, contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_cut_apply_btn")
                    ) {
                        Text(
                            text = if (selectedCuts.isEmpty()) "Select Cuts" else "Apply (${selectedCuts.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartCutStatPill(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextMuted, fontSize = 9.sp)
        Text(value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TextSecondary, fontSize = 11.sp)
            Text(valueText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SmartCutChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color = ScCyan,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) accent.copy(alpha = 0.25f) else CharcoalSurfaceVariant,
        border = BorderStroke(1.dp, if (active) accent else GlassBorder),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else Color.White, modifier = Modifier.size(16.dp))
            Text(label, color = if (active) accent else Color.White, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MiniStepBtn(symbol: String, desc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = CharcoalSurfaceVariant,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
