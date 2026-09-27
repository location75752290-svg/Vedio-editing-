package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TextToVideoScene
import com.example.ui.theme.*

enum class ComparisonViewMode {
    SIDE_BY_SIDE,
    ORIGINAL_ONLY,
    ENHANCED_ONLY
}

/**
 * BeforeAfterReviewDialog:
 * Side-by-side and toggled comparison player between Original and AI Enhanced versions of a scene.
 * Actions: PLAY BOTH, SWITCH, KEEP ORIGINAL, USE ENHANCED.
 */
@Composable
fun BeforeAfterReviewDialog(
    scene: TextToVideoScene,
    onDismiss: () -> Unit,
    onKeepOriginal: () -> Unit,
    onUseEnhanced: () -> Unit
) {
    var viewMode by remember { mutableStateOf(ComparisonViewMode.SIDE_BY_SIDE) }
    var isPlayingBoth by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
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
                        Icon(Icons.Default.Compare, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Before / After Video Review", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Scene ${scene.sceneNumber}: Original vs. AI Enhanced", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Mode Selector Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianCard, RoundedCornerShape(8.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TabButton("Side-by-Side", viewMode == ComparisonViewMode.SIDE_BY_SIDE) {
                        viewMode = ComparisonViewMode.SIDE_BY_SIDE
                    }
                    TabButton("Original", viewMode == ComparisonViewMode.ORIGINAL_ONLY) {
                        viewMode = ComparisonViewMode.ORIGINAL_ONLY
                    }
                    TabButton("AI Enhanced", viewMode == ComparisonViewMode.ENHANCED_ONLY) {
                        viewMode = ComparisonViewMode.ENHANCED_ONLY
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Video View Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when (viewMode) {
                        ComparisonViewMode.SIDE_BY_SIDE -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                // Original Side
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(Color(0xFF141416)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("ORIGINAL", color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Linear zoom • Natural balance", color = Color.White.copy(alpha = 0.4f), fontSize = 10.sp)
                                        if (isPlayingBoth) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("● Playing (1x)", color = AmberGold, fontSize = 9.sp)
                                        }
                                    }
                                }

                                VerticalDivider(color = NeonCyan, thickness = 2.dp)

                                // AI Enhanced Side
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(Color(0xFF101924)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("AI ENHANCED", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Parallax 3D • Kodak 2383 Grade", color = NeonCyan.copy(alpha = 0.7f), fontSize = 10.sp)
                                        if (isPlayingBoth) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("● Playing (1x Sync)", color = Color(0xFF00E676), fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }
                        ComparisonViewMode.ORIGINAL_ONLY -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("ORIGINAL MEDIA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Standard Render Settings", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                            }
                        }
                        ComparisonViewMode.ENHANCED_ONLY -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("AI ENHANCED CINEMATIC CUT", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("3D Parallax • Match Cut • Hollywood Grade", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Player Controls Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { isPlayingBoth = !isPlayingBoth },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPlayingBoth) "Pause Sync" else "Play Both", fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            viewMode = if (viewMode == ComparisonViewMode.ORIGINAL_ONLY) ComparisonViewMode.ENHANCED_ONLY else ComparisonViewMode.ORIGINAL_ONLY
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGold),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Switch View", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Decision Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onKeepOriginal()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Keep Original", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            onUseEnhanced()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("Use Enhanced", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) NeonCyan else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White.copy(alpha = 0.7f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 10.sp
        )
    }
}
