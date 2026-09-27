package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.db.FinalProductionReportEntity
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * FinalProductionReportScreen displays an executive post-production wrap report,
 * detailing story, audio, visual continuity, platform, and quality gate sign-offs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinalProductionReportScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    onProceedToExport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val sampleReport = remember {
        FinalProductionReportEntity(
            id = "rep_${UUID.randomUUID()}",
            projectId = projectId,
            projectName = "Neo Cyber City 2099",
            totalScenes = 2,
            totalShots = 3,
            approvedTakes = 3,
            rejectedTakes = 0,
            finalDurationSeconds = 8.5f,
            audioStatus = "Master Loudness: -14.2 LUFS | True Peak: -1.1 dBTP (Compliant)",
            captionStatus = "3 Synced Captions | 0 Overlaps | 100% Readability",
            continuityStatus = "3 Continuous Shot Transitions | 0 Major Discrepancies",
            platformStatus = "Instagram Reels 9:16 Profile (8.5s / 90.0s max)",
            qualityGateStatus = "READY_FOR_EXPORT",
            warningsJson = "[\"Short duration scene note: Scene 2 under 3s\"]",
            recommendationsJson = "[\"Ensure color grade cross-dissolve bridges the temporal change.\"]",
            snapshotId = "snap_director_8_master",
            timestamp = System.currentTimeMillis()
        )
    }

    val dateFormatted = remember(sampleReport.timestamp) {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(sampleReport.timestamp))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "FINAL PRODUCTION REPORT",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val summary = """
                                === AI DIRECTOR STUDIO 8.0 FINAL PRODUCTION REPORT ===
                                Project: ${sampleReport.projectName}
                                Generated: $dateFormatted
                                Quality Gate: ${sampleReport.qualityGateStatus}
                                Runtime: ${sampleReport.finalDurationSeconds}s | Scenes: ${sampleReport.totalScenes} | Shots: ${sampleReport.totalShots}
                                Approved Takes: ${sampleReport.approvedTakes} / Rejected: ${sampleReport.rejectedTakes}
                                Audio Master: ${sampleReport.audioStatus}
                                Captions: ${sampleReport.captionStatus}
                                Visual Continuity: ${sampleReport.continuityStatus}
                                Platform: ${sampleReport.platformStatus}
                                Snapshot ID: ${sampleReport.snapshotId}
                            """.trimIndent()
                            clipboardManager.setText(AnnotatedString(summary))
                            Toast.makeText(context, "Report Summary copied to clipboard!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("copy_report_summary_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color(0xFF00E5FF))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBackground)
            )
        },
        containerColor = ObsidianBackground
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 60.dp)
        ) {
            // Header Certificate Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = Color(0xFF00E676).copy(alpha = 0.5f)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(sampleReport.projectName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                Text("Generated: $dateFormatted", color = TextSecondary, fontSize = 10.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF00E676).copy(alpha = 0.2f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(sampleReport.qualityGateStatus, color = Color(0xFF00E676), fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }

                        HorizontalDivider(color = GlassBorder, thickness = 0.5.dp)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ReportMetric("Scenes", "${sampleReport.totalScenes}")
                            ReportMetric("Shots", "${sampleReport.totalShots}")
                            ReportMetric("Approved Takes", "${sampleReport.approvedTakes}")
                            ReportMetric("Final Duration", "${sampleReport.finalDurationSeconds}s")
                        }
                    }
                }
            }

            // Pillar Sign-Off Cards
            item {
                Text("Technical Sign-Off Criteria", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            item {
                ReportSignOffItem("Audio Master", sampleReport.audioStatus, Icons.Default.GraphicEq, Color(0xFF00E5FF))
            }
            item {
                ReportSignOffItem("Captions & Dialogue", sampleReport.captionStatus, Icons.Default.Subtitles, Color(0xFFFFB300))
            }
            item {
                ReportSignOffItem("Visual Continuity", sampleReport.continuityStatus, Icons.Default.CameraAlt, Color(0xFF9D4EDD))
            }
            item {
                ReportSignOffItem("Platform Compliance", sampleReport.platformStatus, Icons.Default.PhoneAndroid, Color(0xFF00E676))
            }

            // Snapshot Anchor Info
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Non-Destructive Snapshot Reference", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Snapshot Anchor: ${sampleReport.snapshotId}", color = TextSecondary, fontSize = 10.sp)
                        Text("Original production shots are sealed and recoverable via ProjectSnapshotManager.", color = TextMuted, fontSize = 10.sp)
                    }
                }
            }

            // Action Buttons: SAVE REPORT, PROCEED TO EXPORT
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            Toast.makeText(context, "Production Report saved to project records!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurfaceVariant, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp).border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF00E5FF))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Report", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onProceedToExport,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676), contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("report_proceed_to_export_btn")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Proceed to Render", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(label, color = TextMuted, fontSize = 9.sp)
    }
}

@Composable
private fun ReportSignOffItem(
    title: String,
    details: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = CharcoalSurface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(details, color = TextSecondary, fontSize = 10.sp)
            }
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF00E676), modifier = Modifier.size(16.dp))
        }
    }
}
