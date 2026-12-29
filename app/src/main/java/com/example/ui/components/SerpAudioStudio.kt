package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import kotlin.math.roundToLong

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
    modifier: Modifier = Modifier,
    selectedClipId: String = "",
    onSelectClip: ((trackId: String, clip: AudioClipItem) -> Unit)? = null,
    onSplitSelectedClip: ((trackId: String, clipId: String) -> Unit)? = null
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Tracks & Mixer, 1=EQ & Gate, 2=FX & Duck, 3=Master

    val selectedClipPair: Pair<Int, Int>? = remember(config.tracks, selectedClipId) {
        if (selectedClipId.isBlank()) null
        else {
            var found: Pair<Int, Int>? = null
            config.tracks.forEachIndexed { tIdx, trk ->
                val cIdx = trk.clips.indexOfFirst { it.id == selectedClipId }
                if (cIdx >= 0) found = tIdx to cIdx
            }
            found
        }
    }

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
                            text = "LIVE DSP",
                            color = AudGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${formatAudioTimeMs(currentPlayheadMs)} / ${formatAudioTimeMs(totalDurationMs)}",
                    color = AudCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Tracks & Clips", "EQ & Gate", "FX & Duck", "Master").forEachIndexed { idx, label ->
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
                        // Waveform strip for current track (real decoded data only)
                        Surface(
                            color = Color(0xFF101318),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            if (waveform.isNotEmpty()) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("audio_studio_waveform_canvas")
                                ) {
                                    val count = waveform.size.coerceAtLeast(1)
                                    val stepX = size.width / count
                                    val midY = size.height / 2f
                                    waveform.forEachIndexed { idx, s ->
                                        val amp = s.peakNorm.coerceIn(0.05f, 1f) * midY
                                        val x = idx * stepX + stepX * 0.5f
                                        drawLine(
                                            color = AudCyan,
                                            start = Offset(x, midY - amp),
                                            end = Offset(x, midY + amp),
                                            strokeWidth = (stepX * 0.6f).coerceIn(1f, 3f)
                                        )
                                    }
                                    if (totalDurationMs > 0L) {
                                        val pX = ((currentPlayheadMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)) * size.width
                                        drawLine(color = AudAmber, start = Offset(pX, 0f), end = Offset(pX, size.height), strokeWidth = 2f)
                                    }
                                }
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "No decoded waveform available for active video",
                                        color = TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        // Real Media Picker Add Track Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tracks (${config.tracks.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                AudioChipButton("+ Music", Icons.Default.MusicNote, AudCyan, "add_music_btn") {
                                    onAddTrack(AudioTrackType.BACKGROUND_MUSIC)
                                }
                                AudioChipButton("+ SFX", Icons.AutoMirrored.Filled.VolumeUp, AudAmber, "add_sfx_btn") {
                                    onAddTrack(AudioTrackType.SOUND_EFFECT)
                                }
                                AudioChipButton("+ Voice", Icons.Default.Mic, AudRose, "add_voice_btn") {
                                    onAddTrack(AudioTrackType.VOICEOVER)
                                }
                            }
                        }

                        // Contextual Selected Audio Clip Editor
                        selectedClipPair?.let { (selTIdx, selCIdx) ->
                            val selTrack = config.tracks.getOrNull(selTIdx)
                            val selClip = selTrack?.clips?.getOrNull(selCIdx)
                            if (selTrack != null && selClip != null && selTrack.type != AudioTrackType.ORIGINAL_VIDEO) {
                                Surface(
                                    color = Color(0xFF142129),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, AudCyan.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("selected_audio_clip_inspector")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Selected Clip: ${selClip.title}",
                                                    color = AudCyan,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val fileHint = runCatching { Uri.parse(selClip.uri).lastPathSegment }.getOrNull().orEmpty()
                                                Text(
                                                    text = "Dur ${formatAudioTimeMs(selClip.durationMs)} • @${formatAudioTimeMs(selClip.timelineStartMs)}${if (fileHint.isNotBlank()) " • $fileHint" else ""}",
                                                    color = TextMuted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            FilterChip(
                                                selected = selClip.isMuted,
                                                onClick = {
                                                    onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) { it.copy(isMuted = !it.isMuted) })
                                                },
                                                label = { Text(if (selClip.isMuted) "Muted" else "Active", fontSize = 10.sp) },
                                                modifier = Modifier.heightIn(min = 40.dp).testTag("clip_mute_toggle")
                                            )
                                        }

                                        AudioSettingSlider(
                                            label = "Clip Gain",
                                            valueText = "${selClip.volumePercent.roundToInt()}%",
                                            value = selClip.volumePercent,
                                            range = 0f..200f
                                        ) { g ->
                                            onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) { it.copy(volumePercent = g) })
                                        }

                                        AudioSettingSlider(
                                            label = "Clip Stereo Pan",
                                            valueText = formatPanLabel(selClip.panBalance),
                                            value = selClip.panBalance,
                                            range = -1f..1f
                                        ) { p ->
                                            onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) { it.copy(panBalance = p) })
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                AudioSettingSlider(
                                                    label = "Clip Fade In",
                                                    valueText = "${String.format("%.1f", selClip.fadeInSec)}s",
                                                    value = selClip.fadeInSec,
                                                    range = 0f..5f
                                                ) { fIn ->
                                                    onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) { it.copy(fadeInSec = fIn) })
                                                }
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                AudioSettingSlider(
                                                    label = "Clip Fade Out",
                                                    valueText = "${String.format("%.1f", selClip.fadeOutSec)}s",
                                                    value = selClip.fadeOutSec,
                                                    range = 0f..5f
                                                ) { fOut ->
                                                    onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) { it.copy(fadeOutSec = fOut) })
                                                }
                                            }
                                        }

                                        // Clip Trim, Position, Split & Keyframe Quick Actions (>= 48.dp touch target compliance)
                                        @OptIn(ExperimentalLayoutApi::class)
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AudioChipButton("-0.25s Start", Icons.Default.ChevronLeft, AudAmber, "clip_nudge_left_btn") {
                                                onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) {
                                                    it.copy(timelineStartMs = (it.timelineStartMs - 250L).coerceAtLeast(0L))
                                                })
                                            }
                                            AudioChipButton("+0.25s Start", Icons.Default.ChevronRight, AudAmber, "clip_nudge_right_btn") {
                                                onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) {
                                                    it.copy(timelineStartMs = it.timelineStartMs + 250L)
                                                })
                                            }
                                            AudioChipButton("Trim In +0.25s", Icons.Default.ContentCut, AudCyan, "clip_trim_in_btn") {
                                                onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) {
                                                    MultitrackTimelineEngine.trimAudioClip(it, deltaStartMs = 250L, deltaEndMs = 0L)
                                                })
                                            }
                                            AudioChipButton("Trim Out -0.25s", Icons.Default.ContentCut, AudCyan, "clip_trim_out_btn") {
                                                onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) {
                                                    MultitrackTimelineEngine.trimAudioClip(it, deltaStartMs = 0L, deltaEndMs = -250L)
                                                })
                                            }
                                            if (onSplitSelectedClip != null) {
                                                AudioChipButton("Split @ Playhead", Icons.Default.CallSplit, AudGreen, "clip_split_btn") {
                                                    onSplitSelectedClip(selTrack.id, selClip.id)
                                                }
                                            }
                                            AudioChipButton("+ Volume Keyframe", Icons.Default.Diamond, AudPurple, "clip_add_kf_btn") {
                                                val localMs = (currentPlayheadMs - selClip.timelineStartMs)
                                                    .coerceIn(0L, selClip.durationMs.coerceAtLeast(1L))
                                                onConfigChange(updateClipInConfig(config, selTIdx, selCIdx) { clip ->
                                                    val nextKfs = (clip.keyframes.filterNot { kotlin.math.abs(it.timeMs - localMs) < 50L } +
                                                        AudioVolumeKeyframe(timeMs = localMs, gainPercent = clip.volumePercent))
                                                        .sortedBy { it.timeMs }
                                                    clip.copy(keyframes = nextKfs)
                                                })
                                            }
                                            AudioChipButton("Remove Clip", Icons.Default.DeleteOutline, AudRose, "clip_remove_btn") {
                                                val updatedTracks = config.tracks.mapIndexed { idx, t ->
                                                    if (idx != selTIdx) t
                                                    else t.copy(clips = t.clips.filterIndexed { cI, _ -> cI != selCIdx })
                                                }.filter { it.type == AudioTrackType.ORIGINAL_VIDEO || it.clips.isNotEmpty() }
                                                onConfigChange(config.copy(tracks = updatedTracks))
                                            }
                                        }

                                        if (selClip.keyframes.isNotEmpty()) {
                                            Text(
                                                text = "Keyframes (${selClip.keyframes.size}): " + selClip.keyframes.joinToString {
                                                    "@${formatAudioTimeMs(it.timeMs)}=${it.gainPercent.roundToInt()}%"
                                                },
                                                color = AudPurple,
                                                fontSize = 10.sp,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (config.tracks.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No extra audio tracks added. Video audio (A1) plays by default. Tap + Music, + SFX, or + Voice to import real audio.",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        } else {
                            config.tracks.forEachIndexed { tIdx, track ->
                                Surface(
                                    color = Color(0xFF171B22),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, GlassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("audio_track_card_${track.type.name}")
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(track.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = "${track.type.label} • ${track.clips.size} clip(s)",
                                                    color = TextMuted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                FilterChip(
                                                    selected = track.isMuted,
                                                    onClick = {
                                                        val updated = config.tracks.toMutableList()
                                                        updated[tIdx] = track.copy(isMuted = !track.isMuted)
                                                        onConfigChange(config.copy(tracks = updated))
                                                    },
                                                    label = { Text("Mute", fontSize = 10.sp) },
                                                    modifier = Modifier.heightIn(min = 48.dp).testTag("track_mute_${track.type.name}")
                                                )
                                                FilterChip(
                                                    selected = track.isSolo,
                                                    onClick = {
                                                        val updated = config.tracks.toMutableList()
                                                        updated[tIdx] = track.copy(isSolo = !track.isSolo)
                                                        onConfigChange(config.copy(tracks = updated))
                                                    },
                                                    label = { Text("Solo", fontSize = 10.sp) },
                                                    modifier = Modifier.heightIn(min = 48.dp).testTag("track_solo_${track.type.name}")
                                                )
                                                if (track.type != AudioTrackType.ORIGINAL_VIDEO) {
                                                    IconButton(
                                                        onClick = {
                                                            val updated = config.tracks.filterIndexed { i, _ -> i != tIdx }
                                                            onConfigChange(config.copy(tracks = updated))
                                                        },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete track", tint = AudRose, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                        AudioSettingSlider("Track Gain", "${track.trackGain.roundToInt()}%", track.trackGain, 0f..200f) { g ->
                                            val updated = config.tracks.toMutableList()
                                            updated[tIdx] = track.copy(trackGain = g)
                                            onConfigChange(config.copy(tracks = updated))
                                        }
                                        AudioSettingSlider("Stereo Pan", formatPanLabel(track.panBalance), track.panBalance, -1f..1f) { p ->
                                            val updated = config.tracks.toMutableList()
                                            updated[tIdx] = track.copy(panBalance = p)
                                            onConfigChange(config.copy(tracks = updated))
                                        }

                                        if (track.clips.isNotEmpty() && track.type != AudioTrackType.ORIGINAL_VIDEO) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                track.clips.forEach { clip ->
                                                    val isSel = clip.id == selectedClipId
                                                    Surface(
                                                        onClick = {
                                                            onSelectClip?.invoke(track.id, clip)
                                                            onSeek(clip.timelineStartMs)
                                                        },
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (isSel) AudCyan.copy(alpha = 0.25f) else Color(0xFF202530),
                                                        border = BorderStroke(1.dp, if (isSel) AudCyan else GlassBorder),
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Text(
                                                                text = clip.title,
                                                                color = Color.White,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = "${formatAudioTimeMs(clip.durationMs)} @${formatAudioTimeMs(clip.timelineStartMs)}",
                                                                color = AudCyan,
                                                                fontSize = 9.sp
                                                            )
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

                    1 -> {
                        // EQ & Threshold Noise Gate Tab
                        Text("5-Band Parametric Equalizer", color = AudCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                    modifier = Modifier.heightIn(min = 48.dp)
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Threshold Noise Gate", color = AudAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Attenuates quiet passages below threshold (amplitude gate, not spectral AI denoise)",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = nr.enabled,
                                onCheckedChange = { onConfigChange(config.copy(noiseReduction = nr.copy(enabled = it))) },
                                modifier = Modifier.testTag("noise_gate_switch")
                            )
                        }
                        if (nr.enabled) {
                            AudioSettingSlider("Gate Attenuation", "${(nr.strength * 100).roundToInt()}%", nr.strength, 0f..1f) {
                                onConfigChange(config.copy(noiseReduction = nr.copy(strength = it)))
                            }
                            AudioSettingSlider("Gate Threshold", "${nr.noiseGateThresholdDb.roundToInt()} dB", nr.noiseGateThresholdDb, -60f..-20f) {
                                onConfigChange(config.copy(noiseReduction = nr.copy(noiseGateThresholdDb = it)))
                            }
                        }
                    }

                    2 -> {
                        // FX & Ducking Tab
                        val fx = config.effects
                        Text("Fades & Delay/Echo Feedback", color = AudPurple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        AudioSettingSlider("Master Track Fade In", "${String.format("%.1f", fx.fadeInSec)}s", fx.fadeInSec, 0f..5f) {
                            onConfigChange(config.copy(effects = fx.copy(fadeInSec = it)))
                        }
                        AudioSettingSlider("Master Track Fade Out", "${String.format("%.1f", fx.fadeOutSec)}s", fx.fadeOutSec, 0f..5f) {
                            onConfigChange(config.copy(effects = fx.copy(fadeOutSec = it)))
                        }
                        AudioSettingSlider("Delay Room Blend", "${(fx.reverbAmount * 100).roundToInt()}%", fx.reverbAmount, 0f..1f) {
                            onConfigChange(config.copy(effects = fx.copy(reverbAmount = it)))
                        }
                        AudioSettingSlider("Echo Delay Feedback", "${(fx.echoFeedback * 100).roundToInt()}%", fx.echoFeedback, 0f..0.8f) {
                            onConfigChange(config.copy(effects = fx.copy(echoFeedback = it)))
                        }
                        AudioSettingSlider("Echo Delay Time", "${fx.echoDelayMs} ms", fx.echoDelayMs.toFloat(), 50f..1000f) {
                            onConfigChange(config.copy(effects = fx.copy(echoDelayMs = it.roundToLong())))
                        }

                        HorizontalDivider(color = GlassBorder)

                        val dk = config.ducking
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto Music Ducking", color = AudRose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Lowers A2 Music volume under A3 Voiceover / dialogue intervals",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = dk.enabled,
                                onCheckedChange = { onConfigChange(config.copy(ducking = dk.copy(enabled = it))) },
                                modifier = Modifier.testTag("ducking_switch")
                            )
                        }
                        if (dk.enabled) {
                            AudioSettingSlider("Ducking Threshold", "${dk.thresholdDb.roundToInt()} dB", dk.thresholdDb, -40f..-10f) {
                                onConfigChange(config.copy(ducking = dk.copy(thresholdDb = it)))
                            }
                            AudioSettingSlider("Music Attenuation", "${dk.reductionDb.roundToInt()} dB", dk.reductionDb, -24f..-3f) {
                                onConfigChange(config.copy(ducking = dk.copy(reductionDb = it)))
                            }
                        }
                    }

                    3 -> {
                        // Master Tab
                        Text("Master Output & Soft-Knee Limiter", color = AudGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        AudioSettingSlider("Master Volume", "${config.masterVolume.roundToInt()}%", config.masterVolume, 0f..200f) {
                            onConfigChange(config.copy(masterVolume = it))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Output Limiter (Anti-Clip)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Soft-knee compression & ceiling clamp prevents 0 dBFS clipping", color = TextMuted, fontSize = 10.sp)
                            }
                            Switch(
                                checked = config.masterLimiterEnabled,
                                onCheckedChange = { onConfigChange(config.copy(masterLimiterEnabled = it)) },
                                modifier = Modifier.testTag("limiter_switch")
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

private fun updateClipInConfig(
    config: AudioStudioConfig,
    trackIdx: Int,
    clipIdx: Int,
    transform: (AudioClipItem) -> AudioClipItem
): AudioStudioConfig {
    val updatedTracks = config.tracks.mapIndexed { tI, track ->
        if (tI != trackIdx) track
        else track.copy(
            clips = track.clips.mapIndexed { cI, clip ->
                if (cI == clipIdx) transform(clip) else clip
            }
        )
    }
    return config.copy(tracks = updatedTracks)
}

private fun formatPanLabel(pan: Float): String {
    val pct = (pan * 100f).roundToInt()
    return when {
        pct < -2 -> "${kotlin.math.abs(pct)}% L"
        pct > 2 -> "$pct% R"
        else -> "Center"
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
        modifier = Modifier.heightIn(min = 48.dp).testTag(tag)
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
