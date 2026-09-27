package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ProductionShot
import com.example.domain.model.ProductionShotStatus
import com.example.domain.model.TextToVideoScene
import com.example.ui.theme.*

/**
 * ProductionSceneCard displays detailed production stats and actions for an individual scene.
 */
@Composable
fun ProductionSceneCard(
    scene: TextToVideoScene,
    sceneIndex: Int,
    shots: List<ProductionShot>,
    onOpenScene: () -> Unit = {},
    onGenerateScene: () -> Unit = {},
    onReviewScene: () -> Unit = {},
    onRetakeScene: () -> Unit = {},
    onAssembleScene: () -> Unit = {},
    onResetScene: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showResetDialog by remember { mutableStateOf(false) }

    val sceneShots = shots.filter { it.sceneId == scene.id || it.sceneNumber == sceneIndex + 1 }
    val shotCount = sceneShots.size
    val generatedCount = sceneShots.count {
        it.status in listOf(
            ProductionShotStatus.READY_FOR_REVIEW,
            ProductionShotStatus.APPROVED,
            ProductionShotStatus.RETAKE_REQUIRED,
            ProductionShotStatus.ASSEMBLED
        )
    }
    val approvedCount = sceneShots.count { it.status == ProductionShotStatus.APPROVED || it.status == ProductionShotStatus.ASSEMBLED }
    val retakeCount = sceneShots.count { it.status == ProductionShotStatus.RETAKE_REQUIRED }

    val isFullyApproved = shotCount > 0 && approvedCount == shotCount

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("production_scene_card_${sceneIndex + 1}"),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = CharcoalSurface,
        borderColor = if (isFullyApproved) Color(0xFF00E676).copy(alpha = 0.6f) else GlassBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Scene Badge, Title & Timing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFF9D4EDD)))
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "SCENE ${sceneIndex + 1}",
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = scene.environment,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${String.format("%.1f", scene.durationSeconds)}s • ${scene.cameraDirection.displayName}",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Visual Description
            Text(
                text = scene.visualDescription,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2
            )

            // Badges Row: Music Mood, Lighting
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF9D4EDD).copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "🎵 ${scene.musicMood}",
                        color = Color(0xFF9D4EDD),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF00E5FF).copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "💡 ${scene.lighting.take(20)}",
                        color = Color(0xFF00E5FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Production Status Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Shots: $shotCount",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gen: $generatedCount",
                        color = if (generatedCount > 0) Color(0xFF29B6F6) else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Appr: $approvedCount",
                        color = if (approvedCount > 0) Color(0xFF00E676) else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (retakeCount > 0) {
                        Text(
                            text = "Retake: $retakeCount",
                            color = Color(0xFFFF5252),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Continuity status pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isFullyApproved) Color(0xFF00E676).copy(alpha = 0.2f) else Color(0xFFFFB300).copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isFullyApproved) "CONTINUITY: LOCKED" else "CONTINUITY: PENDING",
                        color = if (isFullyApproved) Color(0xFF00E676) else Color(0xFFFFB300),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = GlassBorder, thickness = 0.8.dp)

            // Production Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onGenerateScene,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E5FF),
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(36.dp).testTag("scene_action_generate_${sceneIndex + 1}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Gen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onReviewScene,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalSurfaceVariant,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(36.dp).border(0.8.dp, Color(0xFF9D4EDD), RoundedCornerShape(10.dp)).testTag("scene_action_review_${sceneIndex + 1}")
                ) {
                    Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF9D4EDD))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Review", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onRetakeScene,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalSurfaceVariant,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(36.dp).border(0.8.dp, Color(0xFFFF5252), RoundedCornerShape(10.dp)).testTag("scene_action_retake_${sceneIndex + 1}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFF5252))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Retake", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.size(36.dp).testTag("scene_action_reset_${sceneIndex + 1}")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Reset Scene", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    // Safety Confirmation Dialog for Resetting Scene
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Scene ${sceneIndex + 1}?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This will clear all generated takes and reset shot statuses for this scene to PLANNED. Approved shots will be non-destructively archived in snapshots.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetScene()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF1744))
                ) {
                    Text("Reset Scene", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = CharcoalSurface
        )
    }
}
