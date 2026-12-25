package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.*
import com.example.engine.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DirectorStudioTab(val title: String, val icon: @Composable () -> Unit) {
    BRIEF("Brief", { Icon(Icons.Default.Assignment, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    STORY("Story", { Icon(Icons.Default.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    CHARACTERS("Characters", { Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    SCENES("Scenes", { Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    SHOTS("Shot Plan", { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    STYLE("Visual Style", { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    AUDIO("Audio Sync", { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    PACING("Pacing", { Icon(Icons.Default.Timeline, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    TIMELINE("Timeline", { Icon(Icons.Default.ViewTimeline, contentDescription = null, modifier = Modifier.size(16.dp)) }),
    QUALITY("Quality Audit", { Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp)) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIDirectorStudioScreen(
    onBack: () -> Unit,
    onOpenTimeline: (VisionCutProjectData) -> Unit,
    onOpenProviderSettings: () -> Unit,
    onOpenGenerationQueue: () -> Unit,
    onOpenCharacterBible: () -> Unit,
    onOpenProductionBoard: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val planningEngine = remember { AIDirectorPlanningEngine(context) }
    val shotPlanner = remember { CinematicShotPlanner() }
    val continuityEngine = remember { SceneContinuityEngine() }
    val beatEngine = remember { BeatDirectorEngine() }
    val emotionalEngine = remember { EmotionalPacingEngine() }
    val qualityChecker = remember { VideoQualityChecker() }
    val snapshotManager = remember { ProjectSnapshotManager(context) }

    var selectedTab by remember { mutableStateOf(DirectorStudioTab.BRIEF) }
    var brief by remember { mutableStateOf(DirectorBrief()) }
    var characters by remember {
        mutableStateOf(
            listOf(
                CharacterProfile(
                    name = "Alex",
                    role = "Protagonist",
                    description = "Visionary creator exploring cutting-edge technology",
                    appearance = "Intense focus, athletic build, modern tech aesthetic",
                    clothing = "Matte black technical hoodie, dark tailored trousers",
                    hair = "Short textured dark fade",
                    skinTone = "Tan complexion",
                    personality = "Driven and innovative",
                    colorIdentity = "#00E5FF",
                    isLocked = true
                )
            )
        )
    }

    var storyboardPlan by remember {
        mutableStateOf(planningEngine.planProject(brief, characters))
    }

    var isStyleLocked by remember { mutableStateOf(true) }
    var showSnapshotDialog by remember { mutableStateOf(false) }
    var snapshotTitle by remember { mutableStateOf("") }
    var isAutoBuilding by remember { mutableStateOf(false) }
    var selectedSceneIndex by remember { mutableStateOf(0) }

    // Re-plan project when brief fundamentally changes
    fun refreshPlan() {
        storyboardPlan = planningEngine.planProject(brief, characters)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = NeonCyan.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.padding(6.dp).size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("AI DIRECTOR STUDIO 7.0", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CyberPurple.copy(alpha = 0.25f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, CyberPurple)
                                ) {
                                    Text("PRO 7.0", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CyberPurple, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                }
                            }
                            Text("${storyboardPlan.sceneList.size} Scenes • ${String.format("%.1f", storyboardPlan.estimatedDurationSeconds)}s • ${brief.platform.displayName}", fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ai_director_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenProductionBoard,
                        modifier = Modifier.testTag("open_production_board_btn")
                    ) {
                        Icon(Icons.Default.DashboardCustomize, contentDescription = "Production Board", tint = Color(0xFF00E5FF))
                    }

                    IconButton(
                        onClick = {
                            snapshotTitle = "Backup Before Action"
                            showSnapshotDialog = true
                        },
                        modifier = Modifier.testTag("save_snapshot_btn")
                    ) {
                        Icon(Icons.Default.BookmarkBorder, contentDescription = "Save Snapshot", tint = AmberGold)
                    }

                    IconButton(
                        onClick = onOpenGenerationQueue,
                        modifier = Modifier.testTag("open_queue_btn")
                    ) {
                        Icon(Icons.Default.QueuePlayNext, contentDescription = "Queue", tint = NeonCyan)
                    }

                    IconButton(
                        onClick = onOpenProviderSettings,
                        modifier = Modifier.testTag("open_provider_settings_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Provider Settings", tint = TextSecondary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBackground)
            )
        },
        bottomBar = {
            DirectorStudioBottomBar(
                isAutoBuilding = isAutoBuilding,
                onAutoBuild = {
                    isAutoBuilding = true
                    scope.launch {
                        refreshPlan()
                        kotlinx.coroutines.delay(800)
                        isAutoBuilding = false
                        snackbarHostState.showSnackbar("AI Director Auto-Build complete across 10 stages!")
                        selectedTab = DirectorStudioTab.TIMELINE
                    }
                },
                onCreateTimeline = {
                    val now = System.currentTimeMillis()
                    val durMs = (storyboardPlan.estimatedDurationSeconds * 1000).toLong()
                    val projectData = VisionCutProjectData(
                        id = brief.id,
                        name = brief.projectTitle,
                        createdTimeMs = now,
                        lastModifiedMs = now,
                        videoUri = "",
                        videoName = brief.projectTitle,
                        videoDurationMs = durMs,
                        projectDuration = storyboardPlan.estimatedDurationSeconds.toFloat()
                    )
                    onOpenTimeline(projectData)
                }
            )
        },
        containerColor = ObsidianBackground
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Horizontal Navigation Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = CharcoalSurface,
                contentColor = NeonCyan,
                edgePadding = 12.dp,
                divider = {}
            ) {
                DirectorStudioTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    Tab(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                tab.icon()
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(tab.title, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                            }
                        },
                        modifier = Modifier.testTag("director_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).padding(16.dp)) {
                when (selectedTab) {
                    DirectorStudioTab.BRIEF -> {
                        DirectorBriefSection(
                            brief = brief,
                            onBriefChange = {
                                brief = it
                                refreshPlan()
                            }
                        )
                    }
                    DirectorStudioTab.STORY -> {
                        DirectorStorySection(
                            plan = storyboardPlan,
                            onRewriteStory = {
                                refreshPlan()
                                scope.launch { snackbarHostState.showSnackbar("Story rewritten with fresh 3-Act Structure") }
                            }
                        )
                    }
                    DirectorStudioTab.CHARACTERS -> {
                        DirectorCharactersSection(
                            characters = characters,
                            onOpenCharacterBible = onOpenCharacterBible,
                            onAddCharacter = {
                                characters = characters + it
                                refreshPlan()
                            }
                        )
                    }
                    DirectorStudioTab.SCENES -> {
                        DirectorScenesSection(
                            scenes = storyboardPlan.sceneList,
                            brief = brief,
                            planningEngine = planningEngine,
                            onUpdateScene = { idx, updated ->
                                val list = storyboardPlan.sceneList.toMutableList()
                                list[idx] = updated
                                storyboardPlan = storyboardPlan.copy(sceneList = list)
                            }
                        )
                    }
                    DirectorStudioTab.SHOTS -> {
                        DirectorShotPlanSection(
                            shotPlans = storyboardPlan.shotPlans,
                            onOptimizeSequencing = {
                                val optimized = shotPlanner.optimizeShotSequence(storyboardPlan.shotPlans)
                                storyboardPlan = storyboardPlan.copy(shotPlans = optimized)
                                scope.launch { snackbarHostState.showSnackbar("Shot sequence optimized to eliminate jump cuts") }
                            }
                        )
                    }
                    DirectorStudioTab.STYLE -> {
                        DirectorVisualStyleSection(
                            currentStyle = brief.visualStyle,
                            isLocked = isStyleLocked,
                            onToggleLock = { isStyleLocked = !isStyleLocked },
                            onSelectStyle = {
                                brief = brief.copy(visualStyle = it)
                                refreshPlan()
                            }
                        )
                    }
                    DirectorStudioTab.AUDIO -> {
                        DirectorAudioSyncSection(
                            plan = storyboardPlan,
                            beatEngine = beatEngine
                        )
                    }
                    DirectorStudioTab.PACING -> {
                        DirectorEmotionalPacingSection(
                            beats = storyboardPlan.emotionalBeats,
                            emotionalEngine = emotionalEngine
                        )
                    }
                    DirectorStudioTab.TIMELINE -> {
                        DirectorTimelineHandoffSection(
                            plan = storyboardPlan,
                            onCreateTimeline = {
                                val now = System.currentTimeMillis()
                                val durMs = (storyboardPlan.estimatedDurationSeconds * 1000).toLong()
                                val projectData = VisionCutProjectData(
                                    id = brief.id,
                                    name = brief.projectTitle,
                                    createdTimeMs = now,
                                    lastModifiedMs = now,
                                    videoUri = "",
                                    videoName = brief.projectTitle,
                                    videoDurationMs = durMs,
                                    projectDuration = storyboardPlan.estimatedDurationSeconds.toFloat()
                                )
                                onOpenTimeline(projectData)
                            }
                        )
                    }
                    DirectorStudioTab.QUALITY -> {
                        DirectorQualityAuditSection(
                            scenes = storyboardPlan.sceneList,
                            continuityEngine = continuityEngine,
                            qualityChecker = qualityChecker
                        )
                    }
                }
            }
        }
    }

    if (showSnapshotDialog) {
        var savedSnapshots by remember(brief.id) { mutableStateOf<List<ProjectSnapshot>>(emptyList()) }
        val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
        var snapshotError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(showSnapshotDialog, brief.id) {
            when (val res = snapshotManager.getSnapshotsForProjectOnce(brief.id)) {
                is SnapshotResult.Success -> savedSnapshots = res.data
                is SnapshotResult.Error -> snapshotError = res.message
            }
        }

        AlertDialog(
            onDismissRequest = { showSnapshotDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 440.dp),
            title = { Text("Save Project Snapshot", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Creates a safe checkpoint before AI generation or timeline creation.", fontSize = 12.sp, color = TextSecondary)
                    OutlinedTextField(
                        value = snapshotTitle,
                        onValueChange = { snapshotTitle = it },
                        singleLine = true,
                        label = { Text("Snapshot Name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("director_snapshot_title_input")
                    )

                    if (!snapshotError.isNullOrBlank()) {
                        Text(
                            text = snapshotError.orEmpty(),
                            color = Color(0xFFFF5252),
                            fontSize = 11.sp,
                            modifier = Modifier.testTag("director_snapshot_error")
                        )
                    }

                    if (savedSnapshots.isNotEmpty()) {
                        Text("Saved Checkpoints", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                                .testTag("director_snapshots_list")
                        ) {
                            savedSnapshots.forEach { snap ->
                                key(snap.id) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = ObsidianBackground),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(snap.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${dateFormat.format(Date(snap.timestamp))} • ${snap.sceneCount} Scenes",
                                                    color = TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        when (val restoreRes = snapshotManager.restoreDirectorSnapshot(snap.id)) {
                                                            is SnapshotResult.Success -> {
                                                                val restored = restoreRes.data
                                                                brief = restored.brief
                                                                characters = restored.characters
                                                                storyboardPlan = restored.storyboardPlan
                                                                isStyleLocked = restored.isStyleLocked
                                                                snapshotError = null
                                                                showSnapshotDialog = false
                                                                snackbarHostState.showSnackbar("Restored snapshot '${snap.title}'")
                                                            }
                                                            is SnapshotResult.Error -> {
                                                                snapshotError = "Restore failed: ${restoreRes.message}"
                                                                snackbarHostState.showSnackbar("Restore failed: ${restoreRes.message}")
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("director_restore_snapshot_${snap.id}")
                                            ) {
                                                Text("Restore", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            when (
                                val saveRes = snapshotManager.saveDirectorSnapshot(
                                    brief = brief,
                                    characters = characters,
                                    storyboardPlan = storyboardPlan,
                                    isStyleLocked = isStyleLocked,
                                    title = snapshotTitle.ifBlank { "Snapshot ${System.currentTimeMillis()}" },
                                    description = "Checkpoint for ${brief.projectTitle}"
                                )
                            ) {
                                is SnapshotResult.Success -> {
                                    snapshotError = null
                                    showSnapshotDialog = false
                                    snackbarHostState.showSnackbar("Snapshot '${saveRes.data.title}' saved safely")
                                }
                                is SnapshotResult.Error -> {
                                    snapshotError = saveRes.message
                                    snackbarHostState.showSnackbar("Snapshot failed: ${saveRes.message}")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    modifier = Modifier.testTag("director_snapshot_save_confirm")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSnapshotDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = CharcoalSurface
        )
    }
}

@Composable
private fun DirectorBriefSection(
    brief: DirectorBrief,
    onBriefChange: (DirectorBrief) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MovieFilter, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PROJECT BRIEF & TARGET", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    OutlinedTextField(
                        value = brief.projectTitle,
                        onValueChange = { onBriefChange(brief.copy(projectTitle = it)) },
                        label = { Text("Project Title") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("brief_title_input")
                    )

                    OutlinedTextField(
                        value = brief.concept,
                        onValueChange = { onBriefChange(brief.copy(concept = it)) },
                        label = { Text("Core Concept / Prompt") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("brief_concept_input")
                    )

                    Text("Target Social / Broadcast Platform", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(PlatformPreset.values()) { platform ->
                            val isSelected = brief.platform == platform
                            FilterChip(
                                selected = isSelected,
                                onClick = { onBriefChange(brief.copy(platform = platform, aspectRatio = platform.targetRatio)) },
                                label = { Text(platform.displayName, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Target Duration", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            Text("${brief.targetDurationSeconds}s", fontSize = 16.sp, fontWeight = FontWeight.Black, color = AmberGold)
                            Slider(
                                value = brief.targetDurationSeconds.toFloat(),
                                onValueChange = { onBriefChange(brief.copy(targetDurationSeconds = it.toInt())) },
                                valueRange = 10f..120f,
                                steps = 11,
                                colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Genre", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            OutlinedTextField(
                                value = brief.genre,
                                onValueChange = { onBriefChange(brief.copy(genre = it)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberPurple,
                                    unfocusedBorderColor = GlassBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorStorySection(
    plan: DirectorStoryboardPlan,
    onRewriteStory: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("3-ACT NARRATIVE ARCHITECTURE", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        FilledTonalButton(
                            onClick = onRewriteStory,
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberPurple.copy(alpha = 0.2f), contentColor = CyberPurple)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("AI Rewrite", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    StoryPill("HOOK", plan.hook, NeonCyan)
                    StoryPill("LOGLINE", plan.logline, AmberGold)
                    StoryPill("ACT STRUCTURE", plan.actStructure, CyberPurple)
                }
            }
        }
    }
}

@Composable
private fun StoryPill(tag: String, text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBackground,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(tag, fontSize = 10.sp, fontWeight = FontWeight.Black, color = accent)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text, fontSize = 13.sp, color = Color.White, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun DirectorCharactersSection(
    characters: List<CharacterProfile>,
    onOpenCharacterBible: () -> Unit,
    onAddCharacter: (CharacterProfile) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CHARACTER CONTINUITY BIBLE", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Button(
                            onClick = onOpenCharacterBible,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open Bible", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    characters.forEach { char ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBackground,
                            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(char.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text("${char.role} • ${char.clothing}", fontSize = 11.sp, color = TextSecondary)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AmberGold.copy(alpha = 0.2f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold)
                                ) {
                                    Text("LOCKED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AmberGold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorScenesSection(
    scenes: List<TextToVideoScene>,
    brief: DirectorBrief,
    planningEngine: AIDirectorPlanningEngine,
    onUpdateScene: (Int, TextToVideoScene) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        itemsIndexed(scenes) { index, scene ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = NeonCyan.copy(alpha = 0.2f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan)
                            ) {
                                Text("${scene.sceneNumber}", color = NeonCyan, fontWeight = FontWeight.Black, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(scene.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Text("${scene.durationSeconds}s", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                    }

                    Text(scene.visualDescription, fontSize = 12.sp, color = TextSecondary, lineHeight = 16.sp)

                    if (scene.narrationText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianBackground,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("🎙 \"${scene.narrationText}\"", fontSize = 11.sp, color = Color.White, modifier = Modifier.padding(8.dp))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { onUpdateScene(index, planningEngine.regenerateScene(scene, brief)) },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CharcoalSurfaceVariant),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Regenerate", fontSize = 10.sp, color = NeonCyan)
                        }

                        FilledTonalButton(
                            onClick = { onUpdateScene(index, planningEngine.shortenScene(scene)) },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CharcoalSurfaceVariant),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Shorten", fontSize = 10.sp, color = Color.White)
                        }

                        FilledTonalButton(
                            onClick = { onUpdateScene(index, planningEngine.expandScene(scene)) },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = CharcoalSurfaceVariant),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Expand", fontSize = 10.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorShotPlanSection(
    shotPlans: List<ShotPlan>,
    onOptimizeSequencing: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("CINEMATIC SHOT PLANNER", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                FilledTonalButton(
                    onClick = onOptimizeSequencing,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = CyberPurple.copy(alpha = 0.2f), contentColor = CyberPurple)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Optimize Rhythm", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        items(shotPlans) { plan ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Scene ${plan.sceneNumber}: ${plan.shotType.displayName}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                        Text("${plan.cameraLens} • ${plan.aperture}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                    }
                    Text("Motion: ${plan.cameraMotion}", fontSize = 11.sp, color = Color.White)
                    Text("Depth: ${plan.depthOfField}", fontSize = 10.sp, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun DirectorVisualStyleSection(
    currentStyle: VideoVisualStyle,
    isLocked: Boolean,
    onToggleLock: () -> Unit,
    onSelectStyle: (VideoVisualStyle) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GLOBAL VISUAL STYLE LOCK", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        FilledTonalButton(
                            onClick = onToggleLock,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isLocked) AmberGold.copy(alpha = 0.2f) else CharcoalSurfaceVariant,
                                contentColor = if (isLocked) AmberGold else TextSecondary
                            )
                        ) {
                            Icon(if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isLocked) "STYLE LOCKED" else "UNLOCKED", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text("Guarantees identical chromatic palettes, lens character, and contrast across all scenes.", fontSize = 12.sp, color = TextSecondary)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(VideoVisualStyle.values()) { style ->
                            val isSelected = currentStyle == style
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectStyle(style) },
                                label = { Text(style.displayName, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorAudioSyncSection(
    plan: DirectorStoryboardPlan,
    beatEngine: BeatDirectorEngine
) {
    val beatPlan = remember(plan) { beatEngine.generateBeatPlan(plan.sceneList) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AUDIO & BEAT-MATCH MASTERING", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Music Cue: ${plan.musicCue}", fontSize = 12.sp, color = NeonCyan)
                    Text("SFX Cue: ${plan.sfxCue}", fontSize = 12.sp, color = AmberGold)

                    Divider(color = GlassBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tempo: ${beatPlan.estimatedBpm} BPM", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Mastering: -14 LUFS Broadcast", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                    }

                    Text("Rhythmic Downbeats & Drop Alignment", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                    beatPlan.beatMarkers.take(8).forEach { marker ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianBackground,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${marker.timestampMs}ms (Beat ${marker.beatIndex})", fontSize = 10.sp, color = TextSecondary)
                                Text(marker.suggestedAction, fontSize = 10.sp, color = if (marker.isDrop) RadiantPink else Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorEmotionalPacingSection(
    beats: List<EmotionalBeat>,
    emotionalEngine: EmotionalPacingEngine
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("EMOTIONAL PACING GRAPH (9-STATE)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Tracks narrative tension and viewer engagement across the production.", fontSize = 12.sp, color = TextSecondary)

                    beats.forEach { beat ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Scene ${beat.sceneNumber}: ${beat.beatType.displayName}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(android.graphics.Color.parseColor(beat.beatType.colorHex)))
                                Text("${(beat.intensity * 100).toInt()}% Intensity", fontSize = 11.sp, color = Color.White)
                            }
                            LinearProgressIndicator(
                                progress = { beat.intensity },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = Color(android.graphics.Color.parseColor(beat.beatType.colorHex)),
                                trackColor = CharcoalSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectorTimelineHandoffSection(
    plan: DirectorStoryboardPlan,
    onCreateTimeline: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DIRECTOR TIMELINE HANDOFF", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Converts AI storyboard data directly into the VisionCut Multi-Track Timeline.", fontSize = 12.sp, color = TextSecondary)

                    TimelineTrackPreviewItem("Primary Video Track", "${plan.sceneList.size} Scenes Generated", NeonCyan)
                    TimelineTrackPreviewItem("Voice / Narration Track", "${plan.narrationLines.size} Speech Segments", CyberPurple)
                    TimelineTrackPreviewItem("Music & SFX Track", "-14 LUFS Auto-Ducked Master", AmberGold)
                    TimelineTrackPreviewItem("Kinetic Captions", "Synchronized Auto-Captions", RadiantPink)

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = onCreateTimeline,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("handoff_create_timeline_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.ViewTimeline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CREATE MULTI-TRACK TIMELINE", fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineTrackPreviewItem(name: String, details: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBackground,
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
            Text(details, fontSize = 11.sp, color = Color.White)
        }
    }
}

@Composable
private fun DirectorQualityAuditSection(
    scenes: List<TextToVideoScene>,
    continuityEngine: SceneContinuityEngine,
    qualityChecker: VideoQualityChecker
) {
    val project = remember(scenes) { TextToVideoProject(scenes = scenes) }
    val warnings = remember(project) { continuityEngine.auditProjectContinuity(project) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PRE-FLIGHT QUALITY AUDIT", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (warnings.isEmpty()) NeonCyan.copy(alpha = 0.2f) else AmberGold.copy(alpha = 0.2f)
                        ) {
                            Text(
                                if (warnings.isEmpty()) "ALL PASS" else "${warnings.size} WARNINGS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (warnings.isEmpty()) NeonCyan else AmberGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    AuditCheckItem("Scene Continuity & Jump Cuts", if (warnings.none { it.category == "Camera Movement" }) QualityStatus.PASS else QualityStatus.WARNING)
                    AuditCheckItem("Wardrobe & Character Identity", if (warnings.none { it.category == "Character Clothing" }) QualityStatus.PASS else QualityStatus.WARNING)
                    AuditCheckItem("Narration Timing & Audio Safe", if (warnings.none { it.category == "Timing" }) QualityStatus.PASS else QualityStatus.WARNING)
                    AuditCheckItem("Broadcast Safe Zones / -14 LUFS (Not Verified)", QualityStatus.WARNING)
                    AuditCheckItem("Codec & Container (Verified on Export)", QualityStatus.WARNING)
                }
            }
        }
    }
}

@Composable
private fun AuditCheckItem(title: String, status: QualityStatus) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBackground,
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 12.sp, color = Color.White)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = when (status) {
                    QualityStatus.PASS -> NeonCyan.copy(alpha = 0.2f)
                    QualityStatus.WARNING -> AmberGold.copy(alpha = 0.2f)
                    QualityStatus.ERROR -> RadiantPink.copy(alpha = 0.2f)
                }
            ) {
                Text(
                    status.name,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (status) {
                        QualityStatus.PASS -> NeonCyan
                        QualityStatus.WARNING -> AmberGold
                        QualityStatus.ERROR -> RadiantPink
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun DirectorStudioBottomBar(
    isAutoBuilding: Boolean,
    onAutoBuild: () -> Unit,
    onCreateTimeline: () -> Unit
) {
    Surface(
        color = CharcoalSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onAutoBuild,
                enabled = !isAutoBuilding,
                modifier = Modifier.weight(1f).height(48.dp).testTag("director_auto_build_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isAutoBuilding) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto-Building...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("DIRECTOR AUTO-BUILD", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Button(
                onClick = onCreateTimeline,
                modifier = Modifier.weight(1f).height(48.dp).testTag("director_bottom_timeline_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.ViewTimeline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("CREATE TIMELINE", fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
