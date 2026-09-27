package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * CinematicPromptBuilderCard:
 * Section 3: CINEMATIC PROMPT BUILDER
 * Structured controls for Shot, Camera, Lens, Depth, Lighting, and Style.
 * Converts chosen values into prompt instructions.
 * Displays the mandatory honesty label: "Prompted Camera Specification".
 */
@Composable
fun CinematicPromptBuilderCard(
    selectedShot: String,
    onSelectShot: (String) -> Unit,
    selectedCamera: String,
    onSelectCamera: (String) -> Unit,
    selectedLens: String,
    onSelectLens: (String) -> Unit,
    selectedDepth: String,
    onSelectDepth: (String) -> Unit,
    selectedLighting: String,
    onSelectLighting: (String) -> Unit,
    selectedStyle: String,
    onSelectStyle: (String) -> Unit,
    onApplyToPrompt: (String) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    val shots = listOf("Extreme Wide", "Wide", "Full", "Medium", "Medium Close", "Close Up", "Extreme Close", "POV", "Over Shoulder")
    val cameras = listOf("Static", "Pan", "Tilt", "Push In", "Pull Out", "Dolly", "Orbit", "Tracking", "Handheld")
    val lenses = listOf("18mm", "24mm", "35mm", "50mm", "85mm", "135mm")
    val depths = listOf("Shallow", "Medium", "Deep")
    val lightings = listOf("Natural", "Golden Hour", "Soft Studio", "Neon", "Low Key", "High Contrast", "Moonlight", "Cinematic")
    val styles = listOf("Cinematic Realistic", "Documentary", "Commercial", "Music Video", "Cyberpunk", "Fantasy", "Anime", "Vintage Film", "Minimal")

    val constructedInstruction = remember(selectedShot, selectedCamera, selectedLens, selectedDepth, selectedLighting, selectedStyle) {
        "Shot framing: $selectedShot shot on $selectedLens prime lens with $selectedDepth depth of field, $selectedCamera movement, $selectedLighting lighting, graded in $selectedStyle aesthetic."
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = CyberPurple, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Cinematic Prompt Builder", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Prompted Camera Specification (AI Instruction)", color = CyberPurple, fontSize = 10.sp)
                    }
                }
                TextButton(onClick = { isExpanded = !isExpanded }) {
                    Text(if (isExpanded) "Hide" else "Customize", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(10.dp))

                // Honesty label banner
                Surface(
                    color = ObsidianBackground,
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Honesty Notice: These settings form a Prompted Camera Specification for the AI text-to-video model; they do not represent physical camera optical sensor metadata.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 9.sp,
                            lineHeight = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 1. SHOT
                ControlRow("SHOT", shots, selectedShot, onSelectShot)

                // 2. CAMERA
                ControlRow("CAMERA", cameras, selectedCamera, onSelectCamera)

                // 3. LENS
                ControlRow("LENS", lenses, selectedLens, onSelectLens)

                // 4. DEPTH
                ControlRow("DEPTH", depths, selectedDepth, onSelectDepth)

                // 5. LIGHTING
                ControlRow("LIGHTING", lightings, selectedLighting, onSelectLighting)

                // 6. STYLE
                ControlRow("STYLE", styles, selectedStyle, onSelectStyle)

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { onApplyToPrompt(constructedInstruction) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Cinematic Camera To Script", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ControlRow(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(3.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(options) { opt ->
                val isSelected = selected == opt
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) CyberPurple.copy(alpha = 0.3f) else ObsidianCardAlt,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) CyberPurple else Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.clickable { onSelect(opt) }
                ) {
                    Text(
                        text = opt,
                        color = if (isSelected) NeonCyan else Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
