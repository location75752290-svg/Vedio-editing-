package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinalCutVariantEngine
import com.example.domain.model.*
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

/**
 * FinalCutComparisonScreen enables side-by-side comparison of the Original Timeline
 * against 5 non-destructive edit variants (Director Cut, Tight Cut, Fast Social Cut, Cinematic Cut, Dialogue Focus Cut).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinalCutComparisonScreen(
    projectId: String,
    onNavigateBack: () -> Unit,
    onApplyVariant: (FinalCutVariantModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val variantEngine = remember { FinalCutVariantEngine() }

    val sampleShots = remember {
        listOf(
            ProductionShot(
                shotId = "shot_comp_1",
                projectId = projectId,
                sceneId = "scene_1",
                sceneNumber = 1,
                shotNumber = 1,
                shotType = CinematicShotType.WIDE,
                cameraMovement = CameraDirectionType.DRONE_SHOT,
                lens = "24mm",
                aperture = "f/2.8",
                durationSeconds = 4.0f,
                visualPrompt = "Wide aerial skyline of Neo Cyber City",
                status = ProductionShotStatus.APPROVED
            ),
            ProductionShot(
                shotId = "shot_comp_2",
                projectId = projectId,
                sceneId = "scene_1",
                sceneNumber = 1,
                shotNumber = 2,
                shotType = CinematicShotType.MEDIUM,
                cameraMovement = CameraDirectionType.TRACKING_SHOT,
                lens = "35mm",
                aperture = "f/2.0",
                durationSeconds = 3.5f,
                visualPrompt = "Medium tracking Vance into rain alley",
                status = ProductionShotStatus.APPROVED
            ),
            ProductionShot(
                shotId = "shot_comp_3",
                projectId = projectId,
                sceneId = "scene_2",
                sceneNumber = 2,
                shotNumber = 1,
                shotType = CinematicShotType.CLOSE_UP,
                cameraMovement = CameraDirectionType.DOLLY_IN,
                lens = "50mm",
                aperture = "f/1.8",
                durationSeconds = 3.0f,
                visualPrompt = "Close-up optic scanner",
                status = ProductionShotStatus.APPROVED
            )
        )
    }

    val originalDuration = remember { sampleShots.sumOf { it.durationSeconds.toDouble() }.toFloat() }
    val variants = remember { variantEngine.generateVariants(projectId, sampleShots, null) }
    var selectedVariantIndex by remember { mutableIntStateOf(1) } // Default to Tight Cut
    val currentVariant = variants.getOrElse(selectedVariantIndex) { variants.first() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "BEFORE / AFTER CUT COMPARISON",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBackground)
            )
        },
        containerColor = ObsidianBackground
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 60.dp)
        ) {
            // Variant Chip Selector
            item {
                Text("Select Target Edit Variant:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(variants.indices.toList()) { idx ->
                        val v = variants[idx]
                        FilterChip(
                            selected = selectedVariantIndex == idx,
                            onClick = { selectedVariantIndex = idx },
                            label = { Text(v.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF9D4EDD),
                                selectedLabelColor = Color.White,
                                containerColor = CharcoalSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }

            // Side by Side Summary Card
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Original Timeline Column
                    GlassCard(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        backgroundColor = CharcoalSurface
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ORIGINAL TIMELINE", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text("Runtime: ${String.format("%.1f", originalDuration)}s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Shots: ${sampleShots.size}", color = TextSecondary, fontSize = 11.sp)
                            Text("Trims: None (Raw)", color = TextSecondary, fontSize = 11.sp)
                            Text("Transitions: Straight cuts", color = TextSecondary, fontSize = 11.sp)
                        }
                    }

                    // Proposed Variant Column
                    GlassCard(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        backgroundColor = CharcoalSurface,
                        borderColor = Color(0xFF9D4EDD).copy(alpha = 0.6f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("PROPOSED CUT", color = Color(0xFF9D4EDD), fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text("Runtime: ${String.format("%.1f", currentVariant.estimatedDurationSeconds)}s", color = Color(0xFF00E676), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            val delta = originalDuration - currentVariant.estimatedDurationSeconds
                            Text("Delta: -${String.format("%.1f", delta)}s (${((delta / originalDuration) * 100).toInt()}%)", color = Color(0xFF00E676), fontSize = 11.sp)
                            Text("Target: ${currentVariant.targetPlatform.displayName}", color = TextSecondary, fontSize = 11.sp)
                            Text("Transitions: ${currentVariant.transitionsApplied.firstOrNull() ?: "Cut"}", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Variant Description & Operation Log
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(currentVariant.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(currentVariant.description, color = TextSecondary, fontSize = 11.sp)

                        HorizontalDivider(color = GlassBorder, thickness = 0.5.dp)

                        Text("Scheduled Non-Destructive Operations:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        currentVariant.trimDurations.forEach { (shotId, newDur) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Trim $shotId -> ${String.format("%.1f", newDur)}s", color = TextMuted, fontSize = 10.sp)
                                Text("Lossless in-point trim", color = Color(0xFF00E5FF), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            // Action Buttons: PREVIEW ORIGINAL, PREVIEW FINAL, APPLY VARIANT
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { Toast.makeText(context, "Playing original unedited timeline preview", Toast.LENGTH_SHORT).show() },
                        colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurfaceVariant, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Text("Preview Original", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { Toast.makeText(context, "Simulating ${currentVariant.name} playback", Toast.LENGTH_SHORT).show() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9D4EDD), contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Text("Preview Variant", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onApplyVariant(currentVariant)
                        Toast.makeText(context, "Applied '${currentVariant.name}' to project timeline!", Toast.LENGTH_SHORT).show()
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676), contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("apply_final_cut_variant_btn")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Proposed Cut Non-Destructively", fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
