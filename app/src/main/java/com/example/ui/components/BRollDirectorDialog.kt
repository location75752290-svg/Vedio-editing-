package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.BRollSuggestion
import com.example.domain.model.TextToVideoScene
import com.example.engine.AIBRollDirectorEngine
import com.example.ui.theme.*

/**
 * BRollDirectorDialog:
 * Analyzes script voiceovers and presents suggested contextual cutaways and B-roll inserts
 * (e.g. laptop coding footage, office exterior, growth analytics, hands on keyboard, city skyline).
 * Displays:
 * - Suggested scene
 * - Reason
 * - Duration
 * - Start position & End position
 * - Narration alignment
 * Actions: ADD, REPLACE, IGNORE
 */
@Composable
fun BRollDirectorDialog(
    scenes: List<TextToVideoScene>,
    onDismiss: () -> Unit,
    onAddBRollToProject: (BRollSuggestion) -> Unit,
    onReplaceSceneBRoll: ((BRollSuggestion) -> Unit)? = null
) {
    val brollEngine = remember { AIBRollDirectorEngine() }
    var suggestions by remember { mutableStateOf(brollEngine.analyzeAndSuggestBRoll(scenes)) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("AI B-Roll Timing Director", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Contextual Inserts & Cutaway Footage", color = NeonCyan, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(suggestions) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(item.title, color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("Scene ${item.suggestedSceneNumber} • ${item.durationSeconds}s", color = AmberGold, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Reason: ${item.reason}", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("Timing: ${item.startPositionSeconds}s – ${item.endPositionSeconds}s • Alignment: \"${item.narrationAlignment}\"", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(item.visualPrompt, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // IGNORE
                                    OutlinedButton(
                                        onClick = {
                                            suggestions = suggestions.filter { it.id != item.id }
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.7f)),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Ignore", fontSize = 10.sp)
                                    }

                                    // REPLACE
                                    if (onReplaceSceneBRoll != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onReplaceSceneBRoll(item)
                                                suggestions = suggestions.filter { it.id != item.id }
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.weight(1.2f)
                                        ) {
                                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(11.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Replace", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }

                                    // ADD
                                    Button(
                                        onClick = {
                                            onAddBRollToProject(item)
                                            suggestions = suggestions.filter { it.id != item.id }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1.2f)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(11.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Add", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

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
                        Text("Close", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            suggestions = brollEngine.analyzeAndSuggestBRoll(scenes)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Re-Analyze", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
