package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.MaskConfig
import com.example.engine.MaskShapeType
import com.example.engine.MaskingEngine
import com.example.engine.ProBlendMode

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)
private val EmeraldGreen = Color(0xFF00E676)

@Composable
fun MaskingScreen(
    videoUri: String,
    onBack: () -> Unit,
    onApplyMask: (MaskConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val engine = remember { MaskingEngine(context) }

    var config by remember { mutableStateOf(MaskConfig(enabled = true)) }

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
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = CyberPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Advanced Masking Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Linear, Radial, Split-Screen & Blend Compositing",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }

            // Reset
            IconButton(onClick = { config = MaskConfig(enabled = true) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = Color.White)
            }
        }

        // Mask Preview & Gesture Reposition Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF060609))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val newX = (config.center.x + dragAmount.x / size.width.toFloat()).coerceIn(0.1f, 0.9f)
                            val newY = (config.center.y + dragAmount.y / size.height.toFloat()).coerceIn(0.1f, 0.9f)
                            config = config.copy(center = Offset(newX, newY))
                        }
                    }
            ) {
                val canvasW = size.width
                val canvasH = size.height

                // Dimmed background
                drawRect(
                    color = if (config.isInverted) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.6f),
                    size = Size(canvasW, canvasH)
                )

                // Mask Path
                val maskPath = engine.createPath(canvasW, canvasH, config)

                // Draw Mask Interior Highlight
                drawPath(
                    path = maskPath,
                    color = if (config.isInverted) Color.Black.copy(alpha = 0.8f) else CyberPurple.copy(alpha = 0.35f)
                )

                // Draw Mask Border Outline
                drawPath(
                    path = maskPath,
                    color = CyberPurple,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Center handle
                val cx = config.center.x * canvasW
                val cy = config.center.y * canvasH
                drawCircle(color = CyberPurple, radius = 6.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(cx, cy))
            }

            // Inverted / Mode indicator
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
                    text = "${config.shape.displayName} • ${if (config.isInverted) "Inverted" else "Normal"}",
                    color = CyberPurple,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(ObsidianCard)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Mask Shape
            Text("Mask Shape Preset:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MaskShapeType.values()) { shape ->
                    val isSel = config.shape == shape
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) CyberPurple else ObsidianBg)
                            .border(1.dp, if (isSel) CyberPurple else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { config = config.copy(shape = shape) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = shape.displayName,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Feather & Opacity Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Feather (Edge Softness):", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(130.dp))
                Slider(
                    value = config.feather,
                    onValueChange = { config = config.copy(feather = it) },
                    valueRange = 0f..50f,
                    colors = SliderDefaults.colors(thumbColor = CyberPurple, activeTrackColor = CyberPurple),
                    modifier = Modifier.weight(1f)
                )
                Text("${config.feather.toInt()}dp", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }

            // Blend Mode Selector
            Text("Compositing Blend Mode:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ProBlendMode.values()) { blend ->
                    val isSel = config.blendMode == blend
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) NeonCyan else ObsidianBg)
                            .border(1.dp, if (isSel) NeonCyan else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { config = config.copy(blendMode = blend) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = blend.displayName,
                            color = if (isSel) Color.Black else Color.White,
                            fontSize = 10.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Invert Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Invert Mask Boundary", color = Color.White, fontSize = 12.sp)
                Switch(
                    checked = config.isInverted,
                    onCheckedChange = { config = config.copy(isInverted = it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = CyberPurple, checkedTrackColor = CyberPurple.copy(alpha = 0.4f))
                )
            }

            // Apply Button
            Button(
                onClick = { onApplyMask(config) },
                colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Mask Layer", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}
