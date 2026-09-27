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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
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
import com.example.domain.model.BasicAdjustments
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

enum class AdjustmentParameter(val label: String) {
    BRIGHTNESS("Brightness"),
    CONTRAST("Contrast"),
    SATURATION("Saturation"),
    TEMPERATURE("Temperature"),
    TINT("Tint"),
    HIGHLIGHTS("Highlights"),
    SHADOWS("Shadows"),
    SHARPEN("Sharpen")
}

@Composable
fun BasicAdjustTool(
    clip: BasicClipModel,
    onApplyAdjustments: (BasicAdjustments) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var adjustments by remember(clip) { mutableStateOf(clip.adjustments) }
    var selectedParam by remember { mutableStateOf(AdjustmentParameter.BRIGHTNESS) }

    val activeValue = when (selectedParam) {
        AdjustmentParameter.BRIGHTNESS -> adjustments.brightness
        AdjustmentParameter.CONTRAST -> adjustments.contrast
        AdjustmentParameter.SATURATION -> adjustments.saturation
        AdjustmentParameter.TEMPERATURE -> adjustments.temperature
        AdjustmentParameter.TINT -> adjustments.tint
        AdjustmentParameter.HIGHLIGHTS -> adjustments.highlights
        AdjustmentParameter.SHADOWS -> adjustments.shadows
        AdjustmentParameter.SHARPEN -> adjustments.sharpen
    }

    fun updateValue(value: Float) {
        adjustments = when (selectedParam) {
            AdjustmentParameter.BRIGHTNESS -> adjustments.copy(brightness = value)
            AdjustmentParameter.CONTRAST -> adjustments.copy(contrast = value)
            AdjustmentParameter.SATURATION -> adjustments.copy(saturation = value)
            AdjustmentParameter.TEMPERATURE -> adjustments.copy(temperature = value)
            AdjustmentParameter.TINT -> adjustments.copy(tint = value)
            AdjustmentParameter.HIGHLIGHTS -> adjustments.copy(highlights = value)
            AdjustmentParameter.SHADOWS -> adjustments.copy(shadows = value)
            AdjustmentParameter.SHARPEN -> adjustments.copy(sharpen = value)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_adjust_tool_panel"),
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
                            Icons.Default.Tune,
                            contentDescription = "Adjust Tool",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Manual Color Adjust",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Fine-tune exposure, tone, highlights, and sharpness",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = { adjustments = BasicAdjustments() },
                    modifier = Modifier.testTag("adjust_reset_button")
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Reset",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Parameter Selector Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdjustmentParameter.values().forEach { param ->
                    val isSelected = selectedParam == param
                    val paramVal = when (param) {
                        AdjustmentParameter.BRIGHTNESS -> adjustments.brightness
                        AdjustmentParameter.CONTRAST -> adjustments.contrast
                        AdjustmentParameter.SATURATION -> adjustments.saturation
                        AdjustmentParameter.TEMPERATURE -> adjustments.temperature
                        AdjustmentParameter.TINT -> adjustments.tint
                        AdjustmentParameter.HIGHLIGHTS -> adjustments.highlights
                        AdjustmentParameter.SHADOWS -> adjustments.shadows
                        AdjustmentParameter.SHARPEN -> adjustments.sharpen
                    }
                    val hasModified = paramVal != 0f

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected) ElectricBlue else if (hasModified) RadiantPink.copy(alpha = 0.2f) else CharcoalSurfaceVariant
                            )
                            .border(
                                1.dp,
                                if (isSelected) ElectricBlue else if (hasModified) RadiantPink.copy(alpha = 0.5f) else GlassBorder,
                                RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedParam = param }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("adjust_tab_${param.name}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = param.label,
                                color = if (isSelected) Color.Black else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                            if (hasModified && !isSelected) {
                                Text(
                                    text = "${if (paramVal > 0) "+" else ""}${paramVal.toInt()}",
                                    color = RadiantPink,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Active Slider (-100 to +100)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalSurfaceVariant)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(selectedParam.label, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${if (activeValue > 0) "+" else ""}${activeValue.toInt()}",
                        color = ElectricBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Slider(
                    value = activeValue,
                    onValueChange = { updateValue(it) },
                    valueRange = -100f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricBlue,
                        activeTrackColor = ElectricBlue,
                        inactiveTrackColor = Color.DarkGray
                    ),
                    modifier = Modifier.testTag("adjust_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("-100", color = TextMuted, fontSize = 9.sp)
                    Text("0 (Default)", color = TextMuted, fontSize = 9.sp)
                    Text("+100", color = TextMuted, fontSize = 9.sp)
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
                        .testTag("adjust_cancel_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        onApplyAdjustments(adjustments)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("adjust_apply_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Apply", tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Adjust", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
