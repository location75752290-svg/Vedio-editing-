package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.VersionSnapshot
import com.example.engine.SnapshotResult
import com.example.engine.TextToVideoVersionManager
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * VersionHistoryDialog:
 * Displays real Room-persisted project checkpoints for [project.id], lets creators save
 * complete state snapshots, and restores validated snapshots without touching active state on failure.
 */
@Composable
fun VersionHistoryDialog(
    project: TextToVideoProject,
    versionManager: TextToVideoVersionManager,
    onDismiss: () -> Unit,
    onRestoreSnapshot: (VersionSnapshot) -> SnapshotResult<TextToVideoProject>
) {
    val scope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    var snapshots by remember(project.id) { mutableStateOf<List<VersionSnapshot>>(emptyList()) }
    var isLoading by remember(project.id) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }

    suspend fun reloadSnapshots() {
        when (val res = versionManager.getSnapshotsForProject(project.id)) {
            is SnapshotResult.Success -> {
                snapshots = res.data
            }
            is SnapshotResult.Error -> {
                isFeedbackError = true
                feedbackMessage = "Unable to load snapshots: ${res.message}"
            }
        }
        isLoading = false
    }

    LaunchedEffect(versionManager, project.id) {
        isLoading = true
        reloadSnapshots()
    }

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

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    enabled = !isSaving,
                    onClick = {
                        scope.launch {
                            isSaving = true
                            val nextIndex = snapshots.size + 1
                            when (val saveRes = versionManager.saveNamedVersion(project, "V$nextIndex Checkpoint")) {
                                is SnapshotResult.Success -> {
                                    reloadSnapshots()
                                    isFeedbackError = false
                                    feedbackMessage = "Saved '${saveRes.data.versionName}' (${saveRes.data.sceneCount} scenes)"
                                }
                                is SnapshotResult.Error -> {
                                    isFeedbackError = true
                                    feedbackMessage = "Save failed: ${saveRes.message}"
                                }
                            }
                            isSaving = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("version_history_save_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (isSaving) "Saving Snapshot..." else "Save Current State Snapshot",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = if (isFeedbackError) Color(0x33FF1744) else Color(0x2200E676),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isFeedbackError) Color(0xFFFF1744) else Color(0xFF00E676)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (isFeedbackError) "version_history_error_banner" else "version_history_success_banner")
                    ) {
                        Text(
                            text = feedbackMessage.orEmpty(),
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!isLoading && snapshots.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("version_history_empty_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.HistoryToggleOff,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No saved snapshots yet",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Tap Save Current State Snapshot to capture a checkpoint.",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .testTag("version_history_list")
                    ) {
                        snapshots.forEach { snap ->
                            key(snap.id) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("version_snapshot_card_${snap.id}")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(snap.versionName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${dateFormat.format(Date(snap.timestamp))} • ${snap.sceneCount} Scenes",
                                                    color = Color.White.copy(alpha = 0.6f),
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    when (val res = onRestoreSnapshot(snap)) {
                                                        is SnapshotResult.Success -> {
                                                            isFeedbackError = false
                                                            feedbackMessage = null
                                                            onDismiss()
                                                        }
                                                        is SnapshotResult.Error -> {
                                                            isFeedbackError = true
                                                            feedbackMessage = "Restore failed: ${res.message}"
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                                                shape = RoundedCornerShape(6.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("version_restore_btn_${snap.id}")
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
    }
}
