package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.ui.theme.*

/**
 * SmartSceneRegenerationDialog:
 * Comprehensive regeneration menu for a single scene providing:
 * - REGENERATE SAME: Re-render with same prompt and settings
 * - REGENERATE WITH ALTERNATIVE: Render alternative camera motion / angle (Pan, Orbit, Low-Angle Push, etc.)
 * - EDIT PROMPT: Tweak scene visual description and narration
 * - CHANGE CAMERA: Pick lens, rig and shot framing
 * - CHANGE STYLE: Adjust visual aesthetic
 * Strict guarantee: Only modifies the selected scene, and retains previous valid media until new output is verified.
 */
@Composable
fun SmartSceneRegenerationDialog(
    scene: TextToVideoScene,
    onDismiss: () -> Unit,
    onRegenerateSame: () -> Unit,
    onRegenerateAlternative: () -> Unit,
    onEditPrompt: () -> Unit,
    onChangeCamera: () -> Unit,
    onChangeStyle: () -> Unit,
    onRestorePreviousAsset: (() -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(10.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Smart Scene Regeneration", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Scene #${scene.sceneNumber} • Non-Destructive Iteration", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scene snapshot info
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Prompt: \"${scene.visualDescription}\"",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Camera: ${scene.cameraDirection.displayName} • ${scene.cameraLens}",
                            color = AmberGold,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Options list
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Option 1: Regenerate Same
                    RegenerationActionCard(
                        title = "Regenerate Same",
                        subtitle = "Re-render scene with identical prompt, seeds & framing",
                        icon = Icons.Default.Refresh,
                        color = NeonCyan,
                        onClick = {
                            onRegenerateSame()
                            onDismiss()
                        }
                    )

                    // Option 2: Regenerate With Alternative
                    RegenerationActionCard(
                        title = "Regenerate With Alternative",
                        subtitle = "Keep characters and environment, but switch camera motion",
                        icon = Icons.Default.FlipCameraAndroid,
                        color = CyberPurple,
                        onClick = {
                            onRegenerateAlternative()
                            onDismiss()
                        }
                    )

                    // Option 3: Edit Prompt
                    RegenerationActionCard(
                        title = "Edit Prompt",
                        subtitle = "Modify visual description or narration before generating",
                        icon = Icons.Default.Edit,
                        color = AmberGold,
                        onClick = {
                            onEditPrompt()
                            onDismiss()
                        }
                    )

                    // Option 4: Change Camera
                    RegenerationActionCard(
                        title = "Change Camera & Lens",
                        subtitle = "Open Cinematic Shot Director (18mm-135mm, motion rigs)",
                        icon = Icons.Default.CameraAlt,
                        color = ElectricBlue,
                        onClick = {
                            onChangeCamera()
                            onDismiss()
                        }
                    )

                    // Option 5: Change Style
                    RegenerationActionCard(
                        title = "Change Style Aesthetic",
                        subtitle = "Adjust color grade, rendering style and film look",
                        icon = Icons.Default.Palette,
                        color = Color(0xFFE040FB),
                        onClick = {
                            onChangeStyle()
                            onDismiss()
                        }
                    )

                    // Optional restore previous asset button
                    if (!scene.previousMediaUri.isNullOrBlank() && onRestorePreviousAsset != null) {
                        OutlinedButton(
                            onClick = {
                                onRestorePreviousAsset()
                                onDismiss()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF00E676)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore Previous Asset Version", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegenerationActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = color.copy(alpha = 0.15f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(16.dp))
        }
    }
}
