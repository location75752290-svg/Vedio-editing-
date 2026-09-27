package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.SpeedCurvePoint
import com.example.engine.SpeedRampConfig
import com.example.engine.SpeedRampEngine
import com.example.engine.SpeedRampPresetType

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val EmeraldGreen = Color(0xFF00E676)
private val CyberPurple = Color(0xFF9D4EDD)

@Composable
fun SpeedRampScreen(
    videoUri: String,
    videoDurationMs: Long = 10000L,
    onBack: () -> Unit,
    onApplySpeedRamp: (SpeedRampConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val engine = remember { SpeedRampEngine(context) }

    var selectedPreset by remember { mutableStateOf(SpeedRampPresetType.CINEMATIC_FLOW) }
    var isReverse by remember { mutableStateOf(false) }
    var preservePitch by remember { mutableStateOf(true) }
    var opticalFlowInterpolation by remember { mutableStateOf(true) }

    val curvePoints = remember {
        mutableStateListOf<SpeedCurvePoint>().apply {
            addAll(SpeedRampPresetType.CINEMATIC_FLOW.curvePoints)
        }
    }

    val currentConfig = remember(selectedPreset, isReverse, preservePitch, opticalFlowInterpolation, curvePoints.toList()) {
        SpeedRampConfig(
            preset = selectedPreset,
            isCustom = true,
            points = curvePoints.toList(),
            preserveAudioPitch = preservePitch,
            isReverse = isReverse,
            frameInterpolation = opticalFlowInterpolation
        )
    }

    val estimatedDurationMs = remember(currentConfig) {
        engine.calculateOutputDurationMs(videoDurationMs, currentConfig)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ObsidianCard)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Speed Ramp Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Smooth velocity curves, freeze frame & optical flow slow-mo",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }

            // Reset curve
            IconButton(onClick = {
                curvePoints.clear()
                curvePoints.addAll(selectedPreset.curvePoints)
            }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = Color.White)
            }
        }

        // Speed Curve Interactive Canvas Editor
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF07070B))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(curvePoints.toList()) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val canvasW = size.width.toFloat()
                            val canvasH = size.height.toFloat()
                            val touchNormX = (change.position.x / canvasW).coerceIn(0f, 1f)
                            val touchNormY = (1f - (change.position.y / canvasH)).coerceIn(0.1f, 4.0f) // 0.1x to 4x

                            // Find closest point to drag
                            var closestIdx = -1
                            var minDistance = Float.MAX_VALUE
                            for (i in 0 until curvePoints.size) {
                                val pt = curvePoints[i]
                                val dist = kotlin.math.abs(pt.timeRatio - touchNormX)
                                if (dist < minDistance && dist < 0.15f) {
                                    minDistance = dist
                                    closestIdx = i
                                }
                            }

                            if (closestIdx != -1) {
                                val current = curvePoints[closestIdx]
                                val newX = if (closestIdx == 0) 0f else if (closestIdx == curvePoints.lastIndex) 1f else touchNormX
                                val newSpeed = (touchNormY * 2.0f).coerceIn(0.2f, 5.0f)
                                curvePoints[closestIdx] = SpeedCurvePoint(newX, newSpeed)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val canvasW = size.width.toFloat()
                            val canvasH = size.height.toFloat()
                            val touchNormX = (tapOffset.x / canvasW).coerceIn(0f, 1f)
                            val touchNormY = (1f - (tapOffset.y / canvasH)).coerceIn(0.1f, 4.0f)
                            val speed = (touchNormY * 2.0f).coerceIn(0.2f, 5.0f)
                            curvePoints.add(SpeedCurvePoint(touchNormX, speed))
                            curvePoints.sortBy { it.timeRatio }
                        }
                    }
            ) {
                val canvasW = size.width
                val canvasH = size.height

                // Grid lines (1.0x line = normal speed)
                val normalSpeedY = canvasH * 0.75f // 1.0x baseline
                drawLine(
                    color = Color.White.copy(alpha = 0.2f),
                    start = Offset(0f, normalSpeedY),
                    end = Offset(canvasW, normalSpeedY),
                    strokeWidth = 1.dp.toPx()
                )

                // 2.0x line
                val fastSpeedY = canvasH * 0.50f
                drawLine(
                    color = Color.White.copy(alpha = 0.1f),
                    start = Offset(0f, fastSpeedY),
                    end = Offset(canvasW, fastSpeedY),
                    strokeWidth = 1.dp.toPx()
                )

                // Draw smooth speed curve
                val pts = curvePoints.sortedBy { it.timeRatio }
                if (pts.size >= 2) {
                    val path = Path()
                    val sampleSteps = 60
                    for (i in 0..sampleSteps) {
                        val progress = i.toFloat() / sampleSteps
                        val speed = engine.getSpeedAtProgress(currentConfig, progress)
                        val x = progress * canvasW
                        // Map speed: 0.1x to 4.0x -> canvasH to 0
                        val y = canvasH - (speed / 4.0f * canvasH).coerceIn(0f, canvasH)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    drawPath(
                        path = path,
                        color = AmberGold,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                // Draw control nodes
                pts.forEach { pt ->
                    val x = pt.timeRatio * canvasW
                    val y = canvasH - (pt.speedMultiplier / 4.0f * canvasH).coerceIn(0f, canvasH)
                    drawCircle(color = NeonCyan, radius = 6.dp.toPx(), center = Offset(x, y))
                    drawCircle(color = Color.Black, radius = 3.dp.toPx(), center = Offset(x, y))
                }
            }

            // Duration & info badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${videoDurationMs / 1000}s ➔ ${estimatedDurationMs / 1000}s (Output)",
                    color = AmberGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Preset Selector
        Text(
            text = "Speed Ramp Presets:",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SpeedRampPresetType.values()) { preset ->
                val isSel = selectedPreset == preset
                Column(
                    modifier = Modifier
                        .width(135.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSel) AmberGold.copy(alpha = 0.2f) else ObsidianCard)
                        .border(1.dp, if (isSel) AmberGold else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .clickable {
                            selectedPreset = preset
                            curvePoints.clear()
                            curvePoints.addAll(preset.curvePoints)
                        }
                        .padding(10.dp)
                ) {
                    Text(preset.displayName, color = if (isSel) AmberGold else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(preset.description, color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp, maxLines = 2)
                }
            }
        }

        // Toggles (Reverse, Audio Pitch, Optical Flow)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianCard)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Preserve Audio Pitch (No Mickey-Mouse effect)", color = Color.White, fontSize = 11.sp)
                Switch(
                    checked = preservePitch,
                    onCheckedChange = { preservePitch = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan, checkedTrackColor = NeonCyan.copy(alpha = 0.4f))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianCard)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AI Optical Flow Frame Blending (Butter-smooth)", color = Color.White, fontSize = 11.sp)
                Switch(
                    checked = opticalFlowInterpolation,
                    onCheckedChange = { opticalFlowInterpolation = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = AmberGold, checkedTrackColor = AmberGold.copy(alpha = 0.4f))
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Apply Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Button(
                onClick = { onApplySpeedRamp(currentConfig) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Speed Ramp to Clip", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}
