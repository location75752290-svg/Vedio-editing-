package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.MediaSourceType
import com.example.domain.model.TextToVideoScene
import com.example.ui.theme.*

/**
 * SceneCardPro:
 * Professional creator-grade storyboard scene card displaying all 13 production facets:
 * Scene number, duration, narration, dialogue, visual prompt, camera, lighting, environment,
 * character, motion, transition, audio, and generation source badge.
 * Provides granular actions: EDIT, DUPLICATE, REORDER (up/down), REGENERATE, ALTERNATIVE, DELETE.
 */
@Composable
fun SceneCardPro(
    scene: TextToVideoScene,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRegenerate: () -> Unit,
    onAlternative: () -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit,
    onCompare: (() -> Unit)? = null,
    onSyncCheck: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (scene.isVisualReady) NeonCyan.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: Scene number, duration, reorder buttons, and delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = NeonCyan,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${scene.sceneNumber}",
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SCENE 0${scene.sceneNumber}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "${scene.durationSeconds}s",
                            color = NeonCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Reorder & Action controls
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canMoveUp) {
                        IconButton(onClick = onMoveUp, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(15.dp))
                        }
                    }
                    if (canMoveDown) {
                        IconButton(onClick = onMoveDown, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(15.dp))
                        }
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Media Source Badge & Engine
            val badgeColor = when (scene.mediaSourceType) {
                MediaSourceType.REAL_AI_VIDEO -> CyberPurple
                MediaSourceType.DEMO_SAMPLE -> AmberGold
                else -> ElectricBlue
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = badgeColor.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = scene.mediaSourceType.label,
                        color = badgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onCompare != null && scene.previousMediaUri.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = CyberPurple.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable { onCompare() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Compare, contentDescription = null, tint = CyberPurple, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("A/B Compare", color = CyberPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (scene.isVisualReady) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onPlay() }
                        ) {
                            Icon(Icons.Default.PlayCircleFilled, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Preview", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Sync warning if voice duration and video duration differ significantly
            val estVoiceDur = (scene.narrationText.split(" ").filter { it.isNotBlank() }.size / 2.5f).coerceAtLeast(1.0f)
            val hasSyncMismatch = onSyncCheck != null && scene.narrationText.isNotBlank() && kotlin.math.abs(estVoiceDur - scene.durationSeconds) > 0.8f
            if (hasSyncMismatch) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AmberGold.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSyncCheck?.invoke() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AmberGold, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Voice (${String.format("%.1f", estVoiceDur)}s) ≠ Video (${scene.durationSeconds}s)",
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text("Auto-Sync ›", color = AmberGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (scene.providerInfo.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Engine: ${scene.providerInfo}",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 9.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Narration & Dialogue
            if (scene.narrationText.isNotBlank()) {
                Surface(
                    color = ObsidianCardAlt,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Narration:", color = AmberGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "\"${scene.narrationText}\"",
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (scene.dialogue.isNotBlank()) {
                Surface(
                    color = ObsidianCardAlt,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Dialogue:", color = CyberPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "\"${scene.dialogue}\"",
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Production Grid (Character, Location, Camera, Lighting, Motion)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                FacetRow(label = "Character", value = scene.characterName.ifBlank { scene.characterInfo.take(28) })
                FacetRow(label = "Location", value = scene.locationName.ifBlank { scene.environment.take(28) })
                FacetRow(label = "Camera", value = "${scene.cameraDirection.displayName} • ${scene.cameraLens} (${scene.cameraSpeed})")
                FacetRow(label = "Lighting", value = scene.lighting.take(34))
                FacetRow(label = "Motion", value = scene.motion.take(34))
                FacetRow(label = "Transition", value = scene.transitionSuggestion)
                FacetRow(label = "Audio", value = "${scene.musicMood} • ${scene.sfxSuggestion}")
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons: EDIT, REGENERATE, ALTERNATIVE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Edit", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onAlternative,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberPurple),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Icon(Icons.Default.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Alternative", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onRegenerate,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Regen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FacetRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$label:",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
