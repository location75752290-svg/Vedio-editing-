package com.example.ui.components.basic_editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Refresh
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
import com.example.domain.model.CropAspectRatioPreset
import com.example.domain.model.CropNormalizedRect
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
fun BasicCropTool(
    clip: BasicClipModel,
    onApplyCrop: (preset: CropAspectRatioPreset, rect: CropNormalizedRect) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPreset by remember(clip) { mutableStateOf(clip.cropPreset) }
    var currentRect by remember(clip) { mutableStateOf(clip.cropRect) }

    val presets = listOf(
        CropAspectRatioPreset.ORIGINAL,
        CropAspectRatioPreset.RATIO_16_9,
        CropAspectRatioPreset.RATIO_9_16,
        CropAspectRatioPreset.RATIO_1_1,
        CropAspectRatioPreset.RATIO_4_5,
        CropAspectRatioPreset.RATIO_4_3,
        CropAspectRatioPreset.RATIO_239_1,
        CropAspectRatioPreset.FREE
    )

    fun calculateRectForPreset(preset: CropAspectRatioPreset): CropNormalizedRect {
        val ratio = preset.ratio ?: return CropNormalizedRect(0f, 0f, 1f, 1f)
        val sourceRatio = (clip.width.toFloat() / clip.height.toFloat().coerceAtLeast(1f)).coerceAtLeast(0.1f)

        return if (ratio > sourceRatio) {
            // Target is wider than source -> crop top/bottom
            val heightFraction = (sourceRatio / ratio).coerceIn(0.1f, 1.0f)
            val inset = (1f - heightFraction) / 2f
            CropNormalizedRect(0f, inset, 1f, 1f - inset)
        } else {
            // Target is taller than source -> crop left/right
            val widthFraction = (ratio / sourceRatio).coerceIn(0.1f, 1.0f)
            val inset = (1f - widthFraction) / 2f
            CropNormalizedRect(inset, 0f, 1f - inset, 1f)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_crop_tool_panel"),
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
                            .background(Brush.linearGradient(listOf(NeonIndigo, ElectricBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Crop,
                            contentDescription = "Crop Tool",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Crop & Aspect Ratio",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Standard framing presets with zero resolution loss",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = {
                        selectedPreset = CropAspectRatioPreset.ORIGINAL
                        currentRect = CropNormalizedRect()
                    },
                    modifier = Modifier.testTag("crop_reset_button")
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Reset Crop",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Aspect Ratio Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val isSelected = selectedPreset == preset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected) ElectricBlue else CharcoalSurfaceVariant
                            )
                            .border(
                                1.dp,
                                if (isSelected) ElectricBlue else GlassBorder,
                                RoundedCornerShape(20.dp)
                            )
                            .clickable {
                                selectedPreset = preset
                                currentRect = calculateRectForPreset(preset)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("crop_chip_${preset.name}")
                    ) {
                        Text(
                            text = preset.label,
                            color = if (isSelected) Color.Black else TextPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Manual Crop Inset Sliders (for Free Crop or fine-tuning)
            if (selectedPreset == CropAspectRatioPreset.FREE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CharcoalSurfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Manual Inset Adjustments", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Horizontal Crop", color = TextMuted, fontSize = 10.sp)
                        Text("${(currentRect.left * 100).toInt()}% - ${((1f - currentRect.right) * 100).toInt()}%", color = ElectricBlue, fontSize = 10.sp)
                    }
                    Slider(
                        value = currentRect.left,
                        onValueChange = { left ->
                            currentRect = currentRect.copy(left = left, right = (1f - left).coerceAtLeast(left + 0.2f))
                        },
                        valueRange = 0f..0.4f,
                        colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Vertical Crop", color = TextMuted, fontSize = 10.sp)
                        Text("${(currentRect.top * 100).toInt()}% - ${((1f - currentRect.bottom) * 100).toInt()}%", color = RadiantPink, fontSize = 10.sp)
                    }
                    Slider(
                        value = currentRect.top,
                        onValueChange = { top ->
                            currentRect = currentRect.copy(top = top, bottom = (1f - top).coerceAtLeast(top + 0.2f))
                        },
                        valueRange = 0f..0.4f,
                        colors = SliderDefaults.colors(thumbColor = RadiantPink, activeTrackColor = RadiantPink)
                    )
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
                        .testTag("crop_cancel_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        onApplyCrop(selectedPreset, currentRect)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("crop_apply_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Apply", tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Crop", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
