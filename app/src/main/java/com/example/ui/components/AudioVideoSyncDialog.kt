package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
 * AudioVideoSyncDialog:
 * Resolves duration mismatches between AI narration voice length and visual video clip length.
 * Prevents dialogue truncation and audio pops.
 */
@Composable
fun AudioVideoSyncDialog(
    scene: TextToVideoScene,
    voiceDurationSec: Float,
    videoDurationSec: Float,
    onDismiss: () -> Unit,
    onAdjustVideoDuration: (Float) -> Unit,
    onAdjustVoiceSpeed: (Float) -> Unit,
    onCustomEditDuration: (Float) -> Unit
) {
    val diff = voiceDurationSec - videoDurationSec
    val isVoiceLonger = diff > 0.3f

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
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
                        Icon(Icons.Default.SyncProblem, contentDescription = null, tint = AmberGold, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("SCENE DURATION MISMATCH", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Scene #${scene.sceneNumber} • Audio & Video Alignment", color = AmberGold, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Stats card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Narration Voice Duration:", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text(String.format("%.1fs", voiceDurationSec), color = CyberPurple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Video Clip Duration:", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text(String.format("%.1fs", videoDurationSec), color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Discrepancy:", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text(
                                if (isVoiceLonger) String.format("+%.1fs (Voice cut off risk)", diff)
                                else String.format("%.1fs (Silent trailing padding)", diff),
                                color = if (isVoiceLonger) RoseRed else AmberGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text("Alignment Options:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Option 1: Adjust Video to match Voice
                    Button(
                        onClick = {
                            onAdjustVideoDuration(voiceDurationSec)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ADJUST VIDEO (Expand to ${String.format("%.1fs", voiceDurationSec)})", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    // Option 2: Adjust Voice Speed (e.g. 1.2x)
                    val speedFactor = (voiceDurationSec / videoDurationSec).coerceIn(0.8f, 1.5f)
                    Button(
                        onClick = {
                            onAdjustVoiceSpeed(speedFactor)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ADJUST VOICE (Pace speech by ${String.format("%.2fx", speedFactor)})", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    // Option 3: Edit Custom Scene Duration
                    OutlinedButton(
                        onClick = {
                            onCustomEditDuration(maxOf(voiceDurationSec, videoDurationSec))
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("EDIT SCENE DURATION MANUALLY", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
