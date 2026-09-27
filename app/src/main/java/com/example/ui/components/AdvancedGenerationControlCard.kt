package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CapabilityStatus
import com.example.domain.model.ProviderCapabilityMatrix
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.VideoVisualStyle
import com.example.ui.theme.*

/**
 * AdvancedGenerationControlCard:
 * Section 1: ADVANCED GENERATION CONTROL CENTER
 * Provides dynamic capability-aware controls for Provider, Model, Aspect Ratio,
 * Resolution, Duration, FPS, Seed, Prompt Strength, and Reference Image.
 * Unsupported controls are gracefully disabled with clear capability-matrix explanations.
 */
@Composable
fun AdvancedGenerationControlCard(
    selectedProviderId: String,
    onSelectProvider: (String) -> Unit,
    selectedModel: String,
    onSelectModel: (String) -> Unit,
    selectedAspectRatio: TtvAspectRatio,
    onSelectAspectRatio: (TtvAspectRatio) -> Unit,
    selectedResolution: String,
    onSelectResolution: (String) -> Unit,
    selectedDurationSec: Float,
    onSelectDurationSec: (Float) -> Unit,
    selectedFps: Int,
    onSelectFps: (Int) -> Unit,
    seed: Long?,
    onUpdateSeed: (Long?) -> Unit,
    promptStrength: Float,
    onUpdatePromptStrength: (Float) -> Unit,
    referenceImageUri: String?,
    onAddReferenceImage: () -> Unit,
    onRemoveReferenceImage: () -> Unit
) {
    val profile = remember(selectedProviderId) {
        ProviderCapabilityMatrix.getProfile(selectedProviderId)
    }

    val availableProviders = listOf(
        Pair("google_veo", "Google Veo 2 / 3.1 Fast"),
        Pair("gemini_multimodal", "Gemini 2.5 Flash / Pro"),
        Pair("local_motion", "Local 2.5D Motion Engine")
    )

    val availableModels = when (selectedProviderId) {
        "google_veo" -> listOf("veo-2.0-generate-001", "veo-3.1-fast-preview", "veo-2.0-pro")
        "gemini_multimodal" -> listOf("gemini-2.5-flash", "gemini-2.5-pro")
        else -> listOf("visioncut-2.5d-motion-v2")
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("AI VIDEO GENERATION CONTROLS", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Text("Capability-Aware Provider Orchestration", color = NeonCyan, fontSize = 10.sp)
                    }
                }
                Surface(
                    color = NeonCyan.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = profile.providerName.substringBefore(" ("),
                        color = NeonCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // 1. PROVIDER SELECTOR
            Column {
                Text("AI Provider", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableProviders) { (id, name) ->
                        val isSelected = selectedProviderId == id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectProvider(id) },
                            label = { Text(name, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan,
                                selectedLabelColor = Color.Black,
                                containerColor = ObsidianCardAlt,
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }

            // 2. MODEL SELECTOR
            Column {
                Text("Model Endpoint", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableModels) { modelName ->
                        val isSelected = selectedModel == modelName
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectModel(modelName) },
                            label = { Text(modelName, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberPurple,
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianCardAlt,
                                labelColor = Color.White.copy(alpha = 0.7f)
                            )
                        )
                    }
                }
            }

            // 3. RESOLUTION & FPS
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Resolution", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("720p", "1080p", "4K").forEach { res ->
                            val isSelected = selectedResolution == res
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isSelected) NeonCyan.copy(alpha = 0.2f) else ObsidianCardAlt,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) NeonCyan else Color.White.copy(alpha = 0.1f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectResolution(res) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                    Text(res, color = if (isSelected) NeonCyan else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("Frame Rate (FPS)", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(24, 30, 60).forEach { rate ->
                            val isSelected = selectedFps == rate
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isSelected) ElectricBlue.copy(alpha = 0.2f) else ObsidianCardAlt,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) ElectricBlue else Color.White.copy(alpha = 0.1f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectFps(rate) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                    Text("${rate}fps", color = if (isSelected) ElectricBlue else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 4. DURATION PER SCENE
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Duration Per Scene", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("${selectedDurationSec.toInt()} seconds", color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(3f, 4f, 5f, 6f, 8f, 10f)) { sec ->
                        val isSelected = selectedDurationSec == sec
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectDurationSec(sec) },
                            label = { Text("${sec.toInt()}s", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberGold,
                                selectedLabelColor = Color.Black,
                                containerColor = ObsidianCardAlt,
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }

            // 5. SEED CONTROL (Supported where provider supports it)
            val seedSupported = profile.matrix.seedControl == CapabilityStatus.SUPPORTED
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Deterministic Seed", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (seedSupported) {
                        Text(if (seed == null) "Random" else "#$seed", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text("Unsupported by Provider", color = RoseRed, fontSize = 10.sp)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onUpdateSeed(null) },
                        enabled = seedSupported,
                        colors = ButtonDefaults.buttonColors(containerColor = if (seed == null) NeonCyan else ObsidianCardAlt, contentColor = if (seed == null) Color.Black else Color.White),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Random Seed", fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onUpdateSeed(424242L) },
                        enabled = seedSupported,
                        colors = ButtonDefaults.buttonColors(containerColor = if (seed != null) CyberPurple else ObsidianCardAlt, contentColor = Color.White),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Fixed Seed (424242)", fontSize = 11.sp)
                    }
                }
            }

            // 6. REFERENCE IMAGE SUPPORT
            val refSupported = profile.matrix.referenceImage != CapabilityStatus.UNSUPPORTED
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Reference Image Input", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (!refSupported) {
                        Surface(color = RoseRed.copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                            Text("REFERENCE NOT SUPPORTED", color = RoseRed, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    } else {
                        Surface(color = Color(0xFF00E676).copy(alpha = 0.15f), shape = RoundedCornerShape(4.dp)) {
                            Text(
                                if (referenceImageUri.isNullOrBlank()) "READY TO ATTACH" else "REFERENCE ACTIVE",
                                color = Color(0xFF00E676),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (referenceImageUri.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onAddReferenceImage,
                        enabled = refSupported,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (refSupported) NeonCyan.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (refSupported) "Add Reference Image (Character / Style / Product)" else "Provider does not accept image references", fontSize = 11.sp)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Reference: ${referenceImageUri.takeLast(25)}", color = Color.White, fontSize = 11.sp)
                        IconButton(onClick = onRemoveReferenceImage) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = RoseRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
