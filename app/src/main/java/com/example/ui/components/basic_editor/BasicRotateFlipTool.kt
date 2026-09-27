package com.example.ui.components.basic_editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rotate90DegreesCcw
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BasicClipModel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BasicRotateFlipTool(
    clip: BasicClipModel,
    onApplyRotateFlip: (rotationDegrees: Int, flipH: Boolean, flipV: Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rotation by remember(clip) { mutableIntStateOf(clip.rotationDegrees) }
    var flipH by remember(clip) { mutableStateOf(clip.flipHorizontal) }
    var flipV by remember(clip) { mutableStateOf(clip.flipVertical) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_rotate_flip_tool_panel"),
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(ElectricBlue, NeonIndigo))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.RotateRight,
                            contentDescription = "Rotate Tool",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Rotate & Flip",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Current: $rotation° ${if (flipH) "| Flip-H" else ""} ${if (flipV) "| Flip-V" else ""}",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = {
                        rotation = 0
                        flipH = false
                        flipV = false
                    },
                    modifier = Modifier.testTag("rotate_reset_button")
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Reset",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Rotate Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Rotation Angle", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("${rotation % 360}°", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            // Continuous 0-360 Slider
            Slider(
                value = (rotation % 360).toFloat(),
                onValueChange = { rotation = it.toInt() },
                valueRange = 0f..360f,
                modifier = Modifier.fillMaxWidth().height(24.dp),
                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
            )

            // 90-Degree Quick Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0, 90, 180, 270).forEach { deg ->
                    val isSelected = (rotation % 360) == deg
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) ElectricBlue else CharcoalSurfaceVariant)
                            .border(1.dp, if (isSelected) ElectricBlue else GlassBorder, RoundedCornerShape(10.dp))
                            .clickable { rotation = deg }
                            .padding(vertical = 10.dp)
                            .testTag("rotate_${deg}_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$deg°",
                            color = if (isSelected) Color.Black else TextPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Flip Controls
            Text("Mirror / Flip", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (flipH) RadiantPink else CharcoalSurfaceVariant)
                        .border(1.dp, if (flipH) RadiantPink else GlassBorder, RoundedCornerShape(10.dp))
                        .clickable { flipH = !flipH }
                        .padding(vertical = 10.dp)
                        .testTag("flip_horizontal_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = if (flipH) Color.White else TextPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            "Flip Horizontal",
                            color = if (flipH) Color.White else TextPrimary,
                            fontWeight = if (flipH) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (flipV) RadiantPink else CharcoalSurfaceVariant)
                        .border(1.dp, if (flipV) RadiantPink else GlassBorder, RoundedCornerShape(10.dp))
                        .clickable { flipV = !flipV }
                        .padding(vertical = 10.dp)
                        .testTag("flip_vertical_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.SwapVert, contentDescription = null, tint = if (flipV) Color.White else TextPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            "Flip Vertical",
                            color = if (flipV) Color.White else TextPrimary,
                            fontWeight = if (flipV) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("rotate_cancel_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        onApplyRotateFlip(rotation % 360, flipH, flipV)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("rotate_apply_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Apply", tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Changes", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
