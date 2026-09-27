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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BasicActiveTool
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class BasicToolbarItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tool: BasicActiveTool,
    val badge: String? = null
)

@Composable
fun BasicEditorToolbar(
    activeTool: BasicActiveTool,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTool: (BasicActiveTool) -> Unit,
    onQuickSplit: () -> Unit,
    onQuickDuplicate: () -> Unit,
    onQuickDelete: () -> Unit,
    onQuickToggleMute: () -> Unit,
    onQuickFlip: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tools = listOf(
        BasicToolbarItem("trim", "Trim", Icons.Default.ContentCut, BasicActiveTool.TRIM),
        BasicToolbarItem("split", "Split", Icons.Default.CallSplit, BasicActiveTool.SPLIT),
        BasicToolbarItem("crop", "Crop", Icons.Default.Crop, BasicActiveTool.CROP),
        BasicToolbarItem("rotate", "Rotate", Icons.Default.RotateRight, BasicActiveTool.ROTATE),
        BasicToolbarItem("flip", "Flip", Icons.Default.SwapHoriz, BasicActiveTool.ROTATE),
        BasicToolbarItem("speed", "Speed", Icons.Default.Speed, BasicActiveTool.SPEED),
        BasicToolbarItem("volume", "Volume", Icons.Default.VolumeUp, BasicActiveTool.AUDIO),
        BasicToolbarItem("mute", "Mute", Icons.Default.VolumeMute, BasicActiveTool.AUDIO),
        BasicToolbarItem("fade", "Fade", Icons.Default.VolumeUp, BasicActiveTool.AUDIO),
        BasicToolbarItem("filter", "Filter", Icons.Default.Palette, BasicActiveTool.FILTER),
        BasicToolbarItem("adjust", "Adjust", Icons.Default.Tune, BasicActiveTool.ADJUST),
        BasicToolbarItem("effects", "FX Pro (50)", Icons.Default.AutoAwesome, BasicActiveTool.EFFECTS, "50"),
        BasicToolbarItem("text", "Text", Icons.Default.TextFields, BasicActiveTool.TEXT),
        BasicToolbarItem("sticker", "Sticker", Icons.Default.EmojiEmotions, BasicActiveTool.STICKER),
        BasicToolbarItem("transition", "Transition", Icons.Default.Difference, BasicActiveTool.TRANSITION),
        BasicToolbarItem("duplicate", "Duplicate", Icons.Default.ContentCopy, BasicActiveTool.NONE),
        BasicToolbarItem("delete", "Delete", Icons.Default.Delete, BasicActiveTool.NONE),
        BasicToolbarItem("inspector", "Details", Icons.Default.Info, BasicActiveTool.INSPECTOR)
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_editor_toolbar"),
        color = CharcoalSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            // Horizontally Scrollable Tool Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Undo / Redo Quick Triggers
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CharcoalSurfaceVariant)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        modifier = Modifier.size(36.dp).testTag("toolbar_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) ElectricBlue else TextMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(18.dp).background(GlassBorder))
                    IconButton(
                        onClick = onRedo,
                        enabled = canRedo,
                        modifier = Modifier.size(36.dp).testTag("toolbar_redo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) RadiantPink else TextMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Individual Tools
                tools.forEach { item ->
                    val isSelected = activeTool == item.tool && item.tool != BasicActiveTool.NONE

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) ElectricBlue.copy(alpha = 0.15f) else CharcoalSurfaceVariant
                            )
                            .border(
                                1.dp,
                                if (isSelected) ElectricBlue else GlassBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                when (item.id) {
                                    "duplicate" -> onQuickDuplicate()
                                    "delete" -> onQuickDelete()
                                    "split" -> onSelectTool(BasicActiveTool.SPLIT)
                                    "mute" -> onQuickToggleMute()
                                    "flip" -> onQuickFlip()
                                    else -> onSelectTool(item.tool)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("basic_tool_${item.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                tint = if (isSelected) ElectricBlue else if (item.id == "delete") RadiantPink else TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.label,
                            color = if (isSelected) ElectricBlue else if (item.id == "delete") RadiantPink else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
