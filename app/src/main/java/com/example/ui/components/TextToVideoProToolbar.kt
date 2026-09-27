package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * TextToVideoProToolbar:
 * Creator-grade quick-access tool chips for Story Director, Characters, Locations, Style Lock,
 * Continuity, B-Roll, Shot Director, Match Cuts, Pacing, Sound Design, Color Continuity, Polish, and Final Cut.
 */
@Composable
fun TextToVideoProToolbar(
    onOpenStoryDirector: () -> Unit,
    onOpenCharacters: () -> Unit,
    onOpenLocations: () -> Unit,
    onOpenStyleLock: () -> Unit,
    onOpenContinuity: () -> Unit,
    onOpenBRoll: () -> Unit,
    onOpenHistory: () -> Unit,
    hasContinuityIssues: Boolean = false,
    onOpenShotDirector: (() -> Unit)? = null,
    onOpenMatchCuts: (() -> Unit)? = null,
    onOpenPacing: (() -> Unit)? = null,
    onOpenSoundDesign: (() -> Unit)? = null,
    onOpenColorContinuity: (() -> Unit)? = null,
    onOpenCinematicPolish: (() -> Unit)? = null,
    onOpenMultiScenePlanner: (() -> Unit)? = null,
    onOpenFinalCutReview: (() -> Unit)? = null,
    onOpenProviderMatrix: (() -> Unit)? = null,
    onOpenMediaStorage: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            ProToolChip(
                label = "Story Director",
                icon = Icons.Default.AutoAwesome,
                tint = NeonCyan,
                onClick = onOpenStoryDirector
            )
        }
        item {
            ProToolChip(
                label = "Cast & Identity",
                icon = Icons.Default.Person,
                tint = CyberPurple,
                onClick = onOpenCharacters
            )
        }
        if (onOpenShotDirector != null) {
            item {
                ProToolChip(
                    label = "Shot & Lens",
                    icon = Icons.Default.CameraAlt,
                    tint = NeonCyan,
                    onClick = onOpenShotDirector
                )
            }
        }
        if (onOpenMultiScenePlanner != null) {
            item {
                ProToolChip(
                    label = "Scene Planner",
                    icon = Icons.Default.PlaylistPlay,
                    tint = ElectricBlue,
                    onClick = onOpenMultiScenePlanner
                )
            }
        }
        if (onOpenCinematicPolish != null) {
            item {
                ProToolChip(
                    label = "Cinematic Polish",
                    icon = Icons.Default.Stars,
                    tint = AmberGold,
                    onClick = onOpenCinematicPolish
                )
            }
        }
        if (onOpenMatchCuts != null) {
            item {
                ProToolChip(
                    label = "Match Cuts",
                    icon = Icons.Default.SwapCalls,
                    tint = NeonCyan,
                    onClick = onOpenMatchCuts
                )
            }
        }
        if (onOpenPacing != null) {
            item {
                ProToolChip(
                    label = "AI Pacing",
                    icon = Icons.Default.Speed,
                    tint = AmberGold,
                    onClick = onOpenPacing
                )
            }
        }
        if (onOpenSoundDesign != null) {
            item {
                ProToolChip(
                    label = "Sound Design",
                    icon = Icons.Default.VolumeUp,
                    tint = Color(0xFF00E676),
                    onClick = onOpenSoundDesign
                )
            }
        }
        if (onOpenColorContinuity != null) {
            item {
                ProToolChip(
                    label = "Color Continuity",
                    icon = Icons.Default.Palette,
                    tint = ElectricBlue,
                    onClick = onOpenColorContinuity
                )
            }
        }
        item {
            ProToolChip(
                label = "Set & Locations",
                icon = Icons.Default.Place,
                tint = ElectricBlue,
                onClick = onOpenLocations
            )
        }
        item {
            ProToolChip(
                label = "Style Lock",
                icon = Icons.Default.Palette,
                tint = NeonCyan,
                onClick = onOpenStyleLock
            )
        }
        item {
            ProToolChip(
                label = "13D Continuity",
                icon = if (hasContinuityIssues) Icons.Default.Warning else Icons.Default.FactCheck,
                tint = if (hasContinuityIssues) AmberGold else EmeraldGreen,
                onClick = onOpenContinuity
            )
        }
        item {
            ProToolChip(
                label = "B-Roll Cutaways",
                icon = Icons.Default.Videocam,
                tint = NeonCyan,
                onClick = onOpenBRoll
            )
        }
        if (onOpenFinalCutReview != null) {
            item {
                ProToolChip(
                    label = "Final Cut Audit",
                    icon = Icons.Default.Verified,
                    tint = EmeraldGreen,
                    onClick = onOpenFinalCutReview
                )
            }
        }
        if (onOpenProviderMatrix != null) {
            item {
                ProToolChip(
                    label = "Provider Matrix",
                    icon = Icons.Default.Hub,
                    tint = NeonCyan,
                    onClick = onOpenProviderMatrix
                )
            }
        }
        item {
            ProToolChip(
                label = "Snapshots & History",
                icon = Icons.Default.History,
                tint = Color.White.copy(alpha = 0.8f),
                onClick = onOpenHistory
            )
        }
        if (onOpenMediaStorage != null) {
            item {
                ProToolChip(
                    label = "Media Storage",
                    icon = Icons.Default.Storage,
                    tint = AmberGold,
                    onClick = onOpenMediaStorage
                )
            }
        }
    }
}

@Composable
private fun ProToolChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
