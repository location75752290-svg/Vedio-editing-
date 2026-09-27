package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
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
import com.example.ui.theme.*

data class PolishProposal(
    val id: String,
    val category: String, // Transition, Color Matching, Audio Balancing, Pacing, Caption Timing, B-Roll, Camera Motion
    val title: String,
    val beforeState: String,
    val proposedState: String,
    val expectedImpact: String,
    val isSelected: Boolean = true
)

/**
 * CinematicPolishDialog:
 * Proposes a suite of 7 Hollywood polish upgrades:
 * 1. Better transitions (kinetic match cut & continuous whip pan)
 * 2. Color matching across scenes
 * 3. Audio balancing & dialogue ducking (-14 LUFS)
 * 4. Pacing adjustment (golden rhythm)
 * 5. Caption timing & kinetic pop
 * 6. Contextual B-roll insertion
 * 7. Camera motion refinement
 *
 * MANDATE: Shows changes BEFORE applying them. Never silently modifies the project.
 * Buttons: PREVIEW CHANGES, APPLY SELECTED, CANCEL.
 */
@Composable
fun CinematicPolishDialog(
    project: TextToVideoProject,
    onDismiss: () -> Unit,
    onPreviewChanges: (List<PolishProposal>) -> Unit,
    onApplySelected: (List<PolishProposal>) -> Unit
) {
    var proposals by remember {
        mutableStateOf(
            listOf(
                PolishProposal(
                    id = "trans_1",
                    category = "Transitions",
                    title = "Smooth Match Cut & Whip Pan",
                    beforeState = "Standard 0.5s Cross Dissolves",
                    proposedState = "Dynamic Kinetic Whip Pan & Eye-Line Match Cuts",
                    expectedImpact = "Eliminates jump cut sensation; enhances narrative flow."
                ),
                PolishProposal(
                    id = "color_1",
                    category = "Color Matching",
                    title = "Harmonized Cinematic Print Look",
                    beforeState = "Disparate individual color tones per scene",
                    proposedState = "Unified Kodak 2383 Film Emulation with balanced skin tones",
                    expectedImpact = "Consistent cinematic aesthetic across all scene cuts."
                ),
                PolishProposal(
                    id = "audio_1",
                    category = "Audio Balancing",
                    title = "Dialogue Ducking & -14 LUFS Normalization",
                    beforeState = "Background music at static 80% volume",
                    proposedState = "Dynamic auto-ducking to -22dB during speech, speech at -14 LUFS",
                    expectedImpact = "Crystal clear speech intelligibility without music overpowering."
                ),
                PolishProposal(
                    id = "pacing_1",
                    category = "Pacing Adjustment",
                    title = "Rhythmic Narrative Timing",
                    beforeState = "Flat 4.0s duration on all scenes",
                    proposedState = "Dynamic pacing: 5.5s establishing, 2.5s action scenes, 4.0s dialogue",
                    expectedImpact = "Synchronizes cut rate with emotional momentum."
                ),
                PolishProposal(
                    id = "caption_1",
                    category = "Caption Timing",
                    title = "Word-Level Kinetic Timing",
                    beforeState = "Static sentence captions",
                    proposedState = "Karaoke highlighted kinetic subtitles synced to audio waveforms",
                    expectedImpact = "85% higher viewer retention in sound-off viewing."
                ),
                PolishProposal(
                    id = "broll_1",
                    category = "B-Roll Insertion",
                    title = "Contextual Cutaways",
                    beforeState = "Continuous single-angle shots",
                    proposedState = "Inserts 2 macro detail cutaways during monologue lines",
                    expectedImpact = "Breaks visual monotony with rich environmental texture."
                ),
                PolishProposal(
                    id = "camera_1",
                    category = "Camera Motion",
                    title = "Organic Camera Paths & Parallax",
                    beforeState = "Static linear zoom paths",
                    proposedState = "Slow cinematic push-ins with eased bezier acceleration curve",
                    expectedImpact = "Premium Hollywood optical camera feel."
                )
            )
        )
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
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("One-Tap Cinematic Polish", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Review Proposed Production Refinements", color = AmberGold, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    "Select refinements to apply. The project will only update the items you approve.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(proposals) { item ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.isSelected) ObsidianCardAlt else ObsidianCard
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (item.isSelected) NeonCyan.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.06f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.isSelected,
                                        onCheckedChange = { checked ->
                                            proposals = proposals.map {
                                                if (it.id == item.id) it.copy(isSelected = checked) else it
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = NeonCyan,
                                            checkmarkColor = Color.Black
                                        ),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(item.category.uppercase(), color = NeonCyan, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("CURRENT:", color = Color.White.copy(alpha = 0.45f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        Text(item.beforeState, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("PROPOSED:", color = AmberGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        Text(item.proposedState, color = Color.White, fontSize = 10.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Impact: ${item.expectedImpact}", color = Color(0xFF00E676), fontSize = 9.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text("Cancel", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = { onPreviewChanges(proposals.filter { it.isSelected }) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Preview Changes", fontSize = 10.sp)
                    }

                    Button(
                        onClick = {
                            onApplySelected(proposals.filter { it.isSelected })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text("Apply Selected (${proposals.count { it.isSelected }})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
