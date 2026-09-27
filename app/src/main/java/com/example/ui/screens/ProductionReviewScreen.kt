package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.domain.engine.AIDirectorReviewEngine
import com.example.domain.engine.TargetedRetakeEngine
import com.example.domain.model.*
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

/**
 * ProductionReviewScreen provides side-by-side comparison of the Director Plan vs Generated Takes,
 * multi-take selection (Take A, B, C), criteria auditing, and targeted retake workflows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductionReviewScreen(
    sceneId: String,
    shotId: String,
    onNavigateBack: () -> Unit,
    onTakeApproved: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reviewEngine = remember { AIDirectorReviewEngine() }
    val retakeEngine = remember { TargetedRetakeEngine() }

    // Mock/Active Production Shot & Takes
    val originalShot = remember {
        ProductionShot(
            shotId = if (shotId.isNotBlank()) shotId else "shot_sample_1",
            projectId = "proj_director_7",
            sceneId = if (sceneId.isNotBlank()) sceneId else "scene_1",
            sceneNumber = 1,
            shotNumber = 1,
            shotType = CinematicShotType.MEDIUM,
            cameraMovement = CameraDirectionType.TRACKING_SHOT,
            lens = "35mm Anamorphic Prime",
            aperture = "f/2.0",
            durationSeconds = 4.0f,
            visualPrompt = "Medium cinematic tracking shot of cyber detective walking down neon-lit rain alleyway, searching for android signals, blue and purple rim light.",
            status = ProductionShotStatus.READY_FOR_REVIEW
        )
    }

    var takesList by remember {
        mutableStateOf(
            listOf(
                ProductionTake(
                    takeId = "take_1_A",
                    shotId = originalShot.shotId,
                    takeLabel = "Take A",
                    provider = "VisionCut 2.5D Motion Engine",
                    model = "motion-v2.5-cinema",
                    mediaSourceType = "AI_IMAGE_MOTION",
                    durationSeconds = 4.0f,
                    resolution = "1080x1920 (9:16)",
                    directorScore = 94,
                    reviewStatus = ReviewStatus.PASS,
                    reviewNotes = "Perfect rim lighting adherence, smooth forward dolly pacing."
                ),
                ProductionTake(
                    takeId = "take_1_B",
                    shotId = originalShot.shotId,
                    takeLabel = "Take B",
                    provider = "VisionCut 2.5D Motion Engine",
                    model = "motion-v2.5-cinema",
                    mediaSourceType = "AI_IMAGE_MOTION",
                    durationSeconds = 3.8f,
                    resolution = "1080x1920 (9:16)",
                    directorScore = 82,
                    reviewStatus = ReviewStatus.WARNING,
                    reviewNotes = "Slight contrast mismatch on left background building."
                )
            )
        )
    }

    var selectedTakeIndex by remember { mutableIntStateOf(0) }
    val currentTake = takesList.getOrElse(selectedTakeIndex) { takesList.first() }

    val reviewReport = remember(currentTake) {
        reviewEngine.reviewTake(originalShot, currentTake)
    }

    var showRetakeDialog by remember { mutableStateOf(false) }
    var selectedRetakeReason by remember { mutableStateOf(RetakeReason.LIGHTING_MISMATCH) }
    var directorNoteInput by remember { mutableStateOf("") }
    var isPlayingPreview by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "DIRECTOR REVIEW MODE",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Scene ${originalShot.sceneNumber} • Shot ${originalShot.shotNumber} (${originalShot.shotType.displayName})",
                            color = Color(0xFF00E5FF),
                            fontSize = 11.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF9D4EDD).copy(alpha = 0.3f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(reviewReport.reviewMode.displayName, color = Color(0xFF9D4EDD), fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBackground)
            )
        },
        containerColor = ObsidianBackground
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Multi-Take Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Take to Evaluate:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(takesList.indices.toList()) { idx ->
                        val take = takesList[idx]
                        FilterChip(
                            selected = selectedTakeIndex == idx,
                            onClick = { selectedTakeIndex = idx },
                            label = { Text("${take.takeLabel} (${take.directorScore}%)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF00E5FF),
                                selectedLabelColor = Color.Black,
                                containerColor = CharcoalSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }

            // 2. Video Preview Screen Simulation Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0D0E15), Color(0xFF1F1B2E), Color(0xFF0D0E15))
                        )
                    )
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { isPlayingPreview = !isPlayingPreview },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = if (isPlayingPreview) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${currentTake.takeLabel} • ${currentTake.mediaSourceType} • ${currentTake.durationSeconds}s",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Score Badge in top right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when (reviewReport.status) {
                                ReviewStatus.PASS -> Color(0xFF00E676)
                                ReviewStatus.WARNING -> Color(0xFFFFB300)
                                ReviewStatus.RETAKE_REQUIRED -> Color(0xFFFF5252)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${currentTake.directorScore}% ${reviewReport.status.displayName}",
                        color = Color.Black,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // 3. Side-by-Side: Director Plan vs Generated Take
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Director Plan Column
                GlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Architecture, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("DIRECTOR PLAN", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Framing: ${originalShot.shotType.displayName}", color = TextSecondary, fontSize = 10.sp)
                        Text("Lens: ${originalShot.lens}", color = TextSecondary, fontSize = 10.sp)
                        Text("Movement: ${originalShot.cameraMovement.displayName}", color = TextSecondary, fontSize = 10.sp)
                        Text("Duration: ${originalShot.durationSeconds}s", color = TextSecondary, fontSize = 10.sp)
                    }
                }

                // Generated Take Column
                GlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFF9D4EDD), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(currentTake.takeLabel.uppercase(), color = Color(0xFF9D4EDD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Provider: ${currentTake.provider}", color = TextSecondary, fontSize = 10.sp)
                        Text("Resolution: ${currentTake.resolution}", color = TextSecondary, fontSize = 10.sp)
                        Text("Duration: ${currentTake.durationSeconds}s", color = TextSecondary, fontSize = 10.sp)
                        Text("Status: ${currentTake.validationStatus}", color = Color(0xFF00E676), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 4. Criteria Review Breakdown
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                backgroundColor = CharcoalSurface
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Director Review Audit", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(reviewReport.summary, color = TextSecondary, fontSize = 11.sp)

                    HorizontalDivider(color = GlassBorder, thickness = 0.5.dp)

                    reviewReport.criteria.forEach { crit ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (crit.passed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (crit.passed) Color(0xFF00E676) else Color(0xFFFFB300),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(crit.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(crit.details, color = TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }

            // 5. Executive Action Buttons: APPROVE, REJECT, TARGETED RETAKE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onTakeApproved(originalShot.shotId, currentTake.takeId)
                        Toast.makeText(context, "${currentTake.takeLabel} approved for timeline assembly!", Toast.LENGTH_SHORT).show()
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E676),
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.2f).height(44.dp).testTag("review_approve_take_btn")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve Take", fontSize = 12.sp, fontWeight = FontWeight.Black)
                }

                Button(
                    onClick = { showRetakeDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalSurfaceVariant,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp).border(1.dp, Color(0xFFFF5252), RoundedCornerShape(12.dp)).testTag("review_request_retake_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFF5252))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Retake", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Targeted Retake Reason Dialog
    if (showRetakeDialog) {
        AlertDialog(
            onDismissRequest = { showRetakeDialog = false },
            title = { Text("Targeted Shot Retake", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Select reason to generate an isolated, corrected prompt:", color = TextSecondary, fontSize = 12.sp)

                    RetakeReason.values().take(4).forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selectedRetakeReason == reason) Color(0xFF9D4EDD).copy(alpha = 0.25f) else Color.Transparent)
                                .border(0.8.dp, if (selectedRetakeReason == reason) Color(0xFF9D4EDD) else GlassBorder, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedRetakeReason == reason,
                                onClick = { selectedRetakeReason = reason }
                            )
                            Text(reason.title, color = Color.White, fontSize = 12.sp)
                        }
                    }

                    OutlinedTextField(
                        value = directorNoteInput,
                        onValueChange = { directorNoteInput = it },
                        label = { Text("Director Guidance Note") },
                        placeholder = { Text("e.g. Keep background, enhance blue rim light") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (revisedPrompt, _) = retakeEngine.generateRetakePrompt(
                            originalShot = originalShot,
                            reason = selectedRetakeReason,
                            directorNote = directorNoteInput
                        )
                        val newTake = retakeEngine.createRetakeTake(originalShot.shotId, takesList.size)
                        takesList = takesList + newTake
                        selectedTakeIndex = takesList.size - 1
                        showRetakeDialog = false
                        Toast.makeText(context, "Queued ${newTake.takeLabel} with targeted correction prompt.", Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black)
                ) {
                    Text("Queue Retake", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRetakeDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = CharcoalSurface
        )
    }
}
