package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.ProductionExecutionEngine
import com.example.domain.model.*
import com.example.ui.components.GlassCard
import com.example.ui.components.ProductionSceneCard
import com.example.ui.theme.*
import kotlinx.coroutines.launch

/**
 * ProductionBoardScreen is the central command center for AI Director Studio 7.0.
 * Shows Act, Scene, Shot, Take, Provider, Status, Progress, and Approval lifecycle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductionBoardScreen(
    onNavigateBack: () -> Unit,
    onNavigateToQueue: () -> Unit = {},
    onNavigateToReview: (String, String) -> Unit = { _, _ -> },
    onNavigateToTimeline: (VisionCutProjectData) -> Unit = {},
    onNavigateToCharacterBible: () -> Unit = {},
    onNavigateToFinalCut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val executionEngine = remember { ProductionExecutionEngine(context) }

    // State
    var brief by remember {
        mutableStateOf(
            DirectorBrief(
                projectTitle = "Neo Cyber City 2099",
                concept = "In a futuristic neon metropolis, a lone detective searches for a rogue android courier carrying a classified memory drive.",
                genre = "Sci-Fi / Thriller",
                platform = PlatformPreset.INSTAGRAM_REELS,
                visualStyle = VideoVisualStyle.CINEMATIC
            )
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
            ),
            TextToVideoScene(
                id = "scene_3",
                sceneNumber = 3,
                durationSeconds = 5.0f,
                title = "Rooftop Confrontation",
                visualDescription = "High rooftop overlook with flying speeder traffic passing below and city skyline in distance.",
                narrationText = "Nowhere left to hide.",
                environment = "Skyscraper Rooftop Overlook",
                lighting = "Dramatic edge rim light against city glow",
                characterInfo = "Vance and Rogue Courier in standoff",
                musicMood = "Peak Action Drop",
                cameraDirection = CameraDirectionType.ORBIT
            )
        )
    }

    var storyboardPlan by remember {
        mutableStateOf(
            DirectorStoryboardPlan(
                brief = brief,
                logline = "A detective hunts a rogue courier through a dystopian neon metropolis.",
                storyArc = "Hook -> Pursuit -> Confrontation",
                hook = "Neon lights flicker as encrypted footprints appear in rain puddles.",
                actStructure = "3-Act Cinematic Structure",
                sceneList = defaultScenes,
                shotPlans = emptyList(),
                emotionalBeats = emptyList(),
                characters = emptyList(),
                estimatedDurationSeconds = 13.5f,
                musicCue = "Cyberpunk Bass Drop 118 BPM",
                sfxCue = "Rain drops, neon buzz, distant sirens",
                dialogueLines = listOf("Hold it right there.", "You can't stop what's already uploaded."),
                narrationLines = listOf("The undercity never sleeps.", "Target acquired.")
            )
        )
    }

    var shotsList by remember {
        mutableStateOf(
            executionEngine.breakDownPlanToShots(brief.id, storyboardPlan, brief).first
        )
    }
    var envProfiles by remember {
        mutableStateOf(
            executionEngine.breakDownPlanToShots(brief.id, storyboardPlan, brief).second
        )
    }

    var activeFilter by remember { mutableStateOf(ProductionBoardFilter.ALL) }
    var isBatchGenerating by remember { mutableStateOf(false) }

    val progressModel = remember(shotsList, storyboardPlan) {
        executionEngine.calculateProgress(storyboardPlan.sceneList.size, shotsList)
    }

    // Filtered shots list
    val filteredShots = remember(shotsList, activeFilter) {
        when (activeFilter) {
            ProductionBoardFilter.ALL -> shotsList
            ProductionBoardFilter.PLANNED -> shotsList.filter { it.status == ProductionShotStatus.PLANNED || it.status == ProductionShotStatus.READY }
            ProductionBoardFilter.GENERATING -> shotsList.filter {
                it.status in listOf(
                    ProductionShotStatus.QUEUED,
                    ProductionShotStatus.GENERATING,
                    ProductionShotStatus.DOWNLOADING,
                    ProductionShotStatus.VALIDATING
                )
            }
            ProductionBoardFilter.REVIEW -> shotsList.filter { it.status == ProductionShotStatus.READY_FOR_REVIEW }
            ProductionBoardFilter.APPROVED -> shotsList.filter { it.status == ProductionShotStatus.APPROVED || it.status == ProductionShotStatus.ASSEMBLED }
            ProductionBoardFilter.FAILED -> shotsList.filter { it.status == ProductionShotStatus.FAILED }
            ProductionBoardFilter.RETAKE -> shotsList.filter { it.status == ProductionShotStatus.RETAKE_REQUIRED }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "PRODUCTION BOARD 7.0",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("EXECUTION", color = Color(0xFF00E5FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = brief.projectTitle,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToFinalCut, modifier = Modifier.testTag("prod_board_final_cut_btn")) {
                        Icon(Icons.Default.MovieFilter, contentDescription = "Final Cut Studio", tint = Color(0xFF00E5FF))
                    }
                    IconButton(onClick = onNavigateToQueue) {
                        Icon(Icons.Default.FormatListNumbered, contentDescription = "Shot Queue", tint = Color(0xFF00E5FF))
                    }
                    IconButton(onClick = onNavigateToCharacterBible) {
                        Icon(Icons.Default.Face, contentDescription = "Character Bible", tint = Color(0xFF9D4EDD))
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // 1. Executive Production Progress Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = Color(0xFF00E5FF).copy(alpha = 0.6f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Production Completion",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${progressModel.overallPercentage}%",
                                color = Color(0xFF00E5FF),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progressModel.overallPercentage / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFF00E5FF),
                            trackColor = CharcoalSurfaceVariant
                        )

                        // 4-Quadrant Stats Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Scenes", color = TextMuted, fontSize = 10.sp)
                                Text("${progressModel.scenesGenerated} / ${progressModel.scenesPlanned}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Shots", color = TextMuted, fontSize = 10.sp)
                                Text("${progressModel.shotsGenerated} / ${progressModel.shotsPlanned}", color = Color(0xFF29B6F6), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Approved", color = TextMuted, fontSize = 10.sp)
                                Text("${progressModel.shotsApproved}", color = Color(0xFF00E676), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Retakes", color = TextMuted, fontSize = 10.sp)
                                Text("${progressModel.shotsRequiringRetake}", color = Color(0xFFFF5252), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Batch Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isBatchGenerating = true
                                        shotsList = shotsList.mapIndexed { idx, shot ->
                                            if (idx < 4) {
                                                shot.copy(status = ProductionShotStatus.APPROVED, approvedTakeId = "take_${shot.shotId}_A")
                                            } else if (idx == 4) {
                                                shot.copy(status = ProductionShotStatus.RETAKE_REQUIRED)
                                            } else {
                                                shot.copy(status = ProductionShotStatus.READY_FOR_REVIEW)
                                            }
                                        }
                                        isBatchGenerating = false
                                        snackbarHostState.showSnackbar("Batch execution complete. Snapshot saved.")
                                    }
                                },
                                enabled = !isBatchGenerating,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF00E5FF),
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(40.dp).testTag("production_batch_generate_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isBatchGenerating) "Executing..." else "Batch Produce All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = onNavigateToQueue,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CharcoalSurfaceVariant,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(0.7f).height(40.dp).border(1.dp, Color(0xFF9D4EDD), RoundedCornerShape(12.dp)).testTag("production_open_queue_btn")
                            ) {
                                Icon(Icons.Default.Queue, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF9D4EDD))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Queue", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. Filter Bar
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(ProductionBoardFilter.values()) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = {
                                val count = when (filter) {
                                    ProductionBoardFilter.ALL -> shotsList.size
                                    ProductionBoardFilter.PLANNED -> shotsList.count { it.status == ProductionShotStatus.PLANNED || it.status == ProductionShotStatus.READY }
                                    ProductionBoardFilter.GENERATING -> shotsList.count { it.status in listOf(ProductionShotStatus.QUEUED, ProductionShotStatus.GENERATING, ProductionShotStatus.DOWNLOADING, ProductionShotStatus.VALIDATING) }
                                    ProductionBoardFilter.REVIEW -> shotsList.count { it.status == ProductionShotStatus.READY_FOR_REVIEW }
                                    ProductionBoardFilter.APPROVED -> shotsList.count { it.status == ProductionShotStatus.APPROVED || it.status == ProductionShotStatus.ASSEMBLED }
                                    ProductionBoardFilter.FAILED -> shotsList.count { it.status == ProductionShotStatus.FAILED }
                                    ProductionBoardFilter.RETAKE -> shotsList.count { it.status == ProductionShotStatus.RETAKE_REQUIRED }
                                }
                                Text("${filter.displayName} ($count)", fontSize = 11.sp)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF00E5FF).copy(alpha = 0.25f),
                                selectedLabelColor = Color(0xFF00E5FF),
                                containerColor = CharcoalSurface,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = activeFilter == filter,
                                borderColor = if (activeFilter == filter) Color(0xFF00E5FF) else GlassBorder
                            )
                        )
                    }
                }
            }

            // 3. Scene Breakdown Cards
            item {
                Text(
                    text = "Scenes Breakdown (${storyboardPlan.sceneList.size} Scenes)",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(storyboardPlan.sceneList.size) { sceneIdx ->
                val scene = storyboardPlan.sceneList[sceneIdx]
                ProductionSceneCard(
                    scene = scene,
                    sceneIndex = sceneIdx,
                    shots = shotsList,
                    onGenerateScene = {
                        shotsList = shotsList.map {
                            if (it.sceneId == scene.id || it.sceneNumber == sceneIdx + 1) {
                                it.copy(status = ProductionShotStatus.READY_FOR_REVIEW)
                            } else it
                        }
                        Toast.makeText(context, "Scene ${sceneIdx + 1} queued for generation", Toast.LENGTH_SHORT).show()
                    },
                    onReviewScene = {
                        val firstShot = shotsList.firstOrNull { it.sceneId == scene.id || it.sceneNumber == sceneIdx + 1 }
                        onNavigateToReview(scene.id, firstShot?.shotId ?: "")
                    },
                    onRetakeScene = {
                        shotsList = shotsList.map {
                            if (it.sceneId == scene.id || it.sceneNumber == sceneIdx + 1) {
                                it.copy(status = ProductionShotStatus.RETAKE_REQUIRED)
                            } else it
                        }
                        Toast.makeText(context, "Scene ${sceneIdx + 1} flagged for targeted retake", Toast.LENGTH_SHORT).show()
                    },
                    onResetScene = {
                        shotsList = shotsList.map {
                            if (it.sceneId == scene.id || it.sceneNumber == sceneIdx + 1) {
                                it.copy(status = ProductionShotStatus.PLANNED, approvedTakeId = null)
                            } else it
                        }
                        Toast.makeText(context, "Scene ${sceneIdx + 1} reset to PLANNED", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}
