package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.model.BroadcastCommentaryEntry
import com.example.domain.model.BroadcastGraphicItem
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.CricketMatchFormat
import com.example.domain.model.MatchFormatType
import com.example.domain.repository.CricketMediaValidationState
import com.example.engine.CricketBroadcastExportHandle
import com.example.engine.CricketBroadcastExportState
import com.example.engine.CricketBroadcastExporter
import com.example.engine.CricketBroadcastOverlayOptions
import com.example.engine.saveVideoToMediaStore
import com.example.ui.components.CricketPlaybackControlsBar
import com.example.ui.components.CricketSaveStatusObserver
import com.example.ui.components.CricketVideoPlayerPanel
import com.example.ui.components.clampCricketFrameStep
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CricketProViewModel
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastProductionStudioScreen(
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

    val matches = if (viewModel != null) viewModel.matches.collectAsStateWithLifecycle().value else emptyList()
    val players = if (viewModel != null) viewModel.players.collectAsStateWithLifecycle().value else emptyList()
    val tacticalSession = if (viewModel != null) viewModel.tacticalSession.collectAsStateWithLifecycle().value else null
    val savedProject = if (viewModel != null) viewModel.broadcastProject.collectAsStateWithLifecycle().value else null
    val allExportRecords = if (viewModel != null) viewModel.exportRecords.collectAsStateWithLifecycle().value else emptyList()
    val activeMatch = matches.firstOrNull { it.matchId == matchId }

    var activeSubTab by remember { mutableStateOf("scoreboard") }
    var hydratedProjectId by remember { mutableStateOf<String?>(null) }

    var productionProject by remember(matchId) {
        mutableStateOf(
            BroadcastProductionProject(
                matchId = matchId,
                projectTitle = ""
            )
        )
    }

    val projectExports = remember(allExportRecords, productionProject.projectId) {
        allExportRecords.filter { it.broadcastId == productionProject.projectId }
    }

    // Source video & preview state
    var sourceVideoUri by remember { mutableStateOf<Uri?>(null) }
    var sourceValidation by remember { mutableStateOf<CricketMediaValidationState?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewSpeed by remember { mutableFloatStateOf(1.0f) }
    var previewPositionMs by remember { mutableLongStateOf(0L) }
    var previewDurationMs by remember { mutableLongStateOf(0L) }
    var seekNonce by remember { mutableLongStateOf(0L) }
    var previewSeekRequest by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    // Overlay options & export state
    var includeScoreboard by remember { mutableStateOf(true) }
    var includeGraphicCard by remember { mutableStateOf(true) }
    var includeCommentaryTicker by remember { mutableStateOf(true) }
    var exportState by remember { mutableStateOf<CricketBroadcastExportState>(CricketBroadcastExportState.Idle) }
    var activeExportHandle by remember { mutableStateOf<CricketBroadcastExportHandle?>(null) }
    var gallerySaveStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(savedProject, matchId) {
        if (savedProject != null && savedProject.matchId == matchId && hydratedProjectId != savedProject.projectId) {
            productionProject = savedProject
            hydratedProjectId = savedProject.projectId
        }
    }

    LaunchedEffect(matchId, viewModel) {
        if (viewModel != null && sourceVideoUri == null) {
            val savedUri = viewModel.getBroadcastMediaUri(matchId)
            if (savedUri.isNotBlank()) {
                sourceVideoUri = runCatching { Uri.parse(savedUri) }.getOrNull()
            }
        }
    }

    LaunchedEffect(sourceVideoUri, viewModel) {
        val uriStr = sourceVideoUri?.toString()
        sourceValidation = if (uriStr.isNullOrBlank() || viewModel == null) null else viewModel.validateMediaUriDirect(uriStr)
    }

    DisposableEffect(Unit) {
        onDispose {
            activeExportHandle?.cancel()
            activeExportHandle = null
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val effectiveUri = if (viewModel != null) {
                    val result = viewModel.persistOrCopyMediaUri(uri, preferredSubdir = "cricket")
                    if (!result.isPersisted) {
                        Toast.makeText(
                            context,
                            result.warningMessage ?: "Could not persist broadcast video access safely. Refusing to save temporary URI.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    result.warningMessage?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    result.effectiveUri
                } else {
                    val persisted = com.example.engine.MediaUriManager.tryTakePersistableReadPermission(context, uri)
                    if (!persisted) {
                        Toast.makeText(context, "Temporary broadcast video URI loaded (permission not persisted).", Toast.LENGTH_SHORT).show()
                    }
                    uri
                }
                sourceVideoUri = effectiveUri
                isPreviewPlaying = false
                previewPositionMs = 0L
                previewDurationMs = 0L
                gallerySaveStatus = null
                exportState = CricketBroadcastExportState.Idle
                viewModel?.saveBroadcastProject(productionProject, mediaUri = effectiveUri.toString())
                Toast.makeText(context, "Loaded broadcast source video.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun persistProject(updated: BroadcastProductionProject) {
        productionProject = updated
        viewModel?.saveBroadcastProject(updated, mediaUri = sourceVideoUri?.toString().orEmpty())
    }

    // Editable inputs for graphics & commentary
    var newGraphicTitle by remember { mutableStateOf("") }
    var newGraphicSubtitle by remember { mutableStateOf("") }
    var newGraphicType by remember { mutableStateOf("Lower-Third") }
    var newGraphicAnimation by remember { mutableStateOf("Slide In") }

    var newCommentaryOver by remember { mutableStateOf("0.0") }
    var newCommentaryType by remember { mutableStateOf("NORMAL") }
    var newCommentaryText by remember { mutableStateOf("") }

    var pendingDeleteGraphic by remember { mutableStateOf<BroadcastGraphicItem?>(null) }
    var pendingDeleteCommentary by remember { mutableStateOf<BroadcastCommentaryEntry?>(null) }

    val hasValidSourceVideo = sourceVideoUri != null &&
        sourceValidation !is CricketMediaValidationState.MissingOrUnreadable
    val overlayOptions = CricketBroadcastOverlayOptions(
        includeScoreboard = includeScoreboard,
        includeLowerThirdGraphic = includeGraphicCard,
        includeCommentaryTicker = includeCommentaryTicker
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("broadcast_production_studio_root")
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
                            .background(Brush.linearGradient(listOf(ElectricBlue, Color(0xFF00E676)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = Color.Black)
                    }
                    Column {
                        Text("BROADCAST & PRODUCTION STUDIO", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Match ID: $matchId • ${if (isPersisted) "Room v7" else "Session Only"}", color = TextSecondary, fontSize = 11.sp)
                    }
                }
                if (isPersisted) {
                    IconButton(
                        onClick = {
                            viewModel?.saveBroadcastProject(productionProject, mediaUri = sourceVideoUri?.toString().orEmpty())
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("save_broadcast_header_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save Broadcast Project", tint = ElectricBlue)
                    }
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_broadcast_studio")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "scoreboard" to "Live Scoreboard",
                    "graphics" to "Graphics Library",
                    "commentary" to "Commentary & Events",
                    "export" to "Broadcast Export"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = activeSubTab == id,
                        onClick = { activeSubTab = id },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("broadcast_tab_$id")
                    )
                }
            }

            HorizontalDivider(color = GlassBorder)

            when (activeSubTab) {
                "scoreboard" -> {
                    val sb = productionProject.scoreboard
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("EDITABLE LIVE SCOREBOARD CONTROLLER", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                        if (activeMatch != null) {
                            OutlinedButton(
                                onClick = {
                                    val fmt = when (activeMatch.format) {
                                        CricketMatchFormat.ODI -> MatchFormatType.ODI
                                        CricketMatchFormat.TEST -> MatchFormatType.TEST
                                        else -> MatchFormatType.T20
                                    }
                                    val updatedSb = sb.copy(
                                        teamHome = activeMatch.teamHome,
                                        teamAway = activeMatch.teamAway,
                                        battingTeam = sb.battingTeam.ifBlank { activeMatch.teamHome },
                                        format = fmt,
                                        batsman1 = sb.batsman1.ifBlank { players.getOrNull(0)?.playerName.orEmpty() },
                                        batsman2 = sb.batsman2.ifBlank { players.getOrNull(1)?.playerName.orEmpty() }
                                    )
                                    val importedEvents = tacticalSession?.matchEvents.orEmpty().map { ev ->
                                        BroadcastCommentaryEntry(
                                            id = "tac_${ev.id}",
                                            overNumber = "${ev.overNumber}.0",
                                            commentaryText = ev.eventDescription,
                                            eventType = ev.eventType
                                        )
                                    }
                                    val existingIds = productionProject.commentaryLog.map { it.id }.toSet()
                                    val mergedLog = productionProject.commentaryLog + importedEvents.filterNot { it.id in existingIds }
                                    persistProject(
                                        productionProject.copy(
                                            projectTitle = productionProject.projectTitle.ifBlank { "${activeMatch.matchTitle} Broadcast" },
                                            scoreboard = updatedSb,
                                            commentaryLog = mergedLog
                                        )
                                    )
                                    Toast.makeText(context, "Synced match teams, players & tactical events.", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sync_broadcast_from_match_btn")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync from Match & Tactical Studio")
                            }
                        }

                        // Live scoreboard preview card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF101319)),
                            border = BorderStroke(1.dp, ElectricBlue),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${sb.battingTeam.ifBlank { "No team set" }} (${sb.format.displayName})", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Innings ${sb.innings}", color = TextSecondary, fontSize = 12.sp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${sb.runs} / ${sb.wickets}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                                    Text("Overs: ${sb.formattedOvers}", color = TextSecondary, fontSize = 16.sp)
                                }
                                HorizontalDivider(color = GlassBorder)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(String.format(Locale.US, "CRR: %.2f", sb.currentRunRate), color = ElectricBlue, fontSize = 12.sp)
                                    Text(String.format(Locale.US, "REQ: %.2f (Target %d)", sb.requiredRunRate, sb.targetScore), color = RadiantPink, fontSize = 12.sp)
                                }
                                Text("Batters: ${sb.batsman1.ifBlank { "Not set" }} & ${sb.batsman2.ifBlank { "Not set" }}", color = TextSecondary, fontSize = 12.sp)
                                Text("Bowler: ${sb.currentBowler.ifBlank { "Not set" }}", color = TextMuted, fontSize = 11.sp)
                            }
                        }

                        // Quick score controls
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Quick Score Controls", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { persistProject(productionProject.copy(scoreboard = sb.copy(runs = sb.runs + 1))) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = TextPrimary),
                                        border = BorderStroke(1.dp, GlassBorder),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scoreboard_plus1_btn")
                                    ) { Text("+1", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { persistProject(productionProject.copy(scoreboard = sb.copy(runs = sb.runs + 4))) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scoreboard_plus4_btn")
                                    ) { Text("+4", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { persistProject(productionProject.copy(scoreboard = sb.copy(runs = sb.runs + 6))) },
                                        colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scoreboard_plus6_btn")
                                    ) { Text("+6", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { persistProject(productionProject.copy(scoreboard = sb.copy(wickets = (sb.wickets + 1).coerceAtMost(10)))) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = RadiantPink),
                                        border = BorderStroke(1.dp, RadiantPink),
                                        modifier = Modifier.weight(1.2f).minimumInteractiveComponentSize().testTag("scoreboard_wicket_btn")
                                    ) { Text("Wkt", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val nextBalls = sb.ballsInCurrentOver + 1
                                            val updatedSb = if (nextBalls >= 6) {
                                                sb.copy(overs = sb.overs + 1, ballsInCurrentOver = 0)
                                            } else {
                                                sb.copy(ballsInCurrentOver = nextBalls)
                                            }
                                            persistProject(productionProject.copy(scoreboard = updatedSb))
                                        },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scoreboard_add_ball_btn")
                                    ) { Text("+1 Legal Ball", fontSize = 11.sp) }
                                    OutlinedButton(
                                        onClick = {
                                            persistProject(productionProject.copy(scoreboard = sb.copy(runs = (sb.runs - 1).coerceAtLeast(0))))
                                        },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scoreboard_minus1_btn")
                                    ) { Text("-1 Run", fontSize = 11.sp) }
                                }
                            }
                        }

                        // Editable scoreboard metadata
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Editable Match & Player Fields", color = ElectricBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                OutlinedTextField(
                                    value = productionProject.projectTitle,
                                    onValueChange = { productionProject = productionProject.copy(projectTitle = it) },
                                    label = { Text("Broadcast Project Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input")
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sb.teamHome,
                                        onValueChange = { productionProject = productionProject.copy(scoreboard = sb.copy(teamHome = it)) },
                                        label = { Text("Home Team") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = sb.teamAway,
                                        onValueChange = { productionProject = productionProject.copy(scoreboard = sb.copy(teamAway = it)) },
                                        label = { Text("Away Team") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sb.battingTeam,
                                        onValueChange = { productionProject = productionProject.copy(scoreboard = sb.copy(battingTeam = it)) },
                                        label = { Text("Batting Team") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("scoreboard_batting_team_input")
                                    )
                                    OutlinedTextField(
                                        value = if (sb.targetScore > 0) sb.targetScore.toString() else "",
                                        onValueChange = { raw ->
                                            val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                                            productionProject = productionProject.copy(scoreboard = sb.copy(targetScore = parsed))
                                        },
                                        label = { Text("Target Score") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Format:", color = TextSecondary, fontSize = 11.sp)
                                    MatchFormatType.values().forEach { fmt ->
                                        FilterChip(
                                            selected = sb.format == fmt,
                                            onClick = { productionProject = productionProject.copy(scoreboard = sb.copy(format = fmt)) },
                                            label = { Text(fmt.name, fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                    listOf(1, 2).forEach { inn ->
                                        FilterChip(
                                            selected = sb.innings == inn,
                                            onClick = { productionProject = productionProject.copy(scoreboard = sb.copy(innings = inn)) },
                                            label = { Text("Inn $inn", fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sb.batsman1,
                                        onValueChange = { productionProject = productionProject.copy(scoreboard = sb.copy(batsman1 = it)) },
                                        label = { Text("Batter 1") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = sb.batsman2,
                                        onValueChange = { productionProject = productionProject.copy(scoreboard = sb.copy(batsman2 = it)) },
                                        label = { Text("Batter 2") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = sb.currentBowler,
                                    onValueChange = { productionProject = productionProject.copy(scoreboard = sb.copy(currentBowler = it)) },
                                    label = { Text("Current Bowler") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        persistProject(productionProject)
                                        if (!isPersisted) {
                                            Toast.makeText(context, "Updated scoreboard (session memory only).", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_scoreboard_fields_btn")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Apply & Save Scoreboard", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                "graphics" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("BROADCAST GRAPHICS & LOWER-THIRDS LIBRARY", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Add Custom Broadcast Graphic", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                OutlinedTextField(
                                    value = newGraphicTitle,
                                    onValueChange = { newGraphicTitle = it },
                                    label = { Text("Graphic Title (e.g. Milestone Card)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("graphic_title_input")
                                )
                                OutlinedTextField(
                                    value = newGraphicSubtitle,
                                    onValueChange = { newGraphicSubtitle = it },
                                    label = { Text("Subtitle (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("graphic_subtitle_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Lower-Third", "Opening Title", "Player Profile", "Match Summary").forEach { type ->
                                        FilterChip(
                                            selected = newGraphicType == type,
                                            onClick = { newGraphicType = type },
                                            label = { Text(type, fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Slide In", "Fade In", "Scale", "Bounce").forEach { anim ->
                                        FilterChip(
                                            selected = newGraphicAnimation == anim,
                                            onClick = { newGraphicAnimation = anim },
                                            label = { Text(anim, fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (newGraphicTitle.isNotBlank()) {
                                            val item = BroadcastGraphicItem(
                                                title = newGraphicTitle.trim(),
                                                type = newGraphicType,
                                                subtitle = newGraphicSubtitle.trim().ifBlank { "Custom Production Overlay" },
                                                animationType = newGraphicAnimation
                                            )
                                            persistProject(productionProject.copy(graphicsLibrary = productionProject.graphicsLibrary + item))
                                            newGraphicTitle = ""
                                            newGraphicSubtitle = ""
                                            if (!isPersisted) {
                                                Toast.makeText(context, "Added graphic to library", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("add_graphic_btn")
                                ) { Text("Add to Graphics Library", fontWeight = FontWeight.Bold) }
                            }
                        }

                        Text("AVAILABLE GRAPHICS (${productionProject.graphicsLibrary.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (productionProject.graphicsLibrary.isEmpty()) {
                            Text("No broadcast graphics created yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        productionProject.graphicsLibrary.forEach { gr ->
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(gr.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Type: ${gr.type} • ${gr.subtitle} • ${gr.animationType}", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteGraphic = gr },
                                        modifier = Modifier.minimumInteractiveComponentSize().size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete graphic", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }

                "commentary" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("COMMENTARY & MATCH PRESENTATION WORKSPACE", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Log Commentary Note / Announcement", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newCommentaryOver,
                                        onValueChange = { newCommentaryOver = it },
                                        label = { Text("Over") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.35f)
                                    )
                                    OutlinedTextField(
                                        value = newCommentaryText,
                                        onValueChange = { newCommentaryText = it },
                                        label = { Text("Commentary Text") },
                                        modifier = Modifier.weight(0.65f).testTag("commentary_text_input")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("NORMAL", "BOUNDARY", "SIX", "WICKET").forEach { eventType ->
                                        FilterChip(
                                            selected = newCommentaryType == eventType,
                                            onClick = { newCommentaryType = eventType },
                                            label = { Text(eventType, fontSize = 11.sp) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (newCommentaryText.isNotBlank()) {
                                            val entry = BroadcastCommentaryEntry(
                                                timestampMs = previewPositionMs,
                                                overNumber = newCommentaryOver.trim().ifBlank { productionProject.scoreboard.formattedOvers },
                                                commentaryText = newCommentaryText.trim(),
                                                eventType = newCommentaryType
                                            )
                                            persistProject(productionProject.copy(commentaryLog = productionProject.commentaryLog + entry))
                                            newCommentaryText = ""
                                            if (!isPersisted) {
                                                Toast.makeText(context, "Logged commentary entry", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("add_commentary_btn")
                                ) { Text("Add Commentary Entry", fontWeight = FontWeight.Bold) }
                            }
                        }

                        Text("LOGGED COMMENTARY (${productionProject.commentaryLog.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (productionProject.commentaryLog.isEmpty()) {
                            Text("No commentary entries yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        productionProject.commentaryLog.forEach { comm ->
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Over ${comm.overNumber} • ${comm.eventType}", color = ElectricBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(comm.commentaryText, color = TextPrimary, fontSize = 13.sp)
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteCommentary = comm },
                                        modifier = Modifier.minimumInteractiveComponentSize().size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete commentary", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }

                "export" -> {
                    val isExporting = exportState is CricketBroadcastExportState.Exporting
                    val dispatchSeek: (Long) -> Unit = { targetMs ->
                        val clamped = targetMs.coerceIn(0L, previewDurationMs.coerceAtLeast(0L))
                        previewPositionMs = clamped
                        previewSeekRequest = (++seekNonce) to clamped
                    }

                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("BROADCAST OVERLAY PREVIEW & MEDIA3 MP4 EXPORT", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                        // Live Media3 video preview with real broadcast overlay composited on top
                        CricketVideoPlayerPanel(
                            uri = sourceVideoUri,
                            label = "Broadcast Source",
                            accentColor = ElectricBlue,
                            isPlaying = isPreviewPlaying && hasValidSourceVideo,
                            playbackSpeed = previewSpeed,
                            seekRequest = previewSeekRequest,
                            validationState = sourceValidation,
                            onIsPlayingChanged = { playing -> isPreviewPlaying = playing },
                            onPositionChanged = { pos -> previewPositionMs = pos },
                            onDurationKnown = { dur -> previewDurationMs = dur },
                            onPickVideo = { videoPickerLauncher.launch(arrayOf("video/*")) },
                            onError = { msg -> Toast.makeText(context, "Source video error: $msg", Toast.LENGTH_SHORT).show() },
                            testTagPrefix = "broadcast_source_player",
                            modifier = Modifier.fillMaxWidth().height(210.dp),
                            overlayContent = {
                                if (includeGraphicCard && productionProject.graphicsLibrary.isNotEmpty()) {
                                    val gr = productionProject.graphicsLibrary.last()
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(top = 40.dp, start = 8.dp, end = 8.dp)
                                            .background(Color(0xCC101319), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(gr.type.uppercase(Locale.US), color = RadiantPink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        Text(gr.title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                val showScore = includeScoreboard
                                val showTicker = includeCommentaryTicker && productionProject.commentaryLog.isNotEmpty()
                                if (showScore || showTicker) {
                                    val sb = productionProject.scoreboard
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (showScore) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xD80A0D14), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    sb.battingTeam.ifBlank { sb.teamHome.ifBlank { "MATCH" } },
                                                    color = ElectricBlue,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "${sb.runs}/${sb.wickets} (${sb.formattedOvers})",
                                                    color = Color(0xFF00E676),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if (showTicker) {
                                            val latest = productionProject.commentaryLog.last()
                                            Text(
                                                "[${latest.overNumber}] ${latest.commentaryText}",
                                                color = TextSecondary,
                                                fontSize = 9.sp,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xCC121620), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("broadcast_preview_commentary_ticker")
                                            )
                                        }
                                    }
                                }
                            }
                        )

                        CricketPlaybackControlsBar(
                            title = "PREVIEW TRANSPORT",
                            accentColor = ElectricBlue,
                            hasMedia = hasValidSourceVideo,
                            isPlaying = isPreviewPlaying,
                            currentPositionMs = previewPositionMs,
                            durationMs = previewDurationMs,
                            playbackSpeed = previewSpeed,
                            onTogglePlayPause = { isPreviewPlaying = !isPreviewPlaying },
                            onSeekTo = dispatchSeek,
                            onStepFrame = { delta ->
                                isPreviewPlaying = false
                                dispatchSeek(clampCricketFrameStep(previewPositionMs, delta, previewDurationMs))
                            },
                            onSpeedSelected = { previewSpeed = it },
                            testTagPrefix = "broadcast_preview_controls"
                        )

                        // Overlay inclusion toggles
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = includeScoreboard,
                                onClick = { includeScoreboard = !includeScoreboard },
                                label = { Text("Scoreboard", fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("broadcast_toggle_scoreboard")
                            )
                            FilterChip(
                                selected = includeGraphicCard,
                                onClick = { includeGraphicCard = !includeGraphicCard },
                                label = { Text("Graphic Card", fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("broadcast_toggle_graphic")
                            )
                            FilterChip(
                                selected = includeCommentaryTicker,
                                onClick = { includeCommentaryTicker = !includeCommentaryTicker },
                                label = { Text("Commentary", fontSize = 11.sp) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("broadcast_toggle_commentary")
                            )
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Production: ${productionProject.projectTitle.ifBlank { "Untitled Broadcast Project" }}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text("• Scoreboard: ${productionProject.scoreboard.teamHome.ifBlank { "Home" }} vs ${productionProject.scoreboard.teamAway.ifBlank { "Away" }} (${productionProject.scoreboard.runs}/${productionProject.scoreboard.wickets})", color = TextSecondary, fontSize = 11.sp)
                                Text("• Graphics: ${productionProject.graphicsLibrary.size} • Commentary: ${productionProject.commentaryLog.size}", color = TextSecondary, fontSize = 11.sp)
                                Text("• Source media is opened read-only and never overwritten.", color = TextMuted, fontSize = 11.sp)
                                Text(
                                    "• Static overlay: MP4 export burns a single snapshot (current scoreboard, latest graphic card, latest commentary). Animation type & duration fields are metadata only.",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel?.saveBroadcastProject(productionProject, mediaUri = sourceVideoUri?.toString().orEmpty())
                            },
                            enabled = isPersisted,
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = ElectricBlue),
                            border = BorderStroke(1.dp, ElectricBlue),
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_broadcast_project_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPersisted) "Save Broadcast Project to Database" else "Save Broadcast Project (No DB Attached)", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val srcUri = sourceVideoUri?.toString().orEmpty()
                                isPreviewPlaying = false
                                gallerySaveStatus = null
                                scope.launch {
                                    // Guarantee broadcast project row exists in Room before export/FK insert
                                    if (viewModel != null) {
                                        exportState = CricketBroadcastExportState.Exporting(
                                            statusMessage = "Saving broadcast project to database…",
                                            outputPath = ""
                                        )
                                        val saved = viewModel.saveBroadcastProjectAndWait(productionProject, mediaUri = srcUri)
                                        if (!saved) {
                                            exportState = CricketBroadcastExportState.Failed(
                                                reason = "Export aborted: could not save broadcast project to database."
                                            )
                                            return@launch
                                        }
                                    }
                                    activeExportHandle = CricketBroadcastExporter.startBroadcastMp4Export(
                                        context = context,
                                        sourceUriString = srcUri,
                                        project = productionProject,
                                        options = overlayOptions
                                    ) { nextState ->
                                        exportState = nextState
                                        if (nextState is CricketBroadcastExportState.Succeeded) {
                                            activeExportHandle = null
                                            viewModel?.saveExportRecord(
                                                CricketExportRecordEntity(
                                                    exportId = "cexp_${UUID.randomUUID().toString().take(8)}",
                                                    broadcastId = productionProject.projectId,
                                                    outputUri = nextState.outputUri,
                                                    durationMs = nextState.durationMs,
                                                    resolution = nextState.resolutionLabel,
                                                    validated = true
                                                )
                                            )
                                            Toast.makeText(context, "Verified MP4 exported.", Toast.LENGTH_SHORT).show()
                                        } else if (nextState is CricketBroadcastExportState.Failed) {
                                            activeExportHandle = null
                                            Toast.makeText(context, "Export failed: ${nextState.reason}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            enabled = hasValidSourceVideo && !isExporting,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("export_broadcast_mp4_btn")
                        ) {
                            Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when {
                                    isExporting -> "Exporting via Media3 Transformer…"
                                    !hasValidSourceVideo -> "Select Source Video to Export MP4"
                                    else -> "Export Broadcast MP4 (Media3 Transformer)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isExporting) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ElectricBlue)
                            OutlinedButton(
                                onClick = { activeExportHandle?.cancel() },
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("cancel_broadcast_export_btn")
                            ) {
                                Text("Cancel Export")
                            }
                        }

                        when (val st = exportState) {
                            is CricketBroadcastExportState.Idle -> {
                                Text(
                                    "Output is written to app storage and validated with MediaMetadataRetriever & MediaExtractor before reporting success.",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            is CricketBroadcastExportState.Exporting -> {
                                Text(st.statusMessage, color = ElectricBlue, fontSize = 12.sp, modifier = Modifier.testTag("broadcast_export_status"))
                            }
                            is CricketBroadcastExportState.Succeeded -> {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                    border = BorderStroke(1.dp, Color(0xFF00E676)),
                                    modifier = Modifier.fillMaxWidth().testTag("broadcast_export_success_card")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Verified MP4 Export Complete", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("File: ${st.outputFile.name}", color = TextPrimary, fontSize = 11.sp)
                                        Text("Resolution: ${st.resolutionLabel} • Duration: ${st.durationMs}ms • Size: ${st.sizeBytes / 1024} KB", color = TextSecondary, fontSize = 11.sp)
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val res = withContext(Dispatchers.IO) {
                                                        saveVideoToMediaStore(
                                                            context,
                                                            st.outputFile,
                                                            productionProject.projectTitle.ifBlank { "CricketBroadcast" }
                                                        )
                                                    }
                                                    gallerySaveStatus = res.fold(
                                                        onSuccess = { uri -> "Saved to Gallery: $uri" },
                                                        onFailure = { err -> "Gallery save failed: ${err.localizedMessage ?: "Unknown error"}" }
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_broadcast_to_gallery_btn")
                                        ) {
                                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Save Verified MP4 to Gallery")
                                        }
                                        gallerySaveStatus?.let { msg ->
                                            Text(
                                                msg,
                                                color = if (msg.startsWith("Saved to Gallery")) Color(0xFF00E676) else RadiantPink,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                            is CricketBroadcastExportState.Failed -> {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                    border = BorderStroke(1.dp, RadiantPink),
                                    modifier = Modifier.fillMaxWidth().testTag("broadcast_export_error_card")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Export Failed", color = RadiantPink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(st.reason, color = TextPrimary, fontSize = 11.sp)
                                        if (st.deletedCorruptOutput) {
                                            Text("Any partial/corrupt output file was removed.", color = TextMuted, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (projectExports.isNotEmpty()) {
                            Text("VERIFIED EXPORT HISTORY (${projectExports.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            projectExports.forEach { rec ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "${rec.resolution.ifBlank { "MP4" }} • ${rec.durationMs}ms • ${if (rec.validated) "Validated" else "Unverified"}",
                                            color = if (rec.validated) Color(0xFF00E676) else RadiantPink,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                        Text(rec.outputUri, color = TextMuted, fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteGraphic?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGraphic = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Broadcast Graphic?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove graphic '${target.title}' (${target.type})?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        persistProject(productionProject.copy(graphicsLibrary = productionProject.graphicsLibrary.filter { it.id != target.id }))
                        pendingDeleteGraphic = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteGraphic = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    pendingDeleteCommentary?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCommentary = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Commentary Entry?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove 'Over ${target.overNumber}: ${target.commentaryText}'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        persistProject(productionProject.copy(commentaryLog = productionProject.commentaryLog.filter { it.id != target.id }))
                        pendingDeleteCommentary = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteCommentary = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}
