package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TextToVideoScene
import com.example.engine.AIPacingEngine
import com.example.engine.AIPacingEngine.PacingStyle
import com.example.ui.theme.*

/**
 * PacingReviewDialog:
 * Inspects rhythmic flow across the storyboard.
 * Displays:
 * - Scene duration vs. narration word density
 * - Speech rate (words/sec)
 * - Pacing style presets (Fast, Normal, Slow, Cinematic)
 * - Action buttons: AI OPTIMIZE PACING, REVIEW CHANGES
 */
@Composable
fun PacingReviewDialog(
    scenes: List<TextToVideoScene>,
    onDismiss: () -> Unit,
    onApplyOptimizedPacing: (List<TextToVideoScene>) -> Unit
) {
    var selectedStyle by remember { mutableStateOf(PacingStyle.CINEMATIC) }
    var report by remember(selectedStyle, scenes) {
        mutableStateOf(AIPacingEngine.analyzePacing(scenes, selectedStyle))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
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
                        Icon(Icons.Default.Speed, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("AI Pacing Engine", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Cadence, Duration & Speech Rate Analysis", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Target Pacing Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PacingStyle.values().forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style.name.lowercase().capitalize(), fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberPurple,
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianCard,
                                labelColor = Color.White.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Summary Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("CURRENT RUNTIME", color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp)
                            Text("${report.totalOriginalDuration}s (${scenes.size} cuts)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Column {
                            Text("OPTIMIZED RUNTIME", color = AmberGold, fontSize = 9.sp)
                            Text("${report.totalOptimizedDuration}s", color = AmberGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Column {
                            Text("CADENCE", color = NeonCyan, fontSize = 9.sp)
                            Text("${String.format("%.1f", report.averageSceneDuration)}s avg", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scene Timeline Breakdown
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(report.sceneMetrics) { metric ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Scene ${metric.sceneIndex + 1} • ${metric.wordCount} words",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        metric.pacingFeedback,
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 9.sp
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${metric.originalDuration}s", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
                                    Text(" ➔ ", color = NeonCyan, fontSize = 10.sp)
                                    Text("${metric.recommendedDuration}s", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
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
                        Text("Review Changes", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            val updated = AIPacingEngine.applyOptimizedPacing(scenes, report)
                            onApplyOptimizedPacing(updated)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Optimize Pacing", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
