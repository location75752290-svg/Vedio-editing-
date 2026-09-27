package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.ProductionExecutionEngine
import com.example.domain.model.*
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

/**
 * ProductionShotQueueScreen manages active and queued background generation tasks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductionShotQueueScreen(
    onNavigateBack: () -> Unit,
    onOpenReview: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val executionEngine = remember { ProductionExecutionEngine(context) }

    val brief = remember {
        DirectorBrief(
            projectTitle = "Neo Cyber City 2099",
            concept = "Cyberpunk detective narrative",
            genre = "Sci-Fi / Thriller",
            platform = PlatformPreset.INSTAGRAM_REELS,
            visualStyle = VideoVisualStyle.CINEMATIC
        )
    }

    val defaultScenes = remember {
        listOf(
            TextToVideoScene(
                id = "scene_1",
                sceneNumber = 1,
                durationSeconds = 4.0f,
                title = "Alleyway Encounter",
                visualDescription = "Rain-soaked neon alleyway with towering holographic billboards reflecting on wet asphalt.",
                narrationText = "The signal leads deeper into the undercity.",
                environment = "Neo Cyber City Lower Alley",
                lighting = "Volumetric cyan and magenta neon rim lighting",
                characterInfo = "Detective Vance in matte tech trench coat",
                musicMood = "Cyberpunk Suspense",
                cameraDirection = CameraDirectionType.TRACKING_SHOT
            ),
            TextToVideoScene(
                id = "scene_2",
                sceneNumber = 2,
                durationSeconds = 4.5f,
                title = "The Signal Discovery",
                visualDescription = "Vance activates an optic scanner, decoding pulsing holographic glyphs floating in the mist.",
                narrationText = "Encrypted biometric signature confirmed.",
                environment = "Puddle-strewn intersection",
                lighting = "Pulsing cyan light from scanner",
                characterInfo = "Detective Vance with illuminated scanner interface",
                musicMood = "Building Tension Beat",
                cameraDirection = CameraDirectionType.DOLLY_IN
            )
        )
    }

    val plan = remember {
        DirectorStoryboardPlan(
            brief = brief,
            logline = "A detective hunts a rogue courier.",
            storyArc = "Pursuit Arc",
            hook = "Encrypted footprints appear.",
            actStructure = "3-Act Cinematic Structure",
            sceneList = defaultScenes,
            shotPlans = emptyList(),
            emotionalBeats = emptyList(),
            characters = emptyList(),
            estimatedDurationSeconds = 8.5f,
            musicCue = "Cyberpunk Bass Drop",
            sfxCue = "Rain drops, neon buzz",
            dialogueLines = listOf("Hold it right there."),
            narrationLines = listOf("The undercity never sleeps.")
        )
    }

    var shotQueue by remember {
        mutableStateOf(
            executionEngine.breakDownPlanToShots(brief.id, plan, brief).first.mapIndexed { idx, shot ->
                when (idx % 4) {
                    0 -> shot.copy(status = ProductionShotStatus.APPROVED, approvedTakeId = "take_${shot.shotId}_A")
                    1 -> shot.copy(status = ProductionShotStatus.GENERATING)
                    2 -> shot.copy(status = ProductionShotStatus.READY_FOR_REVIEW)
                    else -> shot.copy(status = ProductionShotStatus.QUEUED)
                }
            }
        )
    }

    var isQueuePaused by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SHOT QUEUE",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF29B6F6).copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("${shotQueue.size} TASKS", color = Color(0xFF29B6F6), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        isQueuePaused = !isQueuePaused
                        Toast.makeText(context, if (isQueuePaused) "Queue Paused" else "Queue Resumed", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            imageVector = if (isQueuePaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = "Toggle Queue",
                            tint = if (isQueuePaused) Color(0xFF00E676) else Color(0xFFFFB300)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBackground)
            )
        },
        containerColor = ObsidianBackground
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 60.dp)
        ) {
            item {
                // Provider Status Alert Banner
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = Color(0xFF00E5FF).copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Active Engine: VisionCut 2.5D Motion Engine", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Google Veo: NOT CONFIGURED (Using local Motion Engine)", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }

            items(shotQueue) { shot ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_item_${shot.shotId}"),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = when (shot.status) {
                        ProductionShotStatus.APPROVED -> Color(0xFF00E676).copy(alpha = 0.5f)
                        ProductionShotStatus.GENERATING -> Color(0xFF9D4EDD).copy(alpha = 0.8f)
                        ProductionShotStatus.READY_FOR_REVIEW -> Color(0xFFFFB300).copy(alpha = 0.8f)
                        ProductionShotStatus.RETAKE_REQUIRED -> Color(0xFFFF5252).copy(alpha = 0.8f)
                        else -> GlassBorder
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Scene ${shot.sceneNumber} • Shot ${shot.shotNumber}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${shot.shotType.displayName} | ${shot.cameraMovement.displayName}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when (shot.status) {
                                            ProductionShotStatus.APPROVED -> Color(0xFF00E676).copy(alpha = 0.2f)
                                            ProductionShotStatus.GENERATING -> Color(0xFF9D4EDD).copy(alpha = 0.2f)
                                            ProductionShotStatus.READY_FOR_REVIEW -> Color(0xFFFFB300).copy(alpha = 0.2f)
                                            ProductionShotStatus.RETAKE_REQUIRED -> Color(0xFFFF5252).copy(alpha = 0.2f)
                                            else -> Color.White.copy(alpha = 0.1f)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = shot.status.displayName.uppercase(),
                                    color = when (shot.status) {
                                        ProductionShotStatus.APPROVED -> Color(0xFF00E676)
                                        ProductionShotStatus.GENERATING -> Color(0xFF9D4EDD)
                                        ProductionShotStatus.READY_FOR_REVIEW -> Color(0xFFFFB300)
                                        ProductionShotStatus.RETAKE_REQUIRED -> Color(0xFFFF5252)
                                        else -> TextSecondary
                                    },
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        if (shot.status == ProductionShotStatus.GENERATING) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color(0xFF9D4EDD),
                                trackColor = CharcoalSurfaceVariant
                            )
                        }

                        Text(
                            text = shot.visualPrompt,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            lineHeight = 15.sp
                        )

                        // Action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (shot.status == ProductionShotStatus.READY_FOR_REVIEW || shot.status == ProductionShotStatus.APPROVED) {
                                Button(
                                    onClick = { onOpenReview(shot.sceneId, shot.shotId) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF00E5FF),
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Open Review", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else if (shot.status == ProductionShotStatus.RETAKE_REQUIRED) {
                                Button(
                                    onClick = {
                                        shotQueue = shotQueue.map { if (it.shotId == shot.shotId) it.copy(status = ProductionShotStatus.GENERATING) else it }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFF5252),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Retry Retake", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
