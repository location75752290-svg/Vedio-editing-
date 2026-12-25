package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Warning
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
import com.example.engine.AIFinalCutReviewEngine
import com.example.ui.theme.*

/**
 * FinalCutReviewDialog:
 * Comprehensive pre-flight broadcast quality audit before final rendering.
 * Inspects all 13 production criteria.
 * Displays: ✓ PASS, ⚠ WARNING, ✕ ERROR. Actionable recommendations.
 */
@Composable
fun FinalCutReviewDialog(
    project: TextToVideoProject,
    onDismiss: () -> Unit,
    onProceedToExport: () -> Unit
) {
    val report = remember(project) {
        AIFinalCutReviewEngine.conductFinalCutReview(project)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .padding(6.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FactCheck, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("AI Final Cut Review", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Pre-Flight Broadcast Quality Audit", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Score Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuditCountBadge("PASS", report.passCount, Color(0xFF00E676))
                        AuditCountBadge("WARNINGS", report.warningCount, AmberGold)
                        AuditCountBadge("ERRORS", report.errorCount, Color(0xFFFF5252))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Audit Items List
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(report.items) { item ->
                        val (statusColor, statusIcon) = when (item.status) {
                            QualityStatus.PASS -> Pair(Color(0xFF00E676), "✓")
                            QualityStatus.WARNING -> Pair(AmberGold, "⚠")
                            QualityStatus.ERROR -> Pair(Color(0xFFFF5252), "✕")
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                            border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(statusIcon, color = statusColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                    Text(item.category.uppercase(), color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp)
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(item.details, color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)

                                if (item.fixActionDescription != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Action: ${item.fixActionDescription}", color = AmberGold, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close Audit", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            onProceedToExport()
                            onDismiss()
                        },
                        enabled = report.errorCount == 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (report.isReadyForExport) NeonCyan else AmberGold,
                            contentColor = Color.Black,
                            disabledContainerColor = Color.White.copy(alpha = 0.1f),
                            disabledContentColor = Color.White.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(
                            if (report.errorCount > 0) "Blocked (${report.errorCount} Errors)"
                            else "Validate & Export",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditCountBadge(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
    }
}
