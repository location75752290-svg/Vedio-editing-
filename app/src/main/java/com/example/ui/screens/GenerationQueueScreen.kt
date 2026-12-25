package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.db.AppDatabase
import com.example.domain.db.VideoGenerationJobEntity
import com.example.domain.model.JobStatus
import com.example.engine.GenerationJobScheduler
import kotlinx.coroutines.launch

private val ObsidianBg = Color(0xFF0A0A0E)
private val ObsidianCard = Color(0xFF14141C)
private val ObsidianCardAlt = Color(0xFF1B1B26)
private val NeonCyan = Color(0xFF00E5FF)
private val EmeraldGreen = Color(0xFF00E676)
private val AmberGold = Color(0xFFFFB300)
private val RoseRed = Color(0xFFFF1744)

enum class QueueFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerationQueueScreen(
    onBack: () -> Unit,
    onOpenScene: (sceneId: String) -> Unit = {},
    scheduler: GenerationJobScheduler? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val jobDao = remember(database) { database.videoGenerationJobDao() }
    val jobScheduler = remember(scheduler, context, database) {
        scheduler ?: GenerationJobScheduler(context, database = database)
    }

    val allJobs by jobDao.getAllJobs().collectAsState(initial = emptyList())
    var selectedFilter by remember { mutableStateOf(QueueFilter.ALL) }

    val filteredJobs = remember(allJobs, selectedFilter) {
        when (selectedFilter) {
            QueueFilter.ALL -> allJobs
            QueueFilter.ACTIVE -> allJobs.filter {
                it.status in GenerationJobScheduler.ACTIVE_STATUS_NAMES
            }
            QueueFilter.COMPLETED -> allJobs.filter { it.status == JobStatus.COMPLETED.name }
            QueueFilter.FAILED -> allJobs.filter {
                it.status == JobStatus.FAILED.name || it.status == JobStatus.CANCELLED.name
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // HEADER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .testTag("generation_queue_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Generation Queue",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allJobs.size} Total Jobs • ${allJobs.count { it.status == "PROCESSING" }} Processing",
                        color = NeonCyan.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                }

                if (allJobs.any { it.status == "COMPLETED" }) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                allJobs.filter { it.status == "COMPLETED" }.forEach {
                                    jobDao.deleteJobById(it.jobId)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ObsidianCard)
                            .testTag("clear_completed_jobs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Clear Completed",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // FILTER ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QueueFilter.values().forEach { filter ->
                    val isSelected = selectedFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan,
                            selectedLabelColor = Color.Black,
                            containerColor = ObsidianCard,
                            labelColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = if (isSelected) NeonCyan else Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // JOBS LIST
            if (filteredJobs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Generation Jobs",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Jobs submitted from Text-to-Video Studio will appear here.",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredJobs, key = { it.jobId }) { job ->
                        JobItemCard(
                            job = job,
                            onCancel = {
                                scope.launch {
                                    val res = jobScheduler.cancelJob(job.jobId)
                                    if (res.isFailure) {
                                        snackbarHostState.showSnackbar(
                                            res.exceptionOrNull()?.message ?: "Unable to cancel job."
                                        )
                                    }
                                }
                            },
                            onRetry = {
                                scope.launch {
                                    val res = jobScheduler.retryJob(job.jobId)
                                    if (res.isFailure) {
                                        snackbarHostState.showSnackbar(
                                            res.exceptionOrNull()?.message ?: "Unable to retry job."
                                        )
                                    }
                                }
                            },
                            onOpenScene = { onOpenScene(job.sceneId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun JobItemCard(
    job: VideoGenerationJobEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onOpenScene: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDiagnostics by remember { mutableStateOf(false) }

    val statusColor = when (job.status) {
        "COMPLETED" -> EmeraldGreen
        "FAILED", "CANCELLED" -> RoseRed
        "PROCESSING", "DOWNLOADING", "VALIDATING" -> NeonCyan
        else -> AmberGold
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.3f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("job_card_${job.jobId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Job #${job.jobId.takeLast(8)}",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${job.provider} • Scene: ${job.sceneId.takeLast(6)}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = job.status,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // PROGRESS BAR
            LinearProgressIndicator(
                progress = { job.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = statusColor,
                trackColor = Color.White.copy(alpha = 0.1f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${(job.progress * 100).toInt()}% • Retries: ${job.retryCount}",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (job.status in GenerationJobScheduler.ACTIVE_STATUS_NAMES) {
                        OutlinedButton(
                            onClick = onCancel,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, RoseRed.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRed),
                            modifier = Modifier.testTag("cancel_job_${job.jobId}")
                        ) {
                            Text("Cancel", fontSize = 11.sp)
                        }
                    }

                    if (job.status in listOf("FAILED", "CANCELLED")) {
                        Button(
                            onClick = onRetry,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            modifier = Modifier.testTag("retry_job_${job.jobId}")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (job.status == "COMPLETED") {
                        Button(
                            onClick = onOpenScene,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = Color.Black)
                        ) {
                            Text("View Asset", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // SAFE DIAGNOSTICS BUTTON
                    OutlinedButton(
                        onClick = { showDiagnostics = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.8f)),
                        modifier = Modifier.testTag("diagnostics_job_${job.jobId}")
                    ) {
                        Text("Diagnostics", fontSize = 10.sp)
                    }
                }
            }

            if (!job.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoseRed.copy(alpha = 0.1f))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = RoseRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = job.errorMessage ?: "",
                        color = RoseRed,
                        fontSize = 10.sp,
                        maxLines = 2
                    )
                }
            }
        }
    }

    if (showDiagnostics) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            containerColor = ObsidianCard,
            title = {
                Text("Job Diagnostics", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiagnosticItem("Provider", job.provider)
                    DiagnosticItem("Job ID", job.jobId)
                    DiagnosticItem("Project ID", job.projectId.ifBlank { "None" })
                    DiagnosticItem("Scene ID", job.sceneId.ifBlank { "None" })
                    DiagnosticItem("Status", job.status)
                    DiagnosticItem("Retries", job.retryCount.toString())
                    DiagnosticItem("Submitted At", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(job.submittedAt)))
                    DiagnosticItem("Remote Handle", if (job.remoteResultUrl.isNullOrBlank()) "Not assigned" else job.remoteResultUrl!!.take(32))
                    DiagnosticItem("Local Asset", job.localAssetPath ?: "Not saved")
                    if (!job.errorCode.isNullOrBlank()) {
                        DiagnosticItem("Error Code", job.errorCode!!)
                    }
                    if (!job.errorMessage.isNullOrBlank()) {
                        DiagnosticItem("Details", job.errorMessage!!)
                    }
                    Text(
                        "Security Guarantee: No API keys, secret headers, or tokens are displayed or logged.",
                        color = NeonCyan.copy(alpha = 0.7f),
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showDiagnostics = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianCardAlt, contentColor = Color.White)
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun DiagnosticItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}
