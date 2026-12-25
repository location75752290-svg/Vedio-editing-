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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BasicClipModel
import com.example.domain.model.ProEffectCategory
import com.example.domain.model.ProEffectInstance
import com.example.domain.model.ProEffectType
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BasicEffectsTool(
    clip: BasicClipModel,
    onApplyEffects: (List<ProEffectInstance>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeEffects by remember(clip.effects) { mutableStateOf(clip.effects) }
    var selectedCategoryId by remember { mutableStateOf<ProEffectCategory?>(null) }
    var selectedEffectId by remember {
        mutableStateOf<String?>(activeEffects.firstOrNull()?.id)
    }

    val selectedInstance = activeEffects.find { it.id == selectedEffectId }

    val filteredEffects = remember(selectedCategoryId) {
        if (selectedCategoryId == null) {
            ProEffectType.entries
        } else {
            ProEffectType.entries.filter { it.category == selectedCategoryId }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_effects_tool"),
        color = CharcoalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextMuted)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pro Filters & Effects",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Text(
                            text = "50 Real GPU Shaders & Motion Effects (${activeEffects.size} Active)",
                            color = ElectricBlue,
                            fontSize = 10.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (activeEffects.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                activeEffects = emptyList()
                                selectedEffectId = null
                            },
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Clear", color = RadiantPink, fontSize = 10.sp)
                        }
                    }

                    Button(
                        onClick = { onApplyEffects(activeEffects) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Active Effect Controls Panel (if an effect is selected)
            if (selectedInstance != null) {
                ActiveEffectControlPanel(
                    instance = selectedInstance,
                    onUpdateInstance = { updated ->
                        activeEffects = activeEffects.map { if (it.id == updated.id) updated else it }
                    },
                    onRemove = {
                        activeEffects = activeEffects.filter { it.id != selectedInstance.id }
                        selectedEffectId = activeEffects.firstOrNull()?.id
                    },
                    onMoveUp = {
                        val index = activeEffects.indexOfFirst { it.id == selectedInstance.id }
                        if (index > 0) {
                            val list = activeEffects.toMutableList()
                            val item = list.removeAt(index)
                            list.add(index - 1, item)
                            activeEffects = list
                        }
                    },
                    onMoveDown = {
                        val index = activeEffects.indexOfFirst { it.id == selectedInstance.id }
                        if (index in 0 until activeEffects.lastIndex) {
                            val list = activeEffects.toMutableList()
                            val item = list.removeAt(index)
                            list.add(index + 1, item)
                            activeEffects = list
                        }
                    },
                    onDuplicate = {
                        val duplicate = selectedInstance.copy(id = java.util.UUID.randomUUID().toString().take(8))
                        activeEffects = activeEffects + duplicate
                        selectedEffectId = duplicate.id
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Category Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryChip(
                    label = "All (50)",
                    isSelected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null }
                )
                ProEffectCategory.entries.forEach { cat ->
                    val count = ProEffectType.entries.count { it.category == cat }
                    CategoryChip(
                        label = "${cat.label} ($count)",
                        isSelected = selectedCategoryId == cat,
                        onClick = { selectedCategoryId = cat }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Horizontally Scrollable 50 Effects Picker
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(filteredEffects, key = { it.id }) { type ->
                    val isApplied = activeEffects.any { it.type == type }
                    val activeInst = activeEffects.find { it.type == type }
                    val isSelectedForEdit = activeInst != null && activeInst.id == selectedEffectId

                    EffectCard(
                        type = type,
                        isApplied = isApplied,
                        isSelected = isSelectedForEdit,
                        onClick = {
                            if (isApplied) {
                                // Select it for editing or toggle off
                                if (isSelectedForEdit) {
                                    activeEffects = activeEffects.filter { it.type != type }
                                    selectedEffectId = activeEffects.firstOrNull()?.id
                                } else {
                                    selectedEffectId = activeInst?.id
                                }
                            } else {
                                val newInst = ProEffectInstance(type = type)
                                activeEffects = activeEffects + newInst
                                selectedEffectId = newInst.id
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) ElectricBlue else CharcoalSurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.Black else TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun ActiveEffectControlPanel(
    instance: ProEffectInstance,
    onUpdateInstance: (ProEffectInstance) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianCard, RoundedCornerShape(8.dp))
            .border(1.dp, GlassBorder, RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Title & Action Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onUpdateInstance(instance.copy(isEnabled = !instance.isEnabled)) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            if (instance.isEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle",
                            tint = if (instance.isEnabled) EmeraldGreen else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = instance.type.displayName,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${(instance.intensity * 100).toInt()}%",
                        color = ElectricBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = ElectricBlue, modifier = Modifier.size(14.dp))
                    }
                    IconButton(
                        onClick = {
                            onUpdateInstance(
                                instance.copy(
                                    intensity = instance.type.defaultIntensity,
                                    speed = 1.0f,
                                    amount = 1.0f,
                                    radius = 1.0f,
                                    scale = 1.0f,
                                    opacity = 1.0f,
                                    blendMode = "Normal"
                                )
                            )
                        },
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(22.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = RadiantPink, modifier = Modifier.size(14.dp))
                    }
                }
            }

            // Sliders Row 1: Intensity & Opacity
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Intensity", color = TextSecondary, fontSize = 9.sp, modifier = Modifier.width(44.dp))
                Slider(
                    value = instance.intensity,
                    onValueChange = { onUpdateInstance(instance.copy(intensity = it)) },
                    valueRange = 0.0f..1.0f,
                    modifier = Modifier.weight(1f).height(28.dp),
                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                )

                Text("Opacity", color = TextSecondary, fontSize = 9.sp, modifier = Modifier.width(36.dp))
                Slider(
                    value = instance.opacity,
                    onValueChange = { onUpdateInstance(instance.copy(opacity = it)) },
                    valueRange = 0.0f..1.0f,
                    modifier = Modifier.weight(1f).height(28.dp),
                    colors = SliderDefaults.colors(thumbColor = CyanGlow, activeTrackColor = CyanGlow)
                )
            }

            // Sliders Row 2: Speed / Scale / Blend Modes
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (instance.type.category == ProEffectCategory.MOTION || instance.type.category == ProEffectCategory.CREATIVE) {
                    Text("Speed", color = TextSecondary, fontSize = 9.sp, modifier = Modifier.width(34.dp))
                    Slider(
                        value = instance.speed,
                        onValueChange = { onUpdateInstance(instance.copy(speed = it)) },
                        valueRange = 0.2f..2.5f,
                        modifier = Modifier.weight(1f).height(28.dp),
                        colors = SliderDefaults.colors(thumbColor = RadiantPink, activeTrackColor = RadiantPink)
                    )
                }

                // Blend Modes Quick Selector
                val blendModes = listOf("Normal", "Screen", "Multiply", "Overlay")
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    blendModes.forEach { mode ->
                        val isSelected = instance.blendMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) NeonIndigo else CharcoalSurfaceVariant)
                                .clickable { onUpdateInstance(instance.copy(blendMode = mode)) }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(mode, color = if (isSelected) Color.White else TextMuted, fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectCard(
    type: ProEffectType,
    isApplied: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val categoryColor = when (type.category) {
        ProEffectCategory.CINEMATIC -> ElectricBlue
        ProEffectCategory.LIGHT -> Color(0xFFFFB300)
        ProEffectCategory.CREATIVE -> RadiantPink
        ProEffectCategory.MOTION -> CyanGlow
        ProEffectCategory.ARTISTIC -> NeonIndigo
    }

    Card(
        modifier = Modifier
            .width(104.dp)
            .height(104.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (isSelected) 2.dp else if (isApplied) 1.5.dp else 1.dp,
                color = if (isSelected) ElectricBlue else if (isApplied) categoryColor else GlassBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isApplied) categoryColor.copy(alpha = 0.18f) else CharcoalSurfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(categoryColor)
                )

                if (isApplied) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Applied",
                        tint = EmeraldGreen,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Text(
                        text = type.category.label.take(3).uppercase(),
                        color = TextMuted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Middle Icon / Graphic
            val iconVector = when (type.category) {
                ProEffectCategory.CINEMATIC -> Icons.Default.Movie
                ProEffectCategory.LIGHT -> Icons.Default.WbSunny
                ProEffectCategory.CREATIVE -> Icons.Default.Flare
                ProEffectCategory.MOTION -> Icons.Default.Videocam
                ProEffectCategory.ARTISTIC -> Icons.Default.Palette
            }
            Icon(
                iconVector,
                contentDescription = null,
                tint = if (isApplied) categoryColor else TextSecondary,
                modifier = Modifier.size(24.dp)
            )

            // Bottom Label & Number
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = type.displayName,
                    color = if (isApplied) Color.White else TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = type.id.uppercase(),
                    color = TextMuted,
                    fontSize = 8.sp
                )
            }
        }
    }
}
