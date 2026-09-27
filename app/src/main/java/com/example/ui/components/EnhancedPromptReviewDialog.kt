package com.example.ui.components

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.engine.StructuredCinematicPrompt
import com.example.ui.theme.*

/**
 * EnhancedPromptReviewDialog:
 * Displays the decomposed cinematic prompt structure before generation.
 * Grants the creator full control:
 * - USE PROMPT: Accepts the enhanced cinematic prompt
 * - EDIT: Allows in-place editing before committing
 * - RESET: Reverts to original user idea
 * - CANCEL: Exits without changes
 * "Never silently replace the user's original prompt."
 */
@Composable
fun EnhancedPromptReviewDialog(
    originalPrompt: String,
    initialEnhancedPrompt: String,
    structuredPrompt: StructuredCinematicPrompt?,
    onDismiss: () -> Unit,
    onUsePrompt: (String) -> Unit,
    onResetToOriginal: () -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    var currentEnhancedText by remember { mutableStateOf(initialEnhancedPrompt) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.96f)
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
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Cinematic Prompt Review", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("13-Facet Structured Story Enhancement", color = AmberGold, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Original User Idea Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Original Input Idea:", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("\"$originalPrompt\"", color = Color.White, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (isEditing) {
                    Text("Edit Enhanced Prompt:", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = currentEnhancedText,
                        onValueChange = { currentEnhancedText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
                    )
                } else {
                    // Structured Facet Cards
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            Text("Structured Cinematic Prompt:", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = currentEnhancedText,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (structuredPrompt != null) {
                            item {
                                Text("Cinematic Facets Decomposed:", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            item { FacetBadge("Subject", structuredPrompt.subject) }
                            item { FacetBadge("Character / Cast", structuredPrompt.character) }
                            item { FacetBadge("Action", structuredPrompt.action) }
                            item { FacetBadge("Location & Setting", structuredPrompt.location) }
                            item { FacetBadge("Environment", structuredPrompt.environment) }
                            item { FacetBadge("Lighting", structuredPrompt.lighting) }
                            item { FacetBadge("Camera & Motion", "${structuredPrompt.camera} (${structuredPrompt.motion})") }
                            item { FacetBadge("Lens", structuredPrompt.lens) }
                            item { FacetBadge("Composition", structuredPrompt.composition) }
                            item { FacetBadge("Atmosphere & Mood", structuredPrompt.atmosphere) }
                            item { FacetBadge("Style & Color", "${structuredPrompt.style} • ${structuredPrompt.color}") }
                            item { FacetBadge("Continuity", structuredPrompt.continuity) }
                            item { FacetBadge("Duration", structuredPrompt.duration) }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Actions: USE PROMPT, EDIT, RESET, CANCEL
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onResetToOriginal()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.8f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = { isEditing = !isEditing },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isEditing) "Preview" else "Edit", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            onUsePrompt(currentEnhancedText)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Use Prompt", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FacetBadge(label: String, value: String) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = CyberPurple.copy(alpha = 0.2f),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.width(110.dp)
        ) {
            Text(
                text = label,
                color = CyberPurple,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
