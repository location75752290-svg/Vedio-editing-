package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.AIStoryPlan
import com.example.domain.model.VideoPromptCategory
import com.example.domain.model.VideoVisualStyle
import com.example.engine.AIStoryDirectorEngine
import com.example.ui.theme.*

/**
 * StoryDirectorDialog:
 * Allows the creator to enter an idea, configure narrative parameters, and inspect the
 * complete AI Story Director plan (Hook, Logline, Structure, Scenes, Characters, Camera, Audio)
 * BEFORE storyboard generation.
 */
@Composable
fun StoryDirectorDialog(
    initialIdea: String,
    category: VideoPromptCategory,
    style: VideoVisualStyle,
    onDismiss: () -> Unit,
    onContinueToStoryboard: (AIStoryPlan) -> Unit
) {
    val storyDirectorEngine = remember { AIStoryDirectorEngine() }
    var currentIdea by remember { mutableStateOf(initialIdea.ifBlank { "Create a cinematic story about a young developer building his first successful app." }) }
    var storyPlan by remember { mutableStateOf<AIStoryPlan?>(null) }
    var isEditingPlan by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (storyPlan == null) {
            storyPlan = storyDirectorEngine.generateStoryPlan(currentIdea, category, style)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = NeonCyan.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("AI Story Director", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("Cinematic Narrative & Production Blueprint", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Idea Input Box
                OutlinedTextField(
                    value = currentIdea,
                    onValueChange = { currentIdea = it },
                    label = { Text("Story Concept / Idea", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Action Bar: GENERATE, REGENERATE, EDIT
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            storyPlan = storyDirectorEngine.generateStoryPlan(currentIdea, category, style)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Regenerate", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { isEditingPlan = !isEditingPlan },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberPurple),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEditingPlan) "Done Editing" else "Edit Story", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Plan Content
                storyPlan?.let { plan ->
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Title & Logline Card
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(plan.storyTitle, color = NeonCyan, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Structure: ${plan.storyStructure}", color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Hook: \"${plan.hook}\"", color = Color.White, fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Logline: ${plan.logline}", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                }
                            }
                        }

                        // Cast & Locations overview
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Characters (${plan.characterList.size})", color = CyberPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(plan.characterList.joinToString { it.name }, color = Color.White, fontSize = 12.sp)
                                    }
                                }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Locations (${plan.locations.size})", color = ElectricBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(plan.locations.joinToString { it.name }, color = Color.White, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // Scene breakdown
                        item {
                            Text("Scene Sequence Blueprint (${plan.sceneCount} Scenes)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        itemsIndexed(plan.sceneDescriptions) { idx, desc ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("SCENE 0${idx + 1}", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(plan.cameraPlan.getOrElse(idx) { "Dolly-In" }, color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(desc, color = Color.White, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Narration: \"${plan.narration.getOrElse(idx) { "" }}\"", color = AmberGold, fontSize = 11.sp)
                                    if (plan.dialogue.getOrElse(idx) { "" }.isNotBlank()) {
                                        Text("Dialogue: \"${plan.dialogue[idx]}\"", color = CyberPurple, fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        // Audio & CTA
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Audio & Resolution", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Music: ${plan.musicMood}", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                    Text("Ending: ${plan.ending}", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                    Text("CTA: ${plan.cta}", color = AmberGold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Actions: APPLY, EDIT, CANCEL
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.8f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("CANCEL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            storyPlan = null
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("EDIT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            storyPlan?.let { onContinueToStoryboard(it) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.5f).height(46.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("APPLY PLAN", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
