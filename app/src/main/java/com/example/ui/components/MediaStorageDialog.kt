package com.example.ui.components

import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TextToVideoProject
import com.example.engine.TextToVideoAssetCache
import com.example.ui.theme.*
import java.io.File

/**
 * MediaStorageDialog:
 * Inspects, audits, and manages local disk storage used by AI-generated videos,
 * keyframe images, voiceover audio tracks, and background generation caches.
 * Adheres strictly to the rule: "Never delete an asset currently used by an active project."
 */
@Composable
fun MediaStorageDialog(
    project: TextToVideoProject,
    onDismiss: () -> Unit,
    onCacheCleared: () -> Unit
) {
    val context = LocalContext.current
    val assetCache = remember { TextToVideoAssetCache(context) }

    var showConfirmDeleteCache by remember { mutableStateOf(false) }
    var showConfirmDeleteUnused by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Calculate directory statistics
    val projectDir = remember(project.id) { assetCache.getProjectDir(project.id) }
    val cacheDir = remember { File(context.cacheDir, "ttv_work_cache").apply { mkdirs() } }

    val videoFiles = remember(projectDir) {
        projectDir.listFiles { file -> file.extension == "mp4" || file.name.contains("video") }?.toList() ?: emptyList()
    }
    val imageFiles = remember(projectDir) {
        projectDir.listFiles { file -> file.extension in listOf("jpg", "jpeg", "png", "webp") }?.toList() ?: emptyList()
    }
    val audioFiles = remember(projectDir) {
        projectDir.listFiles { file -> file.extension in listOf("wav", "mp3", "aac") }?.toList() ?: emptyList()
    }
    val cacheFiles = remember(cacheDir) {
        cacheDir.listFiles()?.toList() ?: emptyList()
    }

    val videosBytes = videoFiles.sumOf { it.length() }
    val imagesBytes = imageFiles.sumOf { it.length() }
    val audioBytes = audioFiles.sumOf { it.length() }
    val cacheBytes = cacheFiles.sumOf { it.length() }
    val projectTotalBytes = videosBytes + imagesBytes + audioBytes + cacheBytes

    // Available device storage via StatFs
    val availableDeviceBytes = remember {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBlocksLong * stat.blockSizeLong
        } catch (_: Exception) {
            1024L * 1024L * 1024L * 8L // 8GB default fallback
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format("%.1f KB", bytes.toDouble() / 1024.0)
            else -> "$bytes B"
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.85f)
                .padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("AI Media Storage", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Local Asset & Cache Manager", color = NeonCyan, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                statusMessage?.let { msg ->
                    Surface(
                        color = ElectricBlue.copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                // Storage Overview Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Project Media Footprint:", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text(formatBytes(projectTotalBytes), color = NeonCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Device Available Space:", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text(formatBytes(availableDeviceBytes), color = Color(0xFF00E676), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Breakdown list
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        StorageItemRow(
                            icon = Icons.Default.Videocam,
                            title = "Generated Videos",
                            count = "${videoFiles.size} clips",
                            size = formatBytes(videosBytes),
                            color = NeonCyan
                        )
                    }
                    item {
                        StorageItemRow(
                            icon = Icons.Default.Image,
                            title = "Keyframe Images",
                            count = "${imageFiles.size} frames",
                            size = formatBytes(imagesBytes),
                            color = AmberGold
                        )
                    }
                    item {
                        StorageItemRow(
                            icon = Icons.Default.Audiotrack,
                            title = "Narration & Audio Tracks",
                            count = "${audioFiles.size} files",
                            size = formatBytes(audioBytes),
                            color = CyberPurple
                        )
                    }
                    item {
                        StorageItemRow(
                            icon = Icons.Default.Cached,
                            title = "Generation Cache & Temp Jobs",
                            count = "${cacheFiles.size} items",
                            size = formatBytes(cacheBytes),
                            color = Color(0xFFFF9100)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Action Buttons
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showConfirmDeleteUnused = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Unused Assets", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { showConfirmDeleteCache = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseRed.copy(alpha = 0.8f), contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Generation Cache", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Confirmation for Cache Deletion
    if (showConfirmDeleteCache) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteCache = false },
            title = { Text("Clear Generation Cache?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This safely removes intermediate rendering fragments and temporary polling chunks. Active scene media belonging to this project will NOT be deleted.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        try {
                            cacheDir.listFiles()?.forEach { it.delete() }
                            statusMessage = "Cleared generation cache (${formatBytes(cacheBytes)} freed)."
                            onCacheCleared()
                        } catch (e: Exception) {
                            statusMessage = "Error clearing cache: ${e.localizedMessage}"
                        }
                        showConfirmDeleteCache = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseRed)
                ) {
                    Text("Confirm Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteCache = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = ObsidianCard
        )
    }

    // Confirmation for Deleting Unused Assets
    if (showConfirmDeleteUnused) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteUnused = false },
            title = { Text("Delete Unused Assets?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Orphaned files that are not referenced by any scene in the active project will be purged to free storage.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        try {
                            val activeUris = project.scenes.flatMap { listOf(it.generatedMediaUri, it.generatedVoiceUri) }.toSet()
                            var deletedCount = 0
                            projectDir.listFiles()?.forEach { file ->
                                if (file.absolutePath !in activeUris && !file.name.contains(project.id)) {
                                    file.delete()
                                    deletedCount++
                                }
                            }
                            statusMessage = "Removed $deletedCount unreferenced asset files."
                            onCacheCleared()
                        } catch (e: Exception) {
                            statusMessage = "Error: ${e.localizedMessage}"
                        }
                        showConfirmDeleteUnused = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black)
                ) {
                    Text("Purge Unused")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteUnused = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = ObsidianCard
        )
    }
}

@Composable
private fun StorageItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    count: String,
    size: String,
    color: Color
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = color.copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(count, color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
            }
            Text(size, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
