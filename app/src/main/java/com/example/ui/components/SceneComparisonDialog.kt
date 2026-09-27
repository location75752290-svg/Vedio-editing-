package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
 * SceneComparisonDialog:
 * Displays side-by-side comparison between the OLD version of a regenerated scene and the NEW version.
 * Lets the creator choose "KEEP OLD" or "USE NEW" without destructive overwriting.
 */
@Composable
fun SceneComparisonDialog(
    oldScene: TextToVideoScene,
    newScene: TextToVideoScene,
    onKeepOld: () -> Unit,
    onUseNew: () -> Unit
) {
    Dialog(onDismissRequest = onKeepOld) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Compare, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Regeneration Comparison", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = onKeepOld, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Compare Scene 0${newScene.sceneNumber} versions. Choose whether to accept the new generation or preserve the existing version.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // OLD VERSION CARD
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("OLD VERSION", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Camera: ${oldScene.cameraDirection.displayName}", color = Color.White, fontSize = 11.sp)
                            Text("Duration: ${oldScene.durationSeconds}s", color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
                            Text("Source: ${oldScene.mediaSourceType.label}", color = AmberGold, fontSize = 10.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(oldScene.visualDescription, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, maxLines = 4)
                        }
                    }

                    // NEW VERSION CARD
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("NEW VERSION", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Camera: ${newScene.cameraDirection.displayName}", color = Color.White, fontSize = 11.sp)
                            Text("Duration: ${newScene.durationSeconds}s", color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
                            Text("Source: ${newScene.mediaSourceType.label}", color = CyberPurple, fontSize = 10.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(newScene.visualDescription, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, maxLines = 4)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onKeepOld,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Keep Old", fontSize = 12.sp)
                    }

                    Button(
                        onClick = onUseNew,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Use New", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
