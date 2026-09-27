package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.TextToVideoScene

private val ObsidianCard = Color(0xFF14141C)
private val ObsidianCardAlt = Color(0xFF1B1B26)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)
private val EmeraldGreen = Color(0xFF00E676)
private val ElectricBlue = Color(0xFF2979FF)
private val RoseRed = Color(0xFFFF1744)

/**
 * SceneDetailEditDialog:
 * Comprehensive editor for scene prompts, visual specs, camera direction,
 * lighting, environment keywords, and narration script.
 */
@Composable
fun SceneDetailEditDialog(
    scene: TextToVideoScene,
    onDismiss: () -> Unit,
    onSave: (TextToVideoScene) -> Unit,
    onRegenerateVisual: (TextToVideoScene) -> Unit,
    onRegenerateVoice: (TextToVideoScene) -> Unit,
    onGenerateAlternative: (TextToVideoScene) -> Unit = {},
    onSkipScene: (TextToVideoScene) -> Unit = {}
) {
    var title by remember { mutableStateOf(scene.title) }
    var visualDescription by remember { mutableStateOf(scene.visualDescription) }
    var narrationText by remember { mutableStateOf(scene.narrationText) }
    var cameraDirection by remember { mutableStateOf(scene.cameraDirection) }
    var durationSeconds by remember { mutableFloatStateOf(scene.durationSeconds) }
    var lighting by remember { mutableStateOf(scene.lighting) }
    var environment by remember { mutableStateOf(scene.environment) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp)),
            color = ObsidianCard,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(NeonCyan),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${scene.sceneNumber}", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Edit Scene ${scene.sceneNumber}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            // Media Source Type Badge
                            val badgeColor = when (scene.mediaSourceType) {
                                com.example.domain.model.MediaSourceType.REAL_AI_VIDEO -> CyberPurple
                                com.example.domain.model.MediaSourceType.DEMO_SAMPLE -> AmberGold
                                else -> ElectricBlue
                            }
                            Text(
                                text = scene.mediaSourceType.label,
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.6f))
                    }
                }

                // Provider info line
                if (scene.providerInfo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Engine: ${scene.providerInfo}",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Title Field
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Scene Title", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Visual Description Field
                OutlinedTextField(
                    value = visualDescription,
                    onValueChange = { visualDescription = it },
                    label = { Text("Visual Prompt & Composition", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Voice Narration Field
                OutlinedTextField(
                    value = narrationText,
                    onValueChange = { narrationText = it },
                    label = { Text("Voiceover Script / Narration", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Camera Direction
                Text("Camera Direction", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CameraDirectionType.values()) { dir ->
                        val isSelected = cameraDirection == dir
                        FilterChip(
                            selected = isSelected,
                            onClick = { cameraDirection = dir },
                            label = { Text(dir.displayName, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberPurple,
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianCardAlt,
                                labelColor = Color.White.copy(alpha = 0.7f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Granular Regeneration Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val currentUpdated = scene.copy(
                        title = title,
                        visualDescription = visualDescription,
                        narrationText = narrationText,
                        cameraDirection = cameraDirection,
                        durationSeconds = durationSeconds,
                        lighting = lighting,
                        environment = environment
                    )

                    OutlinedButton(
                        onClick = { onRegenerateVisual(currentUpdated) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Regen Visual", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = { onRegenerateVoice(currentUpdated) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricBlue),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Regen Voice", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Alternative & Skip Options (Requirement 10)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val currentUpdated = scene.copy(
                        title = title,
                        visualDescription = visualDescription,
                        narrationText = narrationText,
                        cameraDirection = cameraDirection,
                        durationSeconds = durationSeconds,
                        lighting = lighting,
                        environment = environment
                    )

                    OutlinedButton(
                        onClick = { onGenerateAlternative(currentUpdated) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberPurple),
                        border = BorderStroke(1.dp, CyberPurple.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Alt Angle", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = { onSkipScene(currentUpdated) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.7f)),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text("Skip Scene", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Save Action
                Button(
                    onClick = {
                        onSave(
                            scene.copy(
                                title = title,
                                visualDescription = visualDescription,
                                narrationText = narrationText,
                                cameraDirection = cameraDirection,
                                durationSeconds = durationSeconds,
                                lighting = lighting,
                                environment = environment
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Scene Details", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
