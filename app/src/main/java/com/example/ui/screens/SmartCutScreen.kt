package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VisionCutProjectData
import com.example.engine.AISmartCutEngine
import com.example.engine.SmartCutAnalysisResult
import com.example.engine.SmartCutSuggestion
import com.example.engine.SmartCutType
import kotlinx.coroutines.launch

private val ObsidianDark = Color(0xFF0F0F13)
private val ObsidianCard = Color(0xFF1B1B22)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val RoseRed = Color(0xFFFF3366)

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
    val smartCutEngine = remember { AISmartCutEngine(context) }

    var isAnalyzing by remember { mutableStateOf(true) }
    var analysisPhase by remember { mutableStateOf("Initializing Acoustic & Scene Scanner...") }
    var analysisProgress by remember { mutableStateOf(10) }
    var analysisResult by remember { mutableStateOf<SmartCutAnalysisResult?>(null) }
    val suggestionsList = remember { mutableStateListOf<SmartCutSuggestion>() }

    LaunchedEffect(videoUri) {
        isAnalyzing = true
        scope.launch {
            try {
                val res = smartCutEngine.analyzeVideo(
                    videoUriString = videoUri,
                    onProgress = { phase, prog ->
                        analysisPhase = phase
                        analysisProgress = prog
                    }
                )
                analysisResult = res
                suggestionsList.clear()
                suggestionsList.addAll(res.suggestions)
            } catch (e: Exception) {
                Toast.makeText(context, "Scan error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            } finally {
                isAnalyzing = false
            }
        }
    }

    val totalTimeSavedMs = suggestionsList
        .filter { it.isSelected && it.isRecommendedActionCut }
        .sumOf { it.durationMs }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianDark)
            .statusBarsPadding()
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ObsidianCard)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Smart Cut Pro",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Detect silence, pauses, blur & scene changes",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonCyan.copy(alpha = 0.15f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "NON-DESTRUCTIVE",
                    color = NeonCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (isAnalyzing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        progress = { analysisProgress / 100f },
                        color = NeonCyan,
                        strokeWidth = 4.dp,
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = "$analysisProgress%",
                        color = NeonCyan,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = analysisPhase,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    LinearProgressIndicator(
                        progress = { analysisProgress / 100f },
                        color = NeonCyan,
                        trackColor = ObsidianCard,
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        } else {
            // Metrics Summary Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Time Saved", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    Text(
                        text = String.format("%.1fs", totalTimeSavedMs / 1000f),
                        color = NeonCyan,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Cuts Suggested", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    Text(
                        text = "${suggestionsList.count { it.isSelected && it.isRecommendedActionCut }}",
                        color = AmberGold,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Scenes Detected", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    Text(
                        text = "${analysisResult?.sceneCount ?: 1}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Suggestions List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestionsList) { item ->
                    val isCut = item.isRecommendedActionCut
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianCard)
                            .border(
                                width = 1.dp,
                                color = if (item.isSelected) {
                                    if (isCut) RoseRed.copy(alpha = 0.4f) else NeonCyan.copy(alpha = 0.4f)
                                } else Color.White.copy(alpha = 0.05f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                val idx = suggestionsList.indexOf(item)
                                if (idx >= 0) {
                                    suggestionsList[idx] = item.copy(isSelected = !item.isSelected)
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isSelected,
                            onCheckedChange = { checked ->
                                val idx = suggestionsList.indexOf(item)
                                if (idx >= 0) {
                                    suggestionsList[idx] = item.copy(isSelected = checked)
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = if (isCut) RoseRed else NeonCyan,
                                uncheckedColor = Color.White.copy(alpha = 0.4f)
                            )
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isCut) RoseRed.copy(alpha = 0.2f) else AmberGold.copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isCut) "CUT (${item.durationFormatted})" else "MOMENT",
                                        color = if (isCut) RoseRed else AmberGold,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = item.description,
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Bottom Action Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianCard)
                    .padding(16.dp)
            ) {
                Button(
                    onClick = {
                        val duration = analysisResult?.totalDurationMs ?: videoDurationMs
                        val cutSegments = smartCutEngine.createNonDestructiveCuts(duration, suggestionsList)
                        onApplySmartCuts(cutSegments)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCut,
                        contentDescription = "Apply Smart Cuts",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Apply Smart Cuts to Timeline",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}
