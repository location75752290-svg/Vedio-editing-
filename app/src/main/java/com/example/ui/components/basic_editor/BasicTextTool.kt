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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BasicTextAlignment
import com.example.domain.model.BasicTextLayer
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.UUID

@Composable
fun BasicTextTool(
    existingLayer: BasicTextLayer?,
    currentPlayheadMs: Long,
    totalTimelineDurationMs: Long,
    onSaveTextLayer: (BasicTextLayer) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var textContent by remember { mutableStateOf(existingLayer?.text ?: "Your Title Here") }
    var fontFamily by remember { mutableStateOf(existingLayer?.fontFamily ?: "Bold") }
    var fontSizeSp by remember { mutableFloatStateOf(existingLayer?.fontSizeSp ?: 24f) }
    var alignment by remember { mutableStateOf(existingLayer?.alignment ?: BasicTextAlignment.CENTER) }
    var textColorHex by remember { mutableStateOf(existingLayer?.textColorHex ?: "#FFFFFF") }
    var hasBackground by remember { mutableStateOf(existingLayer?.hasBackground ?: false) }
    var bgColorHex by remember { mutableStateOf(existingLayer?.bgColorHex ?: "#CC000000") }
    var opacity by remember { mutableFloatStateOf(existingLayer?.opacity ?: 1.0f) }

    val startMs = existingLayer?.startTimeMs ?: currentPlayheadMs
    val endMs = existingLayer?.endTimeMs ?: (currentPlayheadMs + 4000L).coerceAtMost(totalTimelineDurationMs.coerceAtLeast(5000L))

    val colorPalette = listOf(
        "#FFFFFF", "#000000", "#FFD700", "#FF1493", "#00E5FF",
        "#76FF03", "#FF6D00", "#9C27B0", "#E91E63", "#00E676"
    )

    val fontFamilies = listOf("Bold", "SansSerif", "Serif", "Monospace", "Cursive")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_text_tool_panel"),
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(listOf(ElectricBlue, RadiantPink))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.TextFields,
                        contentDescription = "Text Overlay",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = if (existingLayer != null) "Edit Text Overlay" else "Add Text Overlay",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Duration: ${formatTimeMs(startMs)} → ${formatTimeMs(endMs)}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Input TextField
            OutlinedTextField(
                value = textContent,
                onValueChange = { textContent = it },
                label = { Text("Text content") },
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = CharcoalSurfaceVariant,
                    unfocusedContainerColor = CharcoalSurfaceVariant
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_input_field")
            )

            // Color Palette
            Text("Text Color", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                colorPalette.forEach { hex ->
                    val color = parseHexColor(hex)
                    val isSelected = textColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                if (isSelected) 2.5.dp else 1.dp,
                                if (isSelected) ElectricBlue else Color.Gray,
                                CircleShape
                            )
                            .clickable { textColorHex = hex }
                            .testTag("text_color_$hex")
                    )
                }
            }

            // Font Families & Alignment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Font Family
                Column(modifier = Modifier.weight(1f)) {
                    Text("Font Style", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fontFamilies.forEach { font ->
                            val isSelected = fontFamily == font
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) ElectricBlue else CharcoalSurfaceVariant)
                                    .clickable { fontFamily = font }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = font,
                                    color = if (isSelected) Color.Black else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Alignment
                Column {
                    Text("Alignment", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { alignment = BasicTextAlignment.LEFT },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (alignment == BasicTextAlignment.LEFT) ElectricBlue else CharcoalSurfaceVariant)
                        ) {
                            Icon(Icons.Default.FormatAlignLeft, contentDescription = "Align Left", tint = if (alignment == BasicTextAlignment.LEFT) Color.Black else TextPrimary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { alignment = BasicTextAlignment.CENTER },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (alignment == BasicTextAlignment.CENTER) ElectricBlue else CharcoalSurfaceVariant)
                        ) {
                            Icon(Icons.Default.FormatAlignCenter, contentDescription = "Align Center", tint = if (alignment == BasicTextAlignment.CENTER) Color.Black else TextPrimary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { alignment = BasicTextAlignment.RIGHT },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (alignment == BasicTextAlignment.RIGHT) ElectricBlue else CharcoalSurfaceVariant)
                        ) {
                            Icon(Icons.Default.FormatAlignRight, contentDescription = "Align Right", tint = if (alignment == BasicTextAlignment.RIGHT) Color.Black else TextPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Size & Opacity Sliders
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Size
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Font Size", color = TextSecondary, fontSize = 11.sp)
                        Text("${fontSizeSp.toInt()}sp", color = ElectricBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = fontSizeSp,
                        onValueChange = { fontSizeSp = it },
                        valueRange = 14f..64f,
                        colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                    )
                }

                // Opacity
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Opacity", color = TextSecondary, fontSize = 11.sp)
                        Text("${(opacity * 100).toInt()}%", color = RadiantPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = RadiantPink, activeTrackColor = RadiantPink)
                    )
                }
            }

            // Background Pill Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CharcoalSurfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Background Box", color = TextPrimary, fontSize = 12.sp)
                Switch(
                    checked = hasBackground,
                    onCheckedChange = { hasBackground = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = ElectricBlue, checkedTrackColor = ElectricBlue.copy(alpha = 0.5f))
                )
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
                        .testTag("text_cancel_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        val layer = existingLayer?.copy(
                            text = textContent,
                            fontFamily = fontFamily,
                            fontSizeSp = fontSizeSp,
                            alignment = alignment,
                            textColorHex = textColorHex,
                            hasBackground = hasBackground,
                            bgColorHex = if (hasBackground) bgColorHex else "#00000000",
                            opacity = opacity
                        ) ?: BasicTextLayer(
                            id = UUID.randomUUID().toString().take(8),
                            text = textContent,
                            startTimeMs = startMs,
                            endTimeMs = endMs,
                            fontFamily = fontFamily,
                            fontSizeSp = fontSizeSp,
                            alignment = alignment,
                            textColorHex = textColorHex,
                            hasBackground = hasBackground,
                            bgColorHex = if (hasBackground) bgColorHex else "#00000000",
                            opacity = opacity
                        )
                        onSaveTextLayer(layer)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("text_save_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Save", tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add to Timeline", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

fun parseHexColor(hex: String): Color {
    return try {
        val clean = hex.removePrefix("#")
        when (clean.length) {
            6 -> Color(android.graphics.Color.parseColor("#$clean"))
            8 -> Color(android.graphics.Color.parseColor("#$clean"))
            else -> Color.White
        }
    } catch (e: Exception) {
        Color.White
    }
}
