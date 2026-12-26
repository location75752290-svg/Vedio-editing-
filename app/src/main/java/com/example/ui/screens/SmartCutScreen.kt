package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ProjectCutItem
import com.example.engine.*
import com.example.ui.components.SerpSmartCutStudioPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private val ScObsidianDark = Color(0xFF0F0F13)
private val ScObsidianCard = Color(0xFF1B1B22)
private val ScNeonGreen = Color(0xFF00E676)

/**
 * Standalone entry screen upgraded to use the real SERP AI Smart Cut Pro engines
 * (`RealSilenceDetectionEngine`, `RealSceneDetectionEngine`, `SerpSmartCutAnalyzer`)
 * instead of the legacy mock `AISmartCutEngine` (preserved untouched on disk).
 */
@Composable
fun SmartCutScreen(
    videoUri: String,
    videoDurationMs: Long,
    onBack: () -> Unit,
    onApplySmartCuts: (List<ProjectCutItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(SmartCutConfig()) }
    val undoStack = remember { mutableStateListOf<List<SmartCutSegment>>() }
    val redoStack = remember { mutableStateListOf<List<SmartCutSegment>>() }
    var isAnalyzing by remember { mutableStateOf(false) }
    var progressPct by remember { mutableIntStateOf(0) }
    var phaseMsg by remember { mutableStateOf("") }
    var statusMsg by remember {
        mutableStateOf(
            if (videoUri.isBlank()) "No video selected. Open a clip to run real audio/video Smart Cut analysis."
            else "Ready. Tap Analyze to scan real PCM audio & video frames."
        )
    }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var afterPreview by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val cancelRef = remember { AtomicBoolean(false) }

    val effectiveEndMs = maxOf(
        videoDurationMs.coerceAtLeast(1000L),
        config.summary?.videoDurationMs ?: 0L
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ScObsidianDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    cancelRef.set(true)
                    activeJob?.cancel()
                    onBack()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(ScObsidianCard)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("SERP AI Smart Cut Pro", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Real PCM silence & frame histogram scene detection", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ScNeonGreen.copy(alpha = 0.16f))
                    .border(1.dp, ScNeonGreen.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text("REAL", color = ScNeonGreen, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SerpSmartCutStudioPanel(
                config = config,
                clipStartMs = 0L,
                clipEndMs = effectiveEndMs,
                currentPlayheadMs = playheadMs,
                isAnalyzing = isAnalyzing,
                analysisProgressPct = progressPct,
                analysisPhaseMessage = phaseMsg,
                isAfterPreviewActive = afterPreview,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = statusMsg,
                maxPanelHeight = maxHeight,
                onConfigChange = { updated ->
                    if (updated.segments != config.segments) {
                        undoStack.add(config.segments.toList())
                        if (undoStack.size > 30) undoStack.removeAt(0)
                        redoStack.clear()
                    }
                    config = updated
                },
                onRunAnalysis = {
                    if (videoUri.isBlank()) {
                        statusMsg = "No video URI provided. Import a video from the editor first."
                        Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
                    } else {
                        activeJob?.cancel()
                        cancelRef.set(false)
                        isAnalyzing = true
                        progressPct = 1
                        phaseMsg = "Decoding audio PCM & scanning video frames..."
                        statusMsg = ""
                        activeJob = scope.launch {
                            val res = SerpSmartCutAnalyzer.analyzeClip(
                                context = context,
                                sourceUri = Uri.parse(videoUri),
                                baseConfig = config,
                                startMs = 0L,
                                endMs = -1L,
                                isCancelled = { cancelRef.get() },
                                onProgress = { pct, phase, _ ->
                                    scope.launch(Dispatchers.Main) {
                                        progressPct = pct
                                        phaseMsg = phase
                                    }
                                }
                            )
                            isAnalyzing = false
                            when (res) {
                                is SerpSmartCutAnalysisOutcome.Success -> {
                                    undoStack.add(config.segments.toList())
                                    redoStack.clear()
                                    config = res.config
                                    statusMsg = res.config.lastStatusMessage
                                }
                                is SerpSmartCutAnalysisOutcome.Cancelled -> {
                                    config = config.copy(lastStatus = SmartCutRunState.CANCELLED, lastStatusMessage = res.message)
                                    statusMsg = res.message
                                }
                                is SerpSmartCutAnalysisOutcome.Failed -> {
                                    config = config.copy(lastStatus = SmartCutRunState.FAILED, lastStatusMessage = res.message)
                                    statusMsg = res.message
                                }
                            }
                        }
                    }
                },
                onCancelAnalysis = {
                    cancelRef.set(true)
                    activeJob?.cancel()
                    isAnalyzing = false
                    statusMsg = "Analysis cancelled."
                },
                onSeek = { playheadMs = it },
                onPreviewCut = { seg ->
                    playheadMs = seg.startMs
                    Toast.makeText(
                        context,
                        "Cut ${formatSmartCutMs(seg.startMs)}–${formatSmartCutMs(seg.endMs)} (open in Video Editor for live playback skip).",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onToggleAfterPreview = { enable -> afterPreview = enable },
                onUndoEdit = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(config.segments.toList())
                        config = config.copy(segments = undoStack.removeAt(undoStack.lastIndex))
                    }
                },
                onRedoEdit = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(config.segments.toList())
                        config = config.copy(segments = redoStack.removeAt(redoStack.lastIndex))
                    }
                },
                onCancelStudio = {
                    cancelRef.set(true)
                    activeJob?.cancel()
                    onBack()
                },
                onApplySelected = {
                    val cutRanges = config.selectedCutSegments().map { it.startMs to it.endMs }
                    if (cutRanges.isEmpty()) {
                        statusMsg = "Select at least one cut segment before applying."
                    } else {
                        val baseClip = ProjectCutItem(
                            id = "smartcut_base",
                            startMs = 0L,
                            endMs = effectiveEndMs,
                            label = "Clip 1",
                            smartCut = config
                        )
                        val kept = SmartCutTimelineMapper.applyCutsToProjectClip(baseClip, cutRanges)
                        onApplySmartCuts(kept)
                    }
                }
            )
        }
    }
}
