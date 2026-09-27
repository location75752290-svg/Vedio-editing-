package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TextToVideoProject
import com.example.ui.theme.*

/**
 * MultiScenePlannerDialog:
 * Displays a multi-scene generation plan prior to executing generation:
 * - TOTAL SCENES & TOTAL DURATION
 * - VIDEO PROVIDER, IMAGE PROVIDER, VOICE PROVIDER, MUSIC
 * - ESTIMATED OPERATIONS
 * - Smart Generation Order (Characters -> Locations -> Key scenes -> Main scenes -> B-roll)
 * - Scene checklist with status: ✓ Ready, → In-Progress, ○ Pending, ✕ Failed
 * Actions: Generate All, Generate Selected, Generate Failed Only.
 */
@Composable
fun MultiScenePlannerDialog(
    project: TextToVideoProject,
    onDismiss: () -> Unit,
    onGenerateAll: () -> Unit,
    onGenerateSelected: (List<String>) -> Unit,
    onGenerateFailedOnly: () -> Unit
) {
    val totalScenes = project.scenes.size
    val totalDuration = project.scenes.sumOf { it.durationSeconds.toDouble() }.toFloat()
    val readyCount = project.scenes.count { it.isVisualReady }
    val failedCount = project.scenes.count { it.generationError != null }
    val pendingCount = totalScenes - readyCount

    var selectedSceneIds by remember {
        mutableStateOf(project.scenes.map { it.id }.toSet())
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .padding(6.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Multi-Scene Generation Planner",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            "Smart Order: Characters → Locations → Key Scenes → B-Roll",
                            color = NeonCyan,
                            fontSize = 10.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Stats Dashboard Grid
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
                            PlanStatChip("TOTAL SCENES", "$totalScenes Scenes", NeonCyan)
                            PlanStatChip("TOTAL DURATION", "${String.format("%.1f", totalDuration)}s", AmberGold)
                            PlanStatChip("OPERATIONS", "${totalScenes * 3} Stages", CyberPurple)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(8.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            ProviderRow("VIDEO PROVIDER", "Google Veo 2 / Imagen 3 (${project.resolution})")
                            ProviderRow("IMAGE PROVIDER", "Google Imagen 3 (4K Keyframes)")
                            ProviderRow("VOICE PROVIDER", project.voiceProfile.name)
                            ProviderRow("MUSIC SOUNDTRACK", "${project.musicConfig.mood} (${project.musicConfig.genre})")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scene Selection Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Storyboard Queue ($totalScenes)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Select All",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            modifier = Modifier.clickable {
                                selectedSceneIds = project.scenes.map { it.id }.toSet()
                            }
                        )
                        Text(
                            "Deselect Ready",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            modifier = Modifier.clickable {
                                selectedSceneIds = project.scenes.filter { !it.isVisualReady }.map { it.id }.toSet()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Scene List
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(project.scenes) { index, scene ->
                        val isSelected = selectedSceneIds.contains(scene.id)
                        val status = when {
                            scene.isVisualReady -> SceneStatus.READY
                            scene.generationError != null -> SceneStatus.FAILED
                            scene.activeJobId != null -> SceneStatus.IN_PROGRESS
                            else -> SceneStatus.PENDING
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) ObsidianCardAlt else ObsidianCard
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) NeonCyan.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.05f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSceneIds = if (isSelected) {
                                        selectedSceneIds - scene.id
                                    } else {
                                        selectedSceneIds + scene.id
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedSceneIds = if (checked) selectedSceneIds + scene.id else selectedSceneIds - scene.id
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = NeonCyan,
                                        checkmarkColor = Color.Black
                                    ),
                                    modifier = Modifier.size(24.dp)
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Scene ${String.format("%02d", scene.sceneNumber)}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "${scene.durationSeconds}s • ${scene.cameraShotType} • ${scene.cameraLens}",
                                            color = Color.White.copy(alpha = 0.6f),
                                            fontSize = 10.sp
                                        )
                                    }
                                    Text(
                                        scene.visualDescription.take(55) + if (scene.visualDescription.length > 55) "..." else "",
                                        color = Color.White.copy(alpha = 0.75f),
                                        fontSize = 10.sp
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Status Indicator
                                SceneStatusBadge(status)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Actions
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Generate Selected
                        OutlinedButton(
                            onClick = {
                                onGenerateSelected(selectedSceneIds.toList())
                                onDismiss()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Generate Selected (${selectedSceneIds.size})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Generate Failed Only
                        if (failedCount > 0) {
                            OutlinedButton(
                                onClick = {
                                    onGenerateFailedOnly()
                                    onDismiss()
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Retry Failed ($failedCount)", fontSize = 11.sp)
                            }
                        }
                    }

                    // Generate All
                    Button(
                        onClick = {
                            onGenerateAll()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Generate All ($pendingCount pending / $totalScenes total)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

enum class SceneStatus {
    READY,
    IN_PROGRESS,
    PENDING,
    FAILED
}

@Composable
private fun SceneStatusBadge(status: SceneStatus) {
    val (color, icon, label) = when (status) {
        SceneStatus.READY -> Triple(Color(0xFF00E676), "✓", "Ready")
        SceneStatus.IN_PROGRESS -> Triple(NeonCyan, "→", "Working")
        SceneStatus.PENDING -> Triple(Color.White.copy(alpha = 0.4f), "○", "Pending")
        SceneStatus.FAILED -> Triple(Color(0xFFFF5252), "✕", "Failed")
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(icon, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(3.dp))
        Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PlanStatChip(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp)
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun ProviderRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp)
        Text(value, color = Color.White.copy(alpha = 0.9f), fontSize = 9.sp, fontWeight = FontWeight.Medium)
    }
}
