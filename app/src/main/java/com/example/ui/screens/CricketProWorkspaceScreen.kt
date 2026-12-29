package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.example.ui.components.CricketSaveStatusObserver
import com.example.ui.theme.*
import com.example.ui.viewmodel.CricketProViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricketProWorkspaceScreen(
    onNavigateBack: () -> Unit,
    onOpenMatchStudio: (String) -> Unit,
    viewModel: CricketProViewModel? = null,
    onOpenBattingStudio: (matchId: String, playerId: String?) -> Unit = { m, _ -> onOpenMatchStudio(m) },
    onOpenBowlingStudio: (matchId: String, playerId: String?) -> Unit = { m, _ -> onOpenMatchStudio(m) },
    onOpenTacticalStudio: (matchId: String) -> Unit = onOpenMatchStudio,
    onOpenTrackingStudio: (matchId: String) -> Unit = onOpenMatchStudio,
    onOpenAdvancedStudio: (matchId: String) -> Unit = onOpenMatchStudio,
    onOpenBroadcastStudio: (matchId: String) -> Unit = onOpenMatchStudio,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPersisted = viewModel != null

    BackHandler(onBack = onNavigateBack)
    CricketSaveStatusObserver(viewModel)

    var selectedTab by remember { mutableStateOf("workspace") }

    // Backing state: Room v7 via shared ViewModel when wired, session memory fallback otherwise
    val fallbackMatches = remember { mutableStateListOf<CricketMatchProject>() }
    val fallbackPlayers = remember { mutableStateListOf<CricketPlayerProfile>() }
    var fallbackActiveMatchId by remember { mutableStateOf<String?>(null) }

    val matchesList = if (viewModel != null) {
        viewModel.matches.collectAsStateWithLifecycle().value
    } else {
        fallbackMatches
    }
    val playersList = if (viewModel != null) {
        viewModel.players.collectAsStateWithLifecycle().value
    } else {
        fallbackPlayers
    }
    val activeMatchId = if (viewModel != null) {
        viewModel.activeMatchId.collectAsStateWithLifecycle().value
    } else {
        fallbackActiveMatchId
    }
    val activeMatch = matchesList.firstOrNull { it.matchId == activeMatchId } ?: matchesList.firstOrNull()

    LaunchedEffect(activeMatch?.matchId, viewModel) {
        if (viewModel != null && activeMatch != null && activeMatchId != activeMatch.matchId) {
            viewModel.selectActiveMatch(activeMatch.matchId)
        }
    }

    var showNewMatchDialog by remember { mutableStateOf(false) }
    var newMatchTitle by remember { mutableStateOf("") }
    var newHomeTeam by remember { mutableStateOf("") }
    var newAwayTeam by remember { mutableStateOf("") }
    var newVenue by remember { mutableStateOf("") }
    var selectedFormat by remember { mutableStateOf(CricketMatchFormat.T20) }

    var showNewPlayerDialog by remember { mutableStateOf(false) }
    var newPlayerName by remember { mutableStateOf("") }
    var newPlayerRole by remember { mutableStateOf(PlayerRole.BATSMAN) }

    var pendingDeleteMatch by remember { mutableStateOf<CricketMatchProject?>(null) }
    var pendingDeletePlayer by remember { mutableStateOf<CricketPlayerProfile?>(null) }

    val videoImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val targetMatch = activeMatch
            if (targetMatch == null) {
                Toast.makeText(context, "Create or select a match project first to attach a video.", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            if (viewModel != null) {
                scope.launch {
                    val result = viewModel.persistOrCopyMediaUri(uri, preferredSubdir = "cricket")
                    if (!result.isPersisted) {
                        Toast.makeText(
                            context,
                            result.warningMessage ?: "Could not persist video access safely. Refusing to save a temporary URI.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    val effectiveUriStr = result.effectiveUri.toString()
                    val updatedSources = (targetMatch.videoSources + effectiveUriStr).distinct()
                    viewModel.saveMatch(
                        match = targetMatch.copy(videoSources = updatedSources, lastModifiedTimestamp = System.currentTimeMillis()),
                        primaryMediaUri = effectiveUriStr
                    )
                    val msg = result.warningMessage ?: "Video attached to '${targetMatch.matchTitle}'."
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            } else {
                val persisted = com.example.engine.MediaUriManager.tryTakePersistableReadPermission(context, uri)
                val updatedSources = (targetMatch.videoSources + uri.toString()).distinct()
                val idx = fallbackMatches.indexOfFirst { it.matchId == targetMatch.matchId }
                if (idx >= 0) {
                    fallbackMatches[idx] = targetMatch.copy(videoSources = updatedSources)
                }
                Toast.makeText(
                    context,
                    if (persisted) "Attached video (session memory only)." else "Attached temporary video URI (session memory only; permission not persisted).",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("cricket_workspace_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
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
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ElectricBlue, RadiantPink))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SportsCricket, contentDescription = null, tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "CRICKET PRO STUDIO",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (isPersisted) {
                                "Room v7 Persistence • Coaching, Tactics, Tracking & Broadcast"
                            } else {
                                "Session Memory Mode • Coaching, Tactics, Tracking & Broadcast"
                            },
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_cricket_workspace")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Back", tint = TextPrimary)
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
                    "workspace" to "Dashboard",
                    "matches" to "Match Projects",
                    "players" to "Player Profiles",
                    "templates" to "Broadcast Templates"
                ).forEach { (id, label) ->
                    val selected = selectedTab == id
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTab = id },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("cricket_tab_$id")
                    )
                }
            }

            HorizontalDivider(color = GlassBorder)

            when (selectedTab) {
                "workspace" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Quick Action Banners
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Card(
                                onClick = { showNewMatchDialog = true },
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, ElectricBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(96.dp)
                                    .testTag("card_new_match")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(12.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("New Match Project", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            Card(
                                onClick = { videoImportLauncher.launch(arrayOf("video/*")) },
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(96.dp)
                                    .testTag("card_import_video")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(12.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Attach Match Video", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }

                        // Active Match Studio Hub (direct navigation to all 6 Cricket Pro modules)
                        Text("CRICKET PRO MODULES", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (activeMatch == null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Create a match project above to unlock Batting, Bowling, Tactical, Tracking, Advanced Analysis, and Broadcast studios linked to that match.",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            CricketStudioLauncherGrid(
                                match = activeMatch,
                                onOpenBatting = { onOpenBattingStudio(activeMatch.matchId, null) },
                                onOpenBowling = { onOpenBowlingStudio(activeMatch.matchId, null) },
                                onOpenTactical = { onOpenTacticalStudio(activeMatch.matchId) },
                                onOpenTracking = { onOpenTrackingStudio(activeMatch.matchId) },
                                onOpenAdvanced = { onOpenAdvancedStudio(activeMatch.matchId) },
                                onOpenBroadcast = { onOpenBroadcastStudio(activeMatch.matchId) }
                            )
                        }

                        Text("RECENT MATCH PROJECTS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (matchesList.isEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isPersisted) {
                                        "No match projects saved yet. Tap 'New Match Project' to create one in Room v7."
                                    } else {
                                        "No match projects yet. Tap 'New Match Project' to create one (session memory only)."
                                    },
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            matchesList.forEach { match ->
                                val isSelected = match.matchId == activeMatch?.matchId
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                    border = BorderStroke(1.dp, if (isSelected) ElectricBlue else GlassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (viewModel != null) {
                                                viewModel.selectActiveMatch(match.matchId)
                                            } else {
                                                fallbackActiveMatchId = match.matchId
                                            }
                                            onOpenMatchStudio(match.matchId)
                                        }
                                        .testTag("match_card_${match.matchId}")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(match.matchTitle, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Surface(
                                                color = ElectricBlue.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(match.format.displayName, color = ElectricBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                        Text("${match.teamHome} vs ${match.teamAway} • Venue: ${match.venue}", color = TextSecondary, fontSize = 12.sp)
                                        Text("Videos attached: ${match.videoSources.size}${if (isSelected) " • Active" else ""}", color = TextMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Text("PLAYER PROFILES", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (playersList.isEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No player profiles yet. Use the Player Profiles tab to add a player.",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                playersList.forEach { player ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                        border = BorderStroke(1.dp, GlassBorder),
                                        modifier = Modifier.width(190.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(player.playerName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(player.role.displayName, color = RadiantPink, fontSize = 11.sp)
                                            Text(player.battingStyle, color = TextSecondary, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "matches" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ALL MATCH PROJECTS (${matchesList.size})", color = ElectricBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { showNewMatchDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                modifier = Modifier.testTag("btn_new_match_project")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Match")
                            }
                        }

                        if (matchesList.isEmpty()) {
                            Text(
                                text = "No match projects created yet. Tap 'New Match' to add one.",
                                color = TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        matchesList.forEach { match ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, if (match.matchId == activeMatch?.matchId) ElectricBlue else GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(match.matchTitle, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("${match.teamHome} vs ${match.teamAway} (${match.format.displayName})", color = TextSecondary, fontSize = 12.sp)
                                            Text("Venue: ${match.venue} • Videos: ${match.videoSources.size}", color = TextMuted, fontSize = 11.sp)
                                        }
                                        IconButton(
                                            onClick = { pendingDeleteMatch = match },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_match_${match.matchId}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete match", tint = RadiantPink)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val selectAndRun = { action: () -> Unit ->
                                            if (viewModel != null) viewModel.selectActiveMatch(match.matchId) else fallbackActiveMatchId = match.matchId
                                            action()
                                        }
                                        OutlinedButton(onClick = { selectAndRun { onOpenBattingStudio(match.matchId, null) } }) { Text("Batting", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { selectAndRun { onOpenBowlingStudio(match.matchId, null) } }) { Text("Bowling", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { selectAndRun { onOpenTacticalStudio(match.matchId) } }) { Text("Tactical", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { selectAndRun { onOpenTrackingStudio(match.matchId) } }) { Text("Tracking", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { selectAndRun { onOpenAdvancedStudio(match.matchId) } }) { Text("Advanced", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { selectAndRun { onOpenBroadcastStudio(match.matchId) } }) { Text("Broadcast", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
                "players" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PLAYER PROFILES (${playersList.size})", color = ElectricBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { showNewPlayerDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White),
                                modifier = Modifier.testTag("btn_new_player_profile")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Player")
                            }
                        }

                        if (playersList.isEmpty()) {
                            Text(
                                text = "No player profiles yet. Tap 'Add Player' to create one.",
                                color = TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        playersList.forEach { player ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(player.playerName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("Role: ${player.role.displayName} • Batting: ${player.battingStyle}", color = TextSecondary, fontSize = 12.sp)
                                            Text("Bowling: ${player.bowlingStyle}", color = TextMuted, fontSize = 11.sp)
                                        }
                                        IconButton(
                                            onClick = { pendingDeletePlayer = player },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_player_${player.playerId}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete player", tint = RadiantPink)
                                        }
                                    }
                                    if (activeMatch != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onOpenBattingStudio(activeMatch.matchId, player.playerId) },
                                                modifier = Modifier.testTag("player_open_batting_${player.playerId}")
                                            ) {
                                                Text("Batting Analysis", fontSize = 11.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { onOpenBowlingStudio(activeMatch.matchId, player.playerId) },
                                                modifier = Modifier.testTag("player_open_bowling_${player.playerId}")
                                            ) {
                                                Text("Bowling Analysis", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "templates" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("BROADCAST & MATCH TEMPLATES", color = ElectricBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        listOf(
                            "T10 Fast Broadcast Package",
                            "T20 League Scoreboard & Lower-Thirds",
                            "ODI International Match Graphics",
                            "Test Match Session Summary Card",
                            "Net Practice Batting Analysis Layout"
                        ).forEach { template ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Tv, contentDescription = null, tint = ElectricBlue)
                                        Text(template, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (activeMatch != null) {
                                                onOpenBroadcastStudio(activeMatch.matchId)
                                            } else {
                                                Toast.makeText(context, "Create a match project first to open Broadcast Studio.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Text("Open Studio", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // New Match Dialog
    if (showNewMatchDialog) {
        AlertDialog(
            onDismissRequest = { showNewMatchDialog = false },
            containerColor = ObsidianCard,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Create New Match Project", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newMatchTitle,
                        onValueChange = { newMatchTitle = it },
                        label = { Text("Match Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_match_title")
                    )
                    OutlinedTextField(
                        value = newHomeTeam,
                        onValueChange = { newHomeTeam = it },
                        label = { Text("Home Team") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_home_team")
                    )
                    OutlinedTextField(
                        value = newAwayTeam,
                        onValueChange = { newAwayTeam = it },
                        label = { Text("Away Team") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_away_team")
                    )
                    OutlinedTextField(
                        value = newVenue,
                        onValueChange = { newVenue = it },
                        label = { Text("Venue (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(CricketMatchFormat.T20, CricketMatchFormat.ODI, CricketMatchFormat.TEST).forEach { fmt ->
                            FilterChip(
                                selected = selectedFormat == fmt,
                                onClick = { selectedFormat = fmt },
                                label = { Text(fmt.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newMatchTitle.isNotBlank()) {
                            val match = CricketMatchProject(
                                matchTitle = newMatchTitle.trim(),
                                teamHome = newHomeTeam.trim().ifBlank { "Home Team" },
                                teamAway = newAwayTeam.trim().ifBlank { "Away Team" },
                                venue = newVenue.trim().ifBlank { "Unspecified Venue" },
                                format = selectedFormat
                            )
                            if (viewModel != null) {
                                viewModel.saveMatch(match)
                                viewModel.selectActiveMatch(match.matchId)
                            } else {
                                fallbackMatches.add(match)
                                fallbackActiveMatchId = match.matchId
                                Toast.makeText(context, "Match project added (session memory only).", Toast.LENGTH_SHORT).show()
                            }
                            newMatchTitle = ""
                            newHomeTeam = ""
                            newAwayTeam = ""
                            newVenue = ""
                            showNewMatchDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                    modifier = Modifier.testTag("confirm_create_match_btn")
                ) {
                    Text("Create Match", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewMatchDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // New Player Dialog
    if (showNewPlayerDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlayerDialog = false },
            containerColor = ObsidianCard,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Add Player Profile", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPlayerName,
                        onValueChange = { newPlayerName = it },
                        label = { Text("Player Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_player_name")
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlayerRole.values().forEach { role ->
                            FilterChip(
                                selected = newPlayerRole == role,
                                onClick = { newPlayerRole = role },
                                label = { Text(role.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlayerName.isNotBlank()) {
                            val player = CricketPlayerProfile(playerName = newPlayerName.trim(), role = newPlayerRole)
                            if (viewModel != null) {
                                viewModel.savePlayer(player, activeMatch?.matchId)
                            } else {
                                fallbackPlayers.add(player)
                                Toast.makeText(context, "Player profile added (session memory only).", Toast.LENGTH_SHORT).show()
                            }
                            newPlayerName = ""
                            showNewPlayerDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_create_player_btn")
                ) {
                    Text("Add Player", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlayerDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    pendingDeleteMatch?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMatch = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Match Project?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Delete '${target.matchTitle}' and its linked analysis, tactical, tracking, and broadcast sessions? Player profiles will be kept.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel != null) {
                            viewModel.deleteMatch(target.matchId)
                        } else {
                            fallbackMatches.removeAll { it.matchId == target.matchId }
                            if (fallbackActiveMatchId == target.matchId) fallbackActiveMatchId = fallbackMatches.firstOrNull()?.matchId
                        }
                        pendingDeleteMatch = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMatch = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    pendingDeletePlayer?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlayer = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Player Profile?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '${target.playerName}' from saved player profiles?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel != null) {
                            viewModel.deletePlayer(target.playerId)
                        } else {
                            fallbackPlayers.removeAll { it.playerId == target.playerId }
                        }
                        pendingDeletePlayer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlayer = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun CricketStudioLauncherGrid(
    match: CricketMatchProject,
    onOpenBatting: () -> Unit,
    onOpenBowling: () -> Unit,
    onOpenTactical: () -> Unit,
    onOpenTracking: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenBroadcast: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Active Match: ${match.matchTitle} (${match.teamHome} vs ${match.teamAway})",
            color = TextSecondary,
            fontSize = 11.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioModuleCard("Batting", Icons.Default.SportsCricket, ElectricBlue, "open_cricket_batting_btn", Modifier.weight(1f), onOpenBatting)
            StudioModuleCard("Bowling", Icons.Default.SportsBaseball, RadiantPink, "open_cricket_bowling_btn", Modifier.weight(1f), onOpenBowling)
            StudioModuleCard("Tactical", Icons.Default.Map, Color(0xFF00E676), "open_cricket_tactical_btn", Modifier.weight(1f), onOpenTactical)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioModuleCard("Tracking", Icons.Default.CenterFocusStrong, Color(0xFFD500F9), "open_cricket_tracking_btn", Modifier.weight(1f), onOpenTracking)
            StudioModuleCard("Advanced", Icons.Default.Analytics, ElectricBlue, "open_cricket_advanced_btn", Modifier.weight(1f), onOpenAdvanced)
            StudioModuleCard("Broadcast", Icons.Default.Tv, Color(0xFF00E676), "open_cricket_broadcast_btn", Modifier.weight(1f), onOpenBroadcast)
        }
    }
}

@Composable
private fun StudioModuleCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
            .height(74.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
        }
    }
}
