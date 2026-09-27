package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.VersionSnapshot
import com.example.engine.TextToVideoVersionManager
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * VersionHistoryDialog:
 * Allows creators to navigate project checkpoints (V1, V2, V3), restore prior states,
 * create recovery snapshots, and duplicate versions.
 */
@Composable
fun VersionHistoryDialog(
    project: TextToVideoProject,
    versionManager: TextToVideoVersionManager,
    onDismiss: () -> Unit,
    onRestoreSnapshot: (VersionSnapshot) -> Unit
) {
    var snapshots by remember { mutableStateOf(versionManager.getAllSnapshots()) }
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Version History & Checkpoints", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Non-destructive iteration snapshots", color = NeonCyan, fontSize = 11.sp)
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Create Snapshot Button
                Button(
                    onClick = {
                        versionManager.saveNamedVersion(project, "V${snapshots.size + 1} Checkpoint")
                        snapshots = versionManager.getAllSnapshots()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Current State Snapshot", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(snapshots) { snap ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(snap.versionName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("${dateFormat.format(Date(snap.timestamp))} • ${snap.sceneCount} Scenes", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                    }

                                    Button(
                                        onClick = {
                                            onRestoreSnapshot(snap)
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Text("Restore", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (snap.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(snap.notes, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
