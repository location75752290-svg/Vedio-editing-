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
fun AdvancedCricketAnalysisStudioScreen(
    matchId: String,
    onNavigateBack: () -> Unit,
    viewModel: CricketProViewModel? = null,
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

    // Live cross-module data loaded from Room v7 via shared ViewModel
    val savedAdvancedSessions = if (viewModel != null) viewModel.advancedSessions.collectAsStateWithLifecycle().value else emptyList()
    val linkedBatting = if (viewModel != null) viewModel.battingSessions.collectAsStateWithLifecycle().value else emptyList()
    val linkedBowling = if (viewModel != null) viewModel.bowlingSessions.collectAsStateWithLifecycle().value else emptyList()
    val linkedTactical = if (viewModel != null) viewModel.tacticalSession.collectAsStateWithLifecycle().value else null
    val linkedTracking = if (viewModel != null) viewModel.trackingSession.collectAsStateWithLifecycle().value else null

    var activeSubTab by remember { mutableStateOf("review") }
    var hydratedSessionId by remember { mutableStateOf<String?>(null) }

    var session by remember(matchId) {
        mutableStateOf(
            AdvancedCricketAnalysisSession(
                matchId = matchId,
                playerId = "",
                sessionTitle = "",
                discipline = "Batting"
            )
        )
    }

    LaunchedEffect(savedAdvancedSessions, matchId) {
        val existing = savedAdvancedSessions.firstOrNull()
        if (existing != null && hydratedSessionId == null) {
            session = existing
            hydratedSessionId = existing.sessionId
        }
    }

    var primaryVideoUri by remember { mutableStateOf<Uri?>(null) }
    var comparisonVideoUri by remember { mutableStateOf<Uri?>(null) }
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

    LaunchedEffect(hydratedSessionId, viewModel) {
        val id = hydratedSessionId
        if (!id.isNullOrBlank() && viewModel != null) {
            val (primaryUriStr, comparisonUriStr) = viewModel.getAnalysisMediaUris(id)
            if (primaryUriStr.isNotBlank() && primaryVideoUri == null) {
                primaryVideoUri = runCatching { Uri.parse(primaryUriStr) }.getOrNull()
            }
            if (comparisonUriStr.isNotBlank() && comparisonVideoUri == null) {
                comparisonVideoUri = runCatching { Uri.parse(comparisonUriStr) }.getOrNull()
                isSideBySideActive = true
            }
        }
    }

    LaunchedEffect(primaryVideoUri, viewModel) {
        val uriStr = primaryVideoUri?.toString()
        primaryValidation = if (uriStr.isNullOrBlank() || viewModel == null) null else viewModel.validateMediaUriDirect(uriStr)
    }
    LaunchedEffect(comparisonVideoUri, viewModel) {
        val uriStr = comparisonVideoUri?.toString()
        comparisonValidation = if (uriStr.isNullOrBlank() || viewModel == null) null else viewModel.validateMediaUriDirect(uriStr)
    }

    var selectedAnnotationType by remember { mutableStateOf("Line") }
    var newAnnotationLabel by remember { mutableStateOf("") }
    var newCalibrationPixels by remember(session.calibration.referencePixels) {
        mutableFloatStateOf(session.calibration.referencePixels.coerceIn(50f, 1000f))
    }
    var pendingDeleteAnnotation by remember { mutableStateOf<AdvancedCricketAnnotation?>(null) }

    val videoImportLauncher = rememberLauncherForActivityResult(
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
                Toast.makeText(context, "Loaded primary review clip.", Toast.LENGTH_SHORT).show()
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
                isSideBySideActive = true
                Toast.makeText(context, "Loaded comparison review clip.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("advanced_cricket_studio_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                        Text("ADVANCED CRICKET ANALYSIS", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Match ID: $matchId • ${if (isPersisted) "Room v7" else "Session Only"}", color = TextSecondary, fontSize = 11.sp)
                    }
                }
                if (isPersisted) {
                    IconButton(
                        onClick = {
                            viewModel?.saveAdvancedSession(
                                session,
                                primaryMediaUri = primaryVideoUri?.toString().orEmpty(),
                                comparisonMediaUri = comparisonVideoUri?.toString().orEmpty()
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("save_advanced_header_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save Analysis Session", tint = ElectricBlue)
                    }
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_advanced_cricket_studio")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            // Cross-Module Linked Match Data Summary (real counts from Room v7)
            if (isPersisted) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("advanced_linked_data_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Bat: ${linkedBatting.size}", color = ElectricBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Bowl: ${linkedBowling.size}", color = RadiantPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Ball Pts: ${linkedTracking?.ballTrajectory?.size ?: 0}", color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Shots: ${linkedTactical?.wagonWheelEntries?.size ?: 0}", color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "review" to "A/B Video Review",
                    "technique" to "Technique Records",
                    "annotations" to "Annotation Engine",
                    "calibration" to "Calibration & Measure",
                    "sessions" to "Session Management"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = activeSubTab == id,
                        onClick = { activeSubTab = id },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("adv_tab_$id")
                    )
                }
            }

            HorizontalDivider(color = GlassBorder)

            when (activeSubTab) {
                "review" -> {
                    val hasPrimaryMedia = primaryVideoUri != null && primaryValidation !is CricketMediaValidationState.MissingOrUnreadable
                    val hasComparisonMedia = comparisonVideoUri != null && comparisonValidation !is CricketMediaValidationState.MissingOrUnreadable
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

                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("A/B SIDE-BY-SIDE REVIEW", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { videoImportLauncher.launch(arrayOf("video/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = ElectricBlue),
                                border = BorderStroke(1.dp, ElectricBlue),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Import Video", fontSize = 11.sp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().height(230.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CricketVideoPlayerPanel(
                                uri = primaryVideoUri,
                                label = "Review Clip A",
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
                                onPickVideo = { videoImportLauncher.launch(arrayOf("video/*")) },
                                onError = { msg -> Toast.makeText(context, "Review clip A error: $msg", Toast.LENGTH_SHORT).show() },
                                testTagPrefix = "advanced_primary_player",
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )

                            if (isSideBySideActive) {
                                CricketVideoPlayerPanel(
                                    uri = comparisonVideoUri,
                                    label = "Review Clip B",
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
                                    onError = { msg -> Toast.makeText(context, "Review clip B error: $msg", Toast.LENGTH_SHORT).show() },
                                    testTagPrefix = "advanced_comparison_player",
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }

                        CricketPlaybackControlsBar(
                            title = "FRAME STEPPING, SPEED & BOOKMARK CONTROLS",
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
                            testTagPrefix = "advanced_controls",
                            extraControls = {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { isSideBySideActive = !isSideBySideActive },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("advanced_side_by_side_btn")
                                    ) {
                                        Text(if (isSideBySideActive) "Single View" else "A/B Split", fontSize = 11.sp)
                                    }
                                    if (isSideBySideActive) {
                                        FilterChip(
                                            selected = isSyncEnabled,
                                            onClick = { isSyncEnabled = !isSyncEnabled },
                                            label = { Text(if (isSyncEnabled) "Sync A/B: On" else "Sync A/B: Off", fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("advanced_sync_toggle_chip")
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val updated = session.copy(bookmarks = session.bookmarks + currentFrameMs)
                                            session = updated
                                            viewModel?.saveAdvancedSession(
                                                updated,
                                                primaryMediaUri = primaryVideoUri?.toString().orEmpty(),
                                                comparisonMediaUri = comparisonVideoUri?.toString().orEmpty()
                                            )
                                            Toast.makeText(context, "Bookmarked frame at ${currentFrameMs}ms", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("advanced_bookmark_frame_btn")
                                    ) {
                                        Text("Bookmark Frame", fontSize = 11.sp)
                                    }
                                }
                            }
                        )
                    }
                }
                "technique" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("DISCIPLINE & TECHNIQUE RECORDS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Batting", "Bowling", "Fielding").forEach { disc ->
                                FilterChip(
                                    selected = session.discipline == disc,
                                    onClick = { session = session.copy(discipline = disc) },
                                    label = { Text(disc, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                        selectedLabelColor = ElectricBlue
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = session.coachNotes,
                            onValueChange = { session = session.copy(coachNotes = it, lastModifiedTimestamp = System.currentTimeMillis()) },
                            label = { Text("Coach Analysis & Technique Notes") },
                            modifier = Modifier.fillMaxWidth().height(140.dp)
                        )
                    }
                }
                "annotations" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("BIOMECHANICAL ANNOTATION ENGINE", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Line", "Arrow", "Circle", "Rectangle", "Angle", "Text").forEach { type ->
                                FilterChip(
                                    selected = selectedAnnotationType == type,
                                    onClick = { selectedAnnotationType = type },
                                    label = { Text(type, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RadiantPink.copy(alpha = 0.2f),
                                        selectedLabelColor = RadiantPink
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = newAnnotationLabel,
                            onValueChange = { newAnnotationLabel = it },
                            label = { Text("Annotation Label / Measurement Note") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (newAnnotationLabel.isNotBlank()) {
                                    val item = AdvancedCricketAnnotation(
                                        type = selectedAnnotationType,
                                        timestampMs = currentFrameMs,
                                        label = newAnnotationLabel.trim(),
                                        notes = newAnnotationLabel.trim()
                                    )
                                    val updated = session.copy(annotations = session.annotations + item)
                                    session = updated
                                    viewModel?.saveAdvancedSession(
                                        updated,
                                        primaryMediaUri = primaryVideoUri?.toString().orEmpty(),
                                        comparisonMediaUri = comparisonVideoUri?.toString().orEmpty()
                                    )
                                    newAnnotationLabel = ""
                                    if (!isPersisted) {
                                        Toast.makeText(context, "Added timestamp-linked annotation", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Annotation at ${currentFrameMs}ms", fontWeight = FontWeight.Bold)
                        }

                        Text("ANNOTATIONS (${session.annotations.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (session.annotations.isEmpty()) {
                            Text("No annotations added yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        session.annotations.forEach { ann ->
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
                                    Column {
                                        Text("[${ann.type}] at ${ann.timestampMs}ms", color = ElectricBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(ann.label, color = TextPrimary, fontSize = 13.sp)
                                    }
                                    IconButton(onClick = { pendingDeleteAnnotation = ann }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }
                "calibration" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("PIXEL-TO-DISTANCE CALIBRATION & MEASUREMENTS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Reference Calibration Setup", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("Pitch Length Reference: 20.12 Meters (22 Yards)", color = TextSecondary, fontSize = 12.sp)
                                Text("Reference Pixels: ${newCalibrationPixels.toInt()} px", color = TextPrimary, fontSize = 12.sp)
                                Slider(
                                    value = newCalibrationPixels,
                                    onValueChange = { newCalibrationPixels = it },
                                    valueRange = 50f..1000f,
                                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                                )
                                Button(
                                    onClick = {
                                        val updated = session.copy(
                                            calibration = CricketCalibrationConfig(
                                                referenceLengthMeters = 20.12f,
                                                referencePixels = newCalibrationPixels,
                                                isCalibrated = true
                                            )
                                        )
                                        session = updated
                                        viewModel?.saveAdvancedSession(
                                            updated,
                                            primaryMediaUri = primaryVideoUri?.toString().orEmpty(),
                                            comparisonMediaUri = comparisonVideoUri?.toString().orEmpty()
                                        )
                                        if (!isPersisted) {
                                            Toast.makeText(context, "Applied calibration in session memory only.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Apply & Calibrate Scale", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (session.calibration.isCalibrated) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, Color(0xFF00E676))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Scale Calibrated Active", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Conversion Factor: ${String.format("%.2f", session.calibration.pixelsPerMeter)} px/meter", color = TextSecondary, fontSize = 12.sp)
                                    Text("Classification: Calibrated Estimate (Camera assumed perpendicular)", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                "sessions" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("SESSION MANAGEMENT & PERSISTENCE", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = session.sessionTitle,
                                    onValueChange = { session = session.copy(sessionTitle = it) },
                                    label = { Text("Analysis Session Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Session ID: ${session.sessionId}", color = TextSecondary, fontSize = 11.sp)
                                Text("Discipline: ${session.discipline} • Annotations: ${session.annotations.size} • Bookmarks: ${session.bookmarks.size}", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel?.saveAdvancedSession(
                                    session,
                                    primaryMediaUri = primaryVideoUri?.toString().orEmpty(),
                                    comparisonMediaUri = comparisonVideoUri?.toString().orEmpty()
                                )
                            },
                            enabled = isPersisted,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().testTag("save_advanced_session_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPersisted) "Save Analysis Session to Database" else "Save Analysis Session (No DB Attached)", fontWeight = FontWeight.Bold)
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
            title = { Text("Delete Annotation?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '[${target.type}] at ${target.timestampMs}ms: ${target.label}'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(annotations = session.annotations.filter { it.id != target.id })
                        session = updated
                        viewModel?.saveAdvancedSession(
                            updated,
                            primaryMediaUri = primaryVideoUri?.toString().orEmpty(),
                            comparisonMediaUri = comparisonVideoUri?.toString().orEmpty()
                        )
                        pendingDeleteAnnotation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteAnnotation = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}
