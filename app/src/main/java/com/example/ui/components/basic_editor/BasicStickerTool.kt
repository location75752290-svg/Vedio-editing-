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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import com.example.domain.model.BasicStickerCategory
import com.example.domain.model.BasicStickerLayer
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
fun BasicStickerTool(
    existingSticker: BasicStickerLayer?,
    currentPlayheadMs: Long,
    totalTimelineDurationMs: Long,
    onSaveStickerLayer: (BasicStickerLayer) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(existingSticker?.category ?: BasicStickerCategory.EMOJI) }
    var selectedContent by remember { mutableStateOf(existingSticker?.content ?: "🔥") }
    var scale by remember { mutableFloatStateOf(existingSticker?.scale ?: 1.0f) }
    var rotation by remember { mutableFloatStateOf(existingSticker?.rotation ?: 0f) }
    var opacity by remember { mutableFloatStateOf(existingSticker?.opacity ?: 1.0f) }

    val startMs = existingSticker?.startTimeMs ?: currentPlayheadMs
    val endMs = existingSticker?.endTimeMs ?: (currentPlayheadMs + 3000L).coerceAtMost(totalTimelineDurationMs.coerceAtLeast(5000L))

    val emojiList = listOf("🔥", "⚡", "✨", "🎬", "🚀", "❤️", "👑", "🎯", "💯", "👏", "🍿", "🌟", "🎉", "💎", "💥")
    val shapeList = listOf("● Circle", "■ Square", "▲ Triangle", "★ Star", "◆ Diamond", "♥ Heart", "✦ Sparkle")
    val arrowList = listOf("➔ Right", "➔ Left", "⬆ Up", "⬇ Down", "➜ Curved", "➤ Pointer", "⇛ Double")
    val iconList = listOf("🔔 Subscribe", "👍 Like", "💬 Comment", "↗ Share", "📍 Location", "🎵 Music", "🔒 Lock")

    val activeItems = when (selectedCategory) {
        BasicStickerCategory.EMOJI -> emojiList
        BasicStickerCategory.SHAPES -> shapeList
        BasicStickerCategory.ARROWS -> arrowList
        BasicStickerCategory.ICONS -> iconList
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_sticker_tool_panel"),
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                        .background(Brush.linearGradient(listOf(NeonIndigo, ElectricBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.EmojiEmotions,
                        contentDescription = "Sticker Tool",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = if (existingSticker != null) "Edit Sticker" else "Add Sticker / Shape",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Selected: $selectedContent (${formatTimeMs(startMs)} → ${formatTimeMs(endMs)})",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Category Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicStickerCategory.values().forEach { cat ->
                    val isSelected = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) ElectricBlue else CharcoalSurfaceVariant)
                            .border(1.dp, if (isSelected) ElectricBlue else GlassBorder, RoundedCornerShape(20.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (isSelected) Color.Black else TextPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Sticker Items Grid/Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeItems.forEach { item ->
                    val isSelected = selectedContent == item
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) RadiantPink.copy(alpha = 0.2f) else CharcoalSurfaceVariant)
                            .border(
                                1.5.dp,
                                if (isSelected) RadiantPink else GlassBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedContent = item }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.take(4),
                            fontSize = if (selectedCategory == BasicStickerCategory.EMOJI) 24.sp else 12.sp,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Scale & Opacity Controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Scale
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Scale", color = TextSecondary, fontSize = 11.sp)
                        Text("${(scale * 100).toInt()}%", color = ElectricBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = scale,
                        onValueChange = { scale = it },
                        valueRange = 0.5f..2.5f,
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
                        .testTag("sticker_cancel_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        val layer = existingSticker?.copy(
                            category = selectedCategory,
                            content = selectedContent,
                            scale = scale,
                            rotation = rotation,
                            opacity = opacity
                        ) ?: BasicStickerLayer(
                            id = UUID.randomUUID().toString().take(8),
                            category = selectedCategory,
                            content = selectedContent,
                            startTimeMs = startMs,
                            endTimeMs = endMs,
                            scale = scale,
                            rotation = rotation,
                            opacity = opacity
                        )
                        onSaveStickerLayer(layer)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("sticker_save_button"),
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
