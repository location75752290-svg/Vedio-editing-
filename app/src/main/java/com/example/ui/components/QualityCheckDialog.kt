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
import com.example.domain.model.QualityStatus
import com.example.domain.model.TextToVideoProject
import com.example.engine.VideoQualityChecker
import com.example.ui.theme.*

/**
 * QualityCheckDialog:
 * Comprehensive pre-export broadcast quality audit modal.
 * Follows Requirement 18 & 19:
 * - Checks all 14 broadcast quality parameters
 * - Categorizes into PASS, WARNING, ERROR
 * - If an ERROR exists: BLOCKS EXPORT and explains what needs fixing
 * - If WARNINGS exist: requires explicit user confirmation to proceed
 */
@Composable
fun QualityCheckDialog(
    project: TextToVideoProject,
    onDismiss: () -> Unit,
    onProceedToExport: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val qualityChecker = remember(context) { VideoQualityChecker(context) }
    val report = remember(project) { qualityChecker.performFullQualityAudit(project) }
    var userConfirmedWarnings by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, if (report.errorCount > 0) RoseRed.copy(alpha = 0.6f) else NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.88f)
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
                        Icon(
                            if (report.errorCount > 0) Icons.Default.Block else Icons.Default.Verified,
                            contentDescription = null,
                            tint = if (report.errorCount > 0) RoseRed else NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("EXPORT PRE-FLIGHT AUDIT", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            Text(
                                if (report.errorCount > 0) "Export Blocked: ${report.errorCount} Critical Error(s)"
                                else if (report.warningCount > 0) "Pre-Flight Notice: ${report.warningCount} Warning(s)"
                                else "All Broadcast Checks Passed",
                                color = if (report.errorCount > 0) RoseRed else if (report.warningCount > 0) AmberGold else Color(0xFF00E676),
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Summary Badge Bar (Pass, Warning, Error)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChip("PASS: ${report.passCount}", Color(0xFF00E676))
                    StatusChip("WARNING: ${report.warningCount}", AmberGold)
                    StatusChip("ERROR: ${report.errorCount}", if (report.errorCount > 0) RoseRed else Color.White.copy(alpha = 0.3f))
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Pre-flight checklist strip
                Surface(
                    color = ObsidianCardAlt,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PreflightCheckRow("All scenes valid", report.items.none { it.category == "Media Validity" && it.status == QualityStatus.ERROR })
                        PreflightCheckRow("Timeline valid", report.items.none { it.category == "Scene Gaps" && it.status == QualityStatus.ERROR })
                        PreflightCheckRow("Audio loudness: Not verified", report.items.none { it.category == "Audio Clipping" && it.status != QualityStatus.PASS })
                        PreflightCheckRow("Captions timed: Heuristic only", report.items.none { it.category == "Caption Timing" && it.status != QualityStatus.PASS })
                        PreflightCheckRow("No missing assets", report.items.none { it.category == "Missing Assets" && it.status == QualityStatus.ERROR })
                        PreflightCheckRow("Aspect & Resolution: Verified on export", false)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Detailed inspection items
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(report.items) { item ->
                        val chipColor: Color = when (item.status) {
                            QualityStatus.PASS -> Color(0xFF00E676)
                            QualityStatus.WARNING -> AmberGold
                            QualityStatus.ERROR -> RoseRed
                        }
                        val chipText = when (item.status) {
                            QualityStatus.PASS -> "PASS"
                            QualityStatus.WARNING -> "WARN"
                            QualityStatus.ERROR -> "FAIL"
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, chipColor.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Surface(
                                        color = chipColor.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            chipText,
                                            color = chipColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(3.dp))
                                Text(item.details, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)

                                if (item.fixActionDescription != null) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text("Fix Action: ${item.fixActionDescription}", color = AmberGold, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Warning confirmation checkbox if warnings exist
                if (report.errorCount == 0 && report.warningCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = userConfirmedWarnings,
                            onCheckedChange = { userConfirmedWarnings = it },
                            colors = CheckboxDefaults.colors(checkedColor = AmberGold, checkmarkColor = Color.Black)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "I reviewed the warnings and confirm exporting anyway.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                }

                // Action Button: BLOCK EXPORT if errors exist
                if (report.errorCount > 0) {
                    Surface(
                        color = RoseRed.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoseRed.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "EXPORT BLOCKED — FIX ${report.errorCount} ERROR(S) ABOVE",
                                color = RoseRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                } else {
                    val canExport = report.warningCount == 0 || userConfirmedWarnings
                    Button(
                        onClick = {
                            onProceedToExport()
                            onDismiss()
                        },
                        enabled = canExport,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (report.warningCount == 0) NeonCyan else AmberGold,
                            contentColor = Color.Black,
                            disabledContainerColor = Color.White.copy(alpha = 0.1f),
                            disabledContentColor = Color.White.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (report.warningCount == 0) "EXPORT MASTER VIDEO" else "CONFIRM & EXPORT WITH WARNINGS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreflightCheckRow(text: String, isOk: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (isOk) "✓" else "✕",
            color = if (isOk) Color(0xFF00E676) else RoseRed,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
    }
}

@Composable
private fun RowScope.StatusChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        modifier = Modifier.weight(1f)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 4.dp)) {
            Text(text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}
