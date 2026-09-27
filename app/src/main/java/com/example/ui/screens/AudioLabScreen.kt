package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AudioEqualizerBands
import com.example.engine.AudioProConfig
import com.example.engine.AudioProEngine
import com.example.engine.BeatMarker
import kotlinx.coroutines.launch

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)
private val EmeraldGreen = Color(0xFF00E676)
private val RoseRed = Color(0xFFFF1744)

enum class AudioTab(val title: String) {
    VOICE_ENHANCE("AI Voice Clean"),
    EQUALIZER("5-Band EQ"),
    DUCKING("Auto Ducking"),
    BEATS_STEMS("Beats & Stems")
}

@Composable
fun AudioLabScreen(
    audioUriString: String,
    durationMs: Long = 30000L,
    onBack: () -> Unit,
    onApplyAudioConfig: (AudioProConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioEngine = remember { AudioProEngine(context) }

    var config by remember { mutableStateOf(AudioProConfig()) }
    var selectedTab by remember { mutableStateOf(AudioTab.VOICE_ENHANCE) }

    var isStemSplitting by remember { mutableStateOf(false) }
    var stemProgressText by remember { mutableStateOf("") }
    var stemPercent by remember { mutableStateOf(0) }
    var areStemsReady by remember { mutableStateOf(false) }

    var isDetectingBeats by remember { mutableStateOf(false) }
    var beatMarkers by remember { mutableStateOf<List<BeatMarker>>(emptyList()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
    ) {
        // Header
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Audio Lab Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "AI Voice Isolation, 5-Band EQ, Auto-Ducking & Beat Grid",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
        }

        // Live Audio Waveform & Beat Markers Visualizer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF07070B))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasW = size.width
                val canvasH = size.height
                val barCount = 48
                val barW = (canvasW / barCount) * 0.6f
                val spacing = (canvasW / barCount)

                // Simulated Audio Waveform Bars
                for (i in 0 until barCount) {
                    val progress = i.toFloat() / barCount
                    val waveAmp = kotlin.math.sin(progress * 12.0).toFloat() * 0.35f +
                            kotlin.math.cos(progress * 25.0).toFloat() * 0.25f + 0.35f
                    val barH = (waveAmp * canvasH * 0.75f).coerceIn(4.dp.toPx(), canvasH * 0.85f)
                    val x = i * spacing + spacing * 0.2f
                    val y = (canvasH - barH) / 2f

                    drawRoundRect(
                        color = if (config.isVoiceEnhanced) NeonCyan else Color.White.copy(alpha = 0.4f),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                    )
                }

                // Draw Beat Markers
                beatMarkers.forEach { beat ->
                    val beatNormX = (beat.timeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    val bx = beatNormX * canvasW
                    drawLine(
                        color = if (beat.isDownbeat) AmberGold else CyberPurple,
                        start = Offset(bx, 0f),
                        end = Offset(bx, canvasH),
                        strokeWidth = if (beat.isDownbeat) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            // VU Level meter summary
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (beatMarkers.isNotEmpty()) "${beatMarkers.size} Beats Synced" else "Waveform Ready",
                    color = AmberGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Navigation Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AudioTab.values()) { tab ->
                val isSel = selectedTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) NeonCyan else ObsidianCard)
                        .border(1.dp, if (isSel) NeonCyan else Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .clickable { selectedTab = tab }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tab.title,
                        color = if (isSel) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Controls List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                AudioTab.VOICE_ENHANCE -> {
                    item {
                        AudioToggleCard(
                            title = "AI Neural Voice Enhancement",
                            subtitle = "Isolates speech formants, removes room reverberation & boosts clarity",
                            checked = config.isVoiceEnhanced,
                            onCheckedChange = { config = config.copy(isVoiceEnhanced = it) }
                        )
                    }
                    item {
                        AudioSliderCard(
                            title = "Noise Reduction Level",
                            value = config.noiseReductionLevel,
                            min = 0f,
                            max = 1f,
                            onValueChange = { config = config.copy(noiseReductionLevel = it) }
                        )
                    }
                    item {
                        AudioToggleCard(
                            title = "Loudness Normalization (-14 LUFS)",
                            subtitle = "Automatic dynamic gain control for consistent social media volume",
                            checked = config.normalizeLoudness,
                            onCheckedChange = { config = config.copy(normalizeLoudness = it) }
                        )
                    }
                }

                AudioTab.EQUALIZER -> {
                    item {
                        Text("5-Band Studio Equalizer (-12dB to +12dB)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        AudioSliderCard("Sub Bass (60Hz)", config.equalizer.bassBoost, -12f, 12f) {
                            config = config.copy(equalizer = config.equalizer.copy(bassBoost = it))
                        }
                    }
                    item {
                        AudioSliderCard("Low Mid (250Hz)", config.equalizer.lowMid, -12f, 12f) {
                            config = config.copy(equalizer = config.equalizer.copy(lowMid = it))
                        }
                    }
                    item {
                        AudioSliderCard("Dialogue Vocal Presence (3kHz)", config.equalizer.midVoice, -12f, 12f) {
                            config = config.copy(equalizer = config.equalizer.copy(midVoice = it))
                        }
                    }
                    item {
                        AudioSliderCard("High Mid (6kHz)", config.equalizer.highMid, -12f, 12f) {
                            config = config.copy(equalizer = config.equalizer.copy(highMid = it))
                        }
                    }
                    item {
                        AudioSliderCard("Air & Treble (12kHz)", config.equalizer.treble, -12f, 12f) {
                            config = config.copy(equalizer = config.equalizer.copy(treble = it))
                        }
                    }
                }

                AudioTab.DUCKING -> {
                    item {
                        AudioToggleCard(
                            title = "Automatic Smart Ducking",
                            subtitle = "Smoothly lowers background music volume whenever voice dialogue is detected",
                            checked = config.isAudioDuckingEnabled,
                            onCheckedChange = { config = config.copy(isAudioDuckingEnabled = it) }
                        )
                    }
                    item {
                        AudioSliderCard("Ducking Amount (Music Attenuation)", config.duckingAmountDb, -30f, -3f) {
                            config = config.copy(duckingAmountDb = it)
                        }
                    }
                }

                AudioTab.BEATS_STEMS -> {
                    item {
                        // Beat detection
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianCard)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Acoustic Transient Beat Detector", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Detects rhythmic transients for automatic snap-to-beat cutting.", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            Button(
                                onClick = {
                                    isDetectingBeats = true
                                    scope.launch {
                                        try {
                                            val markers = audioEngine.detectBeats(audioUriString, durationMs)
                                            beatMarkers = markers
                                            Toast.makeText(context, "Detected ${markers.size} beat sync points!", Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isDetectingBeats = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                shape = RoundedCornerShape(8.dp),
                                enabled = !isDetectingBeats,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isDetectingBeats) {
                                    CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analyzing Beats...")
                                } else {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Detect Beats & Transients", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        // Vocal Stem Splitter
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianCard)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("AI 2-Stem Isolation (Vocals vs Music)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Separates human voice track from background instrumentation.", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            Button(
                                onClick = {
                                    isStemSplitting = true
                                    scope.launch {
                                        try {
                                            val result = audioEngine.splitVocalsAndMusic(
                                                inputAudioPath = audioUriString,
                                                onProgress = { step, pct ->
                                                    stemProgressText = step
                                                    stemPercent = pct
                                                }
                                            )
                                            areStemsReady = true
                                            Toast.makeText(context, "Vocal and Instrumental stems isolated!", Toast.LENGTH_SHORT).show()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Stem split error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isStemSplitting = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                                shape = RoundedCornerShape(8.dp),
                                enabled = !isStemSplitting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isStemSplitting) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Separating Stems ($stemPercent%)...")
                                } else {
                                    Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (areStemsReady) "Stems Isolated ✓" else "Isolate Vocals & Instrumental", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Apply Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Button(
                onClick = { onApplyAudioConfig(config) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Audio Master to Video", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun AudioToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan, checkedTrackColor = NeonCyan.copy(alpha = 0.4f))
        )
    }
}

@Composable
private fun AudioSliderCard(
    title: String,
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(String.format("%.1f", value), color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = min..max,
            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
