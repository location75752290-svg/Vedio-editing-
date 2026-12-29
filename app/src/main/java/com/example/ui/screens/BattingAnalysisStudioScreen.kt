package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.*
import com.example.domain.repository.CricketMediaValidationState
import com.example.ui.components.CricketPlaybackControlsBar
import com.example.ui.components.CricketSaveStatusObserver
import com.example.ui.components.CricketVideoPlayerPanel
import com.example.ui.components.clampCricketFrameStep
import com.example.ui.theme.*
import com.example.ui.viewmodel.CricketProViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattingAnalysisStudioScreen(
    matchId: String,
    onNavigateBack: () -> Unit,
    viewModel: CricketProViewModel? = null,
    initialPlayerId: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPersisted = viewModel != null

    BackHandler(onBack = onNavigateBack)
    CricketSaveStatusObserver(viewModel)

    LaunchedEffect(matchId, viewModel) {
        viewModel?.selectActiveMatch(matchId)
    }

    val players = if (viewModel != null) viewModel.players.collectAsStateWithLifecycle().value else emptyList()
    val savedSessions = if (viewModel != null) viewModel.battingSessions.collectAsStateWithLifecycle().value else emptyList()

    var activeSubTab by remember { mutableStateOf("video") }
    var hydratedSessionId by remember { mutableStateOf<String?>(null) }

    var session by remember(matchId, initialPlayerId) {
        mutableStateOf(
            BattingAnalysisSession(
                matchId = matchId,
                playerId = initialPlayerId.orEmpty(),
                smartObservations = emptyList()
            )
        )
    }

    // Hydrate from Room v7 once existing sessions load for this match
    LaunchedEffect(savedSessions, matchId) {
        val existing = savedSessions.firstOrNull { initialPlayerId.isNullOrBlank() || it.playerId == initialPlayerId }
            ?: savedSessions.firstOrNull()
        if (existing != null && hydratedSessionId == null) {
            session = existing
            hydratedSessionId = existing.sessionId
        }
    }

    var newManualObservation by remember { mutableStateOf("") }
    var primaryVideoUri by remember(session.videoUriString) {
        mutableStateOf(session.videoUriString.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() })
    }
    var comparisonVideoUri by remember(session.comparisonVideoUriString) {
        mutableStateOf(session.comparisonVideoUriString.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() })
    }
    var isSideBySideActive by remember { mutableStateOf(false) }
    var isSyncEnabled by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var currentFrameMs by remember { mutableLongStateOf(0L) }
    var comparisonFrameMs by remember { mutableLongStateOf(0L) }
    var lastDriftCorrectionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }
    var comparisonDurationMs by remember { mutableLongStateOf(0L) }
    var seekNonce by remember { mutableLongStateOf(0L) }
    var primarySeekRequest by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var comparisonSeekRequest by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var primaryValidation by remember { mutableStateOf<CricketMediaValidationState?>(null) }
    var comparisonValidation by remember { mutableStateOf<CricketMediaValidationState?>(null) }
    var pendingDeleteAnnotation by remember { mutableStateOf<BattingAnnotationItem?>(null) }
    var pendingDeleteObservation by remember { mutableStateOf<Pair<Int, String>?>(null) }

    LaunchedEffect(primaryVideoUri, viewModel) {
        val uriStr = primaryVideoUri?.toString()
        primaryValidation = if (uriStr.isNullOrBlank() || viewModel == null) null else viewModel.validateMediaUriDirect(uriStr)
    }
    LaunchedEffect(comparisonVideoUri, viewModel) {
        val uriStr = comparisonVideoUri?.toString()
        comparisonValidation = if (uriStr.isNullOrBlank() || viewModel == null) null else viewModel.validateMediaUriDirect(uriStr)
    }

    var selectedAnnotationTool by remember { mutableStateOf("Line") }
    var newAnnotationNote by remember { mutableStateOf("") }

    val primaryVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val effectiveUri = if (viewModel != null) {
                    val result = viewModel.persistOrCopyMediaUri(uri, preferredSubdir = "cricket")
                    if (!result.isPersisted) {
                        Toast.makeText(
                            context,
                            result.warningMessage ?: "Could not persist video access safely. Refusing to attach temporary URI.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    result.warningMessage?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    result.effectiveUri
                } else {
                    val persisted = com.example.engine.MediaUriManager.tryTakePersistableReadPermission(context, uri)
                    if (!persisted) {
                        Toast.makeText(context, "Temporary video URI loaded (permission not persisted).", Toast.LENGTH_SHORT).show()
                    }
                    uri
                }
                primaryVideoUri = effectiveUri
                isPlaying = false
                currentFrameMs = 0L
                totalDurationMs = 0L
                session = session.copy(videoUriString = effectiveUri.toString())
                Toast.makeText(context, "Loaded primary batting clip.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val comparisonVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val effectiveUri = if (viewModel != null) {
                    val result = viewModel.persistOrCopyMediaUri(uri, preferredSubdir = "cricket")
                    if (!result.isPersisted) {
                        Toast.makeText(
                            context,
                            result.warningMessage ?: "Could not persist comparison video access safely.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    result.warningMessage?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    result.effectiveUri
                } else {
                    val persisted = com.example.engine.MediaUriManager.tryTakePersistableReadPermission(context, uri)
                    if (!persisted) {
                        Toast.makeText(context, "Temporary comparison URI loaded (permission not persisted).", Toast.LENGTH_SHORT).show()
                    }
                    uri
                }
                comparisonVideoUri = effectiveUri
                isPlaying = false
                comparisonDurationMs = 0L
                session = session.copy(comparisonVideoUriString = effectiveUri.toString())
                isSideBySideActive = true
                Toast.makeText(context, "Loaded comparison batting clip.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("batting_analysis_studio_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ElectricBlue, RadiantPink))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SportsCricket, contentDescription = null, tint = Color.White)
                    }
                    Column {
                        Text("BATTING ANALYSIS STUDIO", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Match ID: $matchId • ${if (isPersisted) "Room v7" else "Session Only"}", color = TextSecondary, fontSize = 11.sp)
                    }
                }
                if (isPersisted) {
                    IconButton(
                        onClick = {
                            viewModel?.saveBattingSession(session)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("save_batting_session_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save Batting Session", tint = ElectricBlue)
                    }
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_batting_studio")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            // Linked Player Selector
            if (players.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Player:", color = TextSecondary, fontSize = 11.sp)
                    players.forEach { player ->
                        FilterChip(
                            selected = session.playerId == player.playerId,
                            onClick = { session = session.copy(playerId = player.playerId) },
                            label = { Text(player.playerName, fontSize = 11.sp) },
                            modifier = Modifier.testTag("batting_player_chip_${player.playerId}")
                        )
                    }
                }
            }

            // Navigation Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "video" to "Video & Frame",
                    "technique" to "Technique",
                    "shot" to "Shot Class",
                    "annotations" to "Annotations",
                    "assistant" to "Notes"
                ).forEach { (id, label) ->
                    val selected = activeSubTab == id
                    FilterChip(
                        selected = selected,
                        onClick = { activeSubTab = id },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("batting_tab_$id")
                    )
                }
            }

            HorizontalDivider(color = GlassBorder)

            when (activeSubTab) {
                "video" -> {
                    val hasPrimaryMedia = primaryVideoUri != null && primaryValidation !is CricketMediaValidationState.MissingOrUnreadable
                    val hasComparisonMedia = comparisonVideoUri != null && comparisonValidation !is CricketMediaValidationState.MissingOrUnreadable
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(230.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CricketVideoPlayerPanel(
                                uri = primaryVideoUri,
                                label = "Primary Clip",
                                accentColor = ElectricBlue,
                                isPlaying = isPlaying && hasPrimaryMedia,
                                playbackSpeed = playbackSpeed,
                                seekRequest = primarySeekRequest,
                                validationState = primaryValidation,
                                onIsPlayingChanged = { playing -> isPlaying = playing },
                                onPositionChanged = { pos ->
                                    currentFrameMs = pos
                                    if (isSideBySideActive && isSyncEnabled && isPlaying && hasComparisonMedia) {
                                        val target = pos.coerceAtMost(comparisonDurationMs.takeIf { it > 0L } ?: pos)
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        if (kotlin.math.abs(comparisonFrameMs - target) > 120L && now - lastDriftCorrectionMs > 350L) {
                                            lastDriftCorrectionMs = now
                                            comparisonSeekRequest = (++seekNonce) to target
                                        }
                                    }
                                },
                                onDurationKnown = { dur -> totalDurationMs = dur },
                                onPickVideo = { primaryVideoLauncher.launch(arrayOf("video/*")) },
                                onError = { msg -> Toast.makeText(context, "Primary clip error: $msg", Toast.LENGTH_SHORT).show() },
                                testTagPrefix = "batting_primary_player",
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )

                            if (isSideBySideActive) {
                                CricketVideoPlayerPanel(
                                    uri = comparisonVideoUri,
                                    label = "Comparison",
                                    accentColor = RadiantPink,
                                    isPlaying = isPlaying && (isSyncEnabled || !hasPrimaryMedia) && hasComparisonMedia,
                                    playbackSpeed = playbackSpeed,
                                    seekRequest = comparisonSeekRequest,
                                    validationState = comparisonValidation,
                                    onIsPlayingChanged = { playing ->
                                        if (!hasPrimaryMedia) isPlaying = playing
                                    },
                                    onPositionChanged = { pos ->
                                        comparisonFrameMs = pos
                                        if (!hasPrimaryMedia) currentFrameMs = pos
                                    },
                                    onDurationKnown = { dur -> comparisonDurationMs = dur },
                                    onPickVideo = { comparisonVideoLauncher.launch(arrayOf("video/*")) },
                                    onError = { msg -> Toast.makeText(context, "Comparison clip error: $msg", Toast.LENGTH_SHORT).show() },
                                    testTagPrefix = "batting_comparison_player",
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }

                        val effectiveDurationMs = maxOf(totalDurationMs, if (isSideBySideActive && isSyncEnabled) comparisonDurationMs else 0L)
                        val dispatchSeek: (Long) -> Unit = { targetMs ->
                            val clamped = targetMs.coerceIn(0L, effectiveDurationMs.coerceAtLeast(0L))
                            currentFrameMs = clamped
                            val nonce = ++seekNonce
                            primarySeekRequest = nonce to clamped
                            if (isSideBySideActive && isSyncEnabled) {
                                comparisonSeekRequest = nonce to clamped.coerceAtMost(comparisonDurationMs.takeIf { it > 0L } ?: clamped)
                            }
                        }

                        CricketPlaybackControlsBar(
                            title = "SLOW MOTION & FRAME NAVIGATION",
                            accentColor = ElectricBlue,
                            hasMedia = hasPrimaryMedia || (isSideBySideActive && hasComparisonMedia),
                            isPlaying = isPlaying,
                            currentPositionMs = currentFrameMs,
                            durationMs = effectiveDurationMs,
                            playbackSpeed = playbackSpeed,
                            onTogglePlayPause = { isPlaying = !isPlaying },
                            onSeekTo = dispatchSeek,
                            onStepFrame = { delta ->
                                isPlaying = false
                                dispatchSeek(clampCricketFrameStep(currentFrameMs, delta, effectiveDurationMs))
                            },
                            onSpeedSelected = { speed -> playbackSpeed = speed },
                            testTagPrefix = "batting_controls",
                            extraControls = {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { isSideBySideActive = !isSideBySideActive },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("batting_side_by_side_btn")
                                    ) {
                                        Text(if (isSideBySideActive) "Single View" else "Side-by-Side", fontSize = 11.sp)
                                    }
                                    if (isSideBySideActive) {
                                        FilterChip(
                                            selected = isSyncEnabled,
                                            onClick = { isSyncEnabled = !isSyncEnabled },
                                            label = { Text(if (isSyncEnabled) "Sync Clips: On" else "Sync Clips: Off", fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("batting_sync_toggle_chip")
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
                "technique" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("EDITABLE BATTING TECHNIQUE CRITERIA", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        val tech = session.technique
                        OutlinedTextField(value = tech.stanceNotes, onValueChange = { session = session.copy(technique = tech.copy(stanceNotes = it)) }, label = { Text("Stance") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.gripNotes, onValueChange = { session = session.copy(technique = tech.copy(gripNotes = it)) }, label = { Text("Grip Notes") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.backliftNotes, onValueChange = { session = session.copy(technique = tech.copy(backliftNotes = it)) }, label = { Text("Backlift") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.headPositionNotes, onValueChange = { session = session.copy(technique = tech.copy(headPositionNotes = it)) }, label = { Text("Head Position") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.frontFootNotes, onValueChange = { session = session.copy(technique = tech.copy(frontFootNotes = it)) }, label = { Text("Front-Foot Movement") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.balanceNotes, onValueChange = { session = session.copy(technique = tech.copy(balanceNotes = it)) }, label = { Text("Balance") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.contactPointNotes, onValueChange = { session = session.copy(technique = tech.copy(contactPointNotes = it)) }, label = { Text("Contact Point") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tech.followThroughNotes, onValueChange = { session = session.copy(technique = tech.copy(followThroughNotes = it)) }, label = { Text("Follow-Through") }, modifier = Modifier.fillMaxWidth())
                    }
                }
                "shot" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("SHOT CLASSIFICATION", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Current Classification: ${session.classification.displayName}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShotClassificationType.values().forEach { shot ->
                                FilterChip(
                                    selected = session.classification == shot,
                                    onClick = { session = session.copy(classification = shot) },
                                    label = { Text(shot.displayName, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                        selectedLabelColor = ElectricBlue
                                    )
                                )
                            }
                        }
                    }
                }
                "annotations" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("BIOMECHANICAL ANNOTATION TOOLS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Line", "Arrow", "Circle", "Angle", "Text").forEach { tool ->
                                FilterChip(
                                    selected = selectedAnnotationTool == tool,
                                    onClick = { selectedAnnotationTool = tool },
                                    label = { Text(tool, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RadiantPink.copy(alpha = 0.2f),
                                        selectedLabelColor = RadiantPink
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = newAnnotationNote,
                            onValueChange = { newAnnotationNote = it },
                            label = { Text("Annotation Note / Measurement") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (newAnnotationNote.isNotBlank()) {
                                    val updatedSession = session.copy(
                                        annotations = session.annotations + BattingAnnotationItem(
                                            type = selectedAnnotationTool,
                                            label = newAnnotationNote.trim(),
                                            timestampMs = currentFrameMs,
                                            notes = newAnnotationNote.trim()
                                        )
                                    )
                                    session = updatedSession
                                    viewModel?.saveBattingSession(updatedSession)
                                    newAnnotationNote = ""
                                    if (!isPersisted) {
                                        Toast.makeText(context, "Added annotation at ${currentFrameMs}ms (session memory only).", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save Annotation to Frame")
                        }
                        Text("SAVED ANNOTATIONS (${session.annotations.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        session.annotations.forEach { ann ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("[${ann.type}] at ${ann.timestampMs}ms", color = ElectricBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(ann.notes, color = TextPrimary, fontSize = 13.sp)
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteAnnotation = ann },
                                        modifier = Modifier.minimumInteractiveComponentSize().size(48.dp).testTag("delete_batting_ann_${ann.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete annotation", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }
                "assistant" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("MANUAL BATTING OBSERVATIONS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "No automated analysis engine is connected. Record manual coaching observations below (${if (isPersisted) "saved to Room v7" else "session memory only"}).",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = newManualObservation,
                            onValueChange = { newManualObservation = it },
                            label = { Text("Add manual observation note") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (newManualObservation.isNotBlank()) {
                                    val entry = "Manual Note: ${newManualObservation.trim()}"
                                    val updatedSession = session.copy(smartObservations = session.smartObservations + entry)
                                    session = updatedSession
                                    viewModel?.saveBattingSession(updatedSession)
                                    newManualObservation = ""
                                    if (!isPersisted) {
                                        Toast.makeText(context, "Added manual note (session memory only).", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Manual Observation", fontWeight = FontWeight.Bold)
                        }
                        if (session.smartObservations.isEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("No observations recorded yet.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
                            }
                        } else {
                            session.smartObservations.forEachIndexed { idx, obs ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.EditNote, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
                                            Text(obs, color = TextPrimary, fontSize = 13.sp)
                                        }
                                        IconButton(
                                            onClick = { pendingDeleteObservation = idx to obs },
                                            modifier = Modifier.minimumInteractiveComponentSize().size(48.dp).testTag("delete_batting_obs_$idx")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete observation", tint = RadiantPink)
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

    pendingDeleteAnnotation?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAnnotation = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Batting Annotation?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '[${target.type}] at ${target.timestampMs}ms: ${target.notes}'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(annotations = session.annotations.filter { it.id != target.id })
                        session = updated
                        viewModel?.saveBattingSession(updated)
                        pendingDeleteAnnotation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteAnnotation = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    pendingDeleteObservation?.let { (idx, obsText) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteObservation = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Observation?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '$obsText'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedList = session.smartObservations.toMutableList().apply { if (idx in indices) removeAt(idx) }
                        val updated = session.copy(smartObservations = updatedList)
                        session = updated
                        viewModel?.saveBattingSession(updated)
                        pendingDeleteObservation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteObservation = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}
