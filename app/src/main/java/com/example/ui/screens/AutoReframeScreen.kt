package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AIAutoReframeEngine
import com.example.engine.AutoReframeConfig
import com.example.engine.ReframeKeyframe
import com.example.engine.ReframeTrackingMode
import com.example.engine.TargetAspectRatio
import kotlinx.coroutines.launch

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val EmeraldGreen = Color(0xFF00E676)
private val CyberPurple = Color(0xFF9D4EDD)

@Composable
fun AutoReframeScreen(
    videoUri: String,
    videoDurationMs: Long = 20000L,
    onBack: () -> Unit,
    onApplyReframe: (AutoReframeConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { AIAutoReframeEngine(context) }

    var selectedRatio by remember { mutableStateOf(TargetAspectRatio.PORTRAIT_9_16) }
    var selectedTrackingMode by remember { mutableStateOf(ReframeTrackingMode.FACE_TRACKING) }
    var smoothPanning by remember { mutableStateOf(true) }
    var manualOffsetX by remember { mutableFloatStateOf(0.5f) }
    var showSafeZones by remember { mutableStateOf(true) }

    var isAnalyzing by remember { mutableStateOf(false) }
    var analysisProgressPercent by remember { mutableStateOf(0) }
    var analysisStepText by remember { mutableStateOf("") }
    var generatedKeyframes by remember { mutableStateOf<List<ReframeKeyframe>>(emptyList()) }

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
                        imageVector = Icons.Default.Crop,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AI Auto Reframe Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Smart subject tracking for TikTok, Shorts & Cinema ratios",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
        }

        // Visual Framing & Safe-zone Guide Preview Area
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF050508))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isAnalyzing) {
                        detectDragGestures { change, dragAmount ->
                            if (!isAnalyzing) {
                                change.consume()
                                manualOffsetX = (manualOffsetX + dragAmount.x / size.width.toFloat()).coerceIn(0.1f, 0.9f)
                            }
                        }
                    }
            ) {
                val fullW = size.width
                val fullH = size.height

                // Draw source frame box (16:9)
                drawRect(
                    color = Color.White.copy(alpha = 0.05f),
                    topLeft = Offset.Zero,
                    size = Size(fullW, fullH)
                )

                // Calculate crop bounding window for target ratio
                val targetRatioVal = selectedRatio.ratioValue
                val cropH = fullH
                val cropW = (cropH * targetRatioVal).coerceAtMost(fullW)

                val cropLeft = ((manualOffsetX * fullW) - cropW / 2f).coerceIn(0f, fullW - cropW)

                // Dimmed outer crop regions
                drawRect(Color.Black.copy(alpha = 0.6f), Offset(0f, 0f), Size(cropLeft, fullH))
                drawRect(Color.Black.copy(alpha = 0.6f), Offset(cropLeft + cropW, 0f), Size(fullW - (cropLeft + cropW), fullH))

                // Bounding Border of target aspect ratio
                drawRect(
                    color = NeonCyan,
                    topLeft = Offset(cropLeft, 0f),
                    size = Size(cropW, cropH),
                    style = Stroke(width = 2.dp.toPx())
                )

                // Safe Zones (TikTok/Reels UI margins)
                if (showSafeZones) {
                    val safeMarginX = cropW * 0.1f
                    val safeMarginTop = cropH * 0.12f
                    val safeMarginBottom = cropH * 0.20f

                    drawRect(
                        color = AmberGold.copy(alpha = 0.6f),
                        topLeft = Offset(cropLeft + safeMarginX, safeMarginTop),
                        size = Size(cropW - 2 * safeMarginX, cropH - safeMarginTop - safeMarginBottom),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )
                    )
                }

                // Center Focal Point Indicator
                val focalX = cropLeft + cropW / 2f
                val focalY = cropH / 2f
                drawCircle(color = NeonCyan, radius = 5.dp.toPx(), center = Offset(focalX, focalY))
            }

            // Safe zone guide label badge
            if (showSafeZones) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberGold.copy(alpha = 0.2f))
                        .border(1.dp, AmberGold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Safe Zone Active (UI Protected)", color = AmberGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Analyzing Progress Indicator
            if (isAnalyzing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            progress = { analysisProgressPercent / 100f },
                            color = NeonCyan,
                            modifier = Modifier.size(52.dp)
                        )
                        Text("$analysisProgressPercent%", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(analysisStepText, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                }
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(ObsidianCard)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Aspect Ratio Selector
            Text("Target Social Format & Aspect Ratio:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TargetAspectRatio.values()) { ratio ->
                    val isSel = selectedRatio == ratio
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) NeonCyan else ObsidianBg)
                            .border(1.dp, if (isSel) NeonCyan else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { selectedRatio = ratio }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = ratio.displayName,
                            color = if (isSel) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Tracking Mode Selector
            Text("Subject Following Strategy:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReframeTrackingMode.values()) { mode ->
                    val isSel = selectedTrackingMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) CyberPurple else ObsidianBg)
                            .border(1.dp, if (isSel) CyberPurple else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { selectedTrackingMode = mode }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = mode.displayName,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Safe Zone & Smooth Panning Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Safe Zone Margins", color = Color.White, fontSize = 12.sp)
                Switch(
                    checked = showSafeZones,
                    onCheckedChange = { showSafeZones = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = AmberGold, checkedTrackColor = AmberGold.copy(alpha = 0.4f))
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        isAnalyzing = true
                        scope.launch {
                            try {
                                val config = AutoReframeConfig(
                                    targetRatio = selectedRatio,
                                    trackingMode = selectedTrackingMode,
                                    smoothPanning = smoothPanning,
                                    manualOffsetX = manualOffsetX
                                )
                                val kfs = engine.generateSmartReframeKeyframes(
                                    videoDurationMs = videoDurationMs,
                                    config = config,
                                    onProgress = { step, pct ->
                                        analysisStepText = step
                                        analysisProgressPercent = pct
                                    }
                                )
                                generatedKeyframes = kfs
                                Toast.makeText(context, "Generated ${kfs.size} auto-pan keyframes!", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Reframe error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            } finally {
                                isAnalyzing = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    enabled = !isAnalyzing,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto Track Subject", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        val config = AutoReframeConfig(
                            targetRatio = selectedRatio,
                            trackingMode = selectedTrackingMode,
                            smoothPanning = smoothPanning,
                            manualOffsetX = manualOffsetX,
                            keyframes = generatedKeyframes
                        )
                        onApplyReframe(config)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Reframe", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
