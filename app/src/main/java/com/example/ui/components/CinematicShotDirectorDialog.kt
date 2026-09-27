package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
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
import com.example.engine.CinematicShotDirectorEngine
import com.example.engine.CinematicShotDirectorEngine.ApertureSim
import com.example.engine.CinematicShotDirectorEngine.CameraMotionType
import com.example.engine.CinematicShotDirectorEngine.CinematicLens
import com.example.engine.CinematicShotDirectorEngine.CinematicShotConfig
import com.example.engine.CinematicShotDirectorEngine.CinematicShotType
import com.example.ui.theme.*

/**
 * CinematicShotDirectorDialog:
 * Comprehensive manual override and inspection dialog for cinematic camera parameters:
 * - 15 Shot Types (Extreme Wide, Wide, Medium Wide, Medium, Medium Close, Close Up, Extreme Close Up, Over Shoulder, POV, Low Angle, High Angle, Top Down, Dutch Angle, Tracking Shot, Establishing Shot)
 * - 7 Cinematic Lenses (18mm, 24mm, 28mm, 35mm, 50mm, 85mm, 135mm)
 * - 14 Camera Motions (Static, Push In, Pull Out, Dolly, Orbit, Pan, Tilt, Tracking, Crane, Handheld, Drone, Slow Zoom, Fast Zoom, Arc)
 * - Aperture & Bokeh Intensity
 * - Composition & Framing
 * - Honesty labeling: "Prompted Camera Specification"
 */
@Composable
fun CinematicShotDirectorDialog(
    scene: TextToVideoScene,
    sceneIndex: Int,
    totalScenes: Int,
    onDismiss: () -> Unit,
    onApplyConfig: (CinematicShotConfig) -> Unit
) {
    val initialConfig = remember {
        CinematicShotDirectorEngine.analyzeAndRecommendShot(scene, sceneIndex, totalScenes)
    }

    var selectedShotType by remember { mutableStateOf(initialConfig.shotType) }
    var selectedLens by remember { mutableStateOf(initialConfig.lens) }
    var selectedMotion by remember { mutableStateOf(initialConfig.motionType) }
    var selectedAperture by remember { mutableStateOf(initialConfig.aperture) }
    var bokehIntensity by remember { mutableStateOf(initialConfig.bokehIntensityPercent) }
    var cameraAngle by remember { mutableStateOf(initialConfig.cameraAngle) }
    var framing by remember { mutableStateOf(initialConfig.framing) }
    var composition by remember { mutableStateOf(initialConfig.composition) }
    var lighting by remember { mutableStateOf(initialConfig.lighting) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .padding(6.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Cinematic Shot Director", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Scene ${scene.sceneNumber}: Lens, Rig & Camera Movement", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Honesty Specification Badge
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCardAlt),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("Prompted Camera Specification", color = AmberGold, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            Text("Engine formats precise optical parameters into generation conditioning prompts.", color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 1. Shot Type (15 types)
                Text("SHOT FRAMING TYPE", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CinematicShotType.values().forEach { shotType ->
                        FilterChip(
                            selected = selectedShotType == shotType,
                            onClick = { selectedShotType = shotType },
                            label = { Text(shotType.displayName, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan,
                                selectedLabelColor = Color.Black,
                                containerColor = ObsidianCard,
                                labelColor = Color.White.copy(alpha = 0.8f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Cinematic Lens System (18mm to 135mm)
                Text("CINEMATIC LENS SYSTEM", color = CyberPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CinematicLens.values().forEach { lens ->
                        FilterChip(
                            selected = selectedLens == lens,
                            onClick = { selectedLens = lens },
                            label = { Text("${lens.focalLength} (${lens.fieldOfView})", fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberPurple,
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianCard,
                                labelColor = Color.White.copy(alpha = 0.8f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(selectedLens.description, color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)

                Spacer(modifier = Modifier.height(12.dp))

                // 3. Camera Motion Director (14 motions)
                Text("CAMERA MOTION DIRECTOR", color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CameraMotionType.values().forEach { motion ->
                        FilterChip(
                            selected = selectedMotion == motion,
                            onClick = { selectedMotion = motion },
                            label = { Text(motion.displayName, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberGold,
                                selectedLabelColor = Color.Black,
                                containerColor = ObsidianCard,
                                labelColor = Color.White.copy(alpha = 0.8f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(selectedMotion.visualPrompt, color = Color.White.copy(alpha = 0.6f), fontSize = 9.sp)

                Spacer(modifier = Modifier.height(12.dp))

                // 4. Aperture & Bokeh Simulation
                Text("APERTURE & BOKEH SIMULATION", color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ApertureSim.values().forEach { ap ->
                        FilterChip(
                            selected = selectedAperture == ap,
                            onClick = { selectedAperture = ap },
                            label = { Text(ap.fStop, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF00E676),
                                selectedLabelColor = Color.Black,
                                containerColor = ObsidianCard,
                                labelColor = Color.White.copy(alpha = 0.8f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bokeh Intensity:", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                    Text("$bokehIntensity%", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
                Slider(
                    value = bokehIntensity.toFloat(),
                    onValueChange = { bokehIntensity = it.toInt() },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF00E676),
                        activeTrackColor = Color(0xFF00E676)
                    ),
                    modifier = Modifier.height(28.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 5. Lighting & Composition Summary
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("LIGHTING:", color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(lighting, color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("COMPOSITION:", color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(composition, color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                        Text("Cancel", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            val config = CinematicShotConfig(
                                shotType = selectedShotType,
                                cameraAngle = cameraAngle,
                                lens = selectedLens,
                                aperture = selectedAperture,
                                bokehIntensityPercent = bokehIntensity,
                                motionType = selectedMotion,
                                framing = framing,
                                composition = composition,
                                lighting = lighting,
                                isManualOverride = true
                            )
                            onApplyConfig(config)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Apply Camera Rig", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
