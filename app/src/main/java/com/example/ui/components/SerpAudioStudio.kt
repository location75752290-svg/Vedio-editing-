package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.ui.theme.*
import kotlin.math.roundToInt

private val AudGreen = Color(0xFF00E676)
private val AudCyan = Color(0xFF00E5FF)
private val AudAmber = Color(0xFFFFD54F)
private val AudRose = Color(0xFFFF4081)
private val AudPurple = Color(0xFFD500F9)

@Composable
fun SerpAudioStudioPanel(
    config: AudioStudioConfig,
    currentPlayheadMs: Long,
    totalDurationMs: Long,
    waveform: List<WaveformSample>,
    maxPanelHeight: Dp,
    onConfigChange: (AudioStudioConfig) -> Unit,
    onSeek: (Long) -> Unit,
    onAddTrack: (AudioTrackType) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Tracks & Mixer, 1=EQ & NR, 2=FX & Duck, 3=Master

    Surface(
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxPanelHeight)
            .testTag("serp_audio_studio_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AudGreen, modifier = Modifier.size(20.dp))
                    Text(
                        text = "SERP Pro Audio Studio",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = AudGreen.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "MULTITRACK DSP",
                            color = AudGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(formatAudioTimeMs(currentPlayheadMs), color = AudCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            // Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Tracks & Mixer", "EQ & NR", "FX & Duck", "Master").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Surface(
                        onClick = { activeTab = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) AudGreen.copy(alpha = 0.22f) else CharcoalSurfaceVariant,
                        border = BorderStroke(1.dp, if (selected) AudGreen else GlassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("audio_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                            Text(
                                text = label,
                                color = if (selected) AudGreen else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        // Tracks & Mixer Tab
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Audio Tracks (${config.tracks.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                AudioChipButton("Add Music", Icons.Default.MusicNote, AudCyan, "add_music_btn") {
                                    onAddTrack(AudioTrackType.BACKGROUND_MUSIC)
                                }
                                AudioChipButton("Add SFX", Icons.Default.VolumeUp, AudAmber, "add_sfx_btn") {
                                    onAddTrack(AudioTrackType.SOUND_EFFECT)
                                }
                                AudioChipButton("Add Voice", Icons.Default.Mic, AudRose, "add_voice_btn") {
                                    onAddTrack(AudioTrackType.VOICEOVER)
                                }
                            }
                        }

                        if (config.tracks.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text("No extra tracks added. Original video audio plays by default. Add Music, SFX, or Voiceover tracks above.", color = TextMuted, fontSize = 11.sp)
                            }
                        } else {
                            config.tracks.forEachIndexed { tIdx, track ->
                                Surface(
                                    color = Color(0xFF171B22),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(track.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                FilterChip(
                                                    selected = track.isMuted,
                                                    onClick = {
                                                        val updated = config.tracks.toMutableList()
                                                        updated[tIdx] = track.copy(isMuted = !track.isMuted)
                                                        onConfigChange(config.copy(tracks = updated))
                                                    },
                                                    label = { Text("Mute", fontSize = 10.sp) },
                                                    modifier = Modifier.heightIn(min = 36.dp)
                                                )
                                                FilterChip(
                                                    selected = track.isSolo,
                                                    onClick = {
                                                        val updated = config.tracks.toMutableList()
                                                        updated[tIdx] = track.copy(isSolo = !track.isSolo)
                                                        onConfigChange(config.copy(tracks = updated))
                                                    },
                                                    label = { Text("Solo", fontSize = 10.sp) },
                                                    modifier = Modifier.heightIn(min = 36.dp)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val updated = config.tracks.filterIndexed { i, _ -> i != tIdx }
                                                        onConfigChange(config.copy(tracks = updated))
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize().size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete track", tint = AudRose)
                                                }
                                            }
                                        }
                                        AudioSettingSlider("Track Gain", "${track.trackGain.roundToInt()}%", track.trackGain, 0f..200f) { g ->
                                            val updated = config.tracks.toMutableList()
                                            updated[tIdx] = track.copy(trackGain = g)
                                            onConfigChange(config.copy(tracks = updated))
                                        }
                                        AudioSettingSlider("Stereo Pan", "${(track.panBalance * 100).roundToInt()}%", track.panBalance, -1f..1f) { p ->
                                            val updated = config.tracks.toMutableList()
                                            updated[tIdx] = track.copy(panBalance = p)
                                            onConfigChange(config.copy(tracks = updated))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // EQ & Noise Reduction Tab
                        Text("5-Band Equalizer", color = AudCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Flat", "Voice Clarity", "Bass Boost", "Podcast", "Music").forEach { preset ->
                                val selected = config.eq.presetName == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = { onConfigChange(config.copy(eq = AudioEqConfig.getPreset(preset))) },
                                    label = { Text(preset, fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 40.dp)
                                )
                            }
                        }

                        config.eq.bands.forEachIndexed { bIdx, band ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${band.name} (${band.frequencyHz.toInt()}Hz)", color = TextSecondary, fontSize = 11.sp)
                                    Text("${String.format("%.1f", band.gainDb)} dB", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = band.gainDb,
                                    onValueChange = { gain ->
                                        val newBands = config.eq.bands.toMutableList()
                                        newBands[bIdx] = band.copy(gainDb = gain)
                                        onConfigChange(config.copy(eq = config.eq.copy(presetName = "Custom", bands = newBands)))
                                    },
                                    valueRange = -24f..24f
                                )
                            }
                        }

                        HorizontalDivider(color = GlassBorder)

                        val nr = config.noiseReduction
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Offline Noise Reduction & Gate", color = AudAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Switch(
                                checked = nr.enabled,
                                onCheckedChange = { onConfigChange(config.copy(noiseReduction = nr.copy(enabled = it))) }
                            )
                        }
                        if (nr.enabled) {
                            AudioSettingSlider("Reduction Strength", "${(nr.strength * 100).roundToInt()}%", nr.strength, 0f..1f) {
                                onConfigChange(config.copy(noiseReduction = nr.copy(strength = it)))
                            }
                            AudioSettingSlider("Noise Gate Threshold", "${nr.noiseGateThresholdDb.roundToInt()} dB", nr.noiseGateThresholdDb, -60f..-20f) {
                                onConfigChange(config.copy(noiseReduction = nr.copy(noiseGateThresholdDb = it)))
                            }
                        }
                    }

                    2 -> {
                        // FX & Ducking Tab
                        val fx = config.effects
                        Text("Audio Effects & Spatial", color = AudPurple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        AudioSettingSlider("Fade In", "${String.format("%.1f", fx.fadeInSec)}s", fx.fadeInSec, 0f..5f) {
                            onConfigChange(config.copy(effects = fx.copy(fadeInSec = it)))
                        }
                        AudioSettingSlider("Fade Out", "${String.format("%.1f", fx.fadeOutSec)}s", fx.fadeOutSec, 0f..5f) {
                            onConfigChange(config.copy(effects = fx.copy(fadeOutSec = it)))
                        }
                        AudioSettingSlider("Reverb Room", "${(fx.reverbAmount * 100).roundToInt()}%", fx.reverbAmount, 0f..1f) {
                            onConfigChange(config.copy(effects = fx.copy(reverbAmount = it)))
                        }
                        AudioSettingSlider("Echo Delay Feedback", "${(fx.echoFeedback * 100).roundToInt()}%", fx.echoFeedback, 0f..0.8f) {
                            onConfigChange(config.copy(effects = fx.copy(echoFeedback = it)))
                        }

                        HorizontalDivider(color = GlassBorder)

                        val dk = config.ducking
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto Background Ducking", color = AudRose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Switch(
                                checked = dk.enabled,
                                onCheckedChange = { onConfigChange(config.copy(ducking = dk.copy(enabled = it))) }
                            )
                        }
                        if (dk.enabled) {
                            AudioSettingSlider("Ducking Threshold", "${dk.thresholdDb.roundToInt()} dB", dk.thresholdDb, -40f..-10f) {
                                onConfigChange(config.copy(ducking = dk.copy(thresholdDb = it)))
                            }
                            AudioSettingSlider("Music Reduction", "${dk.reductionDb.roundToInt()} dB", dk.reductionDb, -24f..-3f) {
                                onConfigChange(config.copy(ducking = dk.copy(reductionDb = it)))
                            }
                        }
                    }

                    3 -> {
                        // Master Tab
                        Text("Master Output & Limiter", color = AudGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        AudioSettingSlider("Master Volume", "${config.masterVolume.roundToInt()}%", config.masterVolume, 0f..200f) {
                            onConfigChange(config.copy(masterVolume = it))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Brickwall Limiter (Anti-Clip)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Prevents audio distortion when gain exceeds 0 dBFS", color = TextMuted, fontSize = 10.sp)
                            }
                            Switch(
                                checked = config.masterLimiterEnabled,
                                onCheckedChange = { onConfigChange(config.copy(masterLimiterEnabled = it)) }
                            )
                        }
                    }
                }
            }

            // Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBackground)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Text("Cancel", color = Color.White, fontSize = 12.sp)
                }
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(containerColor = AudGreen, contentColor = Color.Black),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("audio_studio_apply_btn")
                ) {
                    Text("Apply Audio Studio", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AudioSettingSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TextSecondary, fontSize = 11.sp)
            Text(valueText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun AudioChipButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, accent),
        modifier = Modifier.heightIn(min = 40.dp).testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
            Text(label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}
