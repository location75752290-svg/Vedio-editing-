package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.domain.model.PlatformPreset
import com.example.engine.ExportMaster
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerpProExportStudioPanel(
    projectTitle: String,
    videoUri: Uri?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedResolution by remember { mutableStateOf("1080p (FHD)") }
    var selectedFramerate by remember { mutableStateOf("60 fps") }
    var selectedCodec by remember { mutableStateOf("H.264 (AVC)") }
    var selectedBitrateMode by remember { mutableStateOf("Balanced (25 Mbps)") }
    var customBitrateMbps by remember { mutableFloatStateOf(25f) }
    var selectedPlatformPreset by remember { mutableStateOf("None / Universal") }
    var selectedAudioChannel by remember { mutableStateOf("Stereo") }
    var selectedAudioBitrate by remember { mutableStateOf("320 kbps AAC") }
    var selectedSampleRate by remember { mutableStateOf("48 kHz") }

    var exportState by remember { mutableStateOf(GallerySaveButtonState.IDLE) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var savedGalleryUri by remember { mutableStateOf<Uri?>(null) }
    var savedFileSize by remember { mutableLongStateOf(0L) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val resolutions = listOf("4K (Ultra HD)", "1080p (FHD)", "720p (HD)", "480p (SD)")
    val framerates = listOf("60 fps", "30 fps", "24 fps")
    val codecs = listOf("H.264 (AVC)", "H.265 (HEVC)", "AV1", "ProRes 422")
    val bitrateModes = listOf("High (50 Mbps)", "Balanced (25 Mbps)", "Compact (10 Mbps)", "Custom")
    val platformPresets = listOf("None / Universal", "YouTube", "Instagram Reels", "TikTok", "Cinematic 2.39:1", "9:16 Story", "1:1 Square")
    val audioChannels = listOf("Stereo", "5.1 Surround")
    val audioBitrates = listOf("320 kbps AAC", "192 kbps AAC")
    val sampleRates = listOf("48 kHz", "44.1 kHz")

    fun triggerExport() {
        val src = videoUri
        if (src == null) {
            Toast.makeText(context, "No video source available for export.", Toast.LENGTH_SHORT).show()
            return
        }
        if (exportState == GallerySaveButtonState.SAVING) return

        coroutineScope.launch {
            exportState = GallerySaveButtonState.SAVING
            exportProgress = 0f
            val result = ExportMaster.getInstance(context).exportAndSaveToGallery(
                projectTitle = if (projectTitle.isNotBlank()) projectTitle else "StoryForge_Export",
                inputUriString = src.toString(),
                resolution = selectedResolution,
                framerate = selectedFramerate,
                codec = selectedCodec,
                filterName = selectedPlatformPreset,
                onProgress = { progress, _ ->
                    exportProgress = progress
                }
            )
            if (result.success && result.contentUri != null) {
                savedGalleryUri = result.contentUri
                savedFileSize = result.fileSizeBytes
                exportState = GallerySaveButtonState.SUCCESS
                showSuccessDialog = true
            } else {
                errorMessage = result.errorMessage ?: "Failed to verify exported video in MediaStore."
                exportState = GallerySaveButtonState.FAILURE
                showErrorDialog = true
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xE60A0D14))
            .padding(16.dp)
            .testTag("serp_export_studio_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ElectricBlue, RadiantPink))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White)
                    }
                    Column {
                        Text(
                            text = "SERP PRO UNIFIED EXPORT STUDIO",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Source-Copy Gallery Save • Verified Copy (No Re-Encoding)",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("close_export_studio_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                }
            }

            HorizontalDivider(color = GlassBorder)

            Text(
                text = "Note: This panel performs a direct source-copy save via ExportMaster without re-encoding resolution, framerate, codec, or presets. Use the main Video Editor for Media3 Transformer rendering.",
                color = TextMuted,
                fontSize = 11.sp
            )

            // Platform Presets Section
            Text("PLATFORM & ASPECT PRESET", color = ElectricBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                platformPresets.forEach { preset ->
                    val selected = selectedPlatformPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { selectedPlatformPreset = preset },
                        label = { Text(preset, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("preset_chip_${preset.lowercase().replace(Regex("[^a-z0-9]"), "_")}")
                    )
                }
            }

            // Resolution & Framerate
            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("VIDEO CONTAINER & RESOLUTION", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        resolutions.forEach { res ->
                            val selected = selectedResolution == res
                            Button(
                                onClick = { selectedResolution = res },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) ElectricBlue else CharcoalSurface,
                                    contentColor = if (selected) Color.Black else TextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("res_btn_${res.take(4)}")
                            ) {
                                Text(res.substringBefore(" "), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("FRAME RATE", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        framerates.forEach { fps ->
                            val selected = selectedFramerate == fps
                            OutlinedButton(
                                onClick = { selectedFramerate = fps },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) ElectricBlue.copy(alpha = 0.2f) else Color.Transparent,
                                    contentColor = if (selected) ElectricBlue else TextSecondary
                                ),
                                border = BorderStroke(1.dp, if (selected) ElectricBlue else GlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("fps_btn_${fps.take(2)}")
                            ) {
                                Text(fps, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Codec & Bitrate Mode
            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("VIDEO CODEC", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        codecs.forEach { codec ->
                            val selected = selectedCodec == codec
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCodec = codec },
                                label = { Text(codec, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RadiantPink.copy(alpha = 0.2f),
                                    selectedLabelColor = RadiantPink
                                ),
                                modifier = Modifier.testTag("codec_chip_${codec.take(4)}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("BITRATE & QUALITY", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bitrateModes.forEach { mode ->
                            val selected = selectedBitrateMode == mode
                            OutlinedButton(
                                onClick = { selectedBitrateMode = mode },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) RadiantPink.copy(alpha = 0.2f) else Color.Transparent,
                                    contentColor = if (selected) RadiantPink else TextSecondary
                                ),
                                border = BorderStroke(1.dp, if (selected) RadiantPink else GlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("bitrate_mode_${mode.take(4)}")
                            ) {
                                Text(mode.substringBefore(" "), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (selectedBitrateMode == "Custom") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Custom Target Bitrate", color = TextSecondary, fontSize = 12.sp)
                                Text("${customBitrateMbps.toInt()} Mbps", color = RadiantPink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Slider(
                                value = customBitrateMbps,
                                onValueChange = { customBitrateMbps = it },
                                valueRange = 5f..100f,
                                colors = SliderDefaults.colors(thumbColor = RadiantPink, activeTrackColor = RadiantPink),
                                modifier = Modifier.testTag("custom_bitrate_slider")
                            )
                        }
                    }
                }
            }

            // Audio Export Options
            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AUDIO MULTITRACK MIXDOWN", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        audioChannels.forEach { ch ->
                            val selected = selectedAudioChannel == ch
                            FilterChip(
                                selected = selected,
                                onClick = { selectedAudioChannel = ch },
                                label = { Text(ch, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                    selectedLabelColor = ElectricBlue
                                )
                            )
                        }
                        audioBitrates.forEach { ab ->
                            val selected = selectedAudioBitrate == ab
                            FilterChip(
                                selected = selected,
                                onClick = { selectedAudioBitrate = ab },
                                label = { Text(ab, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                    selectedLabelColor = ElectricBlue
                                )
                            )
                        }
                    }
                }
            }

            // Export Progress / Action Button
            if (exportState == GallerySaveButtonState.SAVING) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, ElectricBlue)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Saving source-copy to Gallery...", color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text("${(exportProgress * 100).toInt()}%", color = ElectricBlue, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { exportProgress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = ElectricBlue,
                            trackColor = CharcoalSurfaceVariant
                        )
                        Text(
                            "Copying and verifying source video (no Media3 transcoding)",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                Button(
                    onClick = ::triggerExport,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_render_export_button")
                ) {
                    Icon(Icons.Default.FileDownloadDone, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE SOURCE COPY TO GALLERY", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    if (showSuccessDialog && savedGalleryUri != null) {
        GallerySaveSuccessDialog(
            contentUri = savedGalleryUri!!,
            fileSizeBytes = savedFileSize,
            displayName = "${projectTitle.ifBlank { "StoryForge_Export" }}.mp4",
            onDismiss = {
                showSuccessDialog = false
                onClose()
            }
        )
    }

    if (showErrorDialog) {
        GallerySaveErrorDialog(
            errorMessage = errorMessage,
            onRetry = ::triggerExport,
            onDismiss = { showErrorDialog = false }
        )
    }
}
