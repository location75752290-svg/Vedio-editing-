package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TextToVideoScene
import com.example.engine.AISoundDesignEngine
import com.example.engine.AISoundDesignEngine.SfxRecommendation
import com.example.ui.theme.*

/**
 * SoundDesignDialog:
 * Layered Hollywood Foley & Sound FX recommendation interface:
 * (Whoosh, Impact, Footsteps, Environment, Rain, Wind, City, Keyboard, Door, Vehicle, Crowd, Nature).
 * MANDATE: Adds suggested SFX to SFX track only upon explicit user approval.
 */
@Composable
fun SoundDesignDialog(
    scenes: List<TextToVideoScene>,
    onDismiss: () -> Unit,
    onAddSfxToTrack: (List<SfxRecommendation>) -> Unit
) {
    val soundscapes = remember(scenes) {
        AISoundDesignEngine.generateProjectSoundscape(scenes)
    }

    var selectedSfxIds by remember {
        mutableStateOf(
            soundscapes.flatMap { it.sfxList }.map { it.id }.toSet()
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .padding(6.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("AI Sound Design Studio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Atmospheric Beds, Foley & Impact FX", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    "Review recommended Foley and environmental beds. Selected sounds will be placed on the SFX track.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(soundscapes) { scape ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Scene ${scape.sceneIndex + 1}: ${scape.sceneTitle}", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("Bed: ${scape.primaryBedAmbience}", color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    scape.sfxList.forEach { sfx ->
                                        val isChecked = selectedSfxIds.contains(sfx.id)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (isChecked) ObsidianCardAlt else Color.Transparent, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    selectedSfxIds = if (checked) selectedSfxIds + sfx.id else selectedSfxIds - sfx.id
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = NeonCyan,
                                                    checkmarkColor = Color.Black
                                                ),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(sfx.sfxName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("${sfx.durationSeconds}s @ ${sfx.cueTimestampSeconds}s", color = AmberGold, fontSize = 9.sp)
                                                }
                                                Text(sfx.description, color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
                                            }
                                            Text("${sfx.volumePercent}%", color = Color(0xFF00E676), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            val approvedList = soundscapes.flatMap { it.sfxList }.filter { selectedSfxIds.contains(it.id) }
                            onAddSfxToTrack(approvedList)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add to SFX Track (${selectedSfxIds.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
