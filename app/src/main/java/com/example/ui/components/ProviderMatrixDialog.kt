package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.CapabilitySupportLevel
import com.example.domain.model.ProviderCapabilityMatrix
import com.example.domain.model.ProviderCapabilityProfile
import com.example.ui.theme.*

/**
 * ProviderMatrixDialog:
 * Complete transparency audit for all integrated AI video/audio/image engines.
 * Displays real-world capabilities without claiming unsupported features.
 */
@Composable
fun ProviderMatrixDialog(
    onDismiss: () -> Unit
) {
    val profiles = ProviderCapabilityMatrix.PROFILES

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .padding(6.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Hub, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Provider Capability Matrix", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Real Capabilities & Honesty Specifications", color = NeonCyan, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(profiles) { profile ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(profile.providerName, color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(profile.description, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)

                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                                Spacer(modifier = Modifier.height(8.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    CapabilityRow("Video Generation", if (profile.supportsVideo) "✓ Supported" else "✕ Unsupported", profile.supportsVideo)
                                    CapabilityRow("Keyframe Image", if (profile.supportsImage) "✓ Supported" else "✕ Unsupported", profile.supportsImage)
                                    CapabilityRow("Text / Script", if (profile.supportsText) "✓ Supported" else "✕ Unsupported", profile.supportsText)
                                    CapabilityRow("Reference Images", profile.referenceImageSupport.label, profile.referenceImageSupport.isNativelySupported)
                                    CapabilityRow("Character Consistency", profile.characterConsistencySupport.label, profile.characterConsistencySupport.isNativelySupported)
                                    CapabilityRow("Camera Instructions", if (profile.cameraInstructionsSupport) "✓ Prompted Specification" else "✕ Unsupported", profile.cameraInstructionsSupport)
                                    CapabilityRow("Max Resolution", profile.maxResolution, true)
                                    CapabilityRow("Audio / Lip Sync", "${profile.supportsAudio.label} / ${profile.supportsLipSync.label}", profile.supportsAudio.isNativelySupported)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close Matrix", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CapabilityRow(label: String, value: String, isSupported: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
        Text(
            value,
            color = if (isSupported) Color(0xFF00E676) else AmberGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
