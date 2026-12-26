package com.example.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.SerpSpeedPresets
import com.example.engine.SpeedCurveConfig
import com.example.engine.SpeedCurveMath
import com.example.engine.SpeedInterpolationMode
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

private val SpeedCyanAccent = Color(0xFF00E5FF)
private val SpeedGoldAccent = Color(0xFFFFD54F)
private val SpeedScaleTicks = listOf(0.1f, 0.3f, 0.5f, 1.0f, 2.0f, 4.0f, 10.0f)

/**
 * Full user-controlled SERP Pro Speed Curve Studio panel.
 * Strictly keeps a bounded max height and vertically scrollable inner controls so compact phones
 * never collapse the video preview above it.
 */
@Composable
fun SerpSpeedCurveStudioPanel(
    speedCurve: SpeedCurveConfig,
    clipDurationMs: Long,
    currentPlayheadNorm: Float,
    maxPanelHeight: Dp,
    onCurveChange: (SpeedCurveConfig) -> Unit,
    onPreviewRegion: (startNorm: Float, endNorm: Float) -> Unit,
    onApply: (SpeedCurveConfig) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDurationMs = clipDurationMs.coerceAtLeast(500L)
    val normalized = remember(speedCurve) { SpeedCurveMath.normalizeCurve(speedCurve) }
    val timeMap = remember(normalized, safeDurationMs) {
        SpeedCurveMath.buildTimeMap(normalized, safeDurationMs, sampleCount = 256)
    }
    val regions = remember(normalized, safeDurationMs) {
        SpeedCurveMath.listSpeedRegions(normalized, safeDurationMs)
    }

    var selectedPointId by remember(normalized.points.size) {
        mutableStateOf(
            normalized.points.firstOrNull { it.id == "m2" || it.id == "h1" }?.id
                ?: normalized.points.getOrNull(1)?.id
                ?: normalized.points.first().id
        )
    }
    LaunchedEffect(normalized.points) {
        if (normalized.points.none { it.id == selectedPointId }) {
            selectedPointId = normalized.points.first().id
        }
    }

    var selectedRegionIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(regions.size) {
        if (selectedRegionIndex >= regions.size) {
            selectedRegionIndex = (regions.size - 1).coerceAtLeast(0)
        }
    }

    var zoomFactor by remember { mutableFloatStateOf(1f) }
    val currentCurveState by rememberUpdatedState(normalized)
    val currentSelectedIdState by rememberUpdatedState(selectedPointId)

    val selectedPointIndex = normalized.points.indexOfFirst { it.id == selectedPointId }.coerceAtLeast(0)
    val selectedPoint = normalized.points[selectedPointIndex]
    val isEndpoint = selectedPointIndex == 0 || selectedPointIndex == normalized.points.lastIndex
    val activeRegion = regions.getOrNull(selectedRegionIndex) ?: regions.firstOrNull()
    val livePlayheadSpeed = SpeedCurveMath.sampleSpeedAt(normalized, currentPlayheadNorm)

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxPanelHeight)
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = CharcoalSurfaceVariant,
        borderColor = SpeedCyanAccent.copy(alpha = 0.45f),
        borderWidth = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(SpeedCyanAccent.copy(alpha = 0.25f), ElectricBlue.copy(alpha = 0.3f)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "Speed Curve Studio",
                            tint = SpeedCyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SERP Speed Curve Studio",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                "%.1fs → %.1fs • Avg %.2fx • %s",
                                safeDurationMs / 1000f,
                                timeMap.totalOutputDurationMs / 1000f,
                                timeMap.effectiveAverageSpeed,
                                normalized.presetName
                            ),
                            color = SpeedCyanAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("speed_duration_summary")
                        )
                    }
                }

                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("close_speed_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Speed Studio",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Vertically scrollable studio content (keeps preview & footer accessible)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Editable Starting Presets Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SerpSpeedPresets.all.forEach { preset ->
                        val isSelected = normalized.presetName.equals(preset.presetName, ignoreCase = true)
                        val slug = preset.presetName.lowercase(Locale.ROOT).replace(" ", "_")
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) SpeedCyanAccent.copy(alpha = 0.22f) else CharcoalSurface
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) SpeedCyanAccent else GlassBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    val copy = preset.copy(
                                        points = preset.points.map { it.copy() },
                                        preserveAudioPitch = normalized.preserveAudioPitch
                                    )
                                    onCurveChange(copy)
                                    selectedPointId = copy.points.getOrNull(1)?.id ?: copy.points.first().id
                                    selectedRegionIndex = 0
                                }
                                .heightIn(min = 38.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("speed_preset_$slug"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.presetName,
                                color = if (isSelected) SpeedCyanAccent else TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 2. Zoom Controls + Live Playhead Speed Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Zoom", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        listOf(1f, 2f, 3f).forEach { z ->
                            val active = abs(zoomFactor - z) < 0.05f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) ElectricBlue.copy(alpha = 0.28f) else CharcoalSurface)
                                    .border(1.dp, if (active) ElectricBlue else GlassBorder, RoundedCornerShape(8.dp))
                                    .clickable { zoomFactor = z }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("speed_curve_zoom_${z.toInt()}x")
                            ) {
                                Text(
                                    text = "${z.toInt()}x",
                                    color = if (active) ElectricBlue else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(RadiantPink.copy(alpha = 0.18f))
                            .border(1.dp, RadiantPink.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "Live %.2fx", livePlayheadSpeed),
                            color = RadiantPink,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // 3. Interactive Zoomable & Scrollable Speed Curve Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBackground)
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                ) {
                    val viewportWidth = maxWidth
                    val graphWidth = viewportWidth * zoomFactor
                    val hScroll = rememberScrollState()
                    val leftLabelPad = 34.dp
                    val rightPad = 14.dp
                    val topPad = 14.dp
                    val bottomPad = 24.dp

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .width(graphWidth)
                                .height(168.dp)
                                .testTag("speed_curve_canvas")
                                .pointerInput(graphWidth) {
                                    detectTapGestures { offset ->
                                        val padL = leftLabelPad.toPx()
                                        val padR = rightPad.toPx()
                                        val padT = topPad.toPx()
                                        val padB = bottomPad.toPx()
                                        val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                                        val plotH = (size.height - padT - padB).coerceAtLeast(1f)
                                        val curve = currentCurveState

                                        var nearestPt: String? = null
                                        var nearestDist = Float.MAX_VALUE
                                        curve.points.forEach { pt ->
                                            val px = padL + pt.normalizedPosition * plotW
                                            val py = padT + (1f - SpeedCurveMath.speedToNormalizedY(pt.speed)) * plotH
                                            val d = hypot(offset.x - px, offset.y - py)
                                            if (d < nearestDist) {
                                                nearestDist = d
                                                nearestPt = pt.id
                                            }
                                        }
                                        if (nearestPt != null && nearestDist <= 56f) {
                                            selectedPointId = nearestPt!!
                                            val idx = curve.points.indexOfFirst { it.id == nearestPt }
                                            if (idx >= 0) {
                                                selectedRegionIndex = idx.coerceAtMost((curve.points.size - 2).coerceAtLeast(0))
                                            }
                                        } else {
                                            // Select the region tapped along the timeline
                                            val normX = ((offset.x - padL) / plotW).coerceIn(0f, 1f)
                                            val hitIdx = curve.points.indices.firstOrNull { i ->
                                                i < curve.points.lastIndex &&
                                                    normX >= curve.points[i].normalizedPosition &&
                                                    normX <= curve.points[i + 1].normalizedPosition
                                            } ?: 0
                                            selectedRegionIndex = hitIdx
                                            selectedPointId = curve.points[hitIdx].id
                                        }
                                    }
                                }
                                .pointerInput(graphWidth) {
                                    var draggingId: String? = null
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            val padL = leftLabelPad.toPx()
                                            val padR = rightPad.toPx()
                                            val padT = topPad.toPx()
                                            val padB = bottomPad.toPx()
                                            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                                            val plotH = (size.height - padT - padB).coerceAtLeast(1f)
                                            val curve = currentCurveState
                                            draggingId = curve.points.minByOrNull { pt ->
                                                val px = padL + pt.normalizedPosition * plotW
                                                val py = padT + (1f - SpeedCurveMath.speedToNormalizedY(pt.speed)) * plotH
                                                hypot(startOffset.x - px, startOffset.y - py)
                                            }?.takeIf { pt ->
                                                val px = padL + pt.normalizedPosition * plotW
                                                val py = padT + (1f - SpeedCurveMath.speedToNormalizedY(pt.speed)) * plotH
                                                hypot(startOffset.x - px, startOffset.y - py) <= 68f
                                            }?.id
                                            draggingId?.let { selectedPointId = it }
                                        },
                                        onDragEnd = { draggingId = null },
                                        onDragCancel = { draggingId = null },
                                        onDrag = { change, _ ->
                                            val activeId = draggingId ?: return@detectDragGestures
                                            change.consume()
                                            val padL = leftLabelPad.toPx()
                                            val padR = rightPad.toPx()
                                            val padT = topPad.toPx()
                                            val padB = bottomPad.toPx()
                                            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                                            val plotH = (size.height - padT - padB).coerceAtLeast(1f)
                                            val normX = ((change.position.x - padL) / plotW).coerceIn(0f, 1f)
                                            val normY = (1f - (change.position.y - padT) / plotH).coerceIn(0f, 1f)
                                            val newSpeed = SpeedCurveMath.normalizedYToSpeed(normY)
                                            val updated = SpeedCurveMath.updatePoint(
                                                config = currentCurveState,
                                                pointId = activeId,
                                                newPosition = normX,
                                                newSpeed = newSpeed
                                            )
                                            onCurveChange(updated)
                                        }
                                    )
                                }
                        ) {
                            val padL = leftLabelPad.toPx()
                            val padR = rightPad.toPx()
                            val padT = topPad.toPx()
                            val padB = bottomPad.toPx()
                            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                            val plotH = (size.height - padT - padB).coerceAtLeast(1f)

                            val labelPaint = Paint().apply {
                                isAntiAlias = true
                                textSize = 9.sp.toPx()
                                color = android.graphics.Color.argb(175, 161, 161, 170)
                                textAlign = Paint.Align.RIGHT
                            }
                            val timePaint = Paint().apply {
                                isAntiAlias = true
                                textSize = 9.sp.toPx()
                                color = android.graphics.Color.argb(165, 161, 161, 170)
                                textAlign = Paint.Align.CENTER
                            }

                            // Horizontal log-scale speed gridlines
                            SpeedScaleTicks.forEach { tickSpeed ->
                                val yNorm = SpeedCurveMath.speedToNormalizedY(tickSpeed)
                                val y = padT + (1f - yNorm) * plotH
                                val isUnity = abs(tickSpeed - 1.0f) < 0.01f
                                drawLine(
                                    color = if (isUnity) SpeedCyanAccent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f),
                                    start = Offset(padL, y),
                                    end = Offset(padL + plotW, y),
                                    strokeWidth = if (isUnity) 1.5.dp.toPx() else 0.75.dp.toPx(),
                                    pathEffect = if (isUnity) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
                                )
                                val lbl = if (tickSpeed >= 1f) "${tickSpeed.toInt()}x" else String.format(Locale.getDefault(), "%.1fx", tickSpeed)
                                drawContext.canvas.nativeCanvas.drawText(lbl, padL - 6.dp.toPx(), y + 3.dp.toPx(), labelPaint)
                            }

                            // Time ticks along X axis
                            val tickCount = if (zoomFactor >= 2.5f) 8 else if (zoomFactor >= 1.8f) 6 else 4
                            for (i in 0..tickCount) {
                                val u = i.toFloat() / tickCount.toFloat()
                                val x = padL + u * plotW
                                drawLine(
                                    color = Color.White.copy(alpha = 0.06f),
                                    start = Offset(x, padT),
                                    end = Offset(x, padT + plotH),
                                    strokeWidth = 0.75.dp.toPx()
                                )
                                val secText = String.format(Locale.getDefault(), "%.1fs", (u * safeDurationMs) / 1000f)
                                drawContext.canvas.nativeCanvas.drawText(secText, x, size.height - 6.dp.toPx(), timePaint)
                            }

                            // Selected region highlight band
                            activeRegion?.let { reg ->
                                val rx0 = padL + reg.startNorm * plotW
                                val rx1 = padL + reg.endNorm * plotW
                                drawRect(
                                    color = SpeedCyanAccent.copy(alpha = 0.11f),
                                    topLeft = Offset(rx0, padT),
                                    size = Size((rx1 - rx0).coerceAtLeast(2f), plotH)
                                )
                            }

                            // Sampled smooth speed curve path + gradient fill
                            val samples = 140
                            val curvePath = Path()
                            val fillPath = Path()
                            for (i in 0..samples) {
                                val u = i.toFloat() / samples.toFloat()
                                val s = SpeedCurveMath.sampleSpeedAt(normalized, u)
                                val x = padL + u * plotW
                                val y = padT + (1f - SpeedCurveMath.speedToNormalizedY(s)) * plotH
                                if (i == 0) {
                                    curvePath.moveTo(x, y)
                                    fillPath.moveTo(x, padT + plotH)
                                    fillPath.lineTo(x, y)
                                } else {
                                    curvePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                            }
                            fillPath.lineTo(padL + plotW, padT + plotH)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(SpeedCyanAccent.copy(alpha = 0.28f), ElectricBlue.copy(alpha = 0.03f)),
                                    startY = padT,
                                    endY = padT + plotH
                                )
                            )
                            drawPath(
                                path = curvePath,
                                brush = Brush.horizontalGradient(listOf(SpeedCyanAccent, ElectricBlue, RadiantPink)),
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )

                            // Live playhead vertical indicator
                            val playX = padL + currentPlayheadNorm.coerceIn(0f, 1f) * plotW
                            drawLine(
                                color = RadiantPink.copy(alpha = 0.9f),
                                start = Offset(playX, padT),
                                end = Offset(playX, padT + plotH),
                                strokeWidth = 1.6.dp.toPx()
                            )

                            // Tangent handle whiskers on selected point for Smooth Cubic mode
                            if (selectedPoint.interpolationAfter == SpeedInterpolationMode.SMOOTH_CUBIC) {
                                val px = padL + selectedPoint.normalizedPosition * plotW
                                val py = padT + (1f - SpeedCurveMath.speedToNormalizedY(selectedPoint.speed)) * plotH
                                val handleLen = 22.dp.toPx()
                                val outDy = -selectedPoint.outHandleOffset * 55.dp.toPx()
                                val inDy = selectedPoint.inHandleOffset * 55.dp.toPx()
                                val outEnd = Offset((px + handleLen).coerceAtMost(padL + plotW), (py + outDy).coerceIn(padT, padT + plotH))
                                val inEnd = Offset((px - handleLen).coerceAtLeast(padL), (py + inDy).coerceIn(padT, padT + plotH))
                                drawLine(SpeedGoldAccent.copy(alpha = 0.7f), Offset(px, py), outEnd, strokeWidth = 1.4.dp.toPx())
                                drawLine(SpeedGoldAccent.copy(alpha = 0.7f), Offset(px, py), inEnd, strokeWidth = 1.4.dp.toPx())
                                drawCircle(SpeedGoldAccent, radius = 3.2.dp.toPx(), center = outEnd)
                                drawCircle(SpeedGoldAccent, radius = 3.2.dp.toPx(), center = inEnd)
                            }

                            // Draggable curve control points
                            normalized.points.forEach { pt ->
                                val px = padL + pt.normalizedPosition * plotW
                                val py = padT + (1f - SpeedCurveMath.speedToNormalizedY(pt.speed)) * plotH
                                val isSel = pt.id == currentSelectedIdState
                                if (isSel) {
                                    drawCircle(SpeedCyanAccent.copy(alpha = 0.25f), radius = 12.dp.toPx(), center = Offset(px, py))
                                }
                                drawCircle(
                                    color = if (isSel) SpeedGoldAccent else SpeedCyanAccent,
                                    radius = if (isSel) 6.8.dp.toPx() else 5.2.dp.toPx(),
                                    center = Offset(px, py)
                                )
                                drawCircle(
                                    color = ObsidianBackground,
                                    radius = 2.6.dp.toPx(),
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }

                // 4. Independent Speed Regions Strip + Preview Region Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        regions.forEach { reg ->
                            val isActive = reg.index == selectedRegionIndex
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) SpeedCyanAccent.copy(alpha = 0.2f) else CharcoalSurface)
                                    .border(1.dp, if (isActive) SpeedCyanAccent else GlassBorder, RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedRegionIndex = reg.index
                                        selectedPointId = reg.startPointId
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("speed_region_chip_${reg.index}")
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.getDefault(),
                                        "R%d %.1fx→%.1fx",
                                        reg.index + 1,
                                        reg.startSpeed,
                                        reg.endSpeed
                                    ),
                                    color = if (isActive) SpeedCyanAccent else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            activeRegion?.let { onPreviewRegion(it.startNorm, it.endNorm) }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("speed_preview_region_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Preview Region", tint = SpeedCyanAccent, modifier = Modifier.size(16.dp))
                        Text("Preview", color = SpeedCyanAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // 5. Point Editing Actions (Add, Delete, Reset Point)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val insertPos = activeRegion?.let { (it.startNorm + it.endNorm) * 0.5f } ?: 0.5f
                            val (updated, newId) = SpeedCurveMath.addPoint(normalized, insertPos)
                            onCurveChange(updated)
                            selectedPointId = newId
                        },
                        enabled = normalized.points.size < SpeedCurveMath.MAX_POINTS,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("speed_add_point_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Add Pt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val updated = SpeedCurveMath.removePoint(normalized, selectedPoint.id)
                            onCurveChange(updated)
                            selectedPointId = updated.points.first().id
                        },
                        enabled = !isEndpoint && normalized.points.size > 2,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("speed_delete_point_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Del Pt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            onCurveChange(SpeedCurveMath.resetPoint(normalized, selectedPoint.id))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("speed_reset_point_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("1.0x Pt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                // 6. Selected Point Speed Slider (0.1x..10.0x)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Point ${selectedPointIndex + 1} Speed",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "%.2fx", selectedPoint.speed),
                            color = SpeedGoldAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("speed_selected_value_label")
                        )
                    }
                    Slider(
                        value = selectedPoint.speed,
                        onValueChange = { newVal ->
                            onCurveChange(SpeedCurveMath.updatePoint(normalized, selectedPoint.id, newSpeed = newVal))
                        },
                        valueRange = SpeedCurveMath.MIN_SPEED..SpeedCurveMath.MAX_SPEED,
                        modifier = Modifier.testTag("speed_point_value_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = SpeedGoldAccent,
                            activeTrackColor = SpeedCyanAccent,
                            inactiveTrackColor = CharcoalSurface
                        )
                    )
                }

                // 7. Exact Timeline Position Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEndpoint) "Timeline Anchor (Edge)" else "Point Timeline Position",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "%.2fs", (selectedPoint.normalizedPosition * safeDurationMs) / 1000f),
                            color = SpeedCyanAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val minPos = if (isEndpoint) 0f else normalized.points[selectedPointIndex - 1].normalizedPosition + SpeedCurveMath.MIN_POINT_SPACING
                    val maxPos = if (isEndpoint) 1f else normalized.points[selectedPointIndex + 1].normalizedPosition - SpeedCurveMath.MIN_POINT_SPACING
                    Slider(
                        value = selectedPoint.normalizedPosition.coerceIn(minPos, maxPos.coerceAtLeast(minPos)),
                        onValueChange = { newPos ->
                            onCurveChange(SpeedCurveMath.updatePoint(normalized, selectedPoint.id, newPosition = newPos))
                        },
                        valueRange = minPos..maxPos.coerceAtLeast(minPos + 0.001f),
                        enabled = !isEndpoint && maxPos > minPos,
                        modifier = Modifier.testTag("speed_point_pos_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = SpeedCyanAccent,
                            activeTrackColor = ElectricBlue,
                            inactiveTrackColor = CharcoalSurface
                        )
                    )
                }

                // 8. Interpolation Mode Chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Segment Interpolation", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SpeedInterpolationMode.entries.forEach { mode ->
                            val isActive = selectedPoint.interpolationAfter == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isActive) ElectricBlue.copy(alpha = 0.28f) else CharcoalSurface)
                                    .border(1.dp, if (isActive) ElectricBlue else GlassBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        onCurveChange(
                                            SpeedCurveMath.updatePoint(
                                                config = normalized,
                                                pointId = selectedPoint.id,
                                                newInterpolation = mode
                                            )
                                        )
                                    }
                                    .heightIn(min = 38.dp)
                                    .testTag("speed_interp_${mode.name.lowercase(Locale.ROOT)}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.displayName,
                                    color = if (isActive) ElectricBlue else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 9. Smoothness & Tangent Handle Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Smoothness", color = TextMuted, fontSize = 10.sp)
                            Text("${(normalized.smoothness * 100).toInt()}%", color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = normalized.smoothness,
                            onValueChange = { s ->
                                onCurveChange(normalized.copy(presetName = "Custom", smoothness = s.coerceIn(0f, 1f)))
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier.testTag("speed_smoothness_slider")
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Handle Tension", color = TextMuted, fontSize = 10.sp)
                            Text(String.format(Locale.getDefault(), "%+.2f", selectedPoint.outHandleOffset), color = SpeedGoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = selectedPoint.outHandleOffset,
                            onValueChange = { h ->
                                onCurveChange(
                                    SpeedCurveMath.updatePoint(
                                        config = normalized,
                                        pointId = selectedPoint.id,
                                        newInHandle = -h,
                                        newOutHandle = h
                                    )
                                )
                            },
                            valueRange = -0.4f..0.4f,
                            modifier = Modifier.testTag("speed_handle_slider")
                        )
                    }
                }

                // 10. Audio Pitch Handling Toggle (honest processing summary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CharcoalSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Preserve Audio Pitch", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (normalized.preserveAudioPitch) {
                                "OLA time-stretch keeps voice natural during speed ramps"
                            } else {
                                "Varispeed resampling shifts pitch proportionally with speed"
                            },
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = normalized.preserveAudioPitch,
                        onCheckedChange = { checked ->
                            onCurveChange(normalized.copy(preserveAudioPitch = checked))
                        },
                        modifier = Modifier.testTag("speed_preserve_pitch_toggle"),
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBackground, checkedTrackColor = SpeedCyanAccent)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Footer Actions: Reset, Cancel, Apply
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onCurveChange(SpeedCurveMath.resetCurve(normalized.preserveAudioPitch)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("speed_reset_curve_btn")
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("speed_cancel_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = { onApply(normalized) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("apply_speed_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SpeedCyanAccent, contentColor = ObsidianBackground)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Apply Speed", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
