package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import com.example.ui.components.CricketSaveStatusObserver
import com.example.ui.theme.*
import com.example.ui.viewmodel.CricketProViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricketTacticalStudioScreen(
    matchId: String,
    onNavigateBack: () -> Unit,
    viewModel: CricketProViewModel? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isPersisted = viewModel != null

    BackHandler(onBack = onNavigateBack)
    CricketSaveStatusObserver(viewModel)

    LaunchedEffect(matchId, viewModel) {
        viewModel?.selectActiveMatch(matchId)
    }

    val players = if (viewModel != null) viewModel.players.collectAsStateWithLifecycle().value else emptyList()
    val savedSession = if (viewModel != null) viewModel.tacticalSession.collectAsStateWithLifecycle().value else null

    var activeSubTab by remember { mutableStateOf("pitch") }
    var hydratedSessionId by remember { mutableStateOf<String?>(null) }

    var session by remember(matchId) {
        mutableStateOf(
            MatchTacticalSession(
                matchId = matchId,
                wagonWheelEntries = emptyList(),
                pitchMapEntries = emptyList(),
                matchEvents = emptyList()
            )
        )
    }

    LaunchedEffect(savedSession, matchId) {
        if (savedSession != null && savedSession.matchId == matchId && hydratedSessionId != savedSession.sessionId) {
            session = savedSession
            hydratedSessionId = savedSession.sessionId
        }
    }

    var newBatterName by remember { mutableStateOf("") }
    var newWagonRuns by remember { mutableIntStateOf(4) }
    var newWagonAngle by remember { mutableFloatStateOf(45f) }
    var newWagonShotType by remember { mutableStateOf("") }

    var newBowlerName by remember { mutableStateOf("") }
    var newLineCat by remember { mutableStateOf("Off Stump") }
    var newLengthCat by remember { mutableStateOf("Good Length") }
    var newPitchX by remember { mutableFloatStateOf(0.5f) }
    var newPitchY by remember { mutableFloatStateOf(0.45f) }
    var newDeliveryOutcome by remember { mutableStateOf("Dot") }

    var newEventDesc by remember { mutableStateOf("") }

    var pendingDeleteWagon by remember { mutableStateOf<WagonWheelEntry?>(null) }
    var pendingDeletePitch by remember { mutableStateOf<PitchMapEntry?>(null) }
    var pendingDeleteEvent by remember { mutableStateOf<MatchEventEntry?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("tactical_studio_root")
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
                        Icon(Icons.Default.SportsCricket, contentDescription = null, tint = Color.Black)
                    }
                    Column {
                        Text("CRICKET TACTICAL STUDIO", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Match ID: $matchId • ${if (isPersisted) "Room v7" else "Session Only"}", color = TextSecondary, fontSize = 11.sp)
                    }
                }
                if (isPersisted) {
                    IconButton(
                        onClick = {
                            viewModel?.saveTacticalSession(session)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("save_tactical_header_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save Tactical Session", tint = ElectricBlue)
                    }
                }
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_tactical_studio")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "pitch" to "Pitch & Field",
                    "wagon" to "Wagon Wheel",
                    "pitchmap" to "Pitch Map",
                    "events" to "Match Events",
                    "reports" to "Match Reports"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = activeSubTab == id,
                        onClick = { activeSubTab = id },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("tactical_tab_$id")
                    )
                }
            }

            HorizontalDivider(color = GlassBorder)

            when (activeSubTab) {
                "pitch" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("INTERACTIVE CRICKET OVAL & FIELD PLACEMENT", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = {
                                val updated = session.copy(fielders = MatchTacticalSession.defaultFielders())
                                session = updated
                                viewModel?.saveTacticalSession(updated)
                                Toast.makeText(context, "Loaded Standard Field Preset", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Standard Field", fontSize = 11.sp)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1B382B))
                                .border(1.dp, Color(0xFF00E676), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                val ovalW = size.width * 0.90f
                                val ovalH = size.height * 0.86f
                                val left = (size.width - ovalW) / 2f
                                val top = (size.height - ovalH) / 2f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawOval(
                                    color = Color(0xFF00E676),
                                    topLeft = Offset(left, top),
                                    size = androidx.compose.ui.geometry.Size(ovalW, ovalH),
                                    style = Stroke(width = 3f)
                                )
                                drawOval(
                                    color = Color(0x55FFFFFF),
                                    topLeft = Offset(cx - ovalW * 0.25f, cy - ovalH * 0.25f),
                                    size = androidx.compose.ui.geometry.Size(ovalW * 0.50f, ovalH * 0.50f),
                                    style = Stroke(width = 1.5f)
                                )
                                val pitchW = (ovalW * 0.09f).coerceAtLeast(14f)
                                val pitchH = ovalH * 0.30f
                                drawRect(
                                    color = Color(0xFFD7CCC8),
                                    topLeft = Offset(cx - pitchW / 2f, cy - pitchH / 2f),
                                    size = androidx.compose.ui.geometry.Size(pitchW, pitchH)
                                )
                                session.fielders.forEach { f ->
                                    val fx = left + f.xNorm.coerceIn(0f, 1f) * ovalW
                                    val fy = top + f.yNorm.coerceIn(0f, 1f) * ovalH
                                    drawCircle(color = Color.White, radius = 7f, center = Offset(fx, fy))
                                }
                            }
                            Text("Top-Down Oval Field & Fielder Positions", color = Color(0x99FFFFFF), fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
                        }

                        Text("FIELDER SQUAD ASSIGNMENTS", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        session.fielders.forEach { fielder ->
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
                                    Text(fielder.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("X: ${String.format("%.2f", fielder.xNorm)} • Y: ${String.format("%.2f", fielder.yNorm)}", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                "wagon" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("INTERACTIVE WAGON WHEEL SHOT EDITOR", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Record New Shot", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (players.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        players.forEach { p ->
                                            FilterChip(
                                                selected = newBatterName == p.playerName,
                                                onClick = { newBatterName = p.playerName },
                                                label = { Text(p.playerName, fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(value = newBatterName, onValueChange = { newBatterName = it }, label = { Text("Batter Name") }, placeholder = { Text("Add player") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = newWagonShotType, onValueChange = { newWagonShotType = it }, label = { Text("Shot Type") }, placeholder = { Text("e.g. Drive, Pull, Flick") }, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { newWagonRuns = 4 }, colors = ButtonDefaults.buttonColors(containerColor = if (newWagonRuns == 4) ElectricBlue else CharcoalSurface)) { Text("4 Runs") }
                                    Button(onClick = { newWagonRuns = 6 }, colors = ButtonDefaults.buttonColors(containerColor = if (newWagonRuns == 6) RadiantPink else CharcoalSurface)) { Text("6 Runs") }
                                    Button(onClick = { newWagonRuns = 1 }, colors = ButtonDefaults.buttonColors(containerColor = if (newWagonRuns == 1) Color(0xFF00E676) else CharcoalSurface)) { Text("1 Run") }
                                }
                                Text("Shot Direction Angle: ${newWagonAngle.toInt()}°", color = TextSecondary, fontSize = 11.sp)
                                Slider(
                                    value = newWagonAngle,
                                    onValueChange = { newWagonAngle = it },
                                    valueRange = 0f..360f,
                                    modifier = Modifier.testTag("wagon_angle_slider")
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF142A20))
                                        .border(1.dp, Color(0x5500E676), RoundedCornerShape(12.dp))
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val radius = minOf(size.width, size.height) * 0.44f
                                        drawCircle(color = Color(0xFF00E676), radius = radius, center = Offset(cx, cy), style = Stroke(2.5f))
                                        session.wagonWheelEntries.forEach { entry ->
                                            val rad = Math.toRadians(entry.angleDegrees.toDouble())
                                            val lenFactor = when {
                                                entry.runs >= 6 -> 1.0f
                                                entry.runs >= 4 -> 0.92f
                                                else -> 0.55f
                                            }
                                            val color = when {
                                                entry.runs >= 6 -> Color(0xFFFF4081)
                                                entry.runs >= 4 -> Color(0xFF00E5FF)
                                                else -> Color(0xFF00E676)
                                            }
                                            drawLine(
                                                color = color,
                                                start = Offset(cx, cy),
                                                end = Offset(
                                                    cx + (radius * lenFactor * kotlin.math.cos(rad)).toFloat(),
                                                    cy + (radius * lenFactor * kotlin.math.sin(rad)).toFloat()
                                                ),
                                                strokeWidth = 3.5f
                                            )
                                        }
                                        // Preview line for current angle slider
                                        val prevRad = Math.toRadians(newWagonAngle.toDouble())
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.7f),
                                            start = Offset(cx, cy),
                                            end = Offset(
                                                cx + (radius * kotlin.math.cos(prevRad)).toFloat(),
                                                cy + (radius * kotlin.math.sin(prevRad)).toFloat()
                                            ),
                                            strokeWidth = 2f
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (newBatterName.isNotBlank() && newWagonShotType.isNotBlank()) {
                                            val entry = WagonWheelEntry(
                                                batterName = newBatterName.trim(),
                                                runs = newWagonRuns,
                                                angleDegrees = newWagonAngle,
                                                shotType = newWagonShotType.trim(),
                                                outcome = if (newWagonRuns >= 4) "Boundary" else "Single"
                                            )
                                            val updated = session.copy(wagonWheelEntries = session.wagonWheelEntries + entry)
                                            session = updated
                                            viewModel?.saveTacticalSession(updated)
                                            if (!isPersisted) {
                                                Toast.makeText(context, "Added shot (session memory only).", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Add Shot to Wagon Wheel", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text("RECORDED SHOTS (${session.wagonWheelEntries.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (session.wagonWheelEntries.isEmpty()) {
                            Text("No shots recorded yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        session.wagonWheelEntries.forEach { entry ->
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
                                        Text("${entry.batterName} — ${entry.shotType}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Runs: ${entry.runs} • Angle: ${entry.angleDegrees}°", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { pendingDeleteWagon = entry }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }
                "pitchmap" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("PITCH MAP LINE & LENGTH TRACKER", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Record Delivery Location", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (players.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        players.forEach { p ->
                                            FilterChip(
                                                selected = newBowlerName == p.playerName,
                                                onClick = { newBowlerName = p.playerName },
                                                label = { Text(p.playerName, fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(value = newBowlerName, onValueChange = { newBowlerName = it }, label = { Text("Bowler Name") }, placeholder = { Text("Add player") }, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Off Stump", "Middle", "Leg Side", "Wide").forEach { line ->
                                        FilterChip(selected = newLineCat == line, onClick = { newLineCat = line }, label = { Text(line, fontSize = 10.sp) })
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Full", "Good Length", "Short", "Yorker").forEach { len ->
                                        FilterChip(selected = newLengthCat == len, onClick = { newLengthCat = len }, label = { Text(len, fontSize = 10.sp) })
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Dot", "1-3", "Four", "Six", "Wicket").forEach { oc ->
                                        FilterChip(selected = newDeliveryOutcome == oc, onClick = { newDeliveryOutcome = oc }, label = { Text(oc, fontSize = 10.sp) })
                                    }
                                }
                                Text(
                                    "Tap pitch to pick landing spot (${String.format("%.2f", newPitchX)}, ${String.format("%.2f", newPitchY)})",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF263238))
                                        .border(1.dp, ElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                ) {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .pointerInput(Unit) {
                                                detectTapGestures { offset ->
                                                    if (size.width > 0 && size.height > 0) {
                                                        newPitchX = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                                        newPitchY = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                                    }
                                                }
                                            }
                                            .testTag("pitch_map_canvas")
                                    ) {
                                        // Draw pitch strip centered
                                        val stripW = size.width * 0.62f
                                        val stripLeft = (size.width - stripW) / 2f
                                        drawRect(
                                            color = Color(0xFFD7CCC8).copy(alpha = 0.25f),
                                            topLeft = Offset(stripLeft, 0f),
                                            size = androidx.compose.ui.geometry.Size(stripW, size.height)
                                        )
                                        // Length guide lines
                                        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.25f),
                                                start = Offset(stripLeft, size.height * frac),
                                                end = Offset(stripLeft + stripW, size.height * frac),
                                                strokeWidth = 1.5f
                                            )
                                        }
                                        session.pitchMapEntries.forEach { pm ->
                                            val col = when (pm.outcome) {
                                                "Wicket" -> Color(0xFFFF4081)
                                                "Four", "Six" -> Color(0xFFFFD54F)
                                                else -> Color(0xFF00E5FF)
                                            }
                                            drawCircle(
                                                color = col,
                                                radius = 6f,
                                                center = Offset(pm.pitchX.coerceIn(0f, 1f) * size.width, pm.pitchY.coerceIn(0f, 1f) * size.height)
                                            )
                                        }
                                        // Active marker
                                        drawCircle(
                                            color = Color(0xFF00E676),
                                            radius = 9f,
                                            center = Offset(newPitchX * size.width, newPitchY * size.height),
                                            style = Stroke(width = 3f)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (newBowlerName.isNotBlank()) {
                                            val entry = PitchMapEntry(
                                                bowlerName = newBowlerName.trim(),
                                                pitchX = newPitchX,
                                                pitchY = newPitchY,
                                                lineCategory = newLineCat,
                                                lengthCategory = newLengthCat,
                                                outcome = newDeliveryOutcome
                                            )
                                            val updated = session.copy(pitchMapEntries = session.pitchMapEntries + entry)
                                            session = updated
                                            viewModel?.saveTacticalSession(updated)
                                            if (!isPersisted) {
                                                Toast.makeText(context, "Recorded delivery (session memory only).", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Mark Delivery on Pitch Map", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text("RECORDED DELIVERIES (${session.pitchMapEntries.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (session.pitchMapEntries.isEmpty()) {
                            Text("No deliveries recorded yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        session.pitchMapEntries.forEach { pm ->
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
                                        Text("${pm.bowlerName} — ${pm.lengthCategory} (${pm.lineCategory})", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Outcome: ${pm.outcome}", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { pendingDeletePitch = pm }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }
                "events" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("MATCH EVENT LOGGER", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Log Match Event / Milestone", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                OutlinedTextField(value = newEventDesc, onValueChange = { newEventDesc = it }, label = { Text("Event Description (e.g. 50 Partnership)") }, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (newEventDesc.isNotBlank()) {
                                            val ev = MatchEventEntry(overNumber = session.matchEvents.size + 1, eventDescription = newEventDesc.trim(), eventType = "MOMENT")
                                            val updated = session.copy(matchEvents = session.matchEvents + ev)
                                            session = updated
                                            viewModel?.saveTacticalSession(updated)
                                            newEventDesc = ""
                                            if (!isPersisted) {
                                                Toast.makeText(context, "Logged match event", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Log Event", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text("LOGGED EVENTS (${session.matchEvents.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (session.matchEvents.isEmpty()) {
                            Text("No match events logged yet.", color = TextMuted, fontSize = 12.sp)
                        }
                        session.matchEvents.forEach { ev ->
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
                                        Text("Over ${ev.overNumber}: ${ev.eventType}", color = ElectricBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(ev.eventDescription, color = TextPrimary, fontSize = 13.sp)
                                    }
                                    IconButton(onClick = { pendingDeleteEvent = ev }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RadiantPink)
                                    }
                                }
                            }
                        }
                    }
                }
                "reports" -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("COMPREHENSIVE CRICKET TACTICAL REPORTS", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Match ID: $matchId Tactical Summary", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("• Total Field Positions Active: ${session.fielders.size}", color = TextSecondary, fontSize = 12.sp)
                                Text("• Wagon Wheel Recorded Shots: ${session.wagonWheelEntries.size}", color = TextSecondary, fontSize = 12.sp)
                                Text("• Pitch Map Deliveries Tracked: ${session.pitchMapEntries.size}", color = TextSecondary, fontSize = 12.sp)
                                Text("• Match Events Logged: ${session.matchEvents.size}", color = TextSecondary, fontSize = 12.sp)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel?.saveTacticalSession(session)
                            },
                            enabled = isPersisted,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().testTag("save_tactical_session_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPersisted) "Save Tactical Session to Database" else "Save Tactical Session (No DB Attached)", fontWeight = FontWeight.Bold)
                        }

                        var tacticalReportStatus by remember { mutableStateOf<String?>(null) }
                        Text(
                            text = "Exports a plain-text tactical summary (.txt) to app storage. Video/PDF broadcast rendering belongs to Broadcast Studio.",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                        Button(
                            onClick = {
                                when (val result = com.example.engine.CricketBroadcastExporter.exportTacticalTextReport(context, matchId, session)) {
                                    is com.example.engine.TacticalReportExportResult.Succeeded -> {
                                        val msg = "Saved verified report: ${result.file.name} (${result.sizeBytes} bytes)"
                                        tacticalReportStatus = msg
                                        Toast.makeText(context, "Tactical summary saved (.txt).", Toast.LENGTH_SHORT).show()
                                    }
                                    is com.example.engine.TacticalReportExportResult.Failed -> {
                                        tacticalReportStatus = "Report export failed: ${result.reason}"
                                        Toast.makeText(context, "Report export failed.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = ElectricBlue),
                            border = BorderStroke(1.dp, ElectricBlue),
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("export_tactical_txt_report_btn")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Tactical Summary (.txt)", fontWeight = FontWeight.Bold)
                        }
                        tacticalReportStatus?.let { status ->
                            Text(
                                text = status,
                                color = if (status.startsWith("Saved verified")) Color(0xFF00E676) else RadiantPink,
                                fontSize = 11.sp,
                                modifier = Modifier.testTag("tactical_report_status_text")
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteWagon?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteWagon = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Wagon Wheel Shot?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '${target.batterName} — ${target.shotType} (${target.runs} runs)'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(wagonWheelEntries = session.wagonWheelEntries.filter { it.id != target.id })
                        session = updated
                        viewModel?.saveTacticalSession(updated)
                        pendingDeleteWagon = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteWagon = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    pendingDeletePitch?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePitch = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Pitch Map Delivery?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '${target.bowlerName} — ${target.lengthCategory} (${target.lineCategory})'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(pitchMapEntries = session.pitchMapEntries.filter { it.id != target.id })
                        session = updated
                        viewModel?.saveTacticalSession(updated)
                        pendingDeletePitch = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeletePitch = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    pendingDeleteEvent?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEvent = null },
            containerColor = ObsidianCard,
            title = { Text("Delete Match Event?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove 'Over ${target.overNumber}: ${target.eventDescription}'?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = session.copy(matchEvents = session.matchEvents.filter { it.id != target.id })
                        session = updated
                        viewModel?.saveTacticalSession(updated)
                        pendingDeleteEvent = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink, contentColor = Color.White)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteEvent = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}
