package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.TextToVideoScene
import com.example.ui.theme.*

data class AlternativeCameraOption(
    val title: String,
    val direction: CameraDirectionType,
    val lens: String,
    val motionSpeed: String,
    val description: String
)

/**
 * SceneAlternativeDialog:
 * Allows creators to generate meaningful visual camera alternatives for a scene
 * while strictly preserving Character, Location, Narrative, and Style.
 */
@Composable
fun SceneAlternativeDialog(
    scene: TextToVideoScene,
    onDismiss: () -> Unit,
    onSelectAlternative: (CameraDirectionType, String, String) -> Unit
) {
    val options = listOf(
        AlternativeCameraOption(
            title = "Continuous 360 Orbit",
            direction = CameraDirectionType.ORBIT,
            lens = "50mm Prime",
            motionSpeed = "Slow",
            description = "Sweeping circular orbit circling the subject, revealing 3D spatial depth and room geometry."
        ),
        AlternativeCameraOption(
            title = "Cinematic Horizontal Pan",
            direction = CameraDirectionType.PAN_LEFT,
            lens = "35mm Prime",
            motionSpeed = "Medium",
            description = "Smooth lateral pan across workspace details, following subject focus."
        ),
        AlternativeCameraOption(
            title = "Heroic Low-Angle Push-In",
            direction = CameraDirectionType.LOW_ANGLE,
            lens = "24mm Wide",
            motionSpeed = "Slow",
            description = "Looking up from low desk level, emphasizing stature, focus, and commanding determination."
        ),
        AlternativeCameraOption(
            title = "Organic Handheld Tracking",
            direction = CameraDirectionType.HANDHELD,
            lens = "35mm Prime",
            motionSpeed = "Natural",
            description = "Realistic human-operated camera with subtle organic breathing and kinetic presence."
        ),
        AlternativeCameraOption(
            title = "Dramatic Dolly Pull-Out",
            direction = CameraDirectionType.DOLLY_OUT,
            lens = "50mm Prime",
            motionSpeed = "Slow",
            description = "Slowly retreating camera revealing environmental scale and solitude."
        )
    ).filter { it.direction != scene.cameraDirection }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Alternative Camera Angles", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Scene 0${scene.sceneNumber} • Preserve Character & Environment", color = CyberPurple, fontSize = 11.sp)
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(options) { opt ->
                        Card(
                            onClick = {
                                onSelectAlternative(opt.direction, opt.lens, opt.motionSpeed)
                            },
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
                                    Text(opt.title, color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("${opt.lens} • ${opt.motionSpeed}", color = AmberGold, fontSize = 10.sp)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(opt.description, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
