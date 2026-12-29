package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
fun SmartTrackingStudioScreen(
    matchId: String,
    onNavigateBack: () -> Unit,
    viewModel: CricketProViewModel? = null,
    onOpenAdvancedAnalysis: () -> Unit = {},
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

    val savedSession = if (viewModel != null) viewModel.trackingSession.collectAsStateWithLifecycle().value else null
    var hydratedSessionId by remember { mutableStateOf<String?>(null) }

    var activeSubTab by remember { mutableStateOf("players") }
    var session by remember(matchId) {
        mutableStateOf(
            SmartTrackingSession(
                matchId = matchId,
                playerTracks = emptyList(),
                ballTrajectory = emptyList(),
                isAutoDetectionEnabled = false
            )
        )
    }

    LaunchedEffect(savedSession, matchId) {
        if (savedSession != null && savedSession.matchId == matchId && hydratedSessionId != savedSession.sessionId) {
            session = savedSession
            hydratedSessionId = savedSession.sessionId
        }
    }

    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var mediaValidation by remember { mutableStateOf<CricketMediaValidationState?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var currentPlaybackMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }
    var seekNonce by remember { mutableLongStateOf(0L) }
    var seekRequest by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    val trackingMode = "Manual Only (No automated detector connected)"

    LaunchedEffect(matchId, viewModel) {
        if (viewModel != null) {
            val savedUri = viewModel.getTrackingMediaUri(matchId)
            if (savedUri.isNotBlank() && videoUri == null) {
                videoUri = runCatching { Uri.parse(savedUri) }.getOrNull()
            }
        }
    }

    LaunchedEffect(videoUri, viewModel) {
        val uriStr = videoUri?.toString()
        mediaValidation = if (uriStr.isNullOrBlank() || viewModel == null) null else viewModel.validateMediaUriDirect(uriStr)
    }

    var pendingRemovePlayer by remember { mutableStateOf<PlayerTrackPoint?>(null) }
    var pendingDeleteBallPoint by remember { mutableStateOf<BallTrackPoint?>(null) }
    var showCurrentFrameOnly by remember { mutableStateOf(false) }
    var isTapToMarkBall by remember { mutableStateOf(false) }
    var manualBallX by remember { mutableFloatStateOf(0.5f) }
    var manualBallY by remember { mutableFloatStateOf(0.5f) }
    var newPlayerTrackName by remember { mutableStateOf("") }
    var newPlayerCenterX by remember { mutableFloatStateOf(0.5f) }
    var newPlayerCenterY by remember { mutableFloatStateOf(0.5f) }
    var showAddPlayerTrackDialog by remember { mutableStateOf(false) }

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
                videoUri = effectiveUri
                isPlaying = false
                currentPlaybackMs = 0L
                totalDurationMs = 0L
                Toast.makeText(context, "Loaded video for playback. Tracking remains manual only.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("smart_tracking_studio_root")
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
                            .background(Brush.linearGradient(listOf(ElectricBlue, Color(0xFFD500F9)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = Color.White)
                    }
                    Column {
                        Text("PLAYER & BALL TRACKING", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Match ID: $matchId • ${if (isPersisted) "Room v7" else "Session Only"}", color = TextSecondary, fontSize = 11.sp)
                    }
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_smart_tracking")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "players" to "Player Detection",
                    "ball" to "Ball Trajectory",
                    "timeline" to "Frame Sync",
                    "session" to "Session State"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = activeSubTab == id,
                        onClick = { activeSubTab = id },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("tracking_tab_$id")
                    )
                }
            }

            HorizontalDivider(color = GlassBorder)

            when (activeSubTab) {
                "players" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PLAYER BOUNDING BOXES & MOVEMENT PATHS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { videoImportLauncher.launch(arrayOf("video/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = ElectricBlue),
                                border = BorderStroke(1.dp, ElectricBlue)
                            ) {
                                Text("Import Video", fontSize = 11.sp)
                            }
                        }

                        val hasMedia = videoUri != null && mediaValidation !is CricketMediaValidationState.MissingOrUnreadable
                        val dispatchSeek: (Long) -> Unit = { targetMs ->
                            val clamped = targetMs.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
                            currentPlaybackMs = clamped
                            seekRequest = (++seekNonce) to clamped
                        }

                        CricketVideoPlayerPanel(
                            uri = videoUri,
                            label = "Tracking Video",
                            accentColor = ElectricBlue,
                            isPlaying = isPlaying && hasMedia,
                            playbackSpeed = playbackSpeed,
                            seekRequest = seekRequest,
                            validationState = mediaValidation,
                            onIsPlayingChanged = { playing -> isPlaying = playing },
                            onPositionChanged = { pos -> currentPlaybackMs = pos },
                            onDurationKnown = { dur -> totalDurationMs = dur },
                            onPickVideo = { videoImportLauncher.launch(arrayOf("video/*")) },
                            onError = { msg -> Toast.makeText(context, "Tracking video error: $msg", Toast.LENGTH_SHORT).show() },
                            testTagPrefix = "tracking_player",
                            modifier = Modifier.fillMaxWidth().height(230.dp),
                            overlayContent = {
                                val visiblePlayers = if (showCurrentFrameOnly) {
                                    session.playerTracks.filter { kotlin.math.abs(it.timestampMs - currentPlaybackMs) <= 150L }
                                } else {
                                    session.playerTracks
                                }
                                val visibleBalls = if (showCurrentFrameOnly) {
                                    session.ballTrajectory.filter { kotlin.math.abs(it.timestampMs - currentPlaybackMs) <= 150L }
                                } else {
                                    session.ballTrajectory
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (isTapToMarkBall) {
                                                Modifier.pointerInput(currentPlaybackMs, session, videoUri) {
                                                    detectTapGestures { offset ->
                                                        if (size.width > 0 && size.height > 0) {
                                                            val xNorm = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                                            val yNorm = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                                            manualBallX = xNorm
                                                            manualBallY = yNorm
                                                            val bp = BallTrackPoint(
                                                                timestampMs = currentPlaybackMs,
                                                                xNorm = xNorm,
                                                                yNorm = yNorm,
                                                                confidence = 0f,
                                                                isManualMarked = true
                                                            )
                                                            val updated = session.copy(ballTrajectory = session.ballTrajectory + bp)
                                                            session = updated
                                                            viewModel?.saveTrackingSession(updated, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                                                            if (!isPersisted) {
                                                                Toast.makeText(
                                                                    context,
                                                                    "Marked ball at (${String.format("%.2f", xNorm)}, ${String.format("%.2f", yNorm)})",
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        }
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    visiblePlayers.forEach { pt ->
                                        val l = pt.leftNorm * w
                                        val t = pt.topNorm * h
                                        val r = pt.rightNorm * w
                                        val b = pt.bottomNorm * h
                                        drawRect(
                                            color = if (pt.playerId == "p1") Color(0xFF00E5FF) else Color(0xFFFF4081),
                                            topLeft = Offset(l, t),
                                            size = androidx.compose.ui.geometry.Size((r - l).coerceAtLeast(4f), (b - t).coerceAtLeast(4f)),
                                            style = Stroke(width = 3f)
                                        )
                                    }
                                    if (visibleBalls.size > 1) {
                                        for (i in 0 until visibleBalls.size - 1) {
                                            val p1 = visibleBalls[i]
                                            val p2 = visibleBalls[i + 1]
                                            drawLine(
                                                color = Color(0xFFFFD54F),
                                                start = Offset(p1.xNorm * w, p1.yNorm * h),
                                                end = Offset(p2.xNorm * w, p2.yNorm * h),
                                                strokeWidth = 4f
                                            )
                                        }
                                    }
                                    visibleBalls.forEach { bp ->
                                        drawCircle(
                                            color = Color(0xFFFFD54F),
                                            radius = 6f,
                                            center = Offset(bp.xNorm * w, bp.yNorm * h)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isTapToMarkBall) {
                                        "Tap frame to mark ball • $currentPlaybackMs ms"
                                    } else {
                                        "Manual Overlay (${if (showCurrentFrameOnly) "Frame ±150ms" else "Full Path"}) • $currentPlaybackMs ms"
                                    },
                                    color = Color(0xCCFFFFFF),
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .background(Color(0x88000000), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = isTapToMarkBall,
                                onClick = { isTapToMarkBall = !isTapToMarkBall },
                                label = { Text(if (isTapToMarkBall) "Tap-to-Mark Ball: ON" else "Tap-to-Mark Ball", fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("tracking_tap_mark_ball_chip")
                            )
                            FilterChip(
                                selected = showCurrentFrameOnly,
                                onClick = { showCurrentFrameOnly = !showCurrentFrameOnly },
                                label = { Text(if (showCurrentFrameOnly) "Current Frame" else "Full Path", fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("tracking_frame_filter_chip")
                            )
                            OutlinedButton(
                                onClick = { showAddPlayerTrackDialog = true },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("tracking_add_player_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Player Box", fontSize = 11.sp)
                            }
                        }

                        CricketPlaybackControlsBar(
                            title = "TRACKING PLAYBACK & FRAME STEP",
                            accentColor = ElectricBlue,
                            hasMedia = hasMedia,
                            isPlaying = isPlaying,
                            currentPositionMs = currentPlaybackMs,
                            durationMs = totalDurationMs,
                            playbackSpeed = playbackSpeed,
                            onTogglePlayPause = { isPlaying = !isPlaying },
                            onSeekTo = dispatchSeek,
                            onStepFrame = { delta ->
                                isPlaying = false
                                dispatchSeek(clampCricketFrameStep(currentPlaybackMs, delta, totalDurationMs))
                            },
                            onSpeedSelected = { speed -> playbackSpeed = speed },
                            testTagPrefix = "tracking_controls"
                        )

                        Text("TRACKED PLAYERS (${session.playerTracks.distinctBy { it.playerId }.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (session.playerTracks.isEmpty()) {
                            Text("No player tracks recorded yet. Tap 'Add Player Box' to mark a player manually at the current frame.", color = TextMuted, fontSize = 12.sp)
                        }
                        session.playerTracks.distinctBy { it.playerId }.forEach { pt ->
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
                                        Text(pt.playerName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("ID: ${pt.playerId} • Frame ${pt.timestampMs}ms • Manual Box", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    OutlinedButton(onClick = { pendingRemovePlayer = pt }) {
                                        Text("Remove", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                "ball" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("CRICKET BALL TRAJECTORY TRACKING", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Manual Ball Marking at Current Frame (${currentPlaybackMs}ms)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("Adjust normalized coordinates below, or enable Tap-to-Mark Ball on the Player Detection tab to tap the video frame directly. Confidence is 0.0 (manual).", color = TextMuted, fontSize = 11.sp)
                                Text("X: ${String.format("%.2f", manualBallX)}  •  Y: ${String.format("%.2f", manualBallY)}", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Slider(value = manualBallX, onValueChange = { manualBallX = it }, valueRange = 0f..1f)
                                Slider(value = manualBallY, onValueChange = { manualBallY = it }, valueRange = 0f..1f)
                                Button(
                                    onClick = {
                                        val bp = BallTrackPoint(
                                            timestampMs = currentPlaybackMs,
                                            xNorm = manualBallX,
                                            yNorm = manualBallY,
                                            confidence = 0f,
                                            isManualMarked = true
                                        )
                                        val updated = session.copy(ballTrajectory = session.ballTrajectory + bp)
                                        session = updated
                                        viewModel?.saveTrackingSession(updated, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                                        if (!isPersisted) {
                                            Toast.makeText(context, "Added ball point (session memory only).", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth().testTag("mark_ball_point_btn")
                                ) {
                                    Text("Mark Ball Position", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text("RECORDED BALL POINTS (${session.ballTrajectory.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (session.ballTrajectory.isEmpty()) {
                            Text("No ball points marked yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        session.ballTrajectory.forEach { bp ->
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
                                        Text("Ball Point at ${bp.timestampMs}ms", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Coordinates: (${String.format("%.2f", bp.xNorm)}, ${String.format("%.2f", bp.yNorm)})", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { pendingDeleteBallPoint = bp }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }
                "timeline" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("FRAME-BY-FRAME SYNCHRONIZATION & SLOW MOTION", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        val hasMedia = videoUri != null && mediaValidation !is CricketMediaValidationState.MissingOrUnreadable
                        val dispatchSeek: (Long) -> Unit = { targetMs ->
                            val clamped = targetMs.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
                            currentPlaybackMs = clamped
                            seekRequest = (++seekNonce) to clamped
                        }
                        CricketPlaybackControlsBar(
                            title = "FRAME-BY-FRAME PLAYBACK CONTROLS",
                            accentColor = ElectricBlue,
                            hasMedia = hasMedia,
                            isPlaying = isPlaying,
                            currentPositionMs = currentPlaybackMs,
                            durationMs = totalDurationMs,
                            playbackSpeed = playbackSpeed,
                            onTogglePlayPause = { isPlaying = !isPlaying },
                            onSeekTo = dispatchSeek,
                            onStepFrame = { delta ->
                                isPlaying = false
                                dispatchSeek(clampCricketFrameStep(currentPlaybackMs, delta, totalDurationMs))
                            },
                            onSpeedSelected = { speed -> playbackSpeed = speed },
                            testTagPrefix = "tracking_timeline_controls",
                            extraControls = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {},
                                        enabled = false,
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("tracking_sync_timeline_unavailable_btn")
                                    ) {
                                        Text("Sync Timeline (Unavailable)", fontSize = 11.sp)
                                    }
                                    Text("General editor timeline synchronization is deferred.", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                        )
                    }
                }
                "session" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("SESSION PERSISTENCE & INTEGRATION", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Tracking Session ID: ${session.sessionId}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("• Match ID: ${session.matchId}", color = TextSecondary, fontSize = 12.sp)
                                Text("• Active Player Tracks: ${session.playerTracks.size}", color = TextSecondary, fontSize = 12.sp)
                                Text("• Ball Trajectory Points: ${session.ballTrajectory.size}", color = TextSecondary, fontSize = 12.sp)
                                Text("• Detection Mode: $trackingMode", color = TextSecondary, fontSize = 12.sp)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel?.saveTrackingSession(session, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                            },
                            enabled = isPersisted,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().testTag("save_tracking_session_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPersisted) "Save Tracking Session to Database" else "Save Tracking Session (No DB Attached)", fontWeight = FontWeight.Bold)
                        }

                        if (isPersisted) {
                            OutlinedButton(
                                onClick = {
                                    viewModel?.saveTrackingSession(session, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                                    onOpenAdvancedAnalysis()
                                },
                                modifier = Modifier.fillMaxWidth().testTag("send_tracking_to_advanced_btn")
                            ) {
                                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save & Open Advanced Analysis")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemovePlayer?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemovePlayer = null },
            containerColor = ObsidianCard,
            title = { Text("Remove Player Track?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove all track points for '${target.playerName}' (ID: ${target.playerId})?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(playerTracks = session.playerTracks.filter { it.playerId != target.playerId })
                        session = updated
                        viewModel?.saveTrackingSession(updated, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                        pendingRemovePlayer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingRemovePlayer = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    pendingDeleteBallPoint?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBallPoint = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Ball Track Point?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove ball point at ${target.timestampMs}ms (${String.format("%.2f", target.xNorm)}, ${String.format("%.2f", target.yNorm)})?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(ballTrajectory = session.ballTrajectory.filter { it.frameId != target.frameId })
                        session = updated
                        viewModel?.saveTrackingSession(updated, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                        pendingDeleteBallPoint = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteBallPoint = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (showAddPlayerTrackDialog) {
        AlertDialog(
            onDismissRequest = { showAddPlayerTrackDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Add Manual Player Box", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPlayerTrackName,
                        onValueChange = { newPlayerTrackName = it },
                        label = { Text("Player Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_player_track_name")
                    )
                    Text("Horizontal Center: ${String.format("%.2f", newPlayerCenterX)}", color = TextSecondary, fontSize = 11.sp)
                    Slider(value = newPlayerCenterX, onValueChange = { newPlayerCenterX = it }, valueRange = 0.1f..0.9f)
                    Text("Vertical Center: ${String.format("%.2f", newPlayerCenterY)}", color = TextSecondary, fontSize = 11.sp)
                    Slider(value = newPlayerCenterY, onValueChange = { newPlayerCenterY = it }, valueRange = 0.15f..0.85f)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newPlayerTrackName.trim().ifBlank { "Player ${session.playerTracks.distinctBy { it.playerId }.size + 1}" }
                        val halfW = 0.08f
                        val halfH = 0.16f
                        val pt = PlayerTrackPoint(
                            timestampMs = currentPlaybackMs,
                            playerId = "p_${java.util.UUID.randomUUID().toString().take(6)}",
                            playerName = name,
                            leftNorm = (newPlayerCenterX - halfW).coerceIn(0f, 1f),
                            topNorm = (newPlayerCenterY - halfH).coerceIn(0f, 1f),
                            rightNorm = (newPlayerCenterX + halfW).coerceIn(0f, 1f),
                            bottomNorm = (newPlayerCenterY + halfH).coerceIn(0f, 1f),
                            isManualCorrection = true
                        )
                        val updated = session.copy(playerTracks = session.playerTracks + pt)
                        session = updated
                        viewModel?.saveTrackingSession(updated, mediaUri = videoUri?.toString().orEmpty(), trackingMode = "MANUAL")
                        newPlayerTrackName = ""
                        showAddPlayerTrackDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                    modifier = Modifier.testTag("confirm_add_player_track_btn")
                ) { Text("Add Box") }
            },
            dismissButton = { TextButton(onClick = { showAddPlayerTrackDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}
