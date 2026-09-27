package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush as ComposeBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AIObjectRemovalEngine
import com.example.engine.BrushStrokePoint
import com.example.engine.ObjectRemovalMask
import kotlinx.coroutines.launch

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val RoseRed = Color(0xFFFF1744)
private val EmeraldGreen = Color(0xFF00E676)

@Composable
fun ObjectRemovalScreen(
    videoUri: String,
    onBack: () -> Unit,
    onApplyRemoval: (ObjectRemovalMask) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { AIObjectRemovalEngine(context) }

    var brushSize by remember { mutableFloatStateOf(35f) }
    var feather by remember { mutableFloatStateOf(10f) }
    var selectedInpaintMode by remember { mutableStateOf("AI Neural Fill") }
    var isComparingBeforeAfter by remember { mutableStateOf(false) }

    val strokeHistory = remember { mutableStateListOf<List<BrushStrokePoint>>() }
    val currentStroke = remember { mutableStateListOf<BrushStrokePoint>() }

    var isProcessing by remember { mutableStateOf(false) }
    var processStepText by remember { mutableStateOf("") }
    var processPercent by remember { mutableStateOf(0) }
    var isRemovalPreviewActive by remember { mutableStateOf(false) }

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
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        tint = RoseRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AI Object Remover Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Brush over unwanted objects or people to erase with AI fill",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }

            // Undo button
            IconButton(
                onClick = {
                    if (strokeHistory.isNotEmpty()) {
                        strokeHistory.removeAt(strokeHistory.lastIndex)
                        isRemovalPreviewActive = false
                    }
                },
                enabled = strokeHistory.isNotEmpty()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (strokeHistory.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f)
                )
            }
        }

        // Interactive Canvas / Inpainting Preview Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF07070A))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isProcessing) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                if (!isProcessing) {
                                    currentStroke.clear()
                                    val normX = offset.x / size.width.toFloat()
                                    val normY = offset.y / size.height.toFloat()
                                    currentStroke.add(BrushStrokePoint(normX, normY))
                                }
                            },
                            onDrag = { change, _ ->
                                if (!isProcessing) {
                                    change.consume()
                                    val normX = change.position.x / size.width.toFloat()
                                    val normY = change.position.y / size.height.toFloat()
                                    currentStroke.add(BrushStrokePoint(normX, normY))
                                }
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) {
                                    strokeHistory.add(currentStroke.toList())
                                    currentStroke.clear()
                                    isRemovalPreviewActive = false
                                }
                            }
                        )
                    }
            ) {
                val canvasW = size.width
                val canvasH = size.height

                // Draw background placeholder or simulated video frame
                if (isRemovalPreviewActive && !isComparingBeforeAfter) {
                    // Inpainted preview rendering
                    drawRect(
                        brush = ComposeBrush.radialGradient(
                            listOf(Color(0xFF1E1E26), Color(0xFF0F0F14)),
                            radius = canvasW * 0.8f
                        )
                    )
                }

                // Draw all historical strokes
                if (!isRemovalPreviewActive || isComparingBeforeAfter) {
                    val allStrokes = strokeHistory + if (currentStroke.isNotEmpty()) listOf(currentStroke.toList()) else emptyList()

                    allStrokes.forEach { stroke ->
                        if (stroke.size > 1) {
                            val path = Path()
                            path.moveTo(stroke[0].x * canvasW, stroke[0].y * canvasH)
                            for (i in 1 until stroke.size) {
                                path.lineTo(stroke[i].x * canvasW, stroke[i].y * canvasH)
                            }

                            drawPath(
                                path = path,
                                color = RoseRed.copy(alpha = 0.55f),
                                style = Stroke(
                                    width = brushSize.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        } else if (stroke.size == 1) {
                            drawCircle(
                                color = RoseRed.copy(alpha = 0.55f),
                                radius = (brushSize.dp.toPx()) / 2f,
                                center = Offset(stroke[0].x * canvasW, stroke[0].y * canvasH)
                            )
                        }
                    }
                }
            }

            // Before/After comparison pill
            if (isRemovalPreviewActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianCard.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Compare, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isComparingBeforeAfter) "Original Frame" else "AI Inpainted Preview",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Processing overlay
            if (isProcessing) {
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
                            progress = { processPercent / 100f },
                            color = RoseRed,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(52.dp)
                        )
                        Text("$processPercent%", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(processStepText, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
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
            // Brush Size & Feather Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Brush Size:", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(75.dp))
                Slider(
                    value = brushSize,
                    onValueChange = { brushSize = it },
                    valueRange = 10f..100f,
                    colors = SliderDefaults.colors(thumbColor = RoseRed, activeTrackColor = RoseRed),
                    modifier = Modifier.weight(1f)
                )
                Text("${brushSize.toInt()}px", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.width(40.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Feather:", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(75.dp))
                Slider(
                    value = feather,
                    onValueChange = { feather = it },
                    valueRange = 0f..40f,
                    colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
                    modifier = Modifier.weight(1f)
                )
                Text("${feather.toInt()}px", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.width(40.dp))
            }

            // Inpaint Mode Selection
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("AI Neural Fill", "Blur Inpaint", "Texture Clone")) { mode ->
                    val isSel = selectedInpaintMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) RoseRed else ObsidianBg)
                            .border(1.dp, if (isSel) RoseRed else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = mode,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val flatPoints = strokeHistory.flatten()
                        if (flatPoints.isEmpty()) {
                            Toast.makeText(context, "Please brush over the object first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isProcessing = true
                        scope.launch {
                            try {
                                val mask = ObjectRemovalMask(
                                    points = flatPoints,
                                    brushSize = brushSize,
                                    feather = feather,
                                    inpaintMode = selectedInpaintMode
                                )
                                engine.removeObjectFromVideo(
                                    videoUri = videoUri,
                                    mask = mask,
                                    onProgress = { step, pct ->
                                        processStepText = step
                                        processPercent = pct
                                    }
                                )
                                isRemovalPreviewActive = true
                                Toast.makeText(context, "Object removed cleanly!", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Inpaint error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            } finally {
                                isProcessing = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseRed, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    enabled = !isProcessing && strokeHistory.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Erase Object", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        val flatPoints = strokeHistory.flatten()
                        val mask = ObjectRemovalMask(
                            points = flatPoints,
                            brushSize = brushSize,
                            feather = feather,
                            inpaintMode = selectedInpaintMode
                        )
                        onApplyRemoval(mask)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    enabled = strokeHistory.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply to Video", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
