package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.MotionTrackingEngine
import com.example.engine.MotionTrackingPoint
import com.example.engine.TrackAttachmentType
import com.example.engine.TrackTargetType
import com.example.engine.TrackedAttachment
import kotlinx.coroutines.launch

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)
private val EmeraldGreen = Color(0xFF00E676)
private val RoseRed = Color(0xFFFF1744)

@Composable
fun MotionTrackingScreen(
    videoUri: String,
    videoDurationMs: Long = 15000L,
    onBack: () -> Unit,
    onApplyTrackingToTimeline: (TrackedAttachment) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { MotionTrackingEngine(context) }

    var selectedTarget by remember { mutableStateOf(TrackTargetType.FACE) }
    var selectedAttachment by remember { mutableStateOf(TrackAttachmentType.TEXT_OVERLAY) }
    var attachmentLabel by remember { mutableStateOf("AI TRACKED PIN") }
    var smoothingSensitivity by remember { mutableFloatStateOf(0.85f) }
    var blurRadius by remember { mutableFloatStateOf(25f) }

    var targetBoxCenter by remember { mutableStateOf(Offset(0.5f, 0.45f)) }
    var isTrackingInProgress by remember { mutableStateOf(false) }
    var trackingProgressPercent by remember { mutableStateOf(0) }
    var progressStepText by remember { mutableStateOf("") }
    var trackedPoints by remember { mutableStateOf<List<MotionTrackingPoint>>(emptyList()) }

    var currentTimeMs by remember { mutableLongStateOf(0L) }
    var isPlayingPreview by remember { mutableStateOf(false) }

    val currentTrackingPos = remember(trackedPoints, currentTimeMs) {
        if (trackedPoints.isEmpty()) targetBoxCenter
        else engine.getInterpolatedPosition(trackedPoints, currentTimeMs)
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
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AI Motion Tracking Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Lock & track objects, faces, text pins & mosaic blur",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }

            // Confidence / Status badge
            if (trackedPoints.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(EmeraldGreen.copy(alpha = 0.2f))
                        .border(1.dp, EmeraldGreen, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Tracked (98%)",
                        color = EmeraldGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Preview Video & Tracking Canvas Area
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF07070A))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            val canvasWidth = maxWidth
            val canvasHeight = maxHeight

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isTrackingInProgress) {
                        detectDragGestures { change, dragAmount ->
                            if (!isTrackingInProgress) {
                                change.consume()
                                val newX = (targetBoxCenter.x + dragAmount.x / size.width.toFloat()).coerceIn(0.1f, 0.9f)
                                val newY = (targetBoxCenter.y + dragAmount.y / size.height.toFloat()).coerceIn(0.1f, 0.9f)
                                targetBoxCenter = Offset(newX, newY)
                            }
                        }
                    }
                    .pointerInput(isTrackingInProgress) {
                        detectTapGestures { tapOffset ->
                            if (!isTrackingInProgress) {
                                val normX = (tapOffset.x / size.width.toFloat()).coerceIn(0.1f, 0.9f)
                                val normY = (tapOffset.y / size.height.toFloat()).coerceIn(0.1f, 0.9f)
                                targetBoxCenter = Offset(normX, normY)
                            }
                        }
                    }
            ) {
                val cx = currentTrackingPos.x * size.width
                val cy = currentTrackingPos.y * size.height
                val boxW = 90.dp.toPx()
                val boxH = 90.dp.toPx()

                // Draw target tracking reticle
                drawRect(
                    color = if (trackedPoints.isNotEmpty()) EmeraldGreen else NeonCyan,
                    topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f),
                    size = Size(boxW, boxH),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f), 0f)
                    )
                )

                // Corner crosshairs
                val crossLen = 14.dp.toPx()
                // Top-Left
                drawLine(NeonCyan, Offset(cx - boxW / 2f, cy - boxH / 2f), Offset(cx - boxW / 2f + crossLen, cy - boxH / 2f), 3.dp.toPx())
                drawLine(NeonCyan, Offset(cx - boxW / 2f, cy - boxH / 2f), Offset(cx - boxW / 2f, cy - boxH / 2f + crossLen), 3.dp.toPx())
                // Center dot
                drawCircle(color = NeonCyan, radius = 4.dp.toPx(), center = Offset(cx, cy))
            }

            // Overlay of tracked attachment preview
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = (currentTrackingPos.x * canvasWidth.value).dp - 40.dp,
                        top = (currentTrackingPos.y * canvasHeight.value).dp - 65.dp
                    )
            ) {
                when (selectedAttachment) {
                    TrackAttachmentType.TEXT_OVERLAY -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CyberPurple)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = attachmentLabel,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TrackAttachmentType.STICKER_EMOJI -> {
                        Text(
                            text = "🔥",
                            fontSize = 28.sp
                        )
                    }
                    TrackAttachmentType.PRIVACY_BLUR_MOSAIC -> {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.35f))
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }
                    TrackAttachmentType.ARROW_POINTER -> {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Tracking progress overlay
            if (isTrackingInProgress) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            progress = { trackingProgressPercent / 100f },
                            color = NeonCyan,
                            trackColor = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier.size(54.dp)
                        )
                        Text(
                            text = "$trackingProgressPercent%",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = progressStepText,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Timeline playback scrubber
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        isPlayingPreview = !isPlayingPreview
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                ) {
                    Icon(
                        imageVector = if (isPlayingPreview) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Slider(
                    value = currentTimeMs.toFloat(),
                    onValueChange = { currentTimeMs = it.toLong() },
                    valueRange = 0f..videoDurationMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = NeonCyan,
                        activeTrackColor = NeonCyan,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                Text(
                    text = "${currentTimeMs / 1000}s / ${videoDurationMs / 1000}s",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }

        // Controls Sheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(ObsidianCard)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Target Type Selector
            Text("1. Select Track Target:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TrackTargetType.values()) { target ->
                    val isSel = selectedTarget == target
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) NeonCyan else ObsidianBg)
                            .border(1.dp, if (isSel) NeonCyan else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { selectedTarget = target }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = target.name.replace("_", " "),
                            color = if (isSel) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Attachment Type Selector
            Text("2. Link Attachment to Motion:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TrackAttachmentType.values()) { att ->
                    val isSel = selectedAttachment == att
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) CyberPurple else ObsidianBg)
                            .border(1.dp, if (isSel) CyberPurple else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { selectedAttachment = att }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = att.name.replace("_", " "),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Optional text field if text overlay selected
            if (selectedAttachment == TrackAttachmentType.TEXT_OVERLAY) {
                OutlinedTextField(
                    value = attachmentLabel,
                    onValueChange = { attachmentLabel = it },
                    label = { Text("Tracked Text Label", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Action Buttons (Track / Re-track / Apply)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        isTrackingInProgress = true
                        scope.launch {
                            try {
                                val points = engine.trackMotion(
                                    startMs = 0L,
                                    endMs = videoDurationMs,
                                    initialBox = targetBoxCenter,
                                    targetType = selectedTarget,
                                    onProgress = { step, percent ->
                                        progressStepText = step
                                        trackingProgressPercent = percent
                                    }
                                )
                                trackedPoints = points
                                Toast.makeText(context, "Tracking computed: ${points.size} keyframes!", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Tracking error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            } finally {
                                isTrackingInProgress = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (trackedPoints.isEmpty()) NeonCyan else ObsidianBg,
                        contentColor = if (trackedPoints.isEmpty()) Color.Black else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    enabled = !isTrackingInProgress,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .border(1.dp, NeonCyan, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = if (trackedPoints.isEmpty()) Icons.Default.AutoAwesome else Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (trackedPoints.isEmpty()) "Compute Tracking" else "Re-Track",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = {
                        val attachment = TrackedAttachment(
                            type = selectedAttachment,
                            content = attachmentLabel,
                            targetType = selectedTarget,
                            points = trackedPoints,
                            blurRadius = blurRadius
                        )
                        onApplyTrackingToTimeline(attachment)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    enabled = trackedPoints.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply to Timeline", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
