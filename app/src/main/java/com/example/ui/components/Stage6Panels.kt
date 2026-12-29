package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ClipTransitionConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import com.example.engine.Stage6PipEngine
import com.example.engine.Stage6TextEngine
import com.example.engine.Stage6TransitionEngine
import com.example.engine.TimelineOverlayClip
import java.util.Locale
import kotlin.math.roundToInt

// =============================================================================
// 1. STAGE 6 TRANSITION STUDIO PANEL
// =============================================================================

@Composable
fun Stage6TransitionStudioPanel(
    segments: List<ProjectCutItem>,
    selectedJunctionIndex: Int,
    onSelectJunctionIndex: (Int) -> Unit,
    draftTransition: ClipTransitionConfig,
    onDraftChange: (ClipTransitionConfig) -> Unit,
    onPreviewTransition: () -> Unit,
    onApplyToJunction: (ClipTransitionConfig) -> Unit,
    onApplyToAllJunctions: (ClipTransitionConfig) -> Unit,
    onRemoveTransition: () -> Unit,
    onResetTransition: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasJunctions = segments.size > 1
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("stage6_transition_panel"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Video Transitions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasJunctions) {
                            "Junction ${selectedJunctionIndex + 1} (${segments.getOrNull(selectedJunctionIndex)?.label ?: "Clip"} → ${segments.getOrNull(selectedJunctionIndex + 1)?.label ?: "Next"})"
                        } else {
                            "Boundary Fade In / Out (Split a clip for inter-clip cuts)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("trans_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("trans_redo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("trans_close_btn")) {
                        Icon(Icons.Default.Check, contentDescription = "Done")
                    }
                }
            }

            if (hasJunctions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in 0 until segments.lastIndex) {
                        val isSel = i == selectedJunctionIndex
                        val existing = segments[i].transitionToNext?.takeIf { it.isActive() }?.type
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectJunctionIndex(i) },
                            label = {
                                Text(
                                    text = if (existing != null) "Cut ${i + 1}: $existing" else "Cut ${i + 1}",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("trans_junction_chip_$i")
                        )
                    }
                }
            }

            Text(
                text = "TRANSITION TYPE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val allowedTypes = if (hasJunctions) {
                    Stage6TransitionEngine.REQUIRED_TRANSITION_TYPES
                } else {
                    listOf(ClipTransitionConfig.TYPE_FADE_IN, ClipTransitionConfig.TYPE_FADE_OUT)
                }
                allowedTypes.forEach { tName ->
                    val isSel = draftTransition.type == tName && draftTransition.enabled
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            onDraftChange(draftTransition.copy(type = tName, enabled = true))
                        },
                        label = { Text(tName, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("trans_type_${tName.replace(" ", "_").lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Duration: ${String.format(Locale.US, "%.2fs", draftTransition.durationMs / 1000f)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (draftTransition.type == ClipTransitionConfig.TYPE_ZOOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("In", "Out").forEach { dir ->
                            FilterChip(
                                selected = draftTransition.direction.equals(dir, true),
                                onClick = { onDraftChange(draftTransition.copy(direction = dir)) },
                                label = { Text("Zoom $dir") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("trans_dir_$dir")
                            )
                        }
                    }
                }
            }

            Slider(
                value = draftTransition.durationMs.toFloat().coerceIn(200f, 2500f),
                onValueChange = { onDraftChange(draftTransition.copy(durationMs = it.roundToInt().toLong())) },
                valueRange = 200f..2500f,
                modifier = Modifier.fillMaxWidth().testTag("trans_duration_slider")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPreviewTransition,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("trans_preview_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Preview")
                }

                OutlinedButton(
                    onClick = onRemoveTransition,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("trans_remove_btn")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }

                OutlinedButton(
                    onClick = onResetTransition,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("trans_reset_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }

                Button(
                    onClick = { onApplyToJunction(draftTransition.copy(enabled = true)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("trans_apply_btn")
                ) {
                    Text("Apply")
                }

                if (hasJunctions && segments.size > 2) {
                    Button(
                        onClick = { onApplyToAllJunctions(draftTransition.copy(enabled = true)) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("trans_apply_all_btn")
                    ) {
                        Text("Apply All")
                    }
                }
            }
        }
    }
}

// =============================================================================
// 2. STAGE 6 MULTI-LAYER TEXT STUDIO PANEL
// =============================================================================

@Composable
fun Stage6TextStudioPanel(
    layers: List<ProjectTextOverlay>,
    selectedLayerId: String,
    currentTimelineMs: Long,
    maxTimelineDurationMs: Long,
    onSelectLayer: (String) -> Unit,
    onAddLayer: () -> Unit,
    onDuplicateLayer: (ProjectTextOverlay) -> Unit,
    onUpdateLayer: (ProjectTextOverlay) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onReorderZ: (id: String, bringForward: Boolean) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLayer = layers.firstOrNull { it.id == selectedLayerId } ?: layers.firstOrNull()
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete Text Layer?") },
            text = { Text("Remove this text layer from the timeline? You can still undo right after.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteId!!
                        pendingDeleteId = null
                        onDeleteLayer(id)
                    },
                    modifier = Modifier.testTag("confirm_delete_text_layer_btn")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }

    val textColorSwatches = listOf("#FFFFFF", "#FFD700", "#00E5FF", "#FF4081", "#76FF03", "#000000")
    val bgColorSwatches = listOf("#00000000", "#99000000", "#E6111111", "#CC0D47A1", "#CC880E4F")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("stage6_text_panel"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Text Layers (${layers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Drag text directly on video preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("text_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("text_redo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_text_button")) {
                        Icon(androidx.compose.material.icons.Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Layer chips + Add row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onAddLayer,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("add_text_layer_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Text")
                    }

                    layers.forEachIndexed { idx, layer ->
                        val isSel = activeLayer?.id == layer.id
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectLayer(layer.id) },
                            label = {
                                Text(
                                    text = "T${idx + 1}: ${layer.text.ifBlank { "Empty" }.take(12)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("text_layer_chip_${idx}")
                        )
                    }
                }

                if (activeLayer == null) {
                    Text(
                        text = "Tap 'Add Text' to place your first independent text layer at playhead.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // Content input directly accessible
                    OutlinedTextField(
                        value = activeLayer.text,
                        onValueChange = { onUpdateLayer(activeLayer.copy(text = it)) },
                        label = { Text("Text Content") },
                        placeholder = { Text("Enter text to overlay...") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("overlay_text_field")
                    )

                    // Font & Alignment immediately below text field
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Stage6TextEngine.AVAILABLE_FONTS.forEach { font ->
                            FilterChip(
                                selected = activeLayer.fontStyle == font,
                                onClick = { onUpdateLayer(activeLayer.copy(fontStyle = font)) },
                                label = { Text(font) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("overlay_font_${font.lowercase()}")
                            )
                        }
                        Stage6TextEngine.ALIGNMENTS.forEach { align ->
                            FilterChip(
                                selected = activeLayer.alignment == align,
                                onClick = { onUpdateLayer(activeLayer.copy(alignment = align)) },
                                label = { Text("Align: $align") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("text_align_$align")
                            )
                        }
                    }

                    // Quick layer actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onDuplicateLayer(activeLayer) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("duplicate_text_layer_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Duplicate")
                        }
                        OutlinedButton(
                            onClick = { pendingDeleteId = activeLayer.id },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("delete_text_layer_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                        IconButton(
                            onClick = { onReorderZ(activeLayer.id, true) },
                            modifier = Modifier.testTag("text_z_up_btn")
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Bring forward")
                        }
                        IconButton(
                            onClick = { onReorderZ(activeLayer.id, false) },
                            modifier = Modifier.testTag("text_z_down_btn")
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Send backward")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Visible", fontSize = 11.sp)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = activeLayer.isEnabled,
                                onCheckedChange = { onUpdateLayer(activeLayer.copy(isEnabled = it)) },
                                modifier = Modifier.testTag("text_enabled_switch")
                            )
                        }
                    }

                    // Timing controls
                    val durSec = (activeLayer.endMs - activeLayer.startMs).coerceAtLeast(300L) / 1000f
                    Text(
                        text = "Timing: ${String.format(Locale.US, "%.1fs", activeLayer.startMs / 1000f)} → ${String.format(Locale.US, "%.1fs", activeLayer.endMs / 1000f)} (${String.format(Locale.US, "%.1fs", durSec)})",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val nextStart = (activeLayer.startMs - 250L).coerceAtLeast(0L)
                                onUpdateLayer(activeLayer.copy(startMs = nextStart))
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("text_start_minus_btn")
                        ) { Text("-0.25s In") }
                        OutlinedButton(
                            onClick = {
                                val nextStart = (activeLayer.startMs + 250L).coerceAtMost(activeLayer.endMs - 300L)
                                onUpdateLayer(activeLayer.copy(startMs = nextStart.coerceAtLeast(0L)))
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("text_start_plus_btn")
                        ) { Text("+0.25s In") }
                        OutlinedButton(
                            onClick = {
                                val nextEnd = (activeLayer.endMs - 250L).coerceAtLeast(activeLayer.startMs + 300L)
                                onUpdateLayer(activeLayer.copy(endMs = nextEnd))
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("text_end_minus_btn")
                        ) { Text("-0.25s Out") }
                        OutlinedButton(
                            onClick = {
                                val nextEnd = (activeLayer.endMs + 250L).coerceAtMost(maxTimelineDurationMs.coerceAtLeast(activeLayer.endMs + 250L))
                                onUpdateLayer(activeLayer.copy(endMs = nextEnd))
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("text_end_plus_btn")
                        ) { Text("+0.25s Out") }
                    }

                    // Colors (Text, Background)
                    Text("TEXT & BACKGROUND COLOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        textColorSwatches.forEachIndexed { idx, hex ->
                            val c = Color(Stage6TextEngine.parseHexColorArgb(hex))
                            val isSel = activeLayer.colorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                    .clickable { onUpdateLayer(activeLayer.copy(colorHex = hex)) }
                                    .testTag("text_color_$idx")
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        bgColorSwatches.forEachIndexed { idx, hex ->
                            val c = Color(Stage6TextEngine.parseHexColorArgb(hex))
                            val isSel = activeLayer.backgroundColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (hex == "#00000000") Color.Transparent else c)
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else Color.Gray, RoundedCornerShape(6.dp))
                                    .clickable { onUpdateLayer(activeLayer.copy(backgroundColorHex = hex)) }
                                    .testTag("text_bg_color_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hex == "#00000000") Text("No", fontSize = 9.sp)
                            }
                        }
                    }

                    // Size, Stroke, Opacity, Rotation, Scale sliders
                    Text("Size (${activeLayer.fontSizeSp.roundToInt()}sp) & Stroke (${String.format(Locale.US, "%.1f", activeLayer.strokeWidth)})", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = activeLayer.fontSizeSp.coerceIn(12f, 54f),
                        onValueChange = { onUpdateLayer(activeLayer.copy(fontSizeSp = it)) },
                        valueRange = 12f..54f,
                        modifier = Modifier.fillMaxWidth().testTag("text_size_slider")
                    )
                    Slider(
                        value = activeLayer.strokeWidth.coerceIn(0f, 8f),
                        onValueChange = { onUpdateLayer(activeLayer.copy(strokeWidth = it)) },
                        valueRange = 0f..8f,
                        modifier = Modifier.fillMaxWidth().testTag("text_stroke_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Drop Shadow", fontSize = 12.sp)
                        Switch(
                            checked = activeLayer.shadowEnabled,
                            onCheckedChange = { onUpdateLayer(activeLayer.copy(shadowEnabled = it)) },
                            modifier = Modifier.testTag("text_shadow_switch")
                        )
                    }

                    Text("Opacity (${(activeLayer.opacity * 100).roundToInt()}%) • Scale (${String.format(Locale.US, "%.2fx", activeLayer.scale)}) • Rot (${activeLayer.rotationDegrees.roundToInt()}°)", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = activeLayer.opacity.coerceIn(0.1f, 1f),
                        onValueChange = { onUpdateLayer(activeLayer.copy(opacity = it)) },
                        valueRange = 0.1f..1f,
                        modifier = Modifier.fillMaxWidth().testTag("text_opacity_slider")
                    )
                    Slider(
                        value = activeLayer.scale.coerceIn(0.4f, 2.5f),
                        onValueChange = { onUpdateLayer(activeLayer.copy(scale = it)) },
                        valueRange = 0.4f..2.5f,
                        modifier = Modifier.fillMaxWidth().testTag("text_scale_slider")
                    )
                    Slider(
                        value = activeLayer.rotationDegrees.coerceIn(-180f, 180f),
                        onValueChange = { onUpdateLayer(activeLayer.copy(rotationDegrees = it)) },
                        valueRange = -180f..180f,
                        modifier = Modifier.fillMaxWidth().testTag("text_rotation_slider")
                    )

                    // Entry / Exit / Text Animations
                    Text("ENTRY & EXIT ANIMATIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Stage6TextEngine.ENTRY_ANIMATIONS.forEach { anim ->
                            FilterChip(
                                selected = activeLayer.entryAnimation == anim,
                                onClick = { onUpdateLayer(activeLayer.copy(entryAnimation = anim)) },
                                label = { Text("In: $anim") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("text_entry_$anim")
                            )
                        }
                        Stage6TextEngine.EXIT_ANIMATIONS.forEach { anim ->
                            FilterChip(
                                selected = activeLayer.exitAnimation == anim,
                                onClick = { onUpdateLayer(activeLayer.copy(exitAnimation = anim)) },
                                label = { Text("Out: $anim") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("text_exit_$anim")
                            )
                        }
                        Stage6TextEngine.TEXT_ANIMATIONS.forEach { anim ->
                            FilterChip(
                                selected = activeLayer.textAnimation == anim,
                                onClick = { onUpdateLayer(activeLayer.copy(textAnimation = anim)) },
                                label = { Text("Loop: $anim") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("text_loop_$anim")
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onClose,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("apply_text_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply")
                }
            }
        }
    }
}

// =============================================================================
// 3. STAGE 6 V2 OVERLAY & REAL VIDEO PiP STUDIO PANEL
// =============================================================================

@Composable
fun Stage6OverlayPipStudioPanel(
    overlays: List<TimelineOverlayClip>,
    selectedOverlayId: String,
    maxTimelineDurationMs: Long,
    onSelectOverlay: (String) -> Unit,
    onAddVideoPipClick: () -> Unit,
    onAddImageOverlayClick: () -> Unit,
    onUpdateOverlay: (TimelineOverlayClip) -> Unit,
    onDeleteOverlay: (String) -> Unit,
    onReorderZ: (id: String, bringForward: Boolean) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeOverlay = overlays.firstOrNull { it.id == selectedOverlayId } ?: overlays.firstOrNull()
    val showDecoderWarning = Stage6PipEngine.exceedsRecommendedVideoPipDecoders(overlays)
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Remove V2 Overlay?") },
            text = { Text("Remove this overlay from track V2? Your original file in storage will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDeleteId!!
                        pendingDeleteId = null
                        onDeleteOverlay(id)
                    },
                    modifier = Modifier.testTag("confirm_delete_pip_btn")
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("stage6_pip_panel"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "V2 Video PiP & Overlays (${overlays.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Drag overlay on preview to move • Decodes real video frames",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("pip_undo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("pip_redo_btn")) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("pip_close_btn")) {
                        Icon(Icons.Default.Check, contentDescription = "Done")
                    }
                }
            }

            if (showDecoderWarning) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("pip_decoder_warning_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                        Text(
                            text = "More than 2 active Video PiPs enabled. Some devices limit simultaneous hardware decoders and fall back to frame-by-frame decoding on export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Add Video PiP & Add Image Overlay + selector chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAddVideoPipClick,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("add_video_pip_btn")
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+ Video PiP")
                }

                OutlinedButton(
                    onClick = onAddImageOverlayClick,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("add_image_overlay_btn")
                ) {
                    Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+ Image Overlay")
                }

                overlays.forEachIndexed { idx, clip ->
                    FilterChip(
                        selected = activeOverlay?.id == clip.id,
                        onClick = { onSelectOverlay(clip.id) },
                        label = {
                            Text(
                                text = "${if (clip.isVideo) "Vid" else "Img"} ${idx + 1}: ${clip.label.take(10)}",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pip_layer_chip_$idx")
                    )
                }
            }

            if (activeOverlay == null) {
                Text(
                    text = "Add a real Video PiP or Image Overlay above to composite onto track V2.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Enable / Z-order / Delete
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Enabled", fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = activeOverlay.isEnabled,
                            onCheckedChange = { onUpdateOverlay(activeOverlay.copy(isEnabled = it)) },
                            modifier = Modifier.testTag("pip_enabled_switch")
                        )
                    }
                    IconButton(
                        onClick = { onReorderZ(activeOverlay.id, true) },
                        modifier = Modifier.testTag("pip_z_up_btn")
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move overlay layer up")
                    }
                    IconButton(
                        onClick = { onReorderZ(activeOverlay.id, false) },
                        modifier = Modifier.testTag("pip_z_down_btn")
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move overlay layer down")
                    }
                    OutlinedButton(
                        onClick = { pendingDeleteId = activeOverlay.id },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("delete_pip_layer_btn")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }

                // Corner Presets
                Text("CORNER PRESETS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Stage6PipEngine.CORNER_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = activeOverlay.cornerPreset == preset,
                            onClick = {
                                val (ax, ay) = Stage6PipEngine.applyCornerPreset(preset)
                                onUpdateOverlay(activeOverlay.copy(cornerPreset = preset, anchorX = ax, anchorY = ay))
                            },
                            label = { Text(preset) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("pip_corner_${preset.replace("-", "_").lowercase()}")
                        )
                    }
                }

                // Crop / Fit mode
                Text("CROP & FIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Stage6PipEngine.CROP_MODES.forEach { crop ->
                        FilterChip(
                            selected = activeOverlay.cropMode == crop,
                            onClick = { onUpdateOverlay(activeOverlay.copy(cropMode = crop)) },
                            label = { Text(crop) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("pip_crop_${crop.replace(":", "_").lowercase()}")
                        )
                    }
                }

                // Scale, Rotation, Opacity
                Text(
                    text = "Scale (${(activeOverlay.scale * 100).roundToInt()}%) • Opacity (${(activeOverlay.opacity * 100).roundToInt()}%) • Rot (${activeOverlay.rotationDegrees.roundToInt()}°)",
                    style = MaterialTheme.typography.labelSmall
                )
                Slider(
                    value = activeOverlay.scale.coerceIn(0.15f, 0.95f),
                    onValueChange = { onUpdateOverlay(activeOverlay.copy(scale = it)) },
                    valueRange = 0.15f..0.95f,
                    modifier = Modifier.fillMaxWidth().testTag("pip_scale_slider")
                )
                Slider(
                    value = activeOverlay.opacity.coerceIn(0.1f, 1f),
                    onValueChange = { onUpdateOverlay(activeOverlay.copy(opacity = it)) },
                    valueRange = 0.1f..1f,
                    modifier = Modifier.fillMaxWidth().testTag("pip_opacity_slider")
                )
                Slider(
                    value = activeOverlay.rotationDegrees.coerceIn(-180f, 180f),
                    onValueChange = { onUpdateOverlay(activeOverlay.copy(rotationDegrees = it)) },
                    valueRange = -180f..180f,
                    modifier = Modifier.fillMaxWidth().testTag("pip_rotation_slider")
                )

                // Timeline Start & Duration controls
                Text(
                    text = "Timeline: ${String.format(Locale.US, "%.1fs", activeOverlay.timelineStartMs / 1000f)} · Dur: ${String.format(Locale.US, "%.1fs", activeOverlay.durationMs / 1000f)}",
                    style = MaterialTheme.typography.labelSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onUpdateOverlay(activeOverlay.copy(timelineStartMs = (activeOverlay.timelineStartMs - 500L).coerceAtLeast(0L))) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pip_start_minus_btn")
                    ) { Text("-0.5s Start") }
                    OutlinedButton(
                        onClick = { onUpdateOverlay(activeOverlay.copy(timelineStartMs = (activeOverlay.timelineStartMs + 500L).coerceAtMost((maxTimelineDurationMs - 250L).coerceAtLeast(0L)))) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pip_start_plus_btn")
                    ) { Text("+0.5s Start") }
                    OutlinedButton(
                        onClick = { onUpdateOverlay(activeOverlay.copy(durationMs = (activeOverlay.durationMs - 500L).coerceAtLeast(250L))) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pip_dur_minus_btn")
                    ) { Text("-0.5s Dur") }
                    OutlinedButton(
                        onClick = { onUpdateOverlay(activeOverlay.copy(durationMs = (activeOverlay.durationMs + 500L).coerceAtMost(maxTimelineDurationMs.coerceAtLeast(activeOverlay.durationMs + 500L)))) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pip_dur_plus_btn")
                    ) { Text("+0.5s Dur") }
                }

                // Video PiP audio volume / mute
                if (activeOverlay.isVideo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PiP Video Audio (${activeOverlay.volumePercent.roundToInt()}%)", fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Mute", fontSize = 11.sp)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = activeOverlay.isMuted,
                                onCheckedChange = { onUpdateOverlay(activeOverlay.copy(isMuted = it)) },
                                modifier = Modifier.testTag("pip_mute_switch")
                            )
                        }
                    }
                    Slider(
                        value = activeOverlay.volumePercent.coerceIn(0f, 150f),
                        onValueChange = { onUpdateOverlay(activeOverlay.copy(volumePercent = it, isMuted = false)) },
                        valueRange = 0f..150f,
                        enabled = !activeOverlay.isMuted,
                        modifier = Modifier.fillMaxWidth().testTag("pip_volume_slider")
                    )
                }
            }
        }
    }
}
