package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.AIFinalCutReviewEngine
import com.example.domain.engine.FinalCutCommandCenter
import com.example.domain.model.*
import com.example.engine.ExportMaster
import com.example.engine.hasLegacyGalleryWritePermission
import com.example.engine.requiredGalleryWritePermission
import com.example.ui.components.GallerySaveButton
import com.example.ui.components.GallerySaveButtonState
import com.example.ui.components.GallerySaveErrorDialog
import com.example.ui.components.GallerySaveSuccessDialog
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import kotlinx.coroutines.launch

/**
 * FinalCutStudioScreen provides the primary command deck for AI Director Studio 8.0
 * with deep narrative, visual, rhythm, audio, and platform audits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinalCutStudioScreen(
    projectId: String,
    videoUri: Uri? = null,
    onNavigateBack: () -> Unit,
    onOpenComparison: () -> Unit = {},
    onOpenProductionReport: () -> Unit = {},
    onProceedToExport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val commandCenter = remember { FinalCutCommandCenter(context) }
    val reviewEngine = remember { AIFinalCutReviewEngine() }

    val brief = remember {
        DirectorBrief(
            projectTitle = "Neo Cyber City 2099",
            concept = "Cyberpunk detective narrative",
            genre = "Sci-Fi / Thriller",
            platform = PlatformPreset.INSTAGRAM_REELS,
            visualStyle = VideoVisualStyle.CINEMATIC
        )
    }

    val sampleShots = remember {
        listOf(
            ProductionShot(
                shotId = "shot_8_1",
                projectId = projectId,
                sceneId = "scene_1",
                sceneNumber = 1,
                shotNumber = 1,
                shotType = CinematicShotType.WIDE,
                cameraMovement = CameraDirectionType.DRONE_SHOT,
                lens = "24mm Prime",
                aperture = "f/2.8",
                durationSeconds = 3.2f,
                visualPrompt = "Wide establishing shot of neon cyberpunk skyscrapers in rain.",
                status = ProductionShotStatus.APPROVED,
                approvedTakeId = "take_8_1_A"
            ),
            ProductionShot(
                shotId = "shot_8_2",
                projectId = projectId,
                sceneId = "scene_1",
                sceneNumber = 1,
                shotNumber = 2,
                shotType = CinematicShotType.MEDIUM,
                cameraMovement = CameraDirectionType.TRACKING_SHOT,
                lens = "35mm Prime",
                aperture = "f/2.0",
                durationSeconds = 2.8f,
                visualPrompt = "Medium tracking shot of detective Vance stepping into puddle.",
                status = ProductionShotStatus.APPROVED,
                approvedTakeId = "take_8_2_A"
            ),
            ProductionShot(
                shotId = "shot_8_3",
                projectId = projectId,
                sceneId = "scene_2",
                sceneNumber = 2,
                shotNumber = 1,
                shotType = CinematicShotType.CLOSE_UP,
                cameraMovement = CameraDirectionType.DOLLY_IN,
                lens = "50mm Prime",
                aperture = "f/1.8",
                durationSeconds = 2.5f,
                visualPrompt = "Close-up optic scanner reflecting cyan holographic glyphs.",
                status = ProductionShotStatus.APPROVED,
                approvedTakeId = "take_8_3_A"
            )
        )
    }

    var isAuditing by remember { mutableStateOf(false) }
    var gallerySaveState by remember { mutableStateOf(GallerySaveButtonState.IDLE) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var savedGalleryUri by remember { mutableStateOf<Uri?>(null) }
    var savedFileSizeBytes by remember { mutableLongStateOf(0L) }
    var savedDisplayName by remember { mutableStateOf("") }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var exportErrorText by remember { mutableStateOf("") }
    var showErrorDialog by remember { mutableStateOf(false) }

    fun executeGallerySave(sourceUri: Uri) {
        if (gallerySaveState == GallerySaveButtonState.SAVING) return
        coroutineScope.launch {
            gallerySaveState = GallerySaveButtonState.SAVING
            exportProgress = 0f
            val result = ExportMaster.getInstance(context).exportAndSaveToGallery(
                projectTitle = brief.projectTitle,
                inputUriString = sourceUri.toString(),
                resolution = "Source Copy",
                framerate = "Original",
                codec = "Original Stream",
                filterName = "Original",
                onProgress = { progress, _ ->
                    exportProgress = progress
                }
            )
            if (result.success && result.contentUri != null) {
                savedGalleryUri = result.contentUri
                savedFileSizeBytes = result.fileSizeBytes
                savedDisplayName = result.displayName
                gallerySaveState = GallerySaveButtonState.SUCCESS
                showSuccessDialog = true
            } else {
                exportErrorText = result.errorMessage ?: "Failed to verify video in MediaStore."
                gallerySaveState = GallerySaveButtonState.FAILURE
                showErrorDialog = true
            }
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val currentUri = videoUri
            if (currentUri != null) {
                executeGallerySave(currentUri)
            }
        } else {
            exportErrorText = "Storage permission is required to save videos to Gallery on Android 9 and below."
            gallerySaveState = GallerySaveButtonState.FAILURE
            showErrorDialog = true
        }
    }

    fun triggerSaveToGallery() {
        if (gallerySaveState == GallerySaveButtonState.SAVING) return
        val sourceUri = videoUri
        if (sourceUri == null) {
            exportErrorText = "No source video is loaded to save to Gallery. Select a valid MP4 first."
            gallerySaveState = GallerySaveButtonState.FAILURE
            showErrorDialog = true
            return
        }
        val legacyPermission = requiredGalleryWritePermission()
        if (legacyPermission != null && !hasLegacyGalleryWritePermission(context)) {
            storagePermissionLauncher.launch(legacyPermission)
            return
        }
        executeGallerySave(sourceUri)
    }

    var currentReview by remember {
        mutableStateOf(
            reviewEngine.executeFullReview(
                projectId = projectId,
                plan = null,
                shots = sampleShots,
                brief = brief,
                analysisMode = FinalCutAnalysisMode.METADATA_REVIEW
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "FINAL CUT STUDIO 8.0",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(currentReview.analysisMode.displayName, color = Color(0xFF00E5FF), fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenComparison() },
                        modifier = Modifier.testTag("final_cut_variants_nav_btn")
                    ) {
                        Icon(Icons.Default.Compare, contentDescription = "Variants", tint = Color(0xFF9D4EDD))
                    }
                    IconButton(
                        onClick = { onOpenProductionReport() },
                        modifier = Modifier.testTag("final_cut_report_nav_btn")
                    ) {
                        Icon(Icons.Default.Assignment, contentDescription = "Report", tint = Color(0xFF00E676))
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
            // 1. Project Master Header Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = Color(0xFF00E5FF).copy(alpha = 0.5f)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(brief.projectTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                Text("Platform: ${brief.platform.displayName} • 9:16 Vertical", color = TextSecondary, fontSize = 11.sp)
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when (currentReview.overallStatus) {
                                            FinalCutAuditStatus.PASS -> Color(0xFF00E676).copy(alpha = 0.2f)
                                            FinalCutAuditStatus.WARNING -> Color(0xFFFFB300).copy(alpha = 0.2f)
                                            FinalCutAuditStatus.REVIEW_REQUIRED -> Color(0xFFFF5252).copy(alpha = 0.2f)
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${currentReview.overallScore}% ${currentReview.overallStatus.displayName}",
                                    color = when (currentReview.overallStatus) {
                                        FinalCutAuditStatus.PASS -> Color(0xFF00E676)
                                        FinalCutAuditStatus.WARNING -> Color(0xFFFFB300)
                                        FinalCutAuditStatus.REVIEW_REQUIRED -> Color(0xFFFF5252)
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        // Specs Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SpecBadge("Runtime", "${sampleShots.sumOf { it.durationSeconds.toDouble() }.let { String.format("%.1f", it) }}s")
                            SpecBadge("Scenes", "${sampleShots.maxOfOrNull { it.sceneNumber } ?: 1}")
                            SpecBadge("Shots", "${sampleShots.size}")
                            SpecBadge("Audio", "-14.2 LUFS")
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    isAuditing = true
                                    currentReview = commandCenter.runFullAudit(
                                        projectId = projectId,
                                        plan = null,
                                        shots = sampleShots,
                                        brief = brief
                                    )
                                    isAuditing = false
                                    Toast.makeText(context, "Full Final Cut Audit Complete!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00E5FF),
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp).testTag("run_final_cut_audit_btn")
                        ) {
                            if (isAuditing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Auditing Timeline...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("RUN FULL FINAL CUT AUDIT", fontSize = 12.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            // 2. Multi-Section Audit Pillars
            item {
                Text("7-Pillar Studio Audit", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            item {
                AuditPillarCard("1. Story & Narrative Arc", currentReview.storyAuditSummary, FinalCutAuditStatus.PASS, Icons.Default.AutoStories, Color(0xFF00E676))
            }
            item {
                AuditPillarCard("2. Visual & Lighting Continuity", currentReview.visualContinuitySummary, FinalCutAuditStatus.PASS, Icons.Default.CameraAlt, Color(0xFF00E5FF))
            }
            item {
                AuditPillarCard("3. Rhythm & Beat Pacing", currentReview.pacingSummary, FinalCutAuditStatus.PASS, Icons.Default.Speed, Color(0xFF9D4EDD))
            }
            item {
                AuditPillarCard("4. Dialogue & Subtitle Sync", currentReview.dialogueSyncSummary, FinalCutAuditStatus.PASS, Icons.Default.Subtitles, Color(0xFFFFB300))
            }
            item {
                AuditPillarCard("5. Audio Mastering & Loudness", currentReview.audioMasterSummary, FinalCutAuditStatus.PASS, Icons.Default.GraphicEq, Color(0xFF00E5FF))
            }
            item {
                AuditPillarCard("6. Platform Safe Zones & Codec", currentReview.platformComplianceSummary, FinalCutAuditStatus.PASS, Icons.Default.PhoneAndroid, Color(0xFF00E676))
            }

            // 3. Actionable Issue Recommendations
            if (currentReview.issues.isNotEmpty()) {
                item {
                    Text("Director Recommendations (${currentReview.issues.size})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                items(currentReview.issues) { issue ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        backgroundColor = CharcoalSurface,
                        borderColor = when (issue.status) {
                            FinalCutAuditStatus.PASS -> Color(0xFF00E676).copy(alpha = 0.4f)
                            FinalCutAuditStatus.WARNING -> Color(0xFFFFB300).copy(alpha = 0.6f)
                            FinalCutAuditStatus.REVIEW_REQUIRED -> Color(0xFFFF5252).copy(alpha = 0.8f)
                        }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${issue.issueType} • Scene ${issue.sceneNumber} Shot ${issue.shotNumber}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.1f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("${(issue.confidence * 100).toInt()}% Conf", color = TextSecondary, fontSize = 9.sp)
                                }
                            }
                            Text(issue.reason, color = TextSecondary, fontSize = 11.sp)
                            Text("Proposal: ${issue.suggestedChange}", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // 4. Bottom Action Deck
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GallerySaveButton(
                        state = gallerySaveState,
                        progress = exportProgress,
                        onClick = { triggerSaveToGallery() },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        testTag = "final_cut_save_to_gallery_button"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenComparison,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CharcoalSurfaceVariant,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp).border(1.dp, Color(0xFF9D4EDD), RoundedCornerShape(12.dp))
                        ) {
                            Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF9D4EDD))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compare Variants", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val gate = commandCenter.evaluateQualityGate(sampleShots, emptyList(), 8.5f)
                                    if (gate.isReadyForExport) {
                                        Toast.makeText(context, "Quality Gate Passed! Ready for Render.", Toast.LENGTH_SHORT).show()
                                        onProceedToExport()
                                    } else {
                                        Toast.makeText(context, "Quality Gate Blocked: ${gate.blockedReasons.firstOrNull()}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00E676),
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("finalize_export_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Finalize & Export", fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }

    if (showSuccessDialog && savedGalleryUri != null) {
        GallerySaveSuccessDialog(
            contentUri = savedGalleryUri!!,
            fileSizeBytes = savedFileSizeBytes,
            displayName = savedDisplayName,
            onDismiss = { showSuccessDialog = false }
        )
    }

    if (showErrorDialog) {
        GallerySaveErrorDialog(
            errorMessage = exportErrorText,
            onRetry = { triggerSaveToGallery() },
            onDismiss = { showErrorDialog = false }
        )
    }
}

@Composable
private fun SpecBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(label, color = TextMuted, fontSize = 9.sp)
    }
}

@Composable
private fun AuditPillarCard(
    title: String,
    summary: String,
    status: FinalCutAuditStatus,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = CharcoalSurface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(summary, color = TextSecondary, fontSize = 10.sp, maxLines = 2)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when (status) {
                            FinalCutAuditStatus.PASS -> Color(0xFF00E676).copy(alpha = 0.2f)
                            FinalCutAuditStatus.WARNING -> Color(0xFFFFB300).copy(alpha = 0.2f)
                            FinalCutAuditStatus.REVIEW_REQUIRED -> Color(0xFFFF5252).copy(alpha = 0.2f)
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = status.displayName,
                    color = when (status) {
                        FinalCutAuditStatus.PASS -> Color(0xFF00E676)
                        FinalCutAuditStatus.WARNING -> Color(0xFFFFB300)
                        FinalCutAuditStatus.REVIEW_REQUIRED -> Color(0xFFFF5252)
                    },
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
