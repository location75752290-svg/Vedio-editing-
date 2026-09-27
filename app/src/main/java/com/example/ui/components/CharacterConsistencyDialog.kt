package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.example.domain.model.TtvCharacter
import com.example.engine.CharacterReferenceManager
import com.example.ui.theme.*

/**
 * CharacterConsistencyDialog:
 * Comprehensive modal for managing cast members, locking reference identity tokens,
 * uploading/generating references, and configuring prompt consistency anchors.
 */
@Composable
fun CharacterConsistencyDialog(
    characters: List<TtvCharacter>,
    onDismiss: () -> Unit,
    onUpdateCharacters: (List<TtvCharacter>) -> Unit
) {
    val charManager = remember { CharacterReferenceManager() }
    var castList by remember { mutableStateOf(characters) }
    var selectedForEdit by remember { mutableStateOf<TtvCharacter?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Character Consistency Pro", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Lock facial features, wardrobe & identity across cuts", color = CyberPurple, fontSize = 11.sp)
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Actions: Add Character & Generate Reference
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val newChar = charManager.createNewCharacter("New Character ${castList.size + 1}")
                            castList = castList + newChar
                            onUpdateCharacters(castList)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Character", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            // Quick Lock/Unlock All
                            val allLocked = castList.all { it.isLocked }
                            castList = castList.map { it.copy(isLocked = !allLocked) }
                            onUpdateCharacters(castList)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Toggle Lock All", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Character List
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(castList) { char ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (char.isLocked) CyberPurple else Color.White.copy(alpha = 0.08f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = if (char.isLocked) CyberPurple.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (char.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                                    contentDescription = null,
                                                    tint = if (char.isLocked) CyberPurple else Color.White.copy(alpha = 0.5f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(char.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                            Text("${char.age} • ${char.gender}", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                        }
                                    }

                                    // Lock/Unlock Button
                                    TextButton(
                                        onClick = {
                                            castList = castList.map { if (it.id == char.id) it.copy(isLocked = !it.isLocked) else it }
                                            onUpdateCharacters(castList)
                                        }
                                    ) {
                                        Text(
                                            text = if (char.isLocked) "LOCKED" else "UNLOCK",
                                            color = if (char.isLocked) CyberPurple else AmberGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Wardrobe: ${char.clothes}", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                                Text("Appearance: ${char.appearance}", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                                Text("Hair: ${char.hair} • Skin: ${char.skinTone}", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            // Simulate reference image generation
                                            val updated = charManager.setReferenceImage(char, "content://media/external/images/media/${char.id}")
                                            castList = castList.map { if (it.id == char.id) updated else it }
                                            onUpdateCharacters(castList)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Gen Reference", fontSize = 10.sp)
                                    }

                                    IconButton(
                                        onClick = {
                                            castList = castList.filter { it.id != char.id }
                                            onUpdateCharacters(castList)
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
